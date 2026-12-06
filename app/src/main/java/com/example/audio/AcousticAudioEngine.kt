package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.data.model.AmbientSound
import com.example.data.model.BellSound
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Artifact-free stereo acoustic playback engine built on Android AudioTrack.
 *
 * Uses a continuous real-time stereo voice mixer for bells so overlapping multi-strike
 * decays, rapid settings previews, and cancellations fade smoothly with zero clicks or pops.
 */
class AcousticAudioEngine(private val context: Context) {

    private val sampleRate = BellSynthesizer.SAMPLE_RATE
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val bellCache = ConcurrentHashMap<BellSound, ShortArray>()
    private val ambientCache = ConcurrentHashMap<AmbientSound, ShortArray>()

    @Volatile
    private var bellVolume: Float = 0.85f

    @Volatile
    private var ambientVolume: Float = 0.45f

    @Volatile
    private var ambientDuckMultiplier: Float = 1.0f

    private var ambientJob: Job? = null
    private var ambientStopSignal: java.util.concurrent.atomic.AtomicBoolean? = null
    private var previewAmbientJob: Job? = null
    private var previewAmbientStopSignal: java.util.concurrent.atomic.AtomicBoolean? = null
    private var multiStrikeJob: Job? = null
    private var bellMixerJob: Job? = null

    private val activeBellVoices = CopyOnWriteArrayList<BellVoice>()
    private val mixerLock = Any()

    private class BellVoice(
        val interleavedStereoPcm: ShortArray,
        val volume: Float,
        val isPreview: Boolean,
    ) {
        var frameCursor: Int = 0
        val totalFrames: Int = interleavedStereoPcm.size / 2
        @Volatile
        var fadingOut: Boolean = false
        var fadeGain: Float = 1.0f
    }

    private val audioAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    fun setBellVolume(volume: Float) {
        bellVolume = volume.coerceIn(0f, 1f)
    }

    fun setAmbientVolume(volume: Float) {
        ambientVolume = volume.coerceIn(0f, 1f)
    }

    fun setAmbientDucked(ducked: Boolean) {
        ambientDuckMultiplier = if (ducked) 0.28f else 1.0f
    }

    fun fadeOutBells() {
        multiStrikeJob?.cancel()
        activeBellVoices.forEach { it.fadingOut = true }
    }

    fun playBell(
        sound: BellSound,
        strikes: Int = 1,
        vibrate: Boolean = false,
        volume: Float = 0.92f,
        strikeIntervalSec: Int = 0,
        onStrike: (() -> Unit)? = null,
    ) {
        playBellInternal(
            sound = sound,
            strikes = strikes,
            vibrate = vibrate,
            volume = volume,
            isPreview = false,
            strikeIntervalSec = strikeIntervalSec,
            onStrike = onStrike,
        )
    }

    fun previewBell(sound: BellSound, vibrate: Boolean) {
        // Smoothly fade out any currently ringing preview bell over ~35ms (zero click!)
        activeBellVoices.forEach { voice ->
            if (voice.isPreview) voice.fadingOut = true
        }
        playBellInternal(
            sound = sound,
            strikes = 1,
            vibrate = vibrate,
            volume = 0.88f,
            isPreview = true,
            strikeIntervalSec = 0,
        )
    }

    fun previewBellStrikes(
        sound: BellSound,
        strikes: Int = 2,
        strikeIntervalSec: Int = 0,
        vibrate: Boolean = false,
    ) {
        activeBellVoices.forEach { voice ->
            if (voice.isPreview) voice.fadingOut = true
        }
        playBellInternal(
            sound = sound,
            strikes = strikes.coerceIn(2, 3),
            vibrate = vibrate,
            volume = 0.85f,
            isPreview = true,
            strikeIntervalSec = strikeIntervalSec,
        )
    }

    private fun playBellInternal(
        sound: BellSound,
        strikes: Int,
        vibrate: Boolean,
        volume: Float,
        isPreview: Boolean,
        strikeIntervalSec: Int,
        onStrike: (() -> Unit)? = null,
    ) {
        multiStrikeJob?.cancel()
        val clampedStrikes = strikes.coerceIn(1, 3)
        val strikeSpacingMs = computeStrikeSpacingMs(sound, strikeIntervalSec)

        if (sound == BellSound.NONE) {
            if (vibrate || onStrike != null) {
                multiStrikeJob = scope.launch {
                    repeat(clampedStrikes) { index ->
                        if (!isActive) return@launch
                        if (vibrate) triggerHapticPulse(strong = true)
                        onStrike?.invoke()
                        if (index < clampedStrikes - 1) delay(strikeSpacingMs)
                    }
                }
            }
            return
        }

        multiStrikeJob = scope.launch {
            val pcm = bellCache.getOrPut(sound) { BellSynthesizer.synthesizeStereo(sound) }
            if (pcm.isEmpty()) return@launch
            repeat(clampedStrikes) { index ->
                if (!isActive) return@launch
                if (vibrate) triggerHapticPulse(strong = index == 0)
                onStrike?.invoke()
                val effectiveVolume = (volume * bellVolume).coerceIn(0f, 1f)
                if (effectiveVolume > 0.005f) {
                    enqueueBellVoice(pcm, effectiveVolume, isPreview)
                }
                if (index < clampedStrikes - 1) {
                    delay(strikeSpacingMs)
                }
            }
        }
    }

