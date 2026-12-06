package com.example.audio

import com.example.data.model.AmbientSound
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Real-time procedural stereo acoustic synthesizer for contemplative soundscapes.
 *
 * Designed for extended meditation sessions (minutes to hours) with:
 * - Infinite, non-repeating real-time stereo generation via [createStream] (zero loop seams,
 *   zero subconscious pattern repetition, instant startup, minimal memory footprint)
 * - Phase-coherent cascaded RBJ Biquad filtering (avoiding parallel filter comb-notches)
 * - Mono-compatible low-end foundation with naturally decorrelated stereo mid/high immersion
 * - Physically-inspired micro-acoustics: broadband leaf/earth raindrop transients, wandering
 *   liquid stone-eddy formants, clustered Minnaert micro-bubbles, and stereo early diffusion
 * - Loudness-matched calibration across all soundscapes with transparent soft-knee headroom
 */
object AmbientSoundSynthesizer {

    const val SAMPLE_RATE = BellSynthesizer.SAMPLE_RATE
    private const val LEGACY_LOOP_SECONDS = 16

    /**
     * Stateful real-time stereo generator producing endless, non-repeating interleaved stereo PCM
     * frames directly into caller-owned buffers (allocation-free in the render hot path).
     */
    interface AmbientSoundStream {
        /**
         * Renders [frameCount] stereo frames into [outBuffer] (length >= frameCount * 2),
         * applying per-frame gain smoothing toward [targetGain] via 1-pole coefficient [smoothingCoeff].
         *
         * @return updated current gain after rendering [frameCount] frames.
         */
        fun renderInterleaved(
            outBuffer: ShortArray,
            frameCount: Int,
            currentGain: Float,
            targetGain: Float,
            smoothingCoeff: Float,
        ): Float

        /**
         * Renders [frameCount] stereo floating-point samples in [-1, 1] into [outL] and [outR].
         */
        fun renderBlock(outL: DoubleArray, outR: DoubleArray, frameCount: Int)
    }

    /**
     * Creates a fresh real-time infinite stereo stream for [sound].
     * Uses a unique time-salted seed by default so every session sounds organically alive.
     */
    fun createStream(
        sound: AmbientSound,
        seed: Long = System.nanoTime() xor (sound.id.hashCode().toLong() shl 32),
    ): AmbientSoundStream {
        val rng = Random(seed)
        return when (sound) {
            AmbientSound.SILENCE -> SilentStream()
            AmbientSound.BROWN_NOISE -> BrownNoiseStream(rng)
            AmbientSound.PINK_NOISE -> PinkNoiseStream(rng)
            AmbientSound.RAIN -> RainStream(rng)
            AmbientSound.STREAM -> StreamBrookStream(rng)
        }
    }

    /**
     * Deterministic 16-second stereo PCM render utility used for offline acoustic analysis and tests.
     * Production playback uses [createStream] directly for infinite, zero-latency streaming.
     */
    fun synthesizeStereoLoop(sound: AmbientSound): ShortArray {
        if (sound == AmbientSound.SILENCE) return ShortArray(2048)
        val totalFrames = SAMPLE_RATE * LEGACY_LOOP_SECONDS
        val stream = createStream(sound, seed = sound.id.hashCode().toLong() * 31L + 17L)
        val out = ShortArray(totalFrames * 2)
        stream.renderInterleaved(
            outBuffer = out,
            frameCount = totalFrames,
            currentGain = 1.0f,
            targetGain = 1.0f,
            smoothingCoeff = 1.0f,
        )
        return out
    }

    // -------------------------------------------------------------------------
    // Base Stream Wrapper (DC blocking + transparent headroom + gain smoothing)
    // -------------------------------------------------------------------------

    private abstract class BaseAmbientStream : AmbientSoundStream {
        private var dcPrevInL = 0.0
        private var dcPrevOutL = 0.0
        private var dcPrevInR = 0.0
        private var dcPrevOutR = 0.0
        private var tmpL = DoubleArray(1024)
        private var tmpR = DoubleArray(1024)

        protected fun masterOutL(sample: Double): Double {
            val dcFree = sample - dcPrevInL + 0.9992 * dcPrevOutL
            dcPrevInL = sample
            dcPrevOutL = dcFree
            return softLimit(dcFree)
        }

        protected fun masterOutR(sample: Double): Double {
            val dcFree = sample - dcPrevInR + 0.9992 * dcPrevOutR
            dcPrevInR = sample
            dcPrevOutR = dcFree
            return softLimit(dcFree)
        }

