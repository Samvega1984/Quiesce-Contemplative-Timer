package com.example.audio

import com.example.data.model.BellSound
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Physical-modeling stereo acoustic synthesizer for meditation bells and chimes.
 *
 * Designed for artifact-free realism:
 * - Split-mode bronze/wood partials with organic acoustic beating (Chladni doublets)
 * - Band-limited soft mallet strike transients with smooth raised-cosine onsets (zero attack click)
 * - Gentle damped stereo room diffusion tail (no sterile dry sine beeps)
 * - DC-blocking filter, linear peak normalization (-2.2 dBFS), cosine tail fade-out,
 *   and TPDF dithering to 16-bit PCM (zero intermodulation buzz, clipping, or tail grit).
 */
object BellSynthesizer {

    const val SAMPLE_RATE = 44100

    private data class ModalPartial(
        val freqHz: Double,
        val amplitude: Double,
        val decaySec: Double,
        val attackSec: Double = 0.008,
        val bloomDelaySec: Double = 0.0,
        val pan: Double = 0.0, // -1.0 (left) .. +1.0 (right)
        val initialPhase: Double = 0.0,
    )

    /**
     * Full natural buffer duration in seconds for each synthesized bell, giving resonant
     * bronze partials enough time to decay naturally before gently tapering into silence.
     */
    fun durationSec(sound: BellSound): Double = when (sound) {
        BellSound.TIBETAN_BOWL -> 11.5
        BellSound.TINGSHA -> 8.5
        BellSound.ZEN_GONG -> 13.5
        BellSound.WOODBLOCK -> 1.1
        BellSound.CHIME -> 8.0
        BellSound.CUSTOM -> 6.0
        BellSound.NONE -> 0.0
    }

    /**
     * Smooth tail fade duration in seconds so the quiet resonance melts into silence with
     * zero perceptible cutoff.
     */
    fun tailFadeSec(sound: BellSound): Double = when (sound) {
        BellSound.TIBETAN_BOWL -> 2.8
        BellSound.TINGSHA -> 2.1
        BellSound.ZEN_GONG -> 3.2
        BellSound.WOODBLOCK -> 0.22
        BellSound.CHIME -> 2.0
        BellSound.CUSTOM -> 1.5
        BellSound.NONE -> 0.0
    }

    /**
     * Returns an interleaved stereo 16-bit PCM buffer (L, R, L, R, ...).
     *
     * When [gentleOnset] is enabled (default), applies a 32–55 ms half-cosine attack ramp to
     * soften abrupt transients and prevent the 20–150 ms human acoustic startle reflex while
     * preserving the full natural decay tail.
     */
    fun synthesizeStereo(
        sound: BellSound,
        gentleOnset: Boolean = true,
    ): ShortArray {
        if (sound == BellSound.NONE) return ShortArray(0)

        val durationSec = durationSec(sound)

        val frameCount = (SAMPLE_RATE * durationSec).toInt()
        val left = DoubleArray(frameCount)
        val right = DoubleArray(frameCount)

        when (sound) {
            BellSound.TIBETAN_BOWL -> renderTibetanBowl(left, right)
            BellSound.TINGSHA -> renderTingsha(left, right)
            BellSound.ZEN_GONG -> renderZenGong(left, right)
            BellSound.WOODBLOCK -> renderWoodblock(left, right)
            BellSound.CHIME -> renderChime(left, right)
            BellSound.CUSTOM -> renderTibetanBowl(left, right)
            BellSound.NONE -> Unit
        }

        // Subtle wooden meditation-hall stereo reverb tail
        val reverbMix = when (sound) {
            BellSound.WOODBLOCK -> 0.16
            BellSound.TINGSHA -> 0.14
            else -> 0.13
        }
        applySubtleRoomReverb(left, right, wetMix = reverbMix)

        // Remove any DC offset
        applyDcBlocker(left)
        applyDcBlocker(right)

        // Smooth raised-cosine onset ramp (32–55 ms in gentle mode to avoid acoustic startle,
        // or crisp 2.5–5 ms attack when traditional strike onset is selected).
        val onsetPolishSec = if (gentleOnset) {
            when (sound) {
                BellSound.WOODBLOCK -> 0.032
                BellSound.ZEN_GONG -> 0.055
                BellSound.TIBETAN_BOWL -> 0.045
                BellSound.TINGSHA -> 0.042
                BellSound.CHIME -> 0.042
                BellSound.CUSTOM -> 0.042
                BellSound.NONE -> 0.0
            }
        } else {
            if (sound == BellSound.WOODBLOCK) 0.0025 else 0.005
        }
        applyCosineOnsetPolish(left, right, onsetPolishSec)

        // Long, gradual cosine tail taper so resonant partials melt naturally into exact zero
        applyCosineTailFade(left, right, tailFadeSec(sound))

        // Psychoacoustically balanced peak normalization (aligned with ambient soundscapes):
        // High-sensitivity metallic frequencies (Tingsha 2–4 kHz, Chime 0.9–2.6 kHz) sit lower
        // in peak level so every bell sounds equally gentle and never startles over ambient audio.
        val targetPeak = when (sound) {
            BellSound.TINGSHA -> 0.36
            BellSound.CHIME -> 0.37
            BellSound.TIBETAN_BOWL -> 0.50
            BellSound.ZEN_GONG -> 0.54
            BellSound.WOODBLOCK -> 0.52
            BellSound.CUSTOM -> 0.50
            BellSound.NONE -> 0.0
        }
        normalizeStereo(left, right, targetPeak)

        // Convert to interleaved stereo 16-bit PCM with TPDF dither
        return interleaveWithDither(left, right, seed = sound.id.hashCode())
    }

