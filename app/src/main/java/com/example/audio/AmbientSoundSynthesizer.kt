package com.example.audio

import com.example.data.model.AmbientSound
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh
import kotlin.random.Random

/**
 * High-resolution procedural stereo synthesizer for organic meditation soundscapes.
 *
 * Synthesizes 16-second seamless equal-power crossfaded stereo PCM loops with:
 * - Biquad Butterworth/resonant tone shaping and natural air-absorption roll-off
 * - Uncorrelated stereo acoustic beds + spatially panned micro-events (raindrops, brook bubbles)
 * - Slow incommensurate organic swell envelopes so loops never feel mechanical or repetitive
 */
object AmbientSoundSynthesizer {

    const val SAMPLE_RATE = BellSynthesizer.SAMPLE_RATE
    private const val LOOP_SECONDS = 16
    private const val CROSSFADE_SECONDS = 2.0

    fun synthesizeStereoLoop(sound: AmbientSound): ShortArray {
        if (sound == AmbientSound.SILENCE) return ShortArray(2048)

        val totalFrames = SAMPLE_RATE * LOOP_SECONDS
        val crossfadeFrames = (SAMPLE_RATE * CROSSFADE_SECONDS).toInt()
        val rawFrames = totalFrames + crossfadeFrames
        val rawL = DoubleArray(rawFrames)
        val rawR = DoubleArray(rawFrames)
        val rng = Random(sound.id.hashCode() * 31 + 17)

        when (sound) {
            AmbientSound.BROWN_NOISE -> generateStereoBrownNoise(rawL, rawR, rawFrames, rng)
            AmbientSound.PINK_NOISE -> generateStereoPinkNoise(rawL, rawR, rawFrames, rng)
            AmbientSound.RAIN -> generateStereoRain(rawL, rawR, rawFrames, rng)
            AmbientSound.STREAM -> generateStereoStream(rawL, rawR, rawFrames, rng)
            AmbientSound.SILENCE -> return ShortArray(2048)
        }

        // Seamless equal-power crossfade over 2 seconds so loop boundary is completely imperceptible
        val interleaved = ShortArray(totalFrames * 2)
        for (i in 0 until totalFrames) {
            val l: Double
            val r: Double
            if (i < crossfadeFrames) {
                val frac = i.toDouble() / crossfadeFrames
                val fadeIn = sin(frac * PI * 0.5)
                val fadeOut = cos(frac * PI * 0.5)
                l = rawL[i] * fadeIn + rawL[totalFrames + i] * fadeOut
                r = rawR[i] * fadeIn + rawR[totalFrames + i] * fadeOut
            } else {
                l = rawL[i]
                r = rawR[i]
            }

            // Warm soft-clip ceiling with generous headroom
            val outL = tanh(l * 0.92) * 0.58
            val outR = tanh(r * 0.92) * 0.58
            interleaved[i * 2] = (outL * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            interleaved[i * 2 + 1] = (outR * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return interleaved
    }

    /**
     * Deep velvety stereo Brownian noise:
     * Shared warm low-end center + gently decorrelated mid-low stereo width,
     * 28 Hz sub-rumble protection, and silky 520 Hz warmth filter.
     */
    private fun generateStereoBrownNoise(
        outL: DoubleArray,
        outR: DoubleArray,
        frames: Int,
        rng: Random,
    ) {
        var centerBrown = 0.0
        var sideBrownL = 0.0
        var sideBrownR = 0.0
        val hpL = BiquadFilter.highPass(SAMPLE_RATE, 28.0, 0.707)
        val hpR = BiquadFilter.highPass(SAMPLE_RATE, 28.0, 0.707)
        val lpL = BiquadFilter.lowPass(SAMPLE_RATE, 520.0, 0.65)
        val lpR = BiquadFilter.lowPass(SAMPLE_RATE, 520.0, 0.65)
        val twoPi = 2.0 * PI

        for (i in 0 until frames) {
            val t = i.toDouble() / SAMPLE_RATE
            centerBrown = (centerBrown + 0.022 * rng.nextDouble(-1.0, 1.0)) / 1.0085
            sideBrownL = (sideBrownL + 0.024 * rng.nextDouble(-1.0, 1.0)) / 1.010
            sideBrownR = (sideBrownR + 0.024 * rng.nextDouble(-1.0, 1.0)) / 1.010

            // Subtle organic slow breath swell (imperceptibly gentle ±6%)
            val breath = 0.94 + 0.06 * sin(twoPi * (1.0 / LOOP_SECONDS) * t)
            val l = lpL.process(hpL.process((centerBrown * 0.68 + sideBrownL * 0.36) * 2.55)) * breath
            val r = lpR.process(hpR.process((centerBrown * 0.68 + sideBrownR * 0.36) * 2.55)) * breath
            outL[i] = l
            outR[i] = r
        }
    }

    /**
     * Silky balanced stereo pink noise:
     * Paul Kellet 7-pole pink filters per channel blended for natural stereo width,
     * with 36 Hz sub-rumble filter and gentle 4.2 kHz air-absorption low-pass so it never hisses.
     */
    private fun generateStereoPinkNoise(
        outL: DoubleArray,
        outR: DoubleArray,
        frames: Int,
        rng: Random,
    ) {
        val pinkCenter = PinkNoiseState()
        val pinkL = PinkNoiseState()
        val pinkR = PinkNoiseState()
        val hpL = BiquadFilter.highPass(SAMPLE_RATE, 36.0, 0.707)
        val hpR = BiquadFilter.highPass(SAMPLE_RATE, 36.0, 0.707)
        val lpL = BiquadFilter.lowPass(SAMPLE_RATE, 4200.0, 0.62)
        val lpR = BiquadFilter.lowPass(SAMPLE_RATE, 4200.0, 0.62)
        val warmL = BiquadFilter.lowPass(SAMPLE_RATE, 950.0, 0.707)
        val warmR = BiquadFilter.lowPass(SAMPLE_RATE, 950.0, 0.707)

        for (i in 0 until frames) {
            val c = pinkCenter.next(rng)
            val sl = pinkL.next(rng)
            val sr = pinkR.next(rng)
            val mixL = c * 0.62 + sl * 0.44
            val mixR = c * 0.62 + sr * 0.44
            val cleanL = hpL.process(mixL)
            val cleanR = hpR.process(mixR)
            // Blend silky upper air with warm mid-low body
            outL[i] = (lpL.process(cleanL) * 0.72 + warmL.process(cleanL) * 0.48) * 1.15
            outR[i] = (lpR.process(cleanR) * 0.72 + warmR.process(cleanR) * 0.48) * 1.15
        }
    }

    /**
     * Realistic layered stereo rainfall:
     * 1) Warm distant rain wash (LPF 340 Hz)
     * 2) Steady mid-band rain on foliage/earth (BPF 420–2400 Hz) with slow gentle wind swells
     * 3) Silky fine rainfall mist (BPF 2600–6200 Hz)
     * 4) Polyphonic spatially-panned raindrop impacts (filtered transient + soft cavity pop, no harsh sine beeps)
     */
    private fun generateStereoRain(
        outL: DoubleArray,
        outR: DoubleArray,
        frames: Int,
        rng: Random,
    ) {
        val pinkWash = PinkNoiseState()
        val pinkL = PinkNoiseState()
        val pinkR = PinkNoiseState()

        val washLpL = BiquadFilter.lowPass(SAMPLE_RATE, 340.0, 0.707)
        val washLpR = BiquadFilter.lowPass(SAMPLE_RATE, 340.0, 0.707)
        val midBpL = BiquadFilter.bandPass(SAMPLE_RATE, 1150.0, 0.65)
        val midBpR = BiquadFilter.bandPass(SAMPLE_RATE, 1220.0, 0.65)
        val mistBpL = BiquadFilter.bandPass(SAMPLE_RATE, 3900.0, 0.85)
        val mistBpR = BiquadFilter.bandPass(SAMPLE_RATE, 4150.0, 0.85)
        val finalLpL = BiquadFilter.lowPass(SAMPLE_RATE, 7600.0, 0.707)
        val finalLpR = BiquadFilter.lowPass(SAMPLE_RATE, 7600.0, 0.707)

        val maxDrops = 12
        val drops = Array(maxDrops) { RaindropVoice() }
        val twoPi = 2.0 * PI

        for (i in 0 until frames) {
            val t = i.toDouble() / SAMPLE_RATE
            val c = pinkWash.next(rng)
            val nl = pinkL.next(rng)
            val nr = pinkR.next(rng)

            // Slow, natural breeze modulation across the rain canopy
            val canopySwellL = 0.88 + 0.08 * sin(twoPi * (1.0 / LOOP_SECONDS) * t) +
                0.04 * sin(twoPi * (3.0 / LOOP_SECONDS) * t + 0.7)
            val canopySwellR = 0.88 + 0.08 * sin(twoPi * (1.0 / LOOP_SECONDS) * t + 0.85) +
                0.04 * sin(twoPi * (2.0 / LOOP_SECONDS) * t + 1.9)

            val washL = washLpL.process(c * 0.75 + nl * 0.30) * 0.58
            val washR = washLpR.process(c * 0.75 + nr * 0.30) * 0.58

            val sheetL = midBpL.process(nl * 0.80 + c * 0.28) * 0.78 * canopySwellL
            val sheetR = midBpR.process(nr * 0.80 + c * 0.28) * 0.78 * canopySwellR

            val mistL = mistBpL.process(nl) * 0.36 * canopySwellL
            val mistR = mistBpR.process(nr) * 0.36 * canopySwellR

            // Spawn organic nearby leaf/puddle raindrop impacts (~14 drops/sec average across stereo field)
            if (rng.nextDouble() < 0.00034) {
                val slot = drops.firstOrNull { !it.active }
                slot?.trigger(rng)
            }

            var dropSumL = 0.0
            var dropSumR = 0.0
            for (d in drops) {
                if (!d.active) continue
                val s = d.nextSample(rng)
                dropSumL += s * d.gainL
                dropSumR += s * d.gainR
            }

            outL[i] = finalLpL.process(washL + sheetL + mistL + dropSumL) * 1.15
            outR[i] = finalLpR.process(washR + sheetR + mistR + dropSumR) * 1.15
        }
    }

    /**
     * Organic mountain brook / calm flowing stream:
     * 1) Warm deep riverbed current (LPF 270 Hz)
     * 2) Dual-band flowing cascade over stones (BPF 620 Hz & 1450 Hz) with wandering stereo eddies
     * 3) Gentle airy foam shimmer (BPF 3100 Hz)
     * 4) Polyphonic rising-pitch resonant water bubbles & soft stone ripples panned gently across L/R
     */
    private fun generateStereoStream(
        outL: DoubleArray,
        outR: DoubleArray,
        frames: Int,
        rng: Random,
    ) {
        var bedBrownL = 0.0
        var bedBrownR = 0.0
        val pinkL = PinkNoiseState()
        val pinkR = PinkNoiseState()

        val bedLpL = BiquadFilter.lowPass(SAMPLE_RATE, 260.0, 0.707)
        val bedLpR = BiquadFilter.lowPass(SAMPLE_RATE, 260.0, 0.707)
        val flowBpL = BiquadFilter.bandPass(SAMPLE_RATE, 640.0, 0.85)
        val flowBpR = BiquadFilter.bandPass(SAMPLE_RATE, 710.0, 0.85)
        val stoneBpL = BiquadFilter.bandPass(SAMPLE_RATE, 1520.0, 1.15)
        val stoneBpR = BiquadFilter.bandPass(SAMPLE_RATE, 1380.0, 1.15)
        val foamBpL = BiquadFilter.bandPass(SAMPLE_RATE, 3200.0, 1.0)
        val foamBpR = BiquadFilter.bandPass(SAMPLE_RATE, 3350.0, 1.0)
        val finalLpL = BiquadFilter.lowPass(SAMPLE_RATE, 6800.0, 0.707)
        val finalLpR = BiquadFilter.lowPass(SAMPLE_RATE, 6800.0, 0.707)

        val maxBubbles = 10
        val bubbles = Array(maxBubbles) { BrookBubbleVoice() }
        val twoPi = 2.0 * PI

        for (i in 0 until frames) {
            val t = i.toDouble() / SAMPLE_RATE
            val wl = rng.nextDouble(-1.0, 1.0)
            val wr = rng.nextDouble(-1.0, 1.0)
            bedBrownL = (bedBrownL + 0.026 * wl) / 1.012
            bedBrownR = (bedBrownR + 0.026 * wr) / 1.012

            val pl = pinkL.next(rng)
            val pr = pinkR.next(rng)

            // Multi-harmonic natural current swells (all periodic on LOOP_SECONDS for seamless looping)
            val currentL = 0.82 + 0.11 * sin(twoPi * (1.0 / LOOP_SECONDS) * t + 0.2) +
                0.07 * sin(twoPi * (3.0 / LOOP_SECONDS) * t + 1.4)
            val currentR = 0.82 + 0.11 * sin(twoPi * (2.0 / LOOP_SECONDS) * t + 1.1) +
                0.07 * sin(twoPi * (3.0 / LOOP_SECONDS) * t + 2.7)
            val eddyL = 0.76 + 0.16 * sin(twoPi * (4.0 / LOOP_SECONDS) * t + 0.5) +
                0.08 * sin(twoPi * (7.0 / LOOP_SECONDS) * t + 2.1)
            val eddyR = 0.76 + 0.16 * sin(twoPi * (5.0 / LOOP_SECONDS) * t + 1.8) +
                0.08 * sin(twoPi * (6.0 / LOOP_SECONDS) * t + 0.3)

            val deepL = bedLpL.process(bedBrownL * 0.72 + bedBrownR * 0.28) * 1.45 * currentL
            val deepR = bedLpR.process(bedBrownR * 0.72 + bedBrownL * 0.28) * 1.45 * currentR

            val flowL = flowBpL.process(pl) * 0.85 * currentL
            val flowR = flowBpR.process(pr) * 0.85 * currentR

            val stoneL = stoneBpL.process(pl) * 0.52 * eddyL
            val stoneR = stoneBpR.process(pr) * 0.52 * eddyR

            val foamL = foamBpL.process(pl) * 0.22 * eddyL
            val foamR = foamBpR.process(pr) * 0.22 * eddyR

            // Spawn soft rising-pitch water bubbles (~9 bubbles/sec average)
            if (rng.nextDouble() < 0.00022) {
                val slot = bubbles.firstOrNull { !it.active }
                slot?.trigger(rng)
            }

            var bubbleL = 0.0
            var bubbleR = 0.0
            for (b in bubbles) {
                if (!b.active) continue
                val s = b.nextSample()
                bubbleL += s * b.gainL
                bubbleR += s * b.gainR
            }

            outL[i] = finalLpL.process(deepL + flowL + stoneL + foamL + bubbleL) * 1.05
            outR[i] = finalLpR.process(deepR + flowR + stoneR + foamR + bubbleR) * 1.05
        }
    }

    /**
     * Paul Kellet's accurate 7-pole pink noise filter (-3 dB/octave).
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
     * Organic raindrop impact voice: short noise splash burst + subtle rising-pitch micro-bubble resonance.
     */
    private class RaindropVoice {
        var active = false
        var gainL = 0.0
        var gainR = 0.0
        private var sampleIdx = 0
        private var totalSamples = 1
        private var amp = 0.0
        private var freq = 1400.0
        private var chirpRate = 1.0
        private var phase = 0.0
        private var noiseLp = 0.0
        private var splashWeight = 0.65

        fun trigger(rng: Random) {
            active = true
            sampleIdx = 0
            val durationMs = rng.nextDouble(16.0, 52.0)
            totalSamples = ((durationMs / 1000.0) * SAMPLE_RATE).toInt().coerceAtLeast(64)
            amp = rng.nextDouble(0.055, 0.18)
            freq = rng.nextDouble(900.0, 3100.0)
            chirpRate = rng.nextDouble(1.00004, 1.00022)
            phase = 0.0
            noiseLp = 0.0
            splashWeight = rng.nextDouble(0.55, 0.85)
            val pan = rng.nextDouble(0.12, 0.88)
            gainL = cos(pan * PI * 0.5)
            gainR = sin(pan * PI * 0.5)
        }

        fun nextSample(rng: Random): Double {
            if (!active) return 0.0
            val frac = sampleIdx.toDouble() / totalSamples
            // Sharp natural attack (first 8%) followed by exponential decay
            val attack = (frac / 0.08).coerceAtMost(1.0)
            val decay = exp(-5.2 * frac)
            val env = attack * decay * amp

            // Filtered splash burst + soft resonant cavity pop
            val white = rng.nextDouble(-1.0, 1.0)
            noiseLp += (white - noiseLp) * 0.34
            val pop = sin(phase)
            phase += 2.0 * PI * freq / SAMPLE_RATE
            freq *= chirpRate

            sampleIdx++
            if (sampleIdx >= totalSamples) active = false
            return (noiseLp * splashWeight + pop * (1.0 - splashWeight) * 0.45) * env
        }
    }

    /**
     * Gentle Minnaert-inspired water bubble voice (soft upward frequency glide characteristic of real brooks).
     */
    private class BrookBubbleVoice {
        var active = false
        var gainL = 0.0
        var gainR = 0.0
        private var sampleIdx = 0
        private var totalSamples = 1
        private var amp = 0.0
        private var startFreq = 650.0
        private var endFreq = 1100.0
        private var phase = 0.0

        fun trigger(rng: Random) {
            active = true
            sampleIdx = 0
            val durationMs = rng.nextDouble(38.0, 95.0)
            totalSamples = ((durationMs / 1000.0) * SAMPLE_RATE).toInt().coerceAtLeast(128)
            amp = rng.nextDouble(0.032, 0.085)
            startFreq = rng.nextDouble(460.0, 1280.0)
            endFreq = startFreq * rng.nextDouble(1.32, 1.72)
            phase = 0.0
            val pan = rng.nextDouble(0.18, 0.82)
            gainL = cos(pan * PI * 0.5)
            gainR = sin(pan * PI * 0.5)
        }

        fun nextSample(): Double {
            if (!active) return 0.0
            val frac = sampleIdx.toDouble() / totalSamples
            val env = sin(frac * PI) * exp(-2.4 * frac) * amp
            val instantFreq = startFreq + (endFreq - startFreq) * (frac * frac)
            phase += 2.0 * PI * instantFreq / SAMPLE_RATE
            sampleIdx++
            if (sampleIdx >= totalSamples) active = false
            return sin(phase) * env
        }
    }

    /**
     * Standard RBJ Audio EQ Cookbook 2nd-order Biquad IIR filter (Direct Form II Transposed).
     */
    private class BiquadFilter(
        private val b0: Double,
        private val b1: Double,
        private val b2: Double,
        private val a1: Double,
        private val a2: Double,
    ) {
        private var z1 = 0.0
        private var z2 = 0.0

        fun process(input: Double): Double {
            val out = b0 * input + z1
            z1 = b1 * input - a1 * out + z2
            z2 = b2 * input - a2 * out
            return out
        }

        companion object {
            fun lowPass(sampleRate: Int, cutoffHz: Double, q: Double): BiquadFilter {
                val w0 = 2.0 * PI * cutoffHz / sampleRate
                val cosW0 = cos(w0)
                val alpha = sin(w0) / (2.0 * q)
                val a0 = 1.0 + alpha
                return BiquadFilter(
                    b0 = ((1.0 - cosW0) / 2.0) / a0,
                    b1 = (1.0 - cosW0) / a0,
                    b2 = ((1.0 - cosW0) / 2.0) / a0,
                    a1 = (-2.0 * cosW0) / a0,
                    a2 = (1.0 - alpha) / a0,
                )
            }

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

            fun bandPass(sampleRate: Int, centerHz: Double, q: Double): BiquadFilter {
                val w0 = 2.0 * PI * centerHz / sampleRate
                val cosW0 = cos(w0)
                val alpha = sin(w0) / (2.0 * q)
                val a0 = 1.0 + alpha
                return BiquadFilter(
                    b0 = alpha / a0,
                    b1 = 0.0,
                    b2 = -alpha / a0,
                    a1 = (-2.0 * cosW0) / a0,
                    a2 = (1.0 - alpha) / a0,
                )
            }
        }
    }
}