        private fun softLimit(x: Double): Double {
            // Linear below 0.72, silky transparent soft-knee above 0.72 so peaks never clip harshly
            val a = kotlin.math.abs(x)
            if (a <= 0.72) return x
            val excess = a - 0.72
            val limited = 0.72 + 0.24 * tanh(excess / 0.24)
            return if (x >= 0.0) limited else -limited
        }

        override fun renderInterleaved(
            outBuffer: ShortArray,
            frameCount: Int,
            currentGain: Float,
            targetGain: Float,
            smoothingCoeff: Float,
        ): Float {
            if (tmpL.size < frameCount) {
                tmpL = DoubleArray(frameCount)
                tmpR = DoubleArray(frameCount)
            }
            renderBlock(tmpL, tmpR, frameCount)
            var g = currentGain
            for (i in 0 until frameCount) {
                g += (targetGain - g) * smoothingCoeff
                val sL = (tmpL[i] * g * Short.MAX_VALUE).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                val sR = (tmpR[i] * g * Short.MAX_VALUE).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                outBuffer[i * 2] = sL.toShort()
                outBuffer[i * 2 + 1] = sR.toShort()
            }
            return g
        }
    }

    private class SilentStream : AmbientSoundStream {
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

    // -------------------------------------------------------------------------
    // 1. BROWN NOISE — Deep velvety -6 dB/oct rumble, steady & speaker-friendly
    // -------------------------------------------------------------------------

    private class BrownNoiseStream(private val rng: Random) : BaseAmbientStream() {
        private var center = 0.0
        private var sideL = 0.0
        private var sideR = 0.0

        // Mono-compatible sub-bass (< 75 Hz) + wide enveloping velvety warmth
        private val sideHp = BiquadFilter.highPass(SAMPLE_RATE, 75.0, 0.707)
        private val hpL = BiquadFilter.highPass(SAMPLE_RATE, 32.0, 0.707)
        private val hpR = BiquadFilter.highPass(SAMPLE_RATE, 32.0, 0.707)
        private val warmShelfL = BiquadFilter.lowShelf(SAMPLE_RATE, 190.0, 2.2, 0.65)
        private val warmShelfR = BiquadFilter.lowShelf(SAMPLE_RATE, 190.0, 2.2, 0.65)
        private val lpL = BiquadFilter.lowPass(SAMPLE_RATE, 1180.0, 0.56)
        private val lpR = BiquadFilter.lowPass(SAMPLE_RATE, 1180.0, 0.56)

        init {
            // Pre-warm integrators & filters so audio starts with full deep warmth immediately
            val dummyL = DoubleArray(512)
            val dummyR = DoubleArray(512)
            renderBlock(dummyL, dummyR, 512)
        }

        override fun renderBlock(outL: DoubleArray, outR: DoubleArray, frameCount: Int) {
            // Leaky integrator pole a = 0.9962 (~26.7 Hz corner): authentic -6 dB/oct brown slope
            val pole = 0.9962
            val step = 0.044
            for (i in 0 until frameCount) {
                center = pole * center + step * rng.nextDouble(-1.0, 1.0)
                sideL = pole * sideL + step * rng.nextDouble(-1.0, 1.0)
                sideR = pole * sideR + step * rng.nextDouble(-1.0, 1.0)

                val side = sideHp.process((sideL - sideR) * 0.707)
                val rawL = center + side * 0.68
                val rawR = center - side * 0.68

                // Slightly higher RMS (~4800) compensates for equal-loudness sensitivity in deep bass
                val shapedL = lpL.process(warmShelfL.process(hpL.process(rawL))) * 0.60
                val shapedR = lpR.process(warmShelfR.process(hpR.process(rawR))) * 0.60

                outL[i] = masterOutL(shapedL)
                outR[i] = masterOutR(shapedR)
            }
        }
    }

    // -------------------------------------------------------------------------
    // 2. PINK NOISE — Phase-coherent silky -3 dB/oct equal-octave hush
    // -------------------------------------------------------------------------

    private class PinkNoiseStream(private val rng: Random) : BaseAmbientStream() {
        private val pinkCenter = PinkNoiseState()
        private val pinkSideL = PinkNoiseState()
        private val pinkSideR = PinkNoiseState()

        // Single clean series cascade (zero parallel filter comb-notching)
        private val sideHp = BiquadFilter.highPass(SAMPLE_RATE, 130.0, 0.707)
        private val hpL = BiquadFilter.highPass(SAMPLE_RATE, 40.0, 0.707)
        private val hpR = BiquadFilter.highPass(SAMPLE_RATE, 40.0, 0.707)
        private val silkyShelfL = BiquadFilter.highShelf(SAMPLE_RATE, 2600.0, -4.2, 0.65)
        private val silkyShelfR = BiquadFilter.highShelf(SAMPLE_RATE, 2600.0, -4.2, 0.65)
        private val airLpL = BiquadFilter.lowPass(SAMPLE_RATE, 7200.0, 0.58)
        private val airLpR = BiquadFilter.lowPass(SAMPLE_RATE, 7200.0, 0.58)