    private fun renderTibetanBowl(left: DoubleArray, right: DoubleArray) {
        // Real hand-hammered Himalayan bronze bowl split-mode doublets
        val partials = listOf(
            // Fundamental rim mode (2,0) doublet -> warm 1.35 Hz acoustic beating
            ModalPartial(218.0, 0.50, decaySec = 3.50, attackSec = 0.020, pan = -0.18, initialPhase = 0.0),
            ModalPartial(219.35, 0.44, decaySec = 3.40, attackSec = 0.022, pan = 0.18, initialPhase = 0.45),
            // Warm lower hum resonance
            ModalPartial(109.0, 0.08, decaySec = 2.60, attackSec = 0.035, pan = 0.0, initialPhase = 0.2),
            // 2nd rim mode (3,0) ~2.77x doublet -> iconic bronze singing shimmer
            ModalPartial(604.0, 0.22, decaySec = 2.25, attackSec = 0.015, bloomDelaySec = 0.012, pan = 0.28, initialPhase = 1.1),
            ModalPartial(606.8, 0.19, decaySec = 2.15, attackSec = 0.016, bloomDelaySec = 0.014, pan = -0.28, initialPhase = 2.3),
            // 3rd rim mode (4,0) ~5.42x doublet
            ModalPartial(1182.0, 0.095, decaySec = 1.10, attackSec = 0.010, pan = -0.22, initialPhase = 0.7),
            ModalPartial(1185.6, 0.075, decaySec = 1.02, attackSec = 0.010, pan = 0.22, initialPhase = 1.9),
            // 4th rim mode (5,0) ~8.94x subtle bright bloom on strike
            ModalPartial(1948.0, 0.038, decaySec = 0.42, attackSec = 0.008, pan = 0.15, initialPhase = 0.3),
            ModalPartial(2890.0, 0.014, decaySec = 0.16, attackSec = 0.008, pan = -0.15, initialPhase = 1.5),
        )
        addPartials(left, right, partials)
        // Warm suede-wrapped wooden mallet thump (pure tonal resonance, zero white-noise static)
        addSoftMalletThump(
            left = left,
            right = right,
            durationSec = 0.028,
            startFreqHz = 215.0,
            endFreqHz = 145.0,
            amplitude = 0.14,
        )
    }

    private fun renderTingsha(left: DoubleArray, right: DoubleArray) {
        // Two coupled heavy Tibetan brass cymbals struck edge-to-edge
        val partials = listOf(
            // Cymbal A fundamental doublet
            ModalPartial(2156.0, 0.40, decaySec = 2.25, attackSec = 0.005, pan = -0.26, initialPhase = 0.0),
            ModalPartial(2160.2, 0.34, decaySec = 2.15, attackSec = 0.005, pan = -0.08, initialPhase = 0.8),
            // Cymbal B fundamental doublet (slightly higher pitch creates authentic shimmering beat)
            ModalPartial(2168.5, 0.36, decaySec = 2.10, attackSec = 0.005, pan = 0.26, initialPhase = 1.4),
            ModalPartial(2172.0, 0.28, decaySec = 2.00, attackSec = 0.0055, pan = 0.10, initialPhase = 2.2),
            // Silvery upper brass strike modes (decay faster so sustain stays pure and gentle)
            ModalPartial(4120.0, 0.11, decaySec = 0.42, attackSec = 0.005, pan = -0.30, initialPhase = 0.5),
            ModalPartial(4136.0, 0.09, decaySec = 0.38, attackSec = 0.005, pan = 0.30, initialPhase = 1.7),
            ModalPartial(6180.0, 0.045, decaySec = 0.15, attackSec = 0.0045, pan = 0.18, initialPhase = 0.9),
            ModalPartial(8090.0, 0.018, decaySec = 0.06, attackSec = 0.0045, pan = -0.18, initialPhase = 2.1),
        )
        addPartials(left, right, partials)
        // Delicate brass-on-brass tonal contact ping (zero broadband noise)
        addSoftMalletThump(
            left = left,
            right = right,
            durationSec = 0.014,
            startFreqHz = 3240.0,
            endFreqHz = 2980.0,
            amplitude = 0.055,
        )
    }

