package com.example.audio

import com.example.data.model.AmbientSound
import kotlin.math.pow

/**
 * Reference-grade real-time 32-bit floating-point stereo ambient soundscape synthesizer.
 *
 * Architecture engineered for offline contemplative practice:
 * - True stereo decorrelation via dual independent xoshiro256++ PRNGs with SplitMix64 seeds
 * - Gaussian amplitude distribution (6-sum CLT) preserving 12–15 dB of natural crest headroom
 * - Sample-rate-invariant IIR filters (matched-Z Paul Kellet 7-pole pink cascade, RBJ biquads,
 *   bilinear inverse ISO 226 grey contour, leaky Brownian integrator) for 44.1 / 48 / 96 kHz DACs
 * - 2nd-order Butterworth 25 Hz DC & subsonic protection + automatic 80 Hz / 185 Hz Phone Speaker Mode
 * - ITU-R BS.1770-4 K-weighted perceptual loudness matching (-20.0 LUFS) with tanh soft limiting
 * - Native 32-bit float rendering + 1-LSB TPDF dither on 16-bit PCM fallback
 * - Logarithmic (perceptually linear dB) fade-out curves so silence never startles the practitioner
 */
object AmbientSoundSynthesizer {

    /** Legacy/test default sample rate aligned with [BellSynthesizer]. */
    const val SAMPLE_RATE = BellSynthesizer.SAMPLE_RATE

    /** Preferred native mobile DAC sample rate when hardware property is unavailable. */
    const val DEFAULT_NATIVE_SAMPLE_RATE = 48000

    /** Target integrated loudness across every active soundscape (ITU-R BS.1770-4). */
    const val TARGET_LUFS = -20.0

    private const val LEGACY_LOOP_SECONDS = 16

    /**
     * Stateful real-time stereo generator producing endless, non-repeating stereo frames
     * directly into caller-owned buffers (allocation-free in the audio render hot path).
     */
    interface AmbientSoundStream {
        /** Updates live DSP parameters (phone speaker mode, breath modulation, Grey EQ depth). */
        fun updateConfig(config: AmbientDspConfig)

        /**
         * Renders [frameCount] stereo 32-bit float frames into [outBuffer] (length >= frameCount * 2),
         * applying per-frame gain smoothing toward [targetGain] via 1-pole coefficient [smoothingCoeff].
         */
        fun renderFloatInterleaved(
            outBuffer: FloatArray,
            frameCount: Int,
            currentGain: Float,
            targetGain: Float,
            smoothingCoeff: Float,
        ): Float

        /**
         * Renders [frameCount] stereo 16-bit PCM frames with 1-LSB TPDF dither into [outBuffer],
         * applying per-frame gain smoothing toward [targetGain].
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
     * Creates a fresh real-time infinite stereo stream for [sound] calibrated to [sampleRate].
     */
    fun createStream(
        sound: AmbientSound,
        sampleRate: Int = SAMPLE_RATE,
        seed: Long = System.nanoTime() xor (sound.id.hashCode().toLong() shl 32),
        config: AmbientDspConfig = AmbientDspConfig(),
    ): AmbientSoundStream {
        val safeRate = sampleRate.coerceIn(22050, 192000)
        return when (sound) {
            AmbientSound.SILENCE -> SilentStream()
            AmbientSound.BROWN_NOISE -> BrownNoiseStream(safeRate, seed, config)
            AmbientSound.PINK_NOISE -> PinkNoiseStream(safeRate, seed, config)
            AmbientSound.GREEN_NOISE -> GreenNoiseStream(safeRate, seed, config)
            AmbientSound.GREY_NOISE -> GreyNoiseStream(safeRate, seed, config)
            AmbientSound.SOFT_WHITE -> SoftWhiteNoiseStream(safeRate, seed, config)
            AmbientSound.VELVET_NOISE -> VelvetNoiseStream(safeRate, seed, config)
            AmbientSound.RAIN -> RainStream(safeRate, seed, config)
            AmbientSound.STREAM -> StreamBrookStream(safeRate, seed, config)
        }
    }

    /**
     * Deterministic 16-second stereo 16-bit PCM render utility used for offline acoustic verification.
     * Production playback uses [createStream] directly at native hardware sample rate in 32-bit float.
     */
    fun synthesizeStereoLoop(
        sound: AmbientSound,
        sampleRate: Int = SAMPLE_RATE,
        config: AmbientDspConfig = AmbientDspConfig(),
    ): ShortArray {
        if (sound == AmbientSound.SILENCE) return ShortArray(2048)
        val totalFrames = sampleRate * LEGACY_LOOP_SECONDS
        val stream = createStream(
            sound = sound,
            sampleRate = sampleRate,
            seed = sound.id.hashCode().toLong() * 31L + 17L,
            config = config,
        )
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

    /**
     * Computes a smooth logarithmic (perceptually linear dB) fade-out gain multiplier.
     *
     * Maps [fractionRemaining] in `[0.0, 1.0]` (`1.0` = full volume at fade start, `0.0` = exact
     * silence at fade end) along a -42 dB exponential curve normalized smoothly to hit exact `0.0`
     * with no sudden perceptual drop-off.
     */
    fun computeLogarithmicFadeGain(fractionRemaining: Float): Float {
        val t = fractionRemaining.coerceIn(0f, 1f).toDouble()
        if (t <= 0.0) return 0f
        if (t >= 1.0) return 1f
        val minFloor = 10.0.pow(-42.0 / 20.0) // ~0.00794 (-42 dB)
        val raw = 10.0.pow(-42.0 * (1.0 - t) / 20.0)
        return ((raw - minFloor) / (1.0 - minFloor)).coerceIn(0.0, 1.0).toFloat()
    }
}