        init {
            val dummyL = DoubleArray(512)
            val dummyR = DoubleArray(512)
            renderBlock(dummyL, dummyR, 512)
        }

        override fun renderBlock(outL: DoubleArray, outR: DoubleArray, frameCount: Int) {
            for (i in 0 until frameCount) {
                val mid = pinkCenter.next(rng)
                val side = sideHp.process((pinkSideL.next(rng) - pinkSideR.next(rng)) * 0.707)

                val rawL = mid * 0.86 + side * 0.44
                val rawR = mid * 0.86 - side * 0.44

                val shapedL = airLpL.process(silkyShelfL.process(hpL.process(rawL))) * 1.12
                val shapedR = airLpR.process(silkyShelfR.process(hpR.process(rawR))) * 1.12

                outL[i] = masterOutL(shapedL)
                outR[i] = masterOutR(shapedR)
            }
        }
    }

    // -------------------------------------------------------------------------
    // 3. RAIN — Layered outdoor rainfall canopy + broadband micro-droplet patter
    // -------------------------------------------------------------------------

    private class RainStream(private val rng: Random) : BaseAmbientStream() {
        private val pinkCenter = PinkNoiseState()
        private val pinkL = PinkNoiseState()
        private val pinkR = PinkNoiseState()

        // Cohesive cascaded rain canopy spectrum (removes cardboard 380 Hz boxiness, keeps lush foliage mist)
        private val hpL = BiquadFilter.highPass(SAMPLE_RATE, 78.0, 0.707)
        private val hpR = BiquadFilter.highPass(SAMPLE_RATE, 78.0, 0.707)
        private val deboxL = BiquadFilter.peaking(SAMPLE_RATE, 380.0, 0.75, -3.2)
        private val deboxR = BiquadFilter.peaking(SAMPLE_RATE, 380.0, 0.75, -3.2)
        private val canopyTiltL = BiquadFilter.highShelf(SAMPLE_RATE, 2200.0, 2.0, 0.65)
        private val canopyTiltR = BiquadFilter.highShelf(SAMPLE_RATE, 2200.0, 2.0, 0.65)
        private val gustLpL = BiquadFilter.lowPass(SAMPLE_RATE, 5400.0, 0.60)
        private val gustLpR = BiquadFilter.lowPass(SAMPLE_RATE, 5600.0, 0.60)

        // Independent non-repeating wind-breeze swells across left & right rain canopy
        private val swellL = OrnsteinUhlenbeckDrift(tauSec = 6.5, stepPerControl = 0.028)
        private val swellR = OrnsteinUhlenbeckDrift(tauSec = 8.2, stepPerControl = 0.025)
        private var controlCounter = 0

        // 16 broadband leaf/earth micro-droplet voices + 4 subtle damped puddle drops
        private val patters = Array(16) { LeafPatterVoice() }
        private val plops = Array(4) { SoftPuddleDropVoice() }
        private val diffuser = StereoMicroDiffuser()

        private var curSwellL = 1.0
        private var curSwellR = 1.0

        init {
            val dummyL = DoubleArray(512)
            val dummyR = DoubleArray(512)
            renderBlock(dummyL, dummyR, 512)
        }