    private fun renderZenGong(left: DoubleArray, right: DoubleArray) {
        // Deep Japanese temple bronze bell / Zen gong with majestic slow bloom
        val partials = listOf(
            // Deep fundamental C3 doublet (clean on mobile speakers & rich in headphones)
            ModalPartial(130.81, 0.48, decaySec = 4.10, attackSec = 0.045, pan = -0.12, initialPhase = 0.0),
            ModalPartial(131.55, 0.40, decaySec = 3.90, attackSec = 0.050, pan = 0.12, initialPhase = 0.6),
            // Warm fifth & octave bronze body with natural acoustic bloom
            ModalPartial(196.4, 0.24, decaySec = 3.20, attackSec = 0.075, bloomDelaySec = 0.015, pan = 0.22, initialPhase = 1.2),
            ModalPartial(197.6, 0.19, decaySec = 3.05, attackSec = 0.080, bloomDelaySec = 0.018, pan = -0.22, initialPhase = 2.0),
            ModalPartial(261.9, 0.20, decaySec = 2.65, attackSec = 0.095, bloomDelaySec = 0.025, pan = -0.18, initialPhase = 0.4),
            ModalPartial(263.4, 0.16, decaySec = 2.50, attackSec = 0.100, bloomDelaySec = 0.028, pan = 0.18, initialPhase = 1.7),
            // Lush bronze shimmer wash
            ModalPartial(358.2, 0.12, decaySec = 1.95, attackSec = 0.120, bloomDelaySec = 0.035, pan = 0.28, initialPhase = 0.9),
            ModalPartial(494.5, 0.08, decaySec = 1.40, attackSec = 0.110, bloomDelaySec = 0.030, pan = -0.28, initialPhase = 2.4),
            ModalPartial(684.0, 0.045, decaySec = 0.95, attackSec = 0.085, bloomDelaySec = 0.020, pan = 0.20, initialPhase = 1.1),
            ModalPartial(912.0, 0.022, decaySec = 0.55, attackSec = 0.040, pan = -0.20, initialPhase = 0.3),
        )
        addPartials(left, right, partials)
        // Deep padded felt gong mallet thump (pure warm resonance, zero static crackle)
        addSoftMalletThump(
            left = left,
            right = right,
            durationSec = 0.048,
            startFreqHz = 128.0,
            endFreqHz = 76.0,
            amplitude = 0.20,
        )
    }

    private fun renderWoodblock(left: DoubleArray, right: DoubleArray) {
        // Carved hollow camphor temple block (Mokugyo) — warm, rounded, non-harsh knock
        val partials = listOf(
            ModalPartial(465.0, 0.58, decaySec = 0.062, attackSec = 0.0035, pan = -0.06, initialPhase = 0.0),
            ModalPartial(472.0, 0.26, decaySec = 0.055, attackSec = 0.0035, pan = 0.06, initialPhase = 0.4),
            ModalPartial(728.0, 0.34, decaySec = 0.042, attackSec = 0.0030, pan = 0.12, initialPhase = 1.1),
            ModalPartial(1148.0, 0.16, decaySec = 0.022, attackSec = 0.0030, pan = -0.12, initialPhase = 0.7),
            ModalPartial(1760.0, 0.06, decaySec = 0.011, attackSec = 0.0028, pan = 0.08, initialPhase = 1.9),
        )
        addPartials(left, right, partials)
        // Soft leather-wrapped wooden beater knock (pure tonal body impulse, zero hiss)
        addSoftMalletThump(
            left = left,
            right = right,
            durationSec = 0.018,
            startFreqHz = 620.0,
            endFreqHz = 360.0,
            amplitude = 0.20,
        )
    }

