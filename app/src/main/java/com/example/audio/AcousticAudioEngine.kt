package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.Process
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.data.model.AmbientSound
import com.example.data.model.BellSound
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import kotlin.math.pow
import kotlin.math.tanh

/**
 * Artifact-free stereo acoustic playback engine built on Android AudioTrack.
 *
 * Uses a continuous real-time stereo voice mixer for bells so overlapping multi-strike
 * decays, rapid settings previews, and cancellations fade smoothly with zero clicks or pops.
 */
class AcousticAudioEngine(private val context: Context) {

    private val sampleRate = BellSynthesizer.SAMPLE_RATE
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val bellAudioDispatcher = Executors.newSingleThreadExecutor { runnable ->
        Thread({
            runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO) }
            runnable.run()
        }, "QuiesceBellAudio").apply { isDaemon = true }
    }.asCoroutineDispatcher()

    private val bellCache = ConcurrentHashMap<BellSound, ShortArray>()

    @Volatile
    private var bellVolume: Float = 0.70f

    @Volatile
    private var ambientVolume: Float = 0.65f

    @Volatile
    private var ambientDuckMultiplier: Float = 1.0f

    @Volatile
    private var ambientEndingFadeMultiplier: Float = 1.0f

    private var ambientJob: Job? = null
    private var ambientStopSignal: java.util.concurrent.atomic.AtomicBoolean? = null
    private var previewAmbientJob: Job? = null
    private var previewAmbientStopSignal: java.util.concurrent.atomic.AtomicBoolean? = null
    private var multiStrikeJob: Job? = null
    private var bellMixerJob: Job? = null
    private var mixerRunning: Boolean = false

    private val activeBellVoices = CopyOnWriteArrayList<BellVoice>()
    private val mixerLock = Any()
    private val ambientLock = Any()
    private val previewLock = Any()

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

    fun setAmbientEndingFade(multiplier: Float) {
        ambientEndingFadeMultiplier = multiplier.coerceIn(0f, 1f)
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
                val effectiveVolume = (volume * computePerceptualBellGain(bellVolume)).coerceIn(0f, 1f)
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

        /**
         * Maps a linear 0..1 UI slider value onto a smooth perceptual loudness curve (x^1.5)
         * shared by both bells and ambient soundscapes so matching slider percentages
         * stay in natural acoustic balance across the entire volume range.
         */
        fun computePerceptualBellGain(linearVolume: Float): Float {
            val clamped = linearVolume.coerceIn(0f, 1f)
            if (clamped <= 0f) return 0f
            return clamped.toDouble().pow(1.5).toFloat().coerceIn(0f, 1f)
        }

        fun computePerceptualAmbientGain(linearVolume: Float): Float =
            computePerceptualBellGain(linearVolume)
    }

    private fun enqueueBellVoice(pcm: ShortArray, volume: Float, isPreview: Boolean) {
        synchronized(mixerLock) {
            activeBellVoices.add(BellVoice(pcm, volume, isPreview))
            if (!mixerRunning) {
                mixerRunning = true
                bellMixerJob = scope.launch(bellAudioDispatcher) { runStereoBellMixer() }
            }
        }
    }

    private suspend fun runStereoBellMixer() {
        val minBufBytes = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(8192)
        // Generous buffer (~185ms+ stereo 16-bit) prevents first-chunk underruns during session start
        val bufferSizeBytes = (minBufBytes * 3).coerceAtLeast(32768)

        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
            .build()

        var track: AudioTrack? = null
        var exitedWithError = false
        try {
            track = AudioTrack.Builder()
                .setAudioAttributes(audioAttributes)
                .setAudioFormat(format)
                .setBufferSizeInBytes(bufferSizeBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            val framesPerChunk = 1024
            val outBuffer = ShortArray(framesPerChunk * 2)

            // Prime the AudioTrack ring buffer with pure silence BEFORE calling play() to avoid
            // a cold-start buffer underrun, then stream ~70ms of silent warm-up frames while
            // raising volume to 1.0 so the hardware DAC / speaker amp settles cleanly before
            // frame 0 of the bell strike arrives.
            track.setVolume(0f)
            outBuffer.fill(0)
            repeat(2) {
                val preWritten = track.write(outBuffer, 0, outBuffer.size)
                if (preWritten < 0) {
                    exitedWithError = true
                    activeBellVoices.clear()
                    return
                }
            }
            track.play()
            track.setVolume(1.0f)
            repeat(3) {
                val warmWritten = track.write(outBuffer, 0, outBuffer.size)
                if (warmWritten < 0) {
                    exitedWithError = true
                    activeBellVoices.clear()
                    return
                }
            }

            // ~35ms smooth voice fade-out per frame when a preview is replaced
            val fadeStepPerFrame = 1.0f / (sampleRate * 0.035f)
            var silentChunksRemaining = 6 // ~140ms silence tail prevents hardware DAC stop pop

            while (scope.isActive && coroutineContextIsActive()) {
                val hasVoices = activeBellVoices.isNotEmpty()
                if (!hasVoices) {
                    if (silentChunksRemaining <= 0) {
                        val shouldStop = synchronized(mixerLock) {
                            if (activeBellVoices.isEmpty()) {
                                mixerRunning = false
                                true
                            } else {
                                false
                            }
                        }
                        if (shouldStop) break
                        silentChunksRemaining = 6
                        continue
                    }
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
            exitedWithError = true
            activeBellVoices.clear()
        } finally {
            runCatching {
                track?.setVolume(0f)
                track?.pause()
                track?.flush()
                track?.stop()
                track?.release()
            }
            synchronized(mixerLock) {
                if (!exitedWithError && activeBellVoices.isNotEmpty() && scope.isActive) {
                    mixerRunning = true
                    bellMixerJob = scope.launch(bellAudioDispatcher) { runStereoBellMixer() }
                } else {
                    mixerRunning = false
                }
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
        synchronized(previewLock) {
            previewAmbientStopSignal?.set(true)
            val previousJob = previewAmbientJob
            if (sound == AmbientSound.SILENCE) {
                previewAmbientStopSignal = null
                previewAmbientJob = null
                return
            }
            val stopSignal = java.util.concurrent.atomic.AtomicBoolean(false)
            previewAmbientStopSignal = stopSignal
            previewAmbientJob = scope.launch {
                if (previousJob != null) {
                    withTimeoutOrNull(180L) { previousJob.join() }
                    previousJob.cancel()
                }
                if (stopSignal.get() || !isActive) return@launch
                runAmbientStream(sound, previewDurationMs = 6000L, stopSignal = stopSignal, isPreview = true)
            }
        }
    }

    fun stopPreviewAmbient() {
        synchronized(previewLock) {
            previewAmbientStopSignal?.set(true)
            previewAmbientStopSignal = null
            previewAmbientJob = null
        }
    }

    fun startAmbient(sound: AmbientSound) {
        synchronized(ambientLock) {
            // Gracefully fade out any prior ambient stream before starting the new one
            ambientStopSignal?.set(true)
            val previousJob = ambientJob
            ambientEndingFadeMultiplier = 1.0f
            if (sound == AmbientSound.SILENCE) {
                ambientStopSignal = null
                ambientJob = null
                return
            }
            val stopSignal = java.util.concurrent.atomic.AtomicBoolean(false)
            ambientStopSignal = stopSignal
            ambientJob = scope.launch {
                if (previousJob != null) {
                    withTimeoutOrNull(250L) { previousJob.join() }
                    previousJob.cancel()
                }
                if (stopSignal.get() || !isActive) return@launch
                runAmbientStream(sound, previewDurationMs = null, stopSignal = stopSignal, isPreview = false)
            }
        }
    }

    fun stopAmbient() {
        synchronized(ambientLock) {
            ambientStopSignal?.set(true)
            ambientStopSignal = null
            ambientJob = null
            ambientEndingFadeMultiplier = 1.0f
        }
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
        sound: AmbientSound,
        previewDurationMs: Long?,
        stopSignal: java.util.concurrent.atomic.AtomicBoolean,
        isPreview: Boolean,
    ) {
        if (sound == AmbientSound.SILENCE) return

        val stream = AmbientSoundSynthesizer.createStream(sound)

        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(16384)
        val bufferSizeBytes = (minBuf * 3).coerceAtLeast(32768)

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
                .setBufferSizeInBytes(bufferSizeBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            val framesPerChunk = 1024
            val outChunk = ShortArray(framesPerChunk * 2)
            // Prime with silence before play() so the ambient stream starts without cold-start pop
            track.setVolume(0f)
            outChunk.fill(0)
            repeat(2) {
                val preWritten = track.write(outChunk, 0, outChunk.size)
                if (preWritten < 0) return
            }
            track.play()
            track.setVolume(1.0f)
            repeat(2) {
                val warmWritten = track.write(outChunk, 0, outChunk.size)
                if (warmWritten < 0) return
            }
            var currentGain = 0f
            val startTime = System.currentTimeMillis()
            // Smooth fade-in and fade-out coefficients at 44.1 kHz (gentle ~2.0s in session, ~0.8s in preview)
            val fadeInCoeff = if (previewDurationMs != null) 0.00014f else 0.000035f
            val fadeOutCoeff = if (previewDurationMs != null) 0.00018f else 0.000055f

            while (scope.isActive && coroutineContextIsActive()) {
                val elapsed = System.currentTimeMillis() - startTime
                val manualStop = stopSignal.get()
                val isStopping = manualStop ||
                    (previewDurationMs != null && elapsed >= previewDurationMs - 1100L)
                val endingFade = if (isPreview) 1.0f else ambientEndingFadeMultiplier
                val perceptualVolume = computePerceptualAmbientGain(ambientVolume)
                val targetGain = if (isStopping) {
                    0f
                } else {
                    perceptualVolume * ambientDuckMultiplier * endingFade
                }
                val activeFadeOutCoeff = if (isPreview && manualStop) 0.0018f else fadeOutCoeff
                val smoothing = if (targetGain < currentGain) activeFadeOutCoeff else fadeInCoeff

                currentGain = stream.renderInterleaved(
                    outBuffer = outChunk,
                    frameCount = framesPerChunk,
                    currentGain = currentGain,
                    targetGain = targetGain,
                    smoothingCoeff = smoothing,
                )

                val written = track.write(outChunk, 0, outChunk.size)
                if (written < 0) break

                if (isStopping && currentGain < 0.0012f) {
                    // Flush one brief zero chunk to prevent hardware DAC stop click
                    outChunk.fill(0)
                    track.write(outChunk, 0, outChunk.size)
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
}