        override fun renderBlock(outL: DoubleArray, outR: DoubleArray, frameCount: Int) {
            for (i in 0 until frameCount) {
                if (controlCounter == 0) {
                    val gL = swellL.next(rng)
                    val gR = swellR.next(rng)
                    curSwellL = 0.90 + 0.14 * gL
                    curSwellR = 0.90 + 0.14 * gR
                    // Breeze slightly brightens the upper foliage rain mist as gusts pass
                    gustLpL.updateLowPass(SAMPLE_RATE, (5200.0 + 1400.0 * gL).coerceIn(3600.0, 7200.0), 0.60)
                    gustLpR.updateLowPass(SAMPLE_RATE, (5400.0 + 1400.0 * gR).coerceIn(3600.0, 7200.0), 0.60)
                }
                controlCounter = (controlCounter + 1) and 63

                val c = pinkCenter.next(rng)
                val nl = pinkL.next(rng)
                val nr = pinkR.next(rng)

                val bedInL = (c * 0.48 + nl * 0.78) * curSwellL
                val bedInR = (c * 0.48 + nr * 0.78) * curSwellR

                val bedL = gustLpL.process(canopyTiltL.process(deboxL.process(hpL.process(bedInL)))) * 0.56
                val bedR = gustLpR.process(canopyTiltR.process(deboxR.process(hpR.process(bedInR)))) * 0.56

                // Spawn realistic broadband micro-droplet patters (~40/sec modulated by breeze)
                val patterProb = 0.00090 * (0.5 * (curSwellL + curSwellR))
                if (rng.nextDouble() < patterProb) {
                    patters.firstOrNull { !it.active }?.trigger(rng)
                }

                // Occasional soft, damped nearby puddle/leaf cavity drop (~3/sec)
                if (rng.nextDouble() < 0.000072) {
                    plops.firstOrNull { !it.active }?.trigger(rng)
                }

                var dropL = 0.0
                var dropR = 0.0
                for (p in patters) {
                    if (!p.active) continue
                    val s = p.nextSample(rng)
                    dropL += s * p.gainL
                    dropR += s * p.gainR
                }
                for (plop in plops) {
                    if (!plop.active) continue
                    val s = plop.nextSample()
                    dropL += s * plop.gainL
                    dropR += s * plop.gainR
                }

                // Early canopy spatial diffusion softens individual droplets into natural rain space
                val diffL = diffuser.processL(dropL)
                val diffR = diffuser.processR(dropR)
                val dropsWetL = dropL * 0.72 + diffL * 0.28 + diffR * 0.08
                val dropsWetR = dropR * 0.72 + diffR * 0.28 + diffL * 0.08

                outL[i] = masterOutL((bedL + dropsWetL) * 2.45)
                outR[i] = masterOutR((bedR + dropsWetR) * 2.45)
            }
        }
    }

    // -------------------------------------------------------------------------
    // 4. STREAM — Living mountain brook: deep current + wandering stone formants
    //             + clustered Minnaert micro-bubbles + airy water shimmer
    // -------------------------------------------------------------------------

    private class StreamBrookStream(private val rng: Random) : BaseAmbientStream() {
        private var bedBrownL = 0.0
        private var bedBrownR = 0.0
        private val pinkL = PinkNoiseState()
        private val pinkR = PinkNoiseState()

        // Deep riverbed foundation
        private val bedHpL = BiquadFilter.highPass(SAMPLE_RATE, 45.0, 0.707)
        private val bedHpR = BiquadFilter.highPass(SAMPLE_RATE, 45.0, 0.707)
        private val bedLpL = BiquadFilter.lowPass(SAMPLE_RATE, 235.0, 0.68)
        private val bedLpR = BiquadFilter.lowPass(SAMPLE_RATE, 235.0, 0.68)

        // Cohesive water cascade body with two wandering liquid stone-eddy formants per channel
        private val waterHpL = BiquadFilter.highPass(SAMPLE_RATE, 220.0, 0.707)
        private val waterHpR = BiquadFilter.highPass(SAMPLE_RATE, 220.0, 0.707)
        private val eddy1L = BiquadFilter.peaking(SAMPLE_RATE, 620.0, 1.75, 5.5)
        private val eddy1R = BiquadFilter.peaking(SAMPLE_RATE, 680.0, 1.75, 5.5)
        private val eddy2L = BiquadFilter.peaking(SAMPLE_RATE, 1520.0, 2.0, 4.8)
        private val eddy2R = BiquadFilter.peaking(SAMPLE_RATE, 1390.0, 2.0, 4.8)
        private val waterLpL = BiquadFilter.lowPass(SAMPLE_RATE, 4600.0, 0.62)
        private val waterLpR = BiquadFilter.lowPass(SAMPLE_RATE, 4800.0, 0.62)

        // Independent slow current & faster stone-eddy random walks
        private val currentDriftL = OrnsteinUhlenbeckDrift(tauSec = 5.2, stepPerControl = 0.032)
        private val currentDriftR = OrnsteinUhlenbeckDrift(tauSec = 6.1, stepPerControl = 0.030)
        private val eddyFreq1L = OrnsteinUhlenbeckDrift(tauSec = 1.6, stepPerControl = 0.065)
        private val eddyFreq1R = OrnsteinUhlenbeckDrift(tauSec = 1.9, stepPerControl = 0.060)
        private val eddyFreq2L = OrnsteinUhlenbeckDrift(tauSec = 1.1, stepPerControl = 0.080)
        private val eddyFreq2R = OrnsteinUhlenbeckDrift(tauSec = 1.3, stepPerControl = 0.075)
        private val riffleAmpL = OrnsteinUhlenbeckDrift(tauSec = 0.9, stepPerControl = 0.085)
        private val riffleAmpR = OrnsteinUhlenbeckDrift(tauSec = 1.05, stepPerControl = 0.080)

        private var curFlowL = 1.0
        private var curFlowR = 1.0
        private var curRiffleL = 1.0
        private var curRiffleR = 1.0
        private var controlCounter = 0