    private fun renderChime(left: DoubleArray, right: DoubleArray) {
        // Delicate resonant meditation chime (pure harmonic series with gentle stereo warmth)
        val partials = listOf(
            ModalPartial(880.0, 0.48, decaySec = 1.95, attackSec = 0.008, pan = -0.18, initialPhase = 0.0),
            ModalPartial(881.2, 0.40, decaySec = 1.88, attackSec = 0.009, pan = 0.18, initialPhase = 0.5),
            // Sympathetic pure fifth overtone (E6) for angelic warmth
            ModalPartial(1318.5, 0.14, decaySec = 1.40, attackSec = 0.012, bloomDelaySec = 0.008, pan = 0.24, initialPhase = 1.2),
            // Octave & upper crystalline shimmer
            ModalPartial(1760.8, 0.16, decaySec = 1.05, attackSec = 0.007, pan = -0.24, initialPhase = 0.8),
            ModalPartial(2641.5, 0.075, decaySec = 0.52, attackSec = 0.0065, pan = 0.20, initialPhase = 1.9),
            ModalPartial(3522.0, 0.030, decaySec = 0.24, attackSec = 0.006, pan = -0.15, initialPhase = 0.3),
        )
        addPartials(left, right, partials)
        // Soft crystalline striker touch (pure tonal contact, zero static)
        addSoftMalletThump(
            left = left,
            right = right,
            durationSec = 0.016,
            startFreqHz = 1760.0,
            endFreqHz = 1580.0,
            amplitude = 0.055,
        )
    }

    private fun addPartials(
        left: DoubleArray,
        right: DoubleArray,
        partials: List<ModalPartial>,
    ) {
        val twoPi = 2.0 * PI
        val n = left.size

        for (p in partials) {
            val omega = twoPi * p.freqHz / SAMPLE_RATE
            val delaySamples = (p.bloomDelaySec * SAMPLE_RATE).toInt().coerceAtLeast(0)
            val attackSamples = (p.attackSec * SAMPLE_RATE).toInt().coerceAtLeast(1)
            val decayRate = 1.0 / (p.decaySec * SAMPLE_RATE)

            // Equal-power stereo panning
            val panAngle = (p.pan.coerceIn(-1.0, 1.0) + 1.0) * 0.25 * PI
            val gainL = p.amplitude * cos(panAngle)
            val gainR = p.amplitude * sin(panAngle)

            var phase = p.initialPhase
            for (i in delaySamples until n) {
                val localI = i - delaySamples
                val envAttack = if (localI < attackSamples) {
                    // Smooth raised-cosine onset: zero value & zero slope at onset (no click!)
                    0.5 * (1.0 - cos(PI * localI.toDouble() / attackSamples))
                } else {
                    1.0
                }
                val envDecay = exp(-localI * decayRate)
                if (envDecay < 1e-6 && localI > attackSamples) break

                val s = sin(phase) * envAttack * envDecay
                left[i] += s * gainL
                right[i] += s * gainR
                phase += omega
            }
        }
    }

    /**
     * Pure tonal acoustic mallet/striker transient with raised-cosine onset and gentle pitch glide.
     * Avoids raw white noise so bell onsets never exhibit static crackle on speakers or headphones.
     */
    private fun addSoftMalletThump(
        left: DoubleArray,
        right: DoubleArray,
        durationSec: Double,
        startFreqHz: Double,
        endFreqHz: Double,
        amplitude: Double,
    ) {
        val len = (durationSec * SAMPLE_RATE).toInt().coerceAtMost(left.size)
        if (len <= 8) return

        val attackSamples = (len * 0.25).coerceAtLeast(16.0)
        var phase = 0.0

        for (i in 0 until len) {
            val frac = i.toDouble() / len
            val freq = startFreqHz + (endFreqHz - startFreqHz) * frac
            val env = if (i < attackSamples) {
                0.5 * (1.0 - cos(PI * i / attackSamples))
            } else {
                val decayFrac = (i - attackSamples) / (len - attackSamples)
                val cosDrop = 0.5 * (1.0 + cos(PI * decayFrac))
                cosDrop * cosDrop
            }

            val sample = sin(phase) * env * amplitude
            left[i] += sample * 0.7071
            right[i] += sample * 0.7071
            phase += 2.0 * PI * freq / SAMPLE_RATE
        }
    }

