package com.example.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan
import kotlin.math.tanh

/**
 * Lock-free, allocation-free DSP building blocks for reference-grade real-time ambient synthesis.
 *
 * All filter coefficients are computed dynamically from the hardware sample rate (sample-rate
 * invariant across 44.1 kHz, 48 kHz, 96 kHz, etc.) using bilinear / matched-Z transforms.
 */
internal class Xoshiro256PlusPlus(seed: Long) {
    private var s0: Long
    private var s1: Long
    private var s2: Long
    private var s3: Long

    init {
        // Initialize 256-bit state using SplitMix64 so even trivial/zero seeds yield full entropy
        var z = seed
        fun nextSplitMix(): Long {
            z += -7046029254386353131L // 0x9E3779B97F4A7C15
            var x = z
            x = (x xor (x ushr 30)) * -4658895280553007687L // 0xBF58476D1CE4E5B9
            x = (x xor (x ushr 27)) * -7723592293110705685L // 0x94D049BB133111EB
            return x xor (x ushr 31)
        }
        s0 = nextSplitMix()
        s1 = nextSplitMix()
        s2 = nextSplitMix()
        s3 = nextSplitMix()
        if ((s0 or s1 or s2 or s3) == 0L) {
            s0 = 0x123456789ABCDEF0L
        }
    }

    fun nextLong(): Long {
        val result = java.lang.Long.rotateLeft(s0 + s3, 23) + s0
        val t = s1 shl 17
        s2 = s2 xor s0
        s3 = s3 xor s1
        s1 = s1 xor s2
        s0 = s0 xor s3
        s2 = s2 xor t
        s3 = java.lang.Long.rotateLeft(s3, 45)
        return result
    }

    /** Uniform double in [0.0, 1.0). */
    fun nextUnit(): Double = (nextLong() ushr 11) * INV_2_POW_53

    /** Uniform double in [-1.0, 1.0). */
    fun nextSigned(): Double = nextUnit() * 2.0 - 1.0

    /** Uniform double in [min, max). */
    fun nextRange(min: Double, max: Double): Double = min + (max - min) * nextUnit()

    /** Uniform int in [minInclusive, maxExclusive). */
    fun nextInt(minInclusive: Int, maxExclusive: Int): Int {
        val span = (maxExclusive - minInclusive).coerceAtLeast(1)
        return minInclusive + ((nextLong() ushr 1) % span).toInt()
    }

    /**
     * Zero-mean, unit-variance Gaussian variate via 6-sum Central Limit Theorem.
     *
     * Sum of 6 independent U(-1, 1) variates has variance 6 * (1/3) = 2.0, so multiplying by
     * 1 / sqrt(2) yields exact σ = 1.0 with smooth natural atmospheric tails (~12.5 dB crest
     * headroom) and zero transcendental math or heap allocations.
     */
    fun nextGaussian(): Double {
        val sum = nextSigned() + nextSigned() + nextSigned() +
            nextSigned() + nextSigned() + nextSigned()
        return sum * INV_SQRT_2
    }

    /** 1-LSB Triangular Probability Density Function (TPDF) dither in (-1.0, 1.0). */
    fun nextTpdfDither(): Double = nextUnit() - nextUnit()

    companion object {
        private const val INV_2_POW_53 = 1.0 / 9007199254740992.0 // 2^-53
        private const val INV_SQRT_2 = 0.7071067811865475
    }
}

/**
 * Paul Kellet's instrumentation-grade 7-pole pink noise IIR filter (±0.05 dB above 9.2 Hz),
 * adapted via matched-Z pole mapping to remain sample-rate invariant at 44.1 kHz, 48 kHz, and
 * higher hardware DAC sample rates.
 */
internal class KelletPinkFilter(sampleRate: Int) {
    private val p0: Double
    private val p1: Double
    private val p2: Double
    private val p3: Double
    private val p4: Double
    private val p5: Double

    private val g0: Double
    private val g1: Double
    private val g2: Double
    private val g3: Double
    private val g4: Double
    private val g5: Double
    private val gWhite: Double
    private val gPrevWhite: Double
    private val normScale: Double

    private var b0 = 0.0
    private var b1 = 0.0
    private var b2 = 0.0
    private var b3 = 0.0
    private var b4 = 0.0
    private var b5 = 0.0
    private var b6 = 0.0