    companion object {
        const val MAX_STRIKE_INTERVAL_SEC = 30

        fun computeStrikeSpacingMs(sound: BellSound, strikeIntervalSec: Int): Long {
            if (strikeIntervalSec > 0) {
                return strikeIntervalSec.coerceIn(1, MAX_STRIKE_INTERVAL_SEC) * 1000L
            }
            return when (sound) {
                BellSound.WOODBLOCK -> 680L
                BellSound.CHIME -> 1800L
                BellSound.TINGSHA -> 2100L
                BellSound.TIBETAN_BOWL -> 2600L
                BellSound.ZEN_GONG -> 3000L
                BellSound.NONE -> 650L
            }
        }
    }

    private fun enqueueBellVoice(pcm: ShortArray, volume: Float, isPreview: Boolean) {
        activeBellVoices.add(BellVoice(pcm, volume, isPreview))
        synchronized(mixerLock) {
            if (bellMixerJob?.isActive != true) {
                bellMixerJob = scope.launch { runStereoBellMixer() }
            }
        }
    }

    private suspend fun runStereoBellMixer() {
        val minBufBytes = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(8192)

        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
            .build()

        var track: AudioTrack? = null
        try {
            track = AudioTrack.Builder()
                .setAudioAttributes(audioAttributes)
                .setAudioFormat(format)
                .setBufferSizeInBytes(minBufBytes * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            track.setVolume(1.0f)
            track.play()

            val framesPerChunk = 1024
            val outBuffer = ShortArray(framesPerChunk * 2)
            // ~35ms smooth voice fade-out per frame when a preview is replaced
            val fadeStepPerFrame = 1.0f / (sampleRate * 0.035f)
            var silentChunksRemaining = 6 // ~140ms silence tail prevents hardware DAC stop pop

            while (scope.isActive && coroutineContextIsActive()) {
                val hasVoices = activeBellVoices.isNotEmpty()
                if (!hasVoices) {
                    if (silentChunksRemaining <= 0) break
                    silentChunksRemaining--
                    outBuffer.fill(0)
                    val written = track.write(outBuffer, 0, outBuffer.size)
                    if (written < 0) break
                    continue
                }

                silentChunksRemaining = 6
                val finishedVoices = ArrayList<BellVoice>()

                for (f in 0 until framesPerChunk) {
                    var sumL = 0.0f
                    var sumR = 0.0f

                    for (voice in activeBellVoices) {
                        val cursor = voice.frameCursor
                        if (cursor >= voice.totalFrames || voice.fadeGain <= 0.0001f) {
                            continue
                        }
                        val gain = voice.volume * voice.fadeGain
                        sumL += (voice.interleavedStereoPcm[cursor * 2] / 32768.0f) * gain
                        sumR += (voice.interleavedStereoPcm[cursor * 2 + 1] / 32768.0f) * gain
                        voice.frameCursor = cursor + 1

                        if (voice.fadingOut) {
                            voice.fadeGain = (voice.fadeGain - fadeStepPerFrame).coerceAtLeast(0f)
                        }
                    }

                    // Only engage gentle soft-knee protection if multiple overlapping strikes exceed 0.92
                    val cleanL = protectHeadroom(sumL)
                    val cleanR = protectHeadroom(sumR)

                    outBuffer[f * 2] = (cleanL * Short.MAX_VALUE).toInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                    outBuffer[f * 2 + 1] = (cleanR * Short.MAX_VALUE).toInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }

                for (voice in activeBellVoices) {
                    if (voice.frameCursor >= voice.totalFrames || voice.fadeGain <= 0.0001f) {
                        finishedVoices.add(voice)
                    }
                }
                if (finishedVoices.isNotEmpty()) {
                    activeBellVoices.removeAll(finishedVoices.toSet())
                }

                val written = track.write(outBuffer, 0, outBuffer.size)
                if (written < 0) break
            }
        } catch (_: Throwable) {
            // Gracefully handle devices/tests without active AudioTrack support
        } finally {
            runCatching {
                track?.pause()
                track?.flush()
                track?.stop()
                track?.release()
            }
        }
    }

    private fun protectHeadroom(sample: Float): Float {
        val absVal = kotlin.math.abs(sample)
        if (absVal <= 0.90f) return sample
        // Transparent soft knee only above -0.9 dBFS when multiple strikes overlap
        val excess = absVal - 0.90f
        val compressed = 0.90f + 0.09f * tanh((excess / 0.09f).toDouble()).toFloat()
        return if (sample >= 0f) compressed else -compressed
    }

    fun previewAmbient(sound: AmbientSound) {
        stopPreviewAmbient()
        if (sound == AmbientSound.SILENCE) return
        val stopSignal = java.util.concurrent.atomic.AtomicBoolean(false)
        previewAmbientStopSignal = stopSignal
        previewAmbientJob = scope.launch {
            val pcm = ambientCache.getOrPut(sound) { synthesizeAmbientLoop(sound) }
            runAmbientStream(pcm, previewDurationMs = 3800L, stopSignal = stopSignal)
        }
    }

    fun stopPreviewAmbient() {
        previewAmbientStopSignal?.set(true)
        previewAmbientStopSignal = null
        previewAmbientJob = null
    }

    fun startAmbient(sound: AmbientSound) {
        // Gracefully fade out any prior ambient stream before starting the new one
        ambientStopSignal?.set(true)
        ambientStopSignal = null
        if (sound == AmbientSound.SILENCE) return
        val stopSignal = java.util.concurrent.atomic.AtomicBoolean(false)
        ambientStopSignal = stopSignal
        ambientJob = scope.launch {
            val pcm = ambientCache.getOrPut(sound) { synthesizeAmbientLoop(sound) }
            runAmbientStream(pcm, previewDurationMs = null, stopSignal = stopSignal)
        }
    }

    fun stopAmbient() {
        ambientStopSignal?.set(true)
        ambientStopSignal = null
        ambientJob = null
    }

    fun stopAll() {
        multiStrikeJob?.cancel()
        activeBellVoices.forEach { it.fadingOut = true }
        stopPreviewAmbient()
        stopAmbient()
    }

    fun triggerHapticPulse(strong: Boolean = false) {
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return

            if (!vibrator.hasVibrator()) return

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = if (strong) {
                    VibrationEffect.createWaveform(longArrayOf(0L, 65L, 90L, 45L), intArrayOf(0, 140, 0, 90), -1)
                } else {
                    VibrationEffect.createOneShot(45L, 95)
                }
                vibrator.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(if (strong) 90L else 45L)
            }
        } catch (_: Throwable) {
            // Gracefully ignore on devices without vibration support
        }
    }

    private suspend fun runAmbientStream(
        loopPcm: ShortArray,
        previewDurationMs: Long?,
        stopSignal: java.util.concurrent.atomic.AtomicBoolean,
    ) {
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(8192)

        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()

        var track: AudioTrack? = null
        try {
            track = AudioTrack.Builder()
                .setAudioAttributes(audioAttributes)
                .setAudioFormat(format)
                .setBufferSizeInBytes(minBuf * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            track.setVolume(1.0f)
            track.play()

            val chunkSize = 2048
            val outChunk = ShortArray(chunkSize)
            var cursor = 0
            var currentGain = 0f
            val startTime = System.currentTimeMillis()
            // Gentle ~1.5s fade-in and ~1.2s fade-out at 44.1 kHz
            val fadeInCoeff = if (previewDurationMs != null) 0.00018f else 0.000045f
            val fadeOutCoeff = if (previewDurationMs != null) 0.00022f else 0.000065f

            while (scope.isActive && coroutineContextIsActive()) {
                val elapsed = System.currentTimeMillis() - startTime
                val isStopping = stopSignal.get() ||
                    (previewDurationMs != null && elapsed >= previewDurationMs - 700L)
                val targetGain = if (isStopping) {
                    0f
                } else {
                    ambientVolume * ambientDuckMultiplier
                }
                val smoothing = if (targetGain < currentGain) fadeOutCoeff else fadeInCoeff

                for (i in 0 until chunkSize) {
                    currentGain += (targetGain - currentGain) * smoothing
                    val sample = (loopPcm[cursor] * currentGain).toInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    outChunk[i] = sample.toShort()
                    cursor++
                    if (cursor >= loopPcm.size) cursor = 0
                }

                val written = track.write(outChunk, 0, chunkSize)
                if (written < 0) break

                if (isStopping && currentGain < 0.0015f) {
                    // Flush one brief zero chunk to prevent DAC stop click
                    outChunk.fill(0)
                    track.write(outChunk, 0, chunkSize)
                    break
                }
            }
        } catch (_: Throwable) {
            // Gracefully handle audio stream interruption or cancellation
        } finally {
            runCatching {
                track?.pause()
                track?.flush()
                track?.stop()
                track?.release()
            }
        }
    }

    private suspend fun coroutineContextIsActive(): Boolean = kotlin.coroutines.coroutineContext.isActive

    private fun synthesizeAmbientLoop(sound: AmbientSound): ShortArray {
        val loopSeconds = 6
        val totalSamples = sampleRate * loopSeconds
        val crossfadeSamples = (sampleRate * 0.5).toInt()
        val rawLength = totalSamples + crossfadeSamples
        val raw = DoubleArray(rawLength)
        val rng = Random(sound.id.hashCode())

        when (sound) {
            AmbientSound.BROWN_NOISE -> {
                var last = 0.0
                for (i in 0 until rawLength) {
                    val white = rng.nextDouble(-1.0, 1.0)
                    last = (last + 0.025 * white) / 1.012
                    raw[i] = last * 2.6
                }
            }

            AmbientSound.PINK_NOISE -> {
                var b0 = 0.0; var b1 = 0.0; var b2 = 0.0
                var b3 = 0.0; var b4 = 0.0; var b5 = 0.0; var b6 = 0.0
                for (i in 0 until rawLength) {
                    val white = rng.nextDouble(-1.0, 1.0)
                    b0 = 0.99886 * b0 + white * 0.0555179
                    b1 = 0.99332 * b1 + white * 0.0750759
                    b2 = 0.96900 * b2 + white * 0.1538520
                    b3 = 0.86650 * b3 + white * 0.3104856
                    b4 = 0.55000 * b4 + white * 0.5329522
                    b5 = -0.7616 * b5 - white * 0.0168980
                    val pink = (b0 + b1 + b2 + b3 + b4 + b5 + b6 + white * 0.5362) * 0.085
                    b6 = white * 0.115926
                    raw[i] = pink
                }
            }

            AmbientSound.RAIN -> {
                var b0 = 0.0; var b1 = 0.0; var b2 = 0.0; var lp = 0.0
                var dropAmp = 0.0
                var dropPhase = 0.0
                var dropFreq = 1800.0
                for (i in 0 until rawLength) {
                    val white = rng.nextDouble(-1.0, 1.0)
                    b0 = 0.996 * b0 + white * 0.06
                    b1 = 0.960 * b1 + white * 0.14
                    b2 = 0.820 * b2 + white * 0.25
                    val bed = (b0 + b1 + b2) * 0.22
                    lp += (bed - lp) * 0.28

                    if (dropAmp < 0.002 && rng.nextDouble() < 0.00055) {
                        dropAmp = rng.nextDouble(0.05, 0.16)
                        dropFreq = rng.nextDouble(1200.0, 3200.0)
                        dropPhase = 0.0
                    }
                    var droplet = 0.0
                    if (dropAmp > 0.001) {
                        droplet = sin(dropPhase) * dropAmp
                        dropPhase += 2.0 * PI * dropFreq / sampleRate
                        dropAmp *= 0.992
                    }
                    raw[i] = (lp + droplet) * 0.85
                }
            }

            AmbientSound.STREAM -> {
                var brown = 0.0
                var lp1 = 0.0
                var lp2 = 0.0
                val twoPi = 2.0 * PI
                for (i in 0 until rawLength) {
                    val t = i.toDouble() / sampleRate
                    val white = rng.nextDouble(-1.0, 1.0)
                    brown = (brown + 0.03 * white) / 1.02
                    lp1 += (white * 0.35 - lp1) * 0.09
                    lp2 += (lp1 - lp2) * 0.06
                    val flowMod = 0.72 + 0.28 * sin(twoPi * (1.0 / loopSeconds) * t)
                    val rippleMod = 0.82 + 0.18 * sin(twoPi * (3.0 / loopSeconds) * t + 1.1)
                    raw[i] = (brown * 1.4 * flowMod + (lp1 - lp2) * 1.6 * rippleMod) * 0.72
                }
            }

            AmbientSound.SILENCE -> return ShortArray(1024)
        }

        val output = ShortArray(totalSamples)
        for (i in 0 until totalSamples) {
            val v = if (i < crossfadeSamples) {
                val frac = i.toDouble() / crossfadeSamples
                val fadeIn = sin(frac * PI * 0.5)
                val fadeOut = cos(frac * PI * 0.5)
                raw[i] * fadeIn + raw[totalSamples + i] * fadeOut
            } else {
                raw[i]
            }
            val clamped = tanh(v) * 0.55
            output[i] = (clamped * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return output
    }
}