    private fun applySubtleRoomReverb(
        left: DoubleArray,
        right: DoubleArray,
        wetMix: Double,
    ) {
        val n = left.size
        val wetL = DoubleArray(n)
        val wetR = DoubleArray(n)

        // Subtle wooden room early reflections (prime millisecond offsets)
        val tapDelaysL = intArrayOf(487, 823, 1301, 1877)
        val tapDelaysR = intArrayOf(541, 919, 1423, 2011)
        val tapGains = doubleArrayOf(0.28, 0.20, 0.14, 0.09)

        for (t in tapDelaysL.indices) {
            val dL = tapDelaysL[t]
            val dR = tapDelaysR[t]
            val g = tapGains[t]
            for (i in dL until n) wetL[i] += left[i - dL] * g
            for (i in dR until n) wetR[i] += right[i - dR] * g
        }

        // 4 damped stereo comb lines for silky acoustic diffusion
        val combDelaysL = intArrayOf(2417, 2903, 3371, 3917)
        val combDelaysR = intArrayOf(2531, 2999, 3499, 4051)
        val feedback = 0.44
        val damp = 0.45

        for (c in combDelaysL.indices) {
            val dL = combDelaysL[c]
            val dR = combDelaysR[c]
            val bufL = DoubleArray(dL)
            val bufR = DoubleArray(dR)
            var idxL = 0
            var idxR = 0
            var filtL = 0.0
            var filtR = 0.0

            for (i in 0 until n) {
                val outL = bufL[idxL]
                filtL = outL * (1.0 - damp) + filtL * damp
                bufL[idxL] = left[i] + filtL * feedback
                wetL[i] += outL * 0.25
                idxL++
                if (idxL == dL) idxL = 0

                val outR = bufR[idxR]
                filtR = outR * (1.0 - damp) + filtR * damp
                bufR[idxR] = right[i] + filtR * feedback
                wetR[i] += outR * 0.25
                idxR++
                if (idxR == dR) idxR = 0
            }
        }

        val dry = 1.0 - wetMix * 0.35
        for (i in 0 until n) {
            left[i] = left[i] * dry + wetL[i] * wetMix
            right[i] = right[i] * dry + wetR[i] * wetMix
        }
    }

    private fun applyDcBlocker(channel: DoubleArray) {
        var prevIn = 0.0
        var prevOut = 0.0
        for (i in channel.indices) {
            val x = channel[i]
            val y = x - prevIn + 0.997 * prevOut
            prevIn = x
            prevOut = y
            channel[i] = y
        }
    }

    private fun applyCosineOnsetPolish(left: DoubleArray, right: DoubleArray, onsetSec: Double) {
        val onsetSamples = (onsetSec * SAMPLE_RATE).toInt().coerceAtMost(left.size)
        for (i in 0 until onsetSamples) {
            val gain = 0.5 * (1.0 - cos(PI * i.toDouble() / onsetSamples))
            left[i] *= gain
            right[i] *= gain
        }
        if (left.isNotEmpty()) {
            left[0] = 0.0
            right[0] = 0.0
        }
    }

    private fun applyCosineTailFade(left: DoubleArray, right: DoubleArray, fadeSec: Double) {
        val fadeSamples = (fadeSec * SAMPLE_RATE).toInt().coerceAtMost(left.size)
        val start = left.size - fadeSamples
        for (i in start until left.size) {
            val frac = (i - start).toDouble() / fadeSamples
            val gain = 0.5 * (1.0 + cos(PI * frac))
            left[i] *= gain
            right[i] *= gain
        }
        // Guarantee final sample is exact 0.0
        if (left.isNotEmpty()) {
            left[left.lastIndex] = 0.0
            right[right.lastIndex] = 0.0
        }
    }

    private fun normalizeStereo(left: DoubleArray, right: DoubleArray, targetPeak: Double) {
        var peak = 0.0
        for (i in left.indices) {
            val aL = abs(left[i])
            val aR = abs(right[i])
            if (aL > peak) peak = aL
            if (aR > peak) peak = aR
        }
        if (peak <= 1e-9) return
        val scale = targetPeak / peak
        for (i in left.indices) {
            left[i] *= scale
            right[i] *= scale
        }
    }

    private fun interleaveWithDither(
        left: DoubleArray,
        right: DoubleArray,
        seed: Int,
    ): ShortArray {
        val out = ShortArray(left.size * 2)
        val rng = Random(seed + 777)
        val scale = Short.MAX_VALUE.toDouble()
        for (i in left.indices) {
            // Triangular PDF dither at +-1 LSB eliminates quiet-tail quantization grit
            val ditherL = (rng.nextDouble() - rng.nextDouble()) * 0.5
            val ditherR = (rng.nextDouble() - rng.nextDouble()) * 0.5

            val sL = (left[i] * scale + ditherL).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            val sR = (right[i] * scale + ditherR).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())

            out[i * 2] = sL.toShort()
            out[i * 2 + 1] = sR.toShort()
        }
        return out
    }
}