    init {
        val ratio = 44100.0 / sampleRate.toDouble()
        fun mapPole(p44: Double): Double = p44.pow(ratio)
        fun mapGain(g44: Double, p44: Double, pNew: Double): Double =
            g44 * ((1.0 - pNew) / (1.0 - p44))

        p0 = mapPole(0.99886)
        p1 = mapPole(0.99332)
        p2 = mapPole(0.96900)
        p3 = mapPole(0.86650)
        p4 = mapPole(0.55000)
        p5 = -0.7616

        g0 = mapGain(0.0555179, 0.99886, p0)
        g1 = mapGain(0.0750759, 0.99332, p1)
        g2 = mapGain(0.1538520, 0.96900, p2)
        g3 = mapGain(0.3104856, 0.86650, p3)
        g4 = mapGain(0.5329522, 0.55000, p4)
        g5 = -0.0168980 * ratio
        gWhite = 0.5362 * sqrt(ratio)
        gPrevWhite = 0.115926 * sqrt(ratio)
        // Preserve consistent broadband power across sample rates
        normScale = 0.11 * sqrt(sampleRate.toDouble() / 44100.0)
    }

    fun process(whiteSample: Double): Double {
        b0 = p0 * b0 + whiteSample * g0
        b1 = p1 * b1 + whiteSample * g1
        b2 = p2 * b2 + whiteSample * g2
        b3 = p3 * b3 + whiteSample * g3
        b4 = p4 * b4 + whiteSample * g4
        b5 = p5 * b5 + whiteSample * g5
        val pink = (b0 + b1 + b2 + b3 + b4 + b5 + b6 + whiteSample * gWhite) * normScale
        b6 = whiteSample * gPrevWhite
        return pink
    }
}

/**
 * Sample-rate-invariant smooth mean-reverting Ornstein-Uhlenbeck drift softly bounded in [-1, 1].
 * Produces truly organic, non-periodic wind swells and stream eddies.
 */
internal class OrnsteinUhlenbeckDrift(
    sampleRate: Int,
    tauSec: Double,
    private val stepPerControl: Double,
    controlIntervalSamples: Int = 64,
) {
    private val controlRate = sampleRate.toDouble() / controlIntervalSamples.toDouble()
    private val decay = exp(-1.0 / (tauSec * controlRate))
    private val smoothAlpha = 1.0 - exp(-1.0 / (0.018 * controlRate))
    private var state = 0.0
    private var smoothed = 0.0

    fun next(rng: Xoshiro256PlusPlus): Double {
        val gauss = rng.nextGaussian() * 0.45
        state = (state * decay + stepPerControl * gauss).coerceIn(-1.4, 1.4)
        smoothed += (state - smoothed) * smoothAlpha
        return tanh(smoothed)
    }
}

/**
 * Sample-rate-scaled prime-length stereo Schroeder all-pass diffuser for organic outdoor depth.
 */