        // Clustered Minnaert micro-bubbles (organic bursts as water tumbles over stones)
        private val bubbles = Array(16) { MinnaertBubbleVoice() }
        private var burstRemaining = 0
        private var burstCountdown = 0
        private var burstPanCenter = 0.5
        private val diffuser = StereoMicroDiffuser()

        init {
            val dummyL = DoubleArray(512)
            val dummyR = DoubleArray(512)
            renderBlock(dummyL, dummyR, 512)
        }

        override fun renderBlock(outL: DoubleArray, outR: DoubleArray, frameCount: Int) {
            for (i in 0 until frameCount) {
                if (controlCounter == 0) {
                    val cL = currentDriftL.next(rng)
                    val cR = currentDriftR.next(rng)
                    curFlowL = 0.88 + 0.16 * cL
                    curFlowR = 0.88 + 0.16 * cR
                    curRiffleL = 0.85 + 0.22 * riffleAmpL.next(rng)
                    curRiffleR = 0.85 + 0.22 * riffleAmpR.next(rng)

                    // Continuously wander liquid stone formants -> living water texture
                    eddy1L.updatePeaking(SAMPLE_RATE, (630.0 + 210.0 * eddyFreq1L.next(rng)).coerceIn(390.0, 920.0), 1.75, 5.8)
                    eddy1R.updatePeaking(SAMPLE_RATE, (680.0 + 210.0 * eddyFreq1R.next(rng)).coerceIn(390.0, 920.0), 1.75, 5.8)
                    eddy2L.updatePeaking(SAMPLE_RATE, (1520.0 + 460.0 * eddyFreq2L.next(rng)).coerceIn(980.0, 2300.0), 2.0, 5.0)
                    eddy2R.updatePeaking(SAMPLE_RATE, (1410.0 + 460.0 * eddyFreq2R.next(rng)).coerceIn(980.0, 2300.0), 2.0, 5.0)
                }
                controlCounter = (controlCounter + 1) and 63

                // Deep riverbed current
                bedBrownL = 0.9945 * bedBrownL + 0.042 * rng.nextDouble(-1.0, 1.0)
                bedBrownR = 0.9945 * bedBrownR + 0.042 * rng.nextDouble(-1.0, 1.0)
                val deepL = bedLpL.process(bedHpL.process(bedBrownL * 0.72 + bedBrownR * 0.28)) * 0.68 * curFlowL
                val deepR = bedLpR.process(bedHpR.process(bedBrownR * 0.72 + bedBrownL * 0.28)) * 0.68 * curFlowR

                // Flowing water over stones with wandering resonant formants
                val pl = pinkL.next(rng)
                val pr = pinkR.next(rng)
                val cascadeL = waterLpL.process(eddy2L.process(eddy1L.process(waterHpL.process(pl)))) * 0.88 * curRiffleL
                val cascadeR = waterLpR.process(eddy2R.process(eddy1R.process(waterHpR.process(pr)))) * 0.88 * curRiffleR

                // Organic Minnaert bubble bursts (natural babble clusters around stones)
                if (burstRemaining > 0) {
                    burstCountdown--
                    if (burstCountdown <= 0) {
                        bubbles.firstOrNull { !it.active }?.trigger(rng, burstPanCenter)
                        burstRemaining--
                        burstCountdown = rng.nextInt(550, 2300) // 12–52 ms between bubbles in a cluster
                    }
                } else if (rng.nextDouble() < 0.00018) {
                    burstRemaining = rng.nextInt(2, 6)
                    burstCountdown = 1
                    burstPanCenter = rng.nextDouble(0.16, 0.84)
                } else if (rng.nextDouble() < 0.00014) {
                    // Occasional single wandering bubble
                    bubbles.firstOrNull { !it.active }?.trigger(rng, rng.nextDouble(0.15, 0.85))
                }

                var bubbleL = 0.0
                var bubbleR = 0.0
                for (b in bubbles) {
                    if (!b.active) continue
                    val s = b.nextSample()
                    bubbleL += s * b.gainL
                    bubbleR += s * b.gainR
                }

                val diffL = diffuser.processL(bubbleL)
                val diffR = diffuser.processR(bubbleR)
                val bubblesWetL = (bubbleL * 0.65 + diffL * 0.35 + diffR * 0.10) * 1.45
                val bubblesWetR = (bubbleR * 0.65 + diffR * 0.35 + diffL * 0.10) * 1.45

                outL[i] = masterOutL((deepL + cascadeL + bubblesWetL) * 1.25)
                outR[i] = masterOutR((deepR + cascadeR + bubblesWetR) * 1.25)
            }
        }
    }

