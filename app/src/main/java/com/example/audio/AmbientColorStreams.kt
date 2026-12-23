package com.example.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Shared real-time stereo DSP stage for all ambient soundscapes.
 *
 * Signal chain per channel:
 *   Dual Independent xoshiro256++ PRNGs -> Gaussian / Color Synthesis ->
 *   2nd-order Butterworth DC & Subsonic Protection (25 Hz full-range, or 80 Hz + 185 Hz warmth
 *   shelf in Phone Speaker Mode) -> Optional Organic Breathing Modulation (0.05–0.15 Hz, ±1.5 dB) ->
 *   ITU-R BS.1770-4 (-20 LUFS) Gain Calibration -> Transparent Soft-Knee Limiter (tanh) ->
 *   32-bit Float Output (or 1-LSB TPDF-Dithered 16-bit PCM).
 */
internal abstract class BaseAmbientStream(
    protected val sampleRate: Int,
    seed: Long,
    initialConfig: AmbientDspConfig,
    private val applySpeakerWarmthShelf: Boolean = true,
) : AmbientSoundSynthesizer.AmbientSoundStream {

    protected val rngL = Xoshiro256PlusPlus(seed xor 0x6A09E667F3BCC909L)
    protected val rngR = Xoshiro256PlusPlus((seed * 6364136223846793005L) xor 0xBB67AE8584CAA73BUL.toLong())
    private val ditherRng = Xoshiro256PlusPlus(seed xor 0x3C6EF372FE94F82BL)

    @Volatile
    private var liveConfig: AmbientDspConfig = initialConfig

    private var appliedSpeakerMode: Boolean = initialConfig.phoneSpeakerMode
    private var speakerBlend: Double = if (initialConfig.phoneSpeakerMode) 1.0 else 0.0
    private val speakerBlendAlpha = 1.0 - exp(-1.0 / (0.045 * sampleRate)) // 45 ms clickless toggle

    // Stage 4: 2nd-order Butterworth subsonic & DC blocker (full-range 25 Hz vs speaker 80 Hz)
    private val fullRangeHpL = BiquadFilter.highPass(sampleRate, 25.0, BUTTERWORTH_Q)
    private val fullRangeHpR = BiquadFilter.highPass(sampleRate, 25.0, BUTTERWORTH_Q)
    private val speakerHpL = BiquadFilter.highPass(sampleRate, 80.0, BUTTERWORTH_Q)
    private val speakerHpR = BiquadFilter.highPass(sampleRate, 80.0, BUTTERWORTH_Q)
    private val speakerWarmthL = BiquadFilter.peaking(sampleRate, 185.0, 0.72, 2.6)
    private val speakerWarmthR = BiquadFilter.peaking(sampleRate, 185.0, 0.72, 2.6)

    // Stage 6: Optional subtle organic breathing modulation (0.05–0.15 Hz, ±1.5 dB)
    private var breathPhase = 0.0
    private var breathDepthSmoothed = if (initialConfig.breathModulationEnabled) 1.0 else 0.0
    private val breathToggleControlAlpha = 1.0 - exp(-64.0 / (0.35 * sampleRate)) // 350 ms smooth engage
    private var breathControlCounter = 0
    private var curBreathGain = 1.0
    private var breathGainStep = 0.0

    private var tmpL = DoubleArray(1024)
    private var tmpR = DoubleArray(1024)

    override fun updateConfig(config: AmbientDspConfig) {
        liveConfig = config
    }

    protected fun currentConfig(): AmbientDspConfig = liveConfig

    protected fun preWarm(frames: Int = (sampleRate * 0.08).toInt().coerceIn(512, 4096)) {
        val dummyL = DoubleArray(frames)
        val dummyR = DoubleArray(frames)
        renderBlock(dummyL, dummyR, frames)
    }

    /**
     * Final post-color processing per stereo sample pair:
     * 25 Hz / 80 Hz Butterworth DC+subsonic guard, optional speaker warmth shelf,
     * optional organic breathing swell, and transparent tanh soft-clipping.
     */
    protected fun processMasterStereo(
        inL: Double,
        inR: Double,
        outL: DoubleArray,
        outR: DoubleArray,
        index: Int,
    ) {
        val cfg = liveConfig
        if (cfg.phoneSpeakerMode != appliedSpeakerMode) {
            // Reset the waking filter branch right before blending it in from 0 weight (clickless)
            if (cfg.phoneSpeakerMode && speakerBlend <= 1e-5) {
                speakerHpL.reset()
                speakerHpR.reset()
                speakerWarmthL.reset()
                speakerWarmthR.reset()
            } else if (!cfg.phoneSpeakerMode && speakerBlend >= 1.0 - 1e-5) {
                fullRangeHpL.reset()
                fullRangeHpR.reset()
            }
            appliedSpeakerMode = cfg.phoneSpeakerMode
        }

        val targetSpeaker = if (cfg.phoneSpeakerMode) 1.0 else 0.0
        var postL: Double
        var postR: Double

        if (targetSpeaker == 0.0 && speakerBlend <= 1e-5) {
            // Settled on full-range headphones / external speaker: skip inactive speaker filters
            speakerBlend = 0.0
            postL = fullRangeHpL.process(inL)
            postR = fullRangeHpR.process(inR)
        } else if (targetSpeaker == 1.0 && speakerBlend >= 1.0 - 1e-5) {
            // Settled on Phone Speaker Mode: skip inactive 25 Hz filter
            speakerBlend = 1.0
            var spkL = speakerHpL.process(inL)
            var spkR = speakerHpR.process(inR)
            if (applySpeakerWarmthShelf) {
                spkL = speakerWarmthL.process(spkL)
                spkR = speakerWarmthR.process(spkR)
            }
            postL = spkL
            postR = spkR
        } else {
            // Active 45 ms clickless crossfade between full-range and speaker paths
            speakerBlend += (targetSpeaker - speakerBlend) * speakerBlendAlpha
            val fullL = fullRangeHpL.process(inL)
            val fullR = fullRangeHpR.process(inR)
            var spkL = speakerHpL.process(inL)
            var spkR = speakerHpR.process(inR)
            if (applySpeakerWarmthShelf) {
                spkL = speakerWarmthL.process(spkL)
                spkR = speakerWarmthR.process(spkR)
            }
            postL = fullL + (spkL - fullL) * speakerBlend
            postR = fullR + (spkR - fullR) * speakerBlend
        }

        // Optional subtle organic breathing swell (0.05–0.15 Hz, ±1.5 dB)
        // Evaluated at 64-sample control rate (~750 Hz) with exact linear per-sample interpolation
        if (breathControlCounter == 0) {
            val targetBreathDepth = if (cfg.breathModulationEnabled) 1.0 else 0.0
            breathDepthSmoothed += (targetBreathDepth - breathDepthSmoothed) * breathToggleControlAlpha
            if (breathDepthSmoothed > 1e-4) {
                breathPhase += 2.0 * PI * cfg.safeBreathRateHz * 64.0 / sampleRate.toDouble()
                if (breathPhase >= 2.0 * PI) breathPhase -= 2.0 * PI
                val modDb = 1.5 * sin(breathPhase) * breathDepthSmoothed
                val nextGain = 10.0.pow(modDb / 20.0)
                breathGainStep = (nextGain - curBreathGain) * (1.0 / 64.0)
            } else {
                breathDepthSmoothed = 0.0
                breathGainStep = (1.0 - curBreathGain) * (1.0 / 64.0)
            }
        }
        breathControlCounter = (breathControlCounter + 1) and 63
        if (breathDepthSmoothed > 0.0 || abs(curBreathGain - 1.0) > 1e-6) {
            curBreathGain += breathGainStep
            postL *= curBreathGain
            postR *= curBreathGain
        }

        outL[index] = softLimit(postL)
        outR[index] = softLimit(postR)
    }

    private fun softLimit(x: Double): Double {
        // Strictly linear below 0.72 (-2.85 dBFS); transparent tanh soft-knee above 0.72
        val a = abs(x)
        if (a <= 0.72) return x
        val excess = a - 0.72
        val limited = 0.72 + 0.24 * tanh(excess / 0.24)
        return if (x >= 0.0) limited else -limited
    }

    override fun renderFloatInterleaved(
        outBuffer: FloatArray,
        frameCount: Int,
        currentGain: Float,
        targetGain: Float,
        smoothingCoeff: Float,
    ): Float {
        ensureTmpCapacity(frameCount)
        renderBlock(tmpL, tmpR, frameCount)
        var g = currentGain
        for (i in 0 until frameCount) {
            g += (targetGain - g) * smoothingCoeff
            outBuffer[i * 2] = (tmpL[i] * g).toFloat().coerceIn(-0.99f, 0.99f)
            outBuffer[i * 2 + 1] = (tmpR[i] * g).toFloat().coerceIn(-0.99f, 0.99f)
        }
        return g
    }

    override fun renderInterleaved(
        outBuffer: ShortArray,
        frameCount: Int,
        currentGain: Float,
        targetGain: Float,
        smoothingCoeff: Float,
    ): Float {
        ensureTmpCapacity(frameCount)
        renderBlock(tmpL, tmpR, frameCount)
        var g = currentGain
        for (i in 0 until frameCount) {
            g += (targetGain - g) * smoothingCoeff
            // 1-LSB TPDF dither before 16-bit quantization keeps quiet fade-outs smooth
            val scaledL = tmpL[i] * g * 32767.0 + ditherRng.nextTpdfDither()
            val scaledR = tmpR[i] * g * 32767.0 + ditherRng.nextTpdfDither()
            outBuffer[i * 2] = scaledL.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            outBuffer[i * 2 + 1] = scaledR.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return g
    }

    private fun ensureTmpCapacity(frameCount: Int) {
        if (tmpL.size < frameCount) {
            tmpL = DoubleArray(frameCount)
            tmpR = DoubleArray(frameCount)
        }
    }

    companion object {
        const val BUTTERWORTH_Q = 0.7071067811865476
    }
}

internal class SilentStream : AmbientSoundSynthesizer.AmbientSoundStream {
    override fun updateConfig(config: AmbientDspConfig) = Unit

    override fun renderFloatInterleaved(
        outBuffer: FloatArray,
        frameCount: Int,
        currentGain: Float,
        targetGain: Float,
        smoothingCoeff: Float,
    ): Float {
        outBuffer.fill(0f, 0, frameCount * 2)
        return targetGain
    }

    override fun renderInterleaved(
        outBuffer: ShortArray,
        frameCount: Int,
        currentGain: Float,
        targetGain: Float,
        smoothingCoeff: Float,
    ): Float {
        outBuffer.fill(0, 0, frameCount * 2)
        return targetGain
    }

    override fun renderBlock(outL: DoubleArray, outR: DoubleArray, frameCount: Int) {
        outL.fill(0.0, 0, frameCount)
        outR.fill(0.0, 0, frameCount)
    }
}

// -----------------------------------------------------------------------------
// 1. BROWN NOISE — Deep velvety -6.02 dB/oct (1/f²) Gaussian leaky integrator
// -----------------------------------------------------------------------------

internal class BrownNoiseStream(
    sampleRate: Int,
    seed: Long,
    initialConfig: AmbientDspConfig,
) : BaseAmbientStream(sampleRate, seed, initialConfig, applySpeakerWarmthShelf = true) {

    // Sample-rate-invariant leaky integrator pole (~20 Hz corner: a ≈ 0.9974 at 48 kHz, 0.9971 at 44.1 kHz)
    private val pole = exp(-2.0 * PI * 20.0 / sampleRate.toDouble())
    // Scale input step so integrated RMS stays sample-rate invariant
    private val inputGain = sqrt(1.0 - pole * pole)
    private var integL = 0.0
    private var integR = 0.0

    // Gentle psychoacoustic warmth shelf + natural acoustic ceiling (preserves pure -6 dB/oct slope)
    private val warmthL = BiquadFilter.peaking(sampleRate, 175.0, 0.70, 1.5)
    private val warmthR = BiquadFilter.peaking(sampleRate, 175.0, 0.70, 1.5)
    private val lpL = BiquadFilter.lowPass(sampleRate, 2400.0, 0.58)
    private val lpR = BiquadFilter.lowPass(sampleRate, 2400.0, 0.58)

    // Calibrated to -20.0 LUFS (ITU-R BS.1770-4)
    private val outputTrim = 0.154

    init {
        preWarm()
    }

    override fun renderBlock(outL: DoubleArray, outR: DoubleArray, frameCount: Int) {
        for (i in 0 until frameCount) {
            integL = pole * integL + inputGain * rngL.nextGaussian()
            integR = pole * integR + inputGain * rngR.nextGaussian()

            val shapedL = lpL.process(warmthL.process(integL)) * outputTrim
            val shapedR = lpR.process(warmthR.process(integR)) * outputTrim

            processMasterStereo(shapedL, shapedR, outL, outR, i)
        }
    }
}

// -----------------------------------------------------------------------------
// 2. PINK NOISE — Dual instrumentation-grade Paul Kellet 7-pole -3.01 dB/oct (1/f)
// -----------------------------------------------------------------------------

internal class PinkNoiseStream(
    sampleRate: Int,
    seed: Long,
    initialConfig: AmbientDspConfig,
) : BaseAmbientStream(sampleRate, seed, initialConfig, applySpeakerWarmthShelf = true) {

    private val pinkL = KelletPinkFilter(sampleRate)
    private val pinkR = KelletPinkFilter(sampleRate)

    // Subtle ultrasonic ceiling (15.5 kHz) preserves true -3 dB/oct pink spectrum without ear strain
    private val lpL = BiquadFilter.lowPass(sampleRate, 15500.0, 0.65)
    private val lpR = BiquadFilter.lowPass(sampleRate, 15500.0, 0.65)

    // Calibrated to -20.0 LUFS (ITU-R BS.1770-4)
    private val outputTrim = 0.241

    init {
        preWarm()
    }

    override fun renderBlock(outL: DoubleArray, outR: DoubleArray, frameCount: Int) {
        for (i in 0 until frameCount) {
            val pL = lpL.process(pinkL.process(rngL.nextGaussian())) * outputTrim
            val pR = lpR.process(pinkR.process(rngR.nextGaussian())) * outputTrim
            processMasterStereo(pL, pR, outL, outR, i)
        }
    }
}

// -----------------------------------------------------------------------------
// 3. GREEN NOISE — Warm mid-band 500 Hz foliage contour + subtle uncorrelated L/R breeze
// -----------------------------------------------------------------------------

internal class GreenNoiseStream(
    sampleRate: Int,
    seed: Long,
    initialConfig: AmbientDspConfig,
) : BaseAmbientStream(sampleRate, seed, initialConfig, applySpeakerWarmthShelf = false) {

    private val pinkL = KelletPinkFilter(sampleRate)
    private val pinkR = KelletPinkFilter(sampleRate)

    // Wide, phase-smooth low-Q mid-band contour centered at 500 Hz (zero honky tunnel resonance)
    // Gentle 12 dB/oct roll-offs below ~120 Hz and above ~3.5 kHz
    private val hpL = BiquadFilter.highPass(sampleRate, 120.0, 0.62)
    private val hpR = BiquadFilter.highPass(sampleRate, 120.0, 0.62)
    private val peakL = BiquadFilter.peaking(sampleRate, 500.0, 0.58, 5.5)
    private val peakR = BiquadFilter.peaking(sampleRate, 500.0, 0.58, 5.5)
    private val lpL = BiquadFilter.lowPass(sampleRate, 3500.0, 0.62)
    private val lpR = BiquadFilter.lowPass(sampleRate, 3500.0, 0.62)

    // Uncorrelated slow L/R foliage breeze modulation (0.088 Hz L, 0.112 Hz R, ±1.2 dB)
    // Evaluated every 64 samples (~750 Hz) with exact linear per-sample interpolation
    private var breezePhaseL = 0.0
    private var breezePhaseR = 1.9
    private val breezeControlIncL = 2.0 * PI * 0.088 * 64.0 / sampleRate.toDouble()
    private val breezeControlIncR = 2.0 * PI * 0.112 * 64.0 / sampleRate.toDouble()
    private var breezeCounter = 0
    private var curModL = 1.0
    private var curModR = 1.0 + 0.135 * sin(1.9)
    private var modStepL = 0.0
    private var modStepR = 0.0

    // Calibrated to -20.0 LUFS (ITU-R BS.1770-4)
    private val outputTrim = 0.257

    init {
        preWarm()
    }

    override fun renderBlock(outL: DoubleArray, outR: DoubleArray, frameCount: Int) {
        for (i in 0 until frameCount) {
            if (breezeCounter == 0) {
                breezePhaseL += breezeControlIncL
                if (breezePhaseL >= 2.0 * PI) breezePhaseL -= 2.0 * PI
                breezePhaseR += breezeControlIncR
                if (breezePhaseR >= 2.0 * PI) breezePhaseR -= 2.0 * PI
                val nextModL = 1.0 + 0.135 * sin(breezePhaseL)
                val nextModR = 1.0 + 0.135 * sin(breezePhaseR)
                modStepL = (nextModL - curModL) * (1.0 / 64.0)
                modStepR = (nextModR - curModR) * (1.0 / 64.0)
            }
            breezeCounter = (breezeCounter + 1) and 63
            curModL += modStepL
            curModR += modStepR

            val gL = lpL.process(peakL.process(hpL.process(pinkL.process(rngL.nextGaussian())))) * outputTrim * curModL
            val gR = lpR.process(peakR.process(hpR.process(pinkR.process(rngR.nextGaussian())))) * outputTrim * curModR

            processMasterStereo(gL, gR, outL, outR, i)
        }
    }
}

// -----------------------------------------------------------------------------
// 4. GREY NOISE — Dynamic Inverse ISO 226 (40–60 phon) Equal-Loudness Contour
// -----------------------------------------------------------------------------

internal class GreyNoiseStream(
    sampleRate: Int,
    seed: Long,
    initialConfig: AmbientDspConfig,
) : BaseAmbientStream(sampleRate, seed, initialConfig, applySpeakerWarmthShelf = false) {

    // 5-band parametric IIR approximating inverse ISO 226 40–60 phon equal-loudness contour
    private val lowShelfL = BiquadFilter.lowShelf(sampleRate, 145.0, 9.5, 0.55)
    private val lowShelfR = BiquadFilter.lowShelf(sampleRate, 145.0, 9.5, 0.55)
    private val lowMidL = BiquadFilter.peaking(sampleRate, 360.0, 0.70, 2.2)
    private val lowMidR = BiquadFilter.peaking(sampleRate, 360.0, 0.70, 2.2)
    // Deep dip across human ear-canal peak sensitivity (2–5 kHz)
    private val earDipL = BiquadFilter.peaking(sampleRate, 3400.0, 0.85, -7.8)
    private val earDipR = BiquadFilter.peaking(sampleRate, 3400.0, 0.85, -7.8)
    private val highAirL = BiquadFilter.highShelf(sampleRate, 11500.0, 4.5, 0.70)
    private val highAirR = BiquadFilter.highShelf(sampleRate, 11500.0, 4.5, 0.70)
    private val ceilLpL = BiquadFilter.lowPass(sampleRate, 16500.0, 0.65)
    private val ceilLpR = BiquadFilter.lowPass(sampleRate, 16500.0, 0.65)

    private var appliedDepth = -1.0
    private var controlCounter = 0

    // Dynamically tracks loudness trim as contour depth adapts to playback volume
    private var dynamicTrim = 0.064

    init {
        updateContourForVolume(initialConfig.volumeFraction)
        preWarm()
    }

    private fun updateContourForVolume(volumeFraction: Float) {
        // Equal-loudness contours flatten as playback SPL rises:
        // whisper-quiet (<=0.25) -> depth 1.00 (40 phon); moderate (0.65) -> 0.82; high (1.0) -> 0.64
        val v = volumeFraction.coerceIn(0f, 1f).toDouble()
        val depth = (1.08 - 0.44 * v).coerceIn(0.64, 1.0)
        if (abs(depth - appliedDepth) < 0.015) return
        appliedDepth = depth

        lowShelfL.updateLowShelf(sampleRate, 145.0, 10.5 * depth, 0.55)
        lowShelfR.updateLowShelf(sampleRate, 145.0, 10.5 * depth, 0.55)
        lowMidL.updatePeaking(sampleRate, 360.0, 0.70, 2.5 * depth)
        lowMidR.updatePeaking(sampleRate, 360.0, 0.70, 2.5 * depth)
        earDipL.updatePeaking(sampleRate, 3400.0, 0.85, -8.2 * depth)
        earDipR.updatePeaking(sampleRate, 3400.0, 0.85, -8.2 * depth)
        highAirL.updateHighShelf(sampleRate, 11500.0, 4.8 * depth, 0.70)
        highAirR.updateHighShelf(sampleRate, 11500.0, 4.8 * depth, 0.70)

        // Compensate K-weighted gain shift as contour flattens so LUFS stays locked at -20.0 LUFS
        dynamicTrim = 0.0613 * (1.0 - 0.13 * (depth - 0.80))
    }

    override fun renderBlock(outL: DoubleArray, outR: DoubleArray, frameCount: Int) {
        for (i in 0 until frameCount) {
            if (controlCounter == 0) {
                updateContourForVolume(currentConfig().volumeFraction)
            }
            controlCounter = (controlCounter + 1) and 63

            val wL = rngL.nextGaussian()
            val wR = rngR.nextGaussian()

            val sL = ceilLpL.process(highAirL.process(earDipL.process(lowMidL.process(lowShelfL.process(wL))))) * dynamicTrim
            val sR = ceilLpR.process(highAirR.process(earDipR.process(lowMidR.process(lowShelfR.process(wR))))) * dynamicTrim

            processMasterStereo(sL, sR, outL, outR, i)
        }
    }
}

// -----------------------------------------------------------------------------
// 5. SOFT WHITE NOISE — Gaussian broadband with -3 dB >8 kHz anti-sibilance polish
// -----------------------------------------------------------------------------

internal class SoftWhiteNoiseStream(
    sampleRate: Int,
    seed: Long,
    initialConfig: AmbientDspConfig,
) : BaseAmbientStream(sampleRate, seed, initialConfig, applySpeakerWarmthShelf = false) {

    // Report Section 4: "Soft White" preset with -3 dB high-shelf above 8 kHz + 16 kHz ceiling
    private val shelfL = BiquadFilter.highShelf(sampleRate, 8000.0, -3.2, 0.70)
    private val shelfR = BiquadFilter.highShelf(sampleRate, 8000.0, -3.2, 0.70)
    private val lpL = BiquadFilter.lowPass(sampleRate, 16000.0, 0.65)
    private val lpR = BiquadFilter.lowPass(sampleRate, 16000.0, 0.65)

    // Calibrated to -20.0 LUFS (ITU-R BS.1770-4)
    private val outputTrim = 0.0755

    init {
        preWarm()
    }

    override fun renderBlock(outL: DoubleArray, outR: DoubleArray, frameCount: Int) {
        for (i in 0 until frameCount) {
            val sL = lpL.process(shelfL.process(rngL.nextGaussian())) * outputTrim
            val sR = lpR.process(shelfR.process(rngR.nextGaussian())) * outputTrim
            processMasterStereo(sL, sR, outL, outR, i)
        }
    }
}

// -----------------------------------------------------------------------------
// 6. VELVET NOISE — Ultra-smooth high-density sparse impulse sequence (battery-light)
// -----------------------------------------------------------------------------

internal class VelvetNoiseStream(
    sampleRate: Int,
    seed: Long,
    initialConfig: AmbientDspConfig,
) : BaseAmbientStream(sampleRate, seed, initialConfig, applySpeakerWarmthShelf = false) {

    // 3000 pulses/sec (grid size ~16 samples at 48 kHz) — well above the 500/sec crackle floor
    private val gridSize = (sampleRate / 3000.0).toInt().coerceAtLeast(10)
    private var gridPosL = 0
    private var gridPosR = 0
    private var impulseIdxL = 0
    private var impulseIdxR = 0
    private var impulseSignL = 1.0
    private var impulseSignR = -1.0

    // Short stereo decorrelation all-pass + silk upper-treble softening for velvety texture
    private val diffuser = StereoMicroDiffuser(sampleRate)
    private val silkShelfL = BiquadFilter.highShelf(sampleRate, 3800.0, -5.0, 0.62)
    private val silkShelfR = BiquadFilter.highShelf(sampleRate, 3800.0, -5.0, 0.62)
    private val silkLpL = BiquadFilter.lowPass(sampleRate, 9200.0, 0.60)
    private val silkLpR = BiquadFilter.lowPass(sampleRate, 9200.0, 0.60)

    // Scale impulse energy by sqrt(gridSize) so level is sample-rate invariant; calibrated to -20.0 LUFS
    private val outputTrim = 0.122 * sqrt(gridSize.toDouble())

    init {
        impulseIdxL = rngL.nextInt(0, gridSize)
        impulseIdxR = rngR.nextInt(0, gridSize)
        preWarm()
    }

    override fun renderBlock(outL: DoubleArray, outR: DoubleArray, frameCount: Int) {
        for (i in 0 until frameCount) {
            val rawL = if (gridPosL == impulseIdxL) impulseSignL else 0.0
            val rawR = if (gridPosR == impulseIdxR) impulseSignR else 0.0

            gridPosL++
            if (gridPosL >= gridSize) {
                gridPosL = 0
                impulseIdxL = rngL.nextInt(0, gridSize)
                impulseSignL = if ((rngL.nextLong() and 1L) == 0L) 1.0 else -1.0
            }
            gridPosR++
            if (gridPosR >= gridSize) {
                gridPosR = 0
                impulseIdxR = rngR.nextInt(0, gridSize)
                impulseSignR = if ((rngR.nextLong() and 1L) == 0L) 1.0 else -1.0
            }

            // Diffuse & shape sparse impulses into silky velvet broadband noise
            val dL = diffuser.processL(rawL)
            val dR = diffuser.processR(rawR)
            val sL = silkLpL.process(silkShelfL.process(dL)) * outputTrim
            val sR = silkLpR.process(silkShelfR.process(dR)) * outputTrim

            processMasterStereo(sL, sR, outL, outR, i)
        }
    }
}