internal class StereoMicroDiffuser(sampleRate: Int) {
    private val scale = sampleRate.toDouble() / 44100.0
    private val apL1 = AllPass((149 * scale).toInt().coerceAtLeast(31), 0.44)
    private val apL2 = AllPass((311 * scale).toInt().coerceAtLeast(67), 0.40)
    private val apR1 = AllPass((173 * scale).toInt().coerceAtLeast(37), 0.44)
    private val apR2 = AllPass((347 * scale).toInt().coerceAtLeast(73), 0.40)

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
 * RBJ Audio EQ Cookbook 2nd-order Biquad IIR filter (Direct Form II Transposed)
 * with sample-rate-invariant bilinear coefficient updates and zero allocations in the audio path.
 */
internal class BiquadFilter(
    private var b0: Double = 1.0,
    private var b1: Double = 0.0,
    private var b2: Double = 0.0,
    private var a1: Double = 0.0,
    private var a2: Double = 0.0,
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
        val safeCutoff = cutoffHz.coerceIn(10.0, sampleRate * 0.47)
        val w0 = 2.0 * PI * safeCutoff / sampleRate
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * q)
        val a0 = 1.0 + alpha
        b0 = ((1.0 - cosW0) / 2.0) / a0
        b1 = (1.0 - cosW0) / a0
        b2 = ((1.0 - cosW0) / 2.0) / a0
        a1 = (-2.0 * cosW0) / a0
        a2 = (1.0 - alpha) / a0
    }

    fun updateHighPass(sampleRate: Int, cutoffHz: Double, q: Double) {
        val safeCutoff = cutoffHz.coerceIn(8.0, sampleRate * 0.45)
        val w0 = 2.0 * PI * safeCutoff / sampleRate
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * q)
        val a0 = 1.0 + alpha
        b0 = ((1.0 + cosW0) / 2.0) / a0
        b1 = (-(1.0 + cosW0)) / a0
        b2 = ((1.0 + cosW0) / 2.0) / a0
        a1 = (-2.0 * cosW0) / a0
        a2 = (1.0 - alpha) / a0
    }

    fun updateBandPass(sampleRate: Int, centerHz: Double, q: Double) {
        val safeCenter = centerHz.coerceIn(20.0, sampleRate * 0.45)
        val w0 = 2.0 * PI * safeCenter / sampleRate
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
        val safeCenter = centerHz.coerceIn(20.0, sampleRate * 0.45)
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * safeCenter / sampleRate
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * q)
        val a0 = 1.0 + alpha / a
        b0 = (1.0 + alpha * a) / a0
        b1 = (-2.0 * cosW0) / a0
        b2 = (1.0 - alpha * a) / a0
        a1 = (-2.0 * cosW0) / a0
        a2 = (1.0 - alpha / a) / a0
    }

    fun updateLowShelf(sampleRate: Int, cutoffHz: Double, gainDb: Double, slope: Double) {
        val safeCutoff = cutoffHz.coerceIn(15.0, sampleRate * 0.45)
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * safeCutoff / sampleRate
        val cosW0 = cos(w0)
        val alpha = sin(w0) / 2.0 * sqrt(((a + 1.0 / a) * (1.0 / slope - 1.0) + 2.0).coerceAtLeast(1e-6))
        val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
        val a0 = (a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha
        b0 = (a * ((a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha)) / a0
        b1 = (2.0 * a * ((a - 1.0) - (a + 1.0) * cosW0)) / a0
        b2 = (a * ((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha)) / a0
        a1 = (-2.0 * ((a - 1.0) + (a + 1.0) * cosW0)) / a0
        a2 = ((a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha) / a0
    }

    fun updateHighShelf(sampleRate: Int, cutoffHz: Double, gainDb: Double, slope: Double) {
        val safeCutoff = cutoffHz.coerceIn(20.0, sampleRate * 0.45)
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * safeCutoff / sampleRate
        val cosW0 = cos(w0)
        val alpha = sin(w0) / 2.0 * sqrt(((a + 1.0 / a) * (1.0 / slope - 1.0) + 2.0).coerceAtLeast(1e-6))
        val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
        val a0 = (a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha
        b0 = (a * ((a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha)) / a0
        b1 = (-2.0 * a * ((a - 1.0) + (a + 1.0) * cosW0)) / a0
        b2 = (a * ((a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha)) / a0
        a1 = (2.0 * ((a - 1.0) - (a + 1.0) * cosW0)) / a0
        a2 = ((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha) / a0
    }

    companion object {
        fun lowPass(sampleRate: Int, cutoffHz: Double, q: Double): BiquadFilter =
            BiquadFilter().apply { updateLowPass(sampleRate, cutoffHz, q) }

        fun highPass(sampleRate: Int, cutoffHz: Double, q: Double): BiquadFilter =
            BiquadFilter().apply { updateHighPass(sampleRate, cutoffHz, q) }

        fun bandPass(sampleRate: Int, centerHz: Double, q: Double): BiquadFilter =
            BiquadFilter().apply { updateBandPass(sampleRate, centerHz, q) }

        fun peaking(sampleRate: Int, centerHz: Double, q: Double, gainDb: Double): BiquadFilter =
            BiquadFilter().apply { updatePeaking(sampleRate, centerHz, q, gainDb) }

        fun lowShelf(sampleRate: Int, cutoffHz: Double, gainDb: Double, slope: Double): BiquadFilter =
            BiquadFilter().apply { updateLowShelf(sampleRate, cutoffHz, gainDb, slope) }

        fun highShelf(sampleRate: Int, cutoffHz: Double, gainDb: Double, slope: Double): BiquadFilter =
            BiquadFilter().apply { updateHighShelf(sampleRate, cutoffHz, gainDb, slope) }
    }
}

/**
 * Sample-rate-invariant ITU-R BS.1770-4 K-weighted integrated loudness meter (LUFS / LKFS).
 *
 * Implements Stage 1 (acoustic head-effect high-shelf +4 dB @ 1682 Hz) cascaded with Stage 2
 * (Revised Low-frequency B-curve high-pass @ 38.1 Hz) to verify perceptual loudness matching
 * across noise colors and soundscapes.
 */
object LoudnessMeter {

    fun measureIntegratedLufs(left: DoubleArray, right: DoubleArray, sampleRate: Int): Double {
        val frames = minOf(left.size, right.size)
        if (frames == 0) return -120.0
        val preL = createStage1PreFilter(sampleRate)
        val rlbL = createStage2RlbFilter(sampleRate)
        val preR = createStage1PreFilter(sampleRate)
        val rlbR = createStage2RlbFilter(sampleRate)

        var sumSqL = 0.0
        var sumSqR = 0.0
        for (i in 0 until frames) {
            val yL = rlbL.process(preL.process(left[i]))
            val yR = rlbR.process(preR.process(right[i]))
            sumSqL += yL * yL
            sumSqR += yR * yR
        }
        val meanPower = (sumSqL + sumSqR) / frames.toDouble()
        if (meanPower <= 1e-12) return -120.0
        return -0.691 + 10.0 * log10(meanPower)
    }

    fun measureInterleavedFloatLufs(
        interleavedFloat: FloatArray,
        frameCount: Int = interleavedFloat.size / 2,
        sampleRate: Int,
    ): Double {
        val frames = frameCount.coerceAtMost(interleavedFloat.size / 2)
        if (frames <= 0) return -120.0
        val left = DoubleArray(frames)
        val right = DoubleArray(frames)
        for (i in 0 until frames) {
            left[i] = interleavedFloat[i * 2].toDouble()
            right[i] = interleavedFloat[i * 2 + 1].toDouble()
        }
        return measureIntegratedLufs(left, right, sampleRate)
    }

    fun measureInterleavedPcm16Lufs(interleavedPcm: ShortArray, sampleRate: Int): Double {
        val frames = interleavedPcm.size / 2
        if (frames == 0) return -120.0
        val left = DoubleArray(frames)
        val right = DoubleArray(frames)
        val invScale = 1.0 / 32768.0
        for (i in 0 until frames) {
            left[i] = interleavedPcm[i * 2] * invScale
            right[i] = interleavedPcm[i * 2 + 1] * invScale
        }
        return measureIntegratedLufs(left, right, sampleRate)
    }

    private fun createStage1PreFilter(sampleRate: Int): BiquadFilter {
        // ITU-R BS.1770-4 Stage 1 acoustic head-effect pre-filter (bilinear transform)
        val db = 3.999843853973347
        val f0 = 1681.974450955533
        val q = 0.7071752369554196
        val k = tan(PI * f0 / sampleRate.toDouble())
        val vh = 10.0.pow(db / 20.0)
        val vb = vh.pow(0.4996667741545416)
        val a0 = 1.0 + k / q + k * k
        return BiquadFilter(
            b0 = (vh + vb * k / q + k * k) / a0,
            b1 = 2.0 * (k * k - vh) / a0,
            b2 = (vh - vb * k / q + k * k) / a0,
            a1 = 2.0 * (k * k - 1.0) / a0,
            a2 = (1.0 - k / q + k * k) / a0,
        )
    }

    private fun createStage2RlbFilter(sampleRate: Int): BiquadFilter {
        // ITU-R BS.1770-4 Stage 2 RLB high-pass weighting filter (bilinear transform)
        val f0 = 38.13547087602444
        val q = 0.5003270373238773
        val k = tan(PI * f0 / sampleRate.toDouble())
        val a0 = 1.0 + k / q + k * k
        return BiquadFilter(
            b0 = 1.0 / a0,
            b1 = -2.0 / a0,
            b2 = 1.0 / a0,
            a1 = 2.0 * (k * k - 1.0) / a0,
            a2 = (1.0 - k / q + k * k) / a0,
        )
    }
}