    // -------------------------------------------------------------------------
    // DSP Building Blocks
    // -------------------------------------------------------------------------

    /**
     * Paul Kellet's accurate 7-pole pink noise filter (-3 dB/octave across 20 Hz – 20 kHz).
     */
    private class PinkNoiseState {
        private var b0 = 0.0
        private var b1 = 0.0
        private var b2 = 0.0
        private var b3 = 0.0
        private var b4 = 0.0
        private var b5 = 0.0
        private var b6 = 0.0

        fun next(rng: Random): Double {
            val white = rng.nextDouble(-1.0, 1.0)
            b0 = 0.99886 * b0 + white * 0.0555179
            b1 = 0.99332 * b1 + white * 0.0750759
            b2 = 0.96900 * b2 + white * 0.1538520
            b3 = 0.86650 * b3 + white * 0.3104856
            b4 = 0.55000 * b4 + white * 0.5329522
            b5 = -0.7616 * b5 - white * 0.0168980
            val pink = (b0 + b1 + b2 + b3 + b4 + b5 + b6 + white * 0.5362) * 0.11
            b6 = white * 0.115926
            return pink
        }
    }

    /**
     * Smooth mean-reverting Ornstein-Uhlenbeck drift bounded softly inside [-1, 1].
     * Produces truly organic, non-periodic wind swells and stream eddies.
     */
    private class OrnsteinUhlenbeckDrift(
        tauSec: Double,
        private val stepPerControl: Double,
    ) {
        private val controlRate = SAMPLE_RATE / 64.0
        private val decay = exp(-1.0 / (tauSec * controlRate))
        private var state = 0.0
        private var smoothed = 0.0

        fun next(rng: Random): Double {
            // Sum of 2 uniforms gives softer Gaussian-like steps
            val gauss = (rng.nextDouble(-1.0, 1.0) + rng.nextDouble(-1.0, 1.0)) * 0.5
            state = (state * decay + stepPerControl * gauss).coerceIn(-1.4, 1.4)
            smoothed += (state - smoothed) * 0.08
            return tanh(smoothed)
        }
    }

    /**
     * Broadband resonant micro-droplet patter (rain hitting leaves & earth).
     * Pure filtered transient noise (3–16 ms) with crisp natural attack — zero artificial sine beeps.
     */
    private class LeafPatterVoice {
        var active = false
        var gainL = 0.0
        var gainR = 0.0
        private var sampleIdx = 0
        private var totalSamples = 1
        private var amp = 0.0
        private var bp = BiquadFilter.bandPass(SAMPLE_RATE, 2400.0, 2.0)

        fun trigger(rng: Random) {
            active = true
            sampleIdx = 0
            val durationMs = rng.nextDouble(3.5, 16.0)
            totalSamples = ((durationMs / 1000.0) * SAMPLE_RATE).toInt().coerceAtLeast(32)
            // Log-skewed amplitude: lots of soft background drops, fewer close drops
            val u = rng.nextDouble()
            amp = 0.045 + 0.18 * (u * u)
            // Closer drops slightly brighter, farther drops warmer
            val centerHz = 1350.0 + 3800.0 * rng.nextDouble()
            val q = rng.nextDouble(1.5, 3.0)
            bp.reset()
            bp.updateBandPass(SAMPLE_RATE, centerHz, q)
            val pan = rng.nextDouble(0.06, 0.94)
            gainL = cos(pan * PI * 0.5)
            gainR = sin(pan * PI * 0.5)
        }

        fun nextSample(rng: Random): Double {
            if (!active) return 0.0
            val frac = sampleIdx.toDouble() / totalSamples
            val attack = (frac / 0.06).coerceAtMost(1.0)
            val env = attack * exp(-5.8 * frac) * amp
            val filtered = bp.process(rng.nextDouble(-1.0, 1.0))
            sampleIdx++
            if (sampleIdx >= totalSamples) active = false
            return filtered * env
        }
    }

    /**
     * Subtle heavily-damped raindrop cavity plop (occasional drop on a broad leaf or puddle).
     */
    private class SoftPuddleDropVoice {
        var active = false
        var gainL = 0.0
        var gainR = 0.0
        private var sampleIdx = 0
        private var totalSamples = 1
        private var amp = 0.0
        private var f0 = 950.0
        private var phase = 0.0

        fun trigger(rng: Random) {
            active = true
            sampleIdx = 0
            f0 = rng.nextDouble(680.0, 1550.0)
            val durationMs = (16000.0 / f0).coerceIn(10.0, 24.0)
            totalSamples = ((durationMs / 1000.0) * SAMPLE_RATE).toInt().coerceAtLeast(64)
            amp = rng.nextDouble(0.018, 0.048)
            phase = 0.0
            val pan = rng.nextDouble(0.12, 0.88)
            gainL = cos(pan * PI * 0.5)
            gainR = sin(pan * PI * 0.5)
        }

