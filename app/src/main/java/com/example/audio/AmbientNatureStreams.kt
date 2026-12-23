package com.example.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

// -----------------------------------------------------------------------------
// 7. RAIN — Layered outdoor rainfall canopy + broadband micro-droplet patter
// -----------------------------------------------------------------------------

internal class RainStream(
    sampleRate: Int,
    seed: Long,
    initialConfig: AmbientDspConfig,
) : BaseAmbientStream(sampleRate, seed, initialConfig, applySpeakerWarmthShelf = true) {

    private val pinkL = KelletPinkFilter(sampleRate)
    private val pinkR = KelletPinkFilter(sampleRate)
    private val dropRng = Xoshiro256PlusPlus(seed xor 0x510E527FADE682D1L)

    // Cohesive cascaded rain canopy spectrum (removes 380 Hz boxiness, keeps lush foliage mist)
    private val hpL = BiquadFilter.highPass(sampleRate, 78.0, BUTTERWORTH_Q)
    private val hpR = BiquadFilter.highPass(sampleRate, 78.0, BUTTERWORTH_Q)
    private val deboxL = BiquadFilter.peaking(sampleRate, 380.0, 0.75, -3.2)
    private val deboxR = BiquadFilter.peaking(sampleRate, 380.0, 0.75, -3.2)
    private val canopyTiltL = BiquadFilter.highShelf(sampleRate, 2200.0, 1.8, 0.65)
    private val canopyTiltR = BiquadFilter.highShelf(sampleRate, 2200.0, 1.8, 0.65)
    private val gustLpL = BiquadFilter.lowPass(sampleRate, 5400.0, 0.60)
    private val gustLpR = BiquadFilter.lowPass(sampleRate, 5600.0, 0.60)

    // Independent non-repeating wind-breeze swells across left & right rain canopy
    private val swellL = OrnsteinUhlenbeckDrift(sampleRate, tauSec = 6.5, stepPerControl = 0.028)
    private val swellR = OrnsteinUhlenbeckDrift(sampleRate, tauSec = 8.2, stepPerControl = 0.025)
    private var controlCounter = 0

    // Sample-rate invariant droplet spawn probabilities (~40 patters/sec, ~3 puddle drops/sec)
    private val basePatterProb = 40.0 / sampleRate.toDouble()
    private val basePlopProb = 3.2 / sampleRate.toDouble()

    private val patters = Array(16) { LeafPatterVoice(sampleRate) }
    private val plops = Array(4) { SoftPuddleDropVoice(sampleRate) }
    private val diffuser = StereoMicroDiffuser(sampleRate)

    private var curSwellL = 1.0
    private var curSwellR = 1.0

    // Calibrated to -20.0 LUFS (ITU-R BS.1770-4)
    private val outputTrim = 0.499

    init {
        preWarm()
    }

    override fun renderBlock(outL: DoubleArray, outR: DoubleArray, frameCount: Int) {
        for (i in 0 until frameCount) {
            if (controlCounter == 0) {
                val gL = swellL.next(dropRng)
                val gR = swellR.next(dropRng)
                curSwellL = 0.90 + 0.14 * gL
                curSwellR = 0.90 + 0.14 * gR
                gustLpL.updateLowPass(sampleRate, (5200.0 + 1300.0 * gL).coerceIn(3600.0, 7200.0), 0.60)
                gustLpR.updateLowPass(sampleRate, (5400.0 + 1300.0 * gR).coerceIn(3600.0, 7200.0), 0.60)
            }
            controlCounter = (controlCounter + 1) and 63

            val nl = pinkL.process(rngL.nextGaussian()) * curSwellL
            val nr = pinkR.process(rngR.nextGaussian()) * curSwellR

            val bedL = gustLpL.process(canopyTiltL.process(deboxL.process(hpL.process(nl)))) * 0.64
            val bedR = gustLpR.process(canopyTiltR.process(deboxR.process(hpR.process(nr)))) * 0.64

            val patterProb = basePatterProb * (0.5 * (curSwellL + curSwellR))
            if (dropRng.nextUnit() < patterProb) {
                patters.firstOrNull { !it.active }?.trigger(dropRng)
            }

            if (dropRng.nextUnit() < basePlopProb) {
                plops.firstOrNull { !it.active }?.trigger(dropRng)
            }

            var dropL = 0.0
            var dropR = 0.0
            for (p in patters) {
                if (!p.active) continue
                val s = p.nextSample(dropRng)
                dropL += s * p.gainL
                dropR += s * p.gainR
            }
            for (plop in plops) {
                if (!plop.active) continue
                val s = plop.nextSample()
                dropL += s * plop.gainL
                dropR += s * plop.gainR
            }

            val diffL = diffuser.processL(dropL)
            val diffR = diffuser.processR(dropR)
            val dropsWetL = dropL * 0.72 + diffL * 0.28 + diffR * 0.08
            val dropsWetR = dropR * 0.72 + diffR * 0.28 + diffL * 0.08

            processMasterStereo(
                inL = (bedL + dropsWetL) * outputTrim,
                inR = (bedR + dropsWetR) * outputTrim,
                outL = outL,
                outR = outR,
                index = i,
            )
        }
    }
}

// -----------------------------------------------------------------------------
// 8. STREAM — Living mountain brook: riverbed current + wandering stone formants
//             + clustered Minnaert micro-bubbles
// -----------------------------------------------------------------------------

internal class StreamBrookStream(
    sampleRate: Int,
    seed: Long,
    initialConfig: AmbientDspConfig,
) : BaseAmbientStream(sampleRate, seed, initialConfig, applySpeakerWarmthShelf = true) {

    private val bedPole = exp(-2.0 * PI * 36.0 / sampleRate.toDouble())
    private val bedInputGain = sqrt(1.0 - bedPole * bedPole)
    private var bedBrownL = 0.0
    private var bedBrownR = 0.0

    private val pinkL = KelletPinkFilter(sampleRate)
    private val pinkR = KelletPinkFilter(sampleRate)
    private val eventRng = Xoshiro256PlusPlus(seed xor 0x9B05688C2B3E6C1FUL.toLong())

    // Deep riverbed foundation
    private val bedHpL = BiquadFilter.highPass(sampleRate, 45.0, BUTTERWORTH_Q)
    private val bedHpR = BiquadFilter.highPass(sampleRate, 45.0, BUTTERWORTH_Q)
    private val bedLpL = BiquadFilter.lowPass(sampleRate, 240.0, 0.68)
    private val bedLpR = BiquadFilter.lowPass(sampleRate, 240.0, 0.68)

    // Cohesive water cascade body with two wandering liquid stone-eddy formants per channel
    private val waterHpL = BiquadFilter.highPass(sampleRate, 220.0, BUTTERWORTH_Q)
    private val waterHpR = BiquadFilter.highPass(sampleRate, 220.0, BUTTERWORTH_Q)
    private val eddy1L = BiquadFilter.peaking(sampleRate, 620.0, 1.75, 5.5)
    private val eddy1R = BiquadFilter.peaking(sampleRate, 680.0, 1.75, 5.5)
    private val eddy2L = BiquadFilter.peaking(sampleRate, 1520.0, 2.0, 4.8)
    private val eddy2R = BiquadFilter.peaking(sampleRate, 1390.0, 2.0, 4.8)
    private val waterLpL = BiquadFilter.lowPass(sampleRate, 4400.0, 0.62)
    private val waterLpR = BiquadFilter.lowPass(sampleRate, 4600.0, 0.62)

    // Independent slow current & faster stone-eddy random walks
    private val currentDriftL = OrnsteinUhlenbeckDrift(sampleRate, tauSec = 5.2, stepPerControl = 0.032)
    private val currentDriftR = OrnsteinUhlenbeckDrift(sampleRate, tauSec = 6.1, stepPerControl = 0.030)
    private val eddyFreq1L = OrnsteinUhlenbeckDrift(sampleRate, tauSec = 1.6, stepPerControl = 0.065)
    private val eddyFreq1R = OrnsteinUhlenbeckDrift(sampleRate, tauSec = 1.9, stepPerControl = 0.060)
    private val eddyFreq2L = OrnsteinUhlenbeckDrift(sampleRate, tauSec = 1.1, stepPerControl = 0.080)
    private val eddyFreq2R = OrnsteinUhlenbeckDrift(sampleRate, tauSec = 1.3, stepPerControl = 0.075)
    private val riffleAmpL = OrnsteinUhlenbeckDrift(sampleRate, tauSec = 0.9, stepPerControl = 0.085)
    private val riffleAmpR = OrnsteinUhlenbeckDrift(sampleRate, tauSec = 1.05, stepPerControl = 0.080)

    private var curFlowL = 1.0
    private var curFlowR = 1.0
    private var curRiffleL = 1.0
    private var curRiffleR = 1.0
    private var controlCounter = 0

    // Sample-rate invariant bubble cluster spawn probabilities
    private val burstStartProb = 8.0 / sampleRate.toDouble()
    private val soloBubbleProb = 6.2 / sampleRate.toDouble()
    private val clusterMinGapSamples = (0.012 * sampleRate).toInt().coerceAtLeast(128)
    private val clusterMaxGapSamples = (0.052 * sampleRate).toInt().coerceAtLeast(clusterMinGapSamples + 64)

    private val bubbles = Array(16) { MinnaertBubbleVoice(sampleRate) }
    private var burstRemaining = 0
    private var burstCountdown = 0
    private var burstPanCenter = 0.5
    private val diffuser = StereoMicroDiffuser(sampleRate)

    // Calibrated to -20.0 LUFS (ITU-R BS.1770-4)
    private val outputTrim = 0.300

    init {
        preWarm()
    }

    override fun renderBlock(outL: DoubleArray, outR: DoubleArray, frameCount: Int) {
        for (i in 0 until frameCount) {
            if (controlCounter == 0) {
                val cL = currentDriftL.next(eventRng)
                val cR = currentDriftR.next(eventRng)
                curFlowL = 0.88 + 0.16 * cL
                curFlowR = 0.88 + 0.16 * cR
                curRiffleL = 0.85 + 0.22 * riffleAmpL.next(eventRng)
                curRiffleR = 0.85 + 0.22 * riffleAmpR.next(eventRng)

                eddy1L.updatePeaking(sampleRate, (630.0 + 210.0 * eddyFreq1L.next(eventRng)).coerceIn(390.0, 920.0), 1.75, 5.8)
                eddy1R.updatePeaking(sampleRate, (680.0 + 210.0 * eddyFreq1R.next(eventRng)).coerceIn(390.0, 920.0), 1.75, 5.8)
                eddy2L.updatePeaking(sampleRate, (1520.0 + 460.0 * eddyFreq2L.next(eventRng)).coerceIn(980.0, 2300.0), 2.0, 5.0)
                eddy2R.updatePeaking(sampleRate, (1410.0 + 460.0 * eddyFreq2R.next(eventRng)).coerceIn(980.0, 2300.0), 2.0, 5.0)
            }
            controlCounter = (controlCounter + 1) and 63

            val gL = rngL.nextGaussian()
            val gR = rngR.nextGaussian()

            // Deep riverbed current
            bedBrownL = bedPole * bedBrownL + bedInputGain * gL
            bedBrownR = bedPole * bedBrownR + bedInputGain * gR
            val deepL = bedLpL.process(bedHpL.process(bedBrownL * 0.78 + bedBrownR * 0.22)) * 0.36 * curFlowL
            val deepR = bedLpR.process(bedHpR.process(bedBrownR * 0.78 + bedBrownL * 0.22)) * 0.36 * curFlowR

            // Flowing water over stones with wandering resonant formants
            val pl = pinkL.process(rngL.nextGaussian())
            val pr = pinkR.process(rngR.nextGaussian())
            val cascadeL = waterLpL.process(eddy2L.process(eddy1L.process(waterHpL.process(pl)))) * 0.92 * curRiffleL
            val cascadeR = waterLpR.process(eddy2R.process(eddy1R.process(waterHpR.process(pr)))) * 0.92 * curRiffleR

            // Organic Minnaert bubble bursts around stones
            if (burstRemaining > 0) {
                burstCountdown--
                if (burstCountdown <= 0) {
                    bubbles.firstOrNull { !it.active }?.trigger(eventRng, burstPanCenter)
                    burstRemaining--
                    burstCountdown = eventRng.nextInt(clusterMinGapSamples, clusterMaxGapSamples)
                }
            } else if (eventRng.nextUnit() < burstStartProb) {
                burstRemaining = eventRng.nextInt(2, 6)
                burstCountdown = 1
                burstPanCenter = eventRng.nextRange(0.16, 0.84)
            } else if (eventRng.nextUnit() < soloBubbleProb) {
                bubbles.firstOrNull { !it.active }?.trigger(eventRng, eventRng.nextRange(0.15, 0.85))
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
            val bubblesWetL = (bubbleL * 0.65 + diffL * 0.35 + diffR * 0.10) * 1.55
            val bubblesWetR = (bubbleR * 0.65 + diffR * 0.35 + diffL * 0.10) * 1.55

            processMasterStereo(
                inL = (deepL + cascadeL + bubblesWetL) * outputTrim,
                inR = (deepR + cascadeR + bubblesWetR) * outputTrim,
                outL = outL,
                outR = outR,
                index = i,
            )
        }
    }
}

// -----------------------------------------------------------------------------
// Micro-Acoustic Transient Voices (Sample-Rate Invariant)
// -----------------------------------------------------------------------------

private class LeafPatterVoice(private val sampleRate: Int) {
    var active = false
    var gainL = 0.0
    var gainR = 0.0
    private var sampleIdx = 0
    private var totalSamples = 1
    private var attackSamples = 1
    private var invAttackSamples = 1.0
    private var decayEnv = 0.0
    private var decayMul = 1.0
    private val bp = BiquadFilter.bandPass(sampleRate, 2400.0, 2.0)

    fun trigger(rng: Xoshiro256PlusPlus) {
        active = true
        sampleIdx = 0
        val durationMs = rng.nextRange(3.5, 16.0)
        totalSamples = ((durationMs / 1000.0) * sampleRate).toInt().coerceAtLeast(32)
        attackSamples = (totalSamples * 0.06).toInt().coerceAtLeast(1)
        invAttackSamples = 1.0 / attackSamples
        val u = rng.nextUnit()
        decayEnv = 0.075 + 0.28 * (u * u)
        decayMul = exp(-5.8 / totalSamples)
        val centerHz = 1350.0 + 3800.0 * rng.nextUnit()
        val q = rng.nextRange(1.5, 3.0)
        bp.reset()
        bp.updateBandPass(sampleRate, centerHz, q)
        val pan = rng.nextRange(0.06, 0.94)
        gainL = cos(pan * PI * 0.5)
        gainR = sin(pan * PI * 0.5)
    }

    fun nextSample(rng: Xoshiro256PlusPlus): Double {
        if (!active) return 0.0
        val attack = if (sampleIdx < attackSamples) sampleIdx * invAttackSamples else 1.0
        val env = attack * decayEnv
        val filtered = bp.process(rng.nextGaussian() * 0.55)
        decayEnv *= decayMul
        sampleIdx++
        if (sampleIdx >= totalSamples) active = false
        return filtered * env
    }
}

private class SoftPuddleDropVoice(private val sampleRate: Int) {
    var active = false
    var gainL = 0.0
    var gainR = 0.0
    private var sampleIdx = 0
    private var totalSamples = 1
    private var attackSamples = 1
    private var invAttackSamples = 1.0
    private var decayEnv = 0.0
    private var decayMul = 1.0
    private var pitchExp = 1.0
    private var pitchDecayMul = 1.0
    private var basePhaseStep = 0.0
    private var phase = 0.0

    fun trigger(rng: Xoshiro256PlusPlus) {
        active = true
        sampleIdx = 0
        val f0 = rng.nextRange(680.0, 1550.0)
        val durationMs = (16000.0 / f0).coerceIn(10.0, 24.0)
        totalSamples = ((durationMs / 1000.0) * sampleRate).toInt().coerceAtLeast(64)
        attackSamples = (totalSamples * 0.07).toInt().coerceAtLeast(1)
        invAttackSamples = 1.0 / attackSamples
        decayEnv = rng.nextRange(0.032, 0.085)
        decayMul = exp(-6.8 / totalSamples)
        pitchExp = 1.0
        pitchDecayMul = exp(-5.5 / totalSamples)
        basePhaseStep = 2.0 * PI * f0 / sampleRate.toDouble()
        phase = 0.0
        val pan = rng.nextRange(0.12, 0.88)
        gainL = cos(pan * PI * 0.5)
        gainR = sin(pan * PI * 0.5)
    }

    fun nextSample(): Double {
        if (!active) return 0.0
        val attack = if (sampleIdx < attackSamples) sampleIdx * invAttackSamples else 1.0
        val env = attack * decayEnv
        phase += basePhaseStep * (1.0 + 0.11 * (1.0 - pitchExp))
        val out = sin(phase) * env
        decayEnv *= decayMul
        pitchExp *= pitchDecayMul
        sampleIdx++
        if (sampleIdx >= totalSamples) active = false
        return out
    }
}

private class MinnaertBubbleVoice(private val sampleRate: Int) {
    var active = false
    var gainL = 0.0
    var gainR = 0.0
    private var sampleIdx = 0
    private var totalSamples = 1
    private var attackSamples = 1
    private var invAttackSamples = 1.0
    private var decayEnv = 0.0
    private var decayMul = 1.0
    private var pitchExp = 1.0
    private var pitchDecayMul = 1.0
    private var basePhaseStep = 0.0
    private var riseRatio = 0.14
    private var phase = 0.0

    fun trigger(rng: Xoshiro256PlusPlus, panCenter: Double) {
        active = true
        sampleIdx = 0
        val f0 = 580.0 * (2500.0 / 580.0).pow(rng.nextUnit())
        val durationMs = (20_000.0 / f0).coerceIn(9.0, 28.0)
        totalSamples = ((durationMs / 1000.0) * sampleRate).toInt().coerceAtLeast(64)
        attackSamples = (totalSamples * 0.06).toInt().coerceAtLeast(1)
        invAttackSamples = 1.0 / attackSamples
        val pitchAtten = sqrt(900.0 / f0).coerceIn(0.55, 1.15)
        decayEnv = rng.nextRange(0.028, 0.088) * pitchAtten
        decayMul = exp(-5.4 / totalSamples)
        pitchExp = 1.0
        pitchDecayMul = exp(-6.0 / totalSamples)
        basePhaseStep = 2.0 * PI * f0 / sampleRate.toDouble()
        riseRatio = rng.nextRange(0.10, 0.22)
        phase = 0.0
        val pan = (panCenter + rng.nextRange(-0.14, 0.14)).coerceIn(0.10, 0.90)
        gainL = cos(pan * PI * 0.5)
        gainR = sin(pan * PI * 0.5)
    }

    fun nextSample(): Double {
        if (!active) return 0.0
        val attack = if (sampleIdx < attackSamples) sampleIdx * invAttackSamples else 1.0
        val env = attack * decayEnv
        phase += basePhaseStep * (1.0 + riseRatio * (1.0 - pitchExp))
        val out = sin(phase) * env
        decayEnv *= decayMul
        pitchExp *= pitchDecayMul
        sampleIdx++
        if (sampleIdx >= totalSamples) active = false
        return out
    }
}