        fun nextSample(): Double {
            if (!active) return 0.0
            val frac = sampleIdx.toDouble() / totalSamples
            val attack = (frac / 0.07).coerceAtMost(1.0)
            val env = attack * exp(-6.8 * frac) * amp
            val instFreq = f0 * (1.0 + 0.11 * (1.0 - exp(-5.5 * frac)))
            phase += 2.0 * PI * instFreq / SAMPLE_RATE
            sampleIdx++
            if (sampleIdx >= totalSamples) active = false
            return sin(phase) * env
        }
    }

    /**
     * Physically-modeled Minnaert brook micro-bubble (van den Doel 2005):
     * Smaller bubbles resonate higher and decay faster, with a subtle natural pitch rise.
     */
    private class MinnaertBubbleVoice {
        var active = false
        var gainL = 0.0
        var gainR = 0.0
        private var sampleIdx = 0
        private var totalSamples = 1
        private var amp = 0.0
        private var f0 = 1000.0
        private var riseRatio = 0.14
        private var phase = 0.0

        fun trigger(rng: Random, panCenter: Double) {
            active = true
            sampleIdx = 0
            // Log-uniform bubble pitch across 580 – 2500 Hz
            f0 = 580.0 * (2500.0 / 580.0).pow(rng.nextDouble())
            // Physical damping: higher-frequency smaller bubbles decay more quickly (9 – 28 ms)
            val durationMs = (20_000.0 / f0).coerceIn(9.0, 28.0)
            totalSamples = ((durationMs / 1000.0) * SAMPLE_RATE).toInt().coerceAtLeast(64)
            // Soft natural amplitude scaled slightly lower for tiny high bubbles
            val pitchAtten = sqrt(900.0 / f0).coerceIn(0.55, 1.15)
            amp = rng.nextDouble(0.016, 0.052) * pitchAtten
            riseRatio = rng.nextDouble(0.10, 0.22)
            phase = 0.0
            val pan = (panCenter + rng.nextDouble(-0.14, 0.14)).coerceIn(0.10, 0.90)
            gainL = cos(pan * PI * 0.5)
            gainR = sin(pan * PI * 0.5)
        }

        fun nextSample(): Double {
            if (!active) return 0.0
            val frac = sampleIdx.toDouble() / totalSamples
            val attack = (frac / 0.06).coerceAtMost(1.0)
            val env = attack * exp(-5.4 * frac) * amp
            val instFreq = f0 * (1.0 + riseRatio * (1.0 - exp(-6.0 * frac)))
            phase += 2.0 * PI * instFreq / SAMPLE_RATE
            sampleIdx++
            if (sampleIdx >= totalSamples) active = false
            return sin(phase) * env
        }
    }

    /**
     * Lightweight prime-length stereo Schroeder all-pass diffuser for organic outdoor depth.
     */
    private class StereoMicroDiffuser {
        private val apL1 = AllPass(149, 0.44)
        private val apL2 = AllPass(311, 0.40)
        private val apR1 = AllPass(173, 0.44)
        private val apR2 = AllPass(347, 0.40)

        fun processL(x: Double): Double = apL2.process(apL1.process(x))
        fun processR(x: Double): Double = apR2.process(apR1.process(x))

        private class AllPass(delaySamples: Int, private val g: Double) {
            private val buf = DoubleArray(delaySamples)
            private var idx = 0

            fun process(input: Double): Double {
                val delayed = buf[idx]
                val v = input + g * delayed
                buf[idx] = v
                idx++
                if (idx >= buf.size) idx = 0
                return delayed - g * v
            }
        }
    }

    /**
     * Standard RBJ Audio EQ Cookbook 2nd-order Biquad IIR filter (Direct Form II Transposed)
     * with allocation-free coefficient updates for smooth real-time modulation.
     */
    private class BiquadFilter(
        private var b0: Double,
        private var b1: Double,
        private var b2: Double,
        private var a1: Double,
        private var a2: Double,
    ) {
        private var z1 = 0.0
        private var z2 = 0.0

        fun reset() {
            z1 = 0.0
            z2 = 0.0
        }

        fun process(input: Double): Double {
            val out = b0 * input + z1
            z1 = b1 * input - a1 * out + z2
            z2 = b2 * input - a2 * out
            return out
        }

        fun updateLowPass(sampleRate: Int, cutoffHz: Double, q: Double) {
            val w0 = 2.0 * PI * cutoffHz / sampleRate
            val cosW0 = cos(w0)
            val alpha = sin(w0) / (2.0 * q)
            val a0 = 1.0 + alpha
            b0 = ((1.0 - cosW0) / 2.0) / a0
            b1 = (1.0 - cosW0) / a0
            b2 = ((1.0 - cosW0) / 2.0) / a0
            a1 = (-2.0 * cosW0) / a0
            a2 = (1.0 - alpha) / a0
        }

        fun updateBandPass(sampleRate: Int, centerHz: Double, q: Double) {
            val w0 = 2.0 * PI * centerHz / sampleRate
            val cosW0 = cos(w0)
            val alpha = sin(w0) / (2.0 * q)
            val a0 = 1.0 + alpha
            b0 = alpha / a0
            b1 = 0.0
            b2 = -alpha / a0
            a1 = (-2.0 * cosW0) / a0
            a2 = (1.0 - alpha) / a0
        }

        fun updatePeaking(sampleRate: Int, centerHz: Double, q: Double, gainDb: Double) {
            val a = 10.0.pow(gainDb / 40.0)
            val w0 = 2.0 * PI * centerHz / sampleRate
            val cosW0 = cos(w0)
            val alpha = sin(w0) / (2.0 * q)
            val a0 = 1.0 + alpha / a
            b0 = (1.0 + alpha * a) / a0
            b1 = (-2.0 * cosW0) / a0
            b2 = (1.0 - alpha * a) / a0
            a1 = (-2.0 * cosW0) / a0
            a2 = (1.0 - alpha / a) / a0
        }

        companion object {
            fun lowPass(sampleRate: Int, cutoffHz: Double, q: Double): BiquadFilter =
                BiquadFilter(1.0, 0.0, 0.0, 0.0, 0.0).apply { updateLowPass(sampleRate, cutoffHz, q) }

            fun highPass(sampleRate: Int, cutoffHz: Double, q: Double): BiquadFilter {
                val w0 = 2.0 * PI * cutoffHz / sampleRate
                val cosW0 = cos(w0)
                val alpha = sin(w0) / (2.0 * q)
                val a0 = 1.0 + alpha
                return BiquadFilter(
                    b0 = ((1.0 + cosW0) / 2.0) / a0,
                    b1 = (-(1.0 + cosW0)) / a0,
                    b2 = ((1.0 + cosW0) / 2.0) / a0,
                    a1 = (-2.0 * cosW0) / a0,
                    a2 = (1.0 - alpha) / a0,
                )
            }

            fun bandPass(sampleRate: Int, centerHz: Double, q: Double): BiquadFilter =
                BiquadFilter(1.0, 0.0, 0.0, 0.0, 0.0).apply { updateBandPass(sampleRate, centerHz, q) }

            fun peaking(sampleRate: Int, centerHz: Double, q: Double, gainDb: Double): BiquadFilter =
                BiquadFilter(1.0, 0.0, 0.0, 0.0, 0.0).apply { updatePeaking(sampleRate, centerHz, q, gainDb) }

            fun lowShelf(sampleRate: Int, cutoffHz: Double, gainDb: Double, slope: Double): BiquadFilter {
                val a = 10.0.pow(gainDb / 40.0)
                val w0 = 2.0 * PI * cutoffHz / sampleRate
                val cosW0 = cos(w0)
                val alpha = sin(w0) / 2.0 * sqrt((a + 1.0 / a) * (1.0 / slope - 1.0) + 2.0)
                val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
                val a0 = (a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha
                return BiquadFilter(
                    b0 = (a * ((a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha)) / a0,
                    b1 = (2.0 * a * ((a - 1.0) - (a + 1.0) * cosW0)) / a0,
                    b2 = (a * ((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha)) / a0,
                    a1 = (-2.0 * ((a - 1.0) + (a + 1.0) * cosW0)) / a0,
                    a2 = ((a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha) / a0,
                )
            }

            fun highShelf(sampleRate: Int, cutoffHz: Double, gainDb: Double, slope: Double): BiquadFilter {
                val a = 10.0.pow(gainDb / 40.0)
                val w0 = 2.0 * PI * cutoffHz / sampleRate
                val cosW0 = cos(w0)
                val alpha = sin(w0) / 2.0 * sqrt((a + 1.0 / a) * (1.0 / slope - 1.0) + 2.0)
                val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
                val a0 = (a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha
                return BiquadFilter(
                    b0 = (a * ((a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha)) / a0,
                    b1 = (-2.0 * a * ((a - 1.0) + (a + 1.0) * cosW0)) / a0,
                    b2 = (a * ((a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha)) / a0,
                    a1 = (2.0 * ((a - 1.0) - (a + 1.0) * cosW0)) / a0,
                    a2 = ((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha) / a0,
                )
            }
        }
    }
}
