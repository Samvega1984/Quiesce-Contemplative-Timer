package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.annotation.RequiresApi
import com.example.data.model.AmbientSound
import com.example.data.model.BellSound
import com.example.data.model.BreathCadence
import com.example.data.model.BreathPhase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Artifact-free stereo acoustic playback engine built on Android AudioTrack.
 *
 * - Bells: continuous real-time stereo voice mixer at 44.1 kHz with smooth multi-strike overlap.
 * - Ambient Soundscapes: dedicated audio-priority thread running at the device's native DAC
 *   sample rate (typically 48 kHz) in 32-bit floating-point PCM ([AudioFormat.ENCODING_PCM_FLOAT]),
 *   with seamless 40 ms equal-power crossfades when switching soundscapes and lock-free live
 *   updates for Phone Speaker Mode, Organic Breath Swell, and dynamic Grey Noise ISO 226 EQ.
 */
class AcousticAudioEngine(private val context: Context) {

    private val bellSampleRate = BellSynthesizer.SAMPLE_RATE
    private val nativeAmbientSampleRate: Int = resolveNativeSampleRate(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val bellAudioDispatcher = Executors.newSingleThreadExecutor { runnable ->
        Thread({
            runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO) }
            runnable.run()
        }, "QuiesceBellAudio").apply { isDaemon = true }
    }.asCoroutineDispatcher()

    private val ambientAudioDispatcher = Executors.newSingleThreadExecutor { runnable ->
        Thread({
            runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO) }
            runnable.run()
        }, "QuiesceAmbientAudio").apply { isDaemon = true }
    }.asCoroutineDispatcher()

    private val bellCache = ConcurrentHashMap<Pair<BellSound, Boolean>, ShortArray>()

    @Volatile
    private var gentleBellOnsetEnabled: Boolean = true

    @Volatile
    private var useAlarmAudioStream: Boolean = false

    @Volatile
    private var bellVolume: Float = 0.70f

    @Volatile
    private var ambientVolume: Float = 0.65f

    @Volatile
    private var ambientDuckMultiplier: Float = 1.0f

    @Volatile
    private var ambientEndingFadeMultiplier: Float = 1.0f

    @Volatile
    private var ambientSpeakerOptimizationEnabled: Boolean = true

    @Volatile
    private var ambientBreathModulationEnabled: Boolean = false

    @Volatile
    private var ambientBreathRateHz: Double = 0.10

    @Volatile
    private var breathHarmonicToneEnabled: Boolean = false

    @Volatile
    private var breathHarmonicCadence: BreathCadence = BreathCadence()

    private val breathHarmonicResetSignal = AtomicBoolean(false)

    private val _outputRoute = MutableStateFlow(AudioRoutingHelper.classifyOutputRoute(context))
    val outputRoute: StateFlow<AudioOutputRoute> = _outputRoute.asStateFlow()

    @Volatile
    private var currentDspConfig: AmbientDspConfig = buildCurrentDspConfig()

    private val _previewingAmbient = MutableStateFlow<AmbientSound?>(null)
    val previewingAmbient: StateFlow<AmbientSound?> = _previewingAmbient.asStateFlow()

    private val routingCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refreshOutputRouting()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            refreshOutputRouting()
        }
    }

    init {
        runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            am?.registerAudioDeviceCallback(routingCallback, Handler(Looper.getMainLooper()))
        }
    }

    private class ActiveAmbientController(
        initialSound: AmbientSound,
        val isPreview: Boolean,
        previewDurationMs: Long?,
        val keepAliveInSilence: Boolean = false,
    ) {
        val stopSignal = AtomicBoolean(false)
        val pendingSound = AtomicReference<AmbientSound?>(null)
        val previewDeadlineMs = AtomicLong(
            if (previewDurationMs != null) System.currentTimeMillis() + previewDurationMs else Long.MAX_VALUE
        )
        @Volatile
        var currentSound: AmbientSound = initialSound
    }

    private var ambientJob: Job? = null
    private var ambientController: ActiveAmbientController? = null
    private var previewAmbientJob: Job? = null
    private var previewController: ActiveAmbientController? = null
    // Tracks the most recent ambient or preview job even after stopAmbient()/stopPreviewAmbient()
    // so rapid pause->resume or stop->preview handoffs can cleanly await/cancel the fading stream.
    private var lastAmbientStreamJob: Job? = null

    private var multiStrikeJob: Job? = null
    private var bellMixerJob: Job? = null
    private var mixerRunning: Boolean = false

    private val activeBellVoices = CopyOnWriteArrayList<BellVoice>()
    private val bellPreDuckUntilMs = AtomicLong(0L)
    private val mixerLock = Any()
    private val ambientStreamLock = Any()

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

    private val alarmBellAudioAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    private fun currentBellAudioAttributes(alarmStream: Boolean = useAlarmAudioStream): AudioAttributes =
        if (alarmStream) alarmBellAudioAttributes else audioAttributes

    private fun buildCurrentDspConfig(): AmbientDspConfig = AmbientDspConfig(
        phoneSpeakerMode = ambientSpeakerOptimizationEnabled &&
            _outputRoute.value == AudioOutputRoute.PHONE_SPEAKER,
        breathModulationEnabled = ambientBreathModulationEnabled,
        breathRateHz = ambientBreathRateHz,
        volumeFraction = ambientVolume,
    )

    private fun refreshDspConfig() {
        currentDspConfig = buildCurrentDspConfig()
    }

    fun isPhoneSpeakerModeActive(): Boolean = currentDspConfig.phoneSpeakerMode

    fun refreshOutputRouting() {
        val route = AudioRoutingHelper.classifyOutputRoute(context)
        if (_outputRoute.value != route) {
            _outputRoute.value = route
        }
        refreshDspConfig()
    }

    fun setBellVolume(volume: Float) {
        bellVolume = volume.coerceIn(0f, 1f)
    }

    fun setGentleBellOnset(enabled: Boolean) {
        gentleBellOnsetEnabled = enabled
    }

    fun setUseAlarmAudioStream(enabled: Boolean) {
        useAlarmAudioStream = enabled
    }

    fun invalidateCustomBellCache() {
        bellCache.remove(BellSound.CUSTOM to true)
        bellCache.remove(BellSound.CUSTOM to false)
    }

    fun bellDurationSec(sound: BellSound): Double {
        if (sound == BellSound.CUSTOM) {
            val customDur = CustomBellAudioStore.durationSec(context)
            return if (customDur > 0.1) customDur else BellSynthesizer.durationSec(BellSound.TIBETAN_BOWL)
        }
        return BellSynthesizer.durationSec(sound)
    }

    fun setAmbientVolume(volume: Float) {
        ambientVolume = volume.coerceIn(0f, 1f)
        refreshDspConfig()
    }

    fun setAmbientSpeakerOptimization(enabled: Boolean) {
        ambientSpeakerOptimizationEnabled = enabled
        refreshOutputRouting()
    }

    fun setAmbientBreathModulation(
        enabled: Boolean,
        cadence: BreathCadence,
    ) {
        ambientBreathModulationEnabled = enabled
        val cycleSec = cadence.cycleDurationSec.coerceIn(4.0, 36.0)
        ambientBreathRateHz = (1.0 / cycleSec).coerceIn(0.05, 0.25)
        refreshDspConfig()
    }

    fun setAmbientBreathModulation(
        enabled: Boolean,
        inhaleSec: Int = 4,
        exhaleSec: Int = 6,
        holdInSec: Int = 0,
        holdOutSec: Int = 0,
    ) {
        ambientBreathModulationEnabled = enabled
        val cycleSec = (inhaleSec + holdInSec + exhaleSec + holdOutSec).coerceIn(6, 36).toDouble()
        ambientBreathRateHz = (1.0 / cycleSec).coerceIn(0.05, 0.25)
        refreshDspConfig()
    }

    /**
     * Enables or disables the eyes-closed soft harmonic breath swell blended into the active
     * session audio stream (audible even when ambient soundscape is set to Silence).
     */
    fun setBreathHarmonicTone(enabled: Boolean, cadence: BreathCadence) {
        val changedOn = enabled && !breathHarmonicToneEnabled
        breathHarmonicCadence = cadence.sanitized()
        breathHarmonicToneEnabled = enabled
        if (changedOn) {
            breathHarmonicResetSignal.set(true)
        }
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
            val gentle = gentleBellOnsetEnabled
            val pcm = bellCache.getOrPut(sound to gentle) {
                if (sound == BellSound.CUSTOM) {
                    CustomBellAudioStore.loadStereoPcm(context, gentleOnset = gentle)
                        ?: BellSynthesizer.synthesizeStereo(BellSound.TIBETAN_BOWL, gentleOnset = gentle)
                } else {
                    BellSynthesizer.synthesizeStereo(sound, gentleOnset = gentle)
                }
            }
            if (pcm.isEmpty()) return@launch
            repeat(clampedStrikes) { index ->
                if (!isActive) return@launch
                val ambientAudible = isAmbientActivelyAudible()
                val balancedBellGain = computeBalancedBellGain(
                    bellVolume = bellVolume,
                    ambientVolume = ambientVolume,
                    ambientAudible = ambientAudible,
                    useAlarmStream = useAlarmAudioStream,
                )
                val effectiveVolume = (volume * balancedBellGain).coerceIn(0f, 1f)
                if (effectiveVolume > 0.005f && ambientAudible) {
                    // Signal the ambient stream slightly before strike onset so the soundscape
                    // begins parting smoothly before short chimes/woodblocks bloom.
                    bellPreDuckUntilMs.set(System.currentTimeMillis() + BELL_PRE_DUCK_HOLD_MS)
                    delay(BELL_PRE_DUCK_LOOKAHEAD_MS)
                    if (!isActive) return@launch
                }
                if (vibrate) triggerHapticPulse(strong = index == 0)
                onStrike?.invoke()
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
        private const val PREVIEW_DURATION_MS = 12_000L
        private const val CROSSFADE_SEC = 0.040 // 40 ms equal-power crossfade on color switches
        // Calibrated monitoring trim (+2.0 dB over -20 LUFS -> -18.0 LUFS at 100%) so equal bell/ambient
        // slider positions place bells gently +1.5..+4.0 LU above the continuous ambient bed.
        internal const val AMBIENT_MONITOR_MAKEUP = 1.26f
        // Gentle -7.5 dB room-breathing dip while a meditation bell strikes and blooms
        internal const val BELL_DUCK_FLOOR = 0.42f
        private const val BELL_BLOOM_DUCK_SEC = 2.8
        private const val BELL_PRE_DUCK_LOOKAHEAD_MS = 65L
        private const val BELL_PRE_DUCK_HOLD_MS = 450L
        // Click-free 45 ms exponential time constant for manual stop/pause (~320 ms to -62 dB),
        // leaving normal 15–60 s session ending fades (driven by ambientEndingFadeMultiplier) untouched.
        internal const val MANUAL_STOP_FADE_TAU_SEC = 0.045
        internal const val STOP_SILENCE_THRESHOLD = 0.0008f
        internal const val MANUAL_STOP_HANDOFF_TIMEOUT_MS = 450L

        internal fun computeExponentialFadeCoeff(tauSec: Double, sampleRate: Int): Float =
            (1.0 - exp(-1.0 / (tauSec * sampleRate))).toFloat()

        private fun resolveNativeSampleRate(context: Context): Int {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            val raw = runCatching {
                am?.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)?.toIntOrNull()
            }.getOrNull()
            // Match 44.1 kHz or 48 kHz DACs natively; cap >48 kHz devices at 48 kHz (all ambient
            // spectra roll off <=16 kHz, avoiding 2x CPU/battery draw for inaudible ultrasonics).
            return when (raw) {
                44100 -> 44100
                48000 -> 48000
                else -> AmbientSoundSynthesizer.DEFAULT_NATIVE_SAMPLE_RATE
            }
        }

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
                BellSound.CUSTOM -> 2600L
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

        /**
         * Keeps bells and active ambient soundscapes harmoniously balanced even when the two
         * sliders diverge widely:
         * - Prevents startling loud bells when a user turns ambient down low and raises device
         *   hardware volume to hear it.
         * - Prevents buried, barely-audible bells when a user turns ambient all the way up while
         *   leaving bell volume very low.
         * - Inside the natural comfort corridor around the active ambient level (and whenever
         *   ambient is silent, faded out, or bells use the independent Alarm stream), preserves
         *   exact 1:1 [computePerceptualBellGain] behavior.
         * - Outside the corridor, applies smooth 5.5:1 soft-knee compression so sliding Bell
         *   Volume remains strictly monotonic and predictable.
         */
        fun computeBalancedBellGain(
            bellVolume: Float,
            ambientVolume: Float,
            ambientAudible: Boolean,
            useAlarmStream: Boolean = false,
        ): Float {
            val rawBell = computePerceptualBellGain(bellVolume)
            if (rawBell <= 0f) return 0f
            if (!ambientAudible || useAlarmStream || ambientVolume <= 0.05f) return rawBell

            val rawAmbient = computePerceptualAmbientGain(ambientVolume)
            val minBell = (rawAmbient * 0.56f).coerceIn(0f, 1f)
            val maxBell = (rawAmbient * 1.45f).coerceIn(0.18f, 1f)
            val clamped = rawBell.coerceIn(minBell, maxBell)
            return (clamped + (rawBell - clamped) * 0.18f).coerceIn(0f, 1f)
        }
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
            bellSampleRate,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(8192)
        val bufferSizeBytes = (minBufBytes * 3).coerceAtLeast(32768)

        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(bellSampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
            .build()

        val activeAlarmStream = useAlarmAudioStream
        var track: AudioTrack? = null
        var exitedWithError = false
        try {
            track = AudioTrack.Builder()
                .setAudioAttributes(currentBellAudioAttributes(activeAlarmStream))
                .setAudioFormat(format)
                .setBufferSizeInBytes(bufferSizeBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            val framesPerChunk = 1024
            val outBuffer = ShortArray(framesPerChunk * 2)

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

            val fadeStepPerFrame = 1.0f / (bellSampleRate * 0.035f)
            var silentChunksRemaining = 6

            while (scope.isActive && coroutineContextIsActive()) {
                val hasVoices = activeBellVoices.isNotEmpty()
                if (!hasVoices) {
                    if (useAlarmAudioStream != activeAlarmStream || silentChunksRemaining <= 0) {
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
        val excess = absVal - 0.90f
        val compressed = 0.90f + 0.09f * tanh((excess / 0.09f).toDouble()).toFloat()
        return if (sample >= 0f) compressed else -compressed
    }

    private fun isAmbientActivelyAudible(): Boolean = synchronized(ambientStreamLock) {
        val activeSession = ambientController
        val sessionAudible = activeSession != null &&
            !activeSession.stopSignal.get() &&
            activeSession.currentSound != AmbientSound.SILENCE &&
            ambientEndingFadeMultiplier > 0.15f
        val activePreview = previewController
        val previewAudible = activePreview != null &&
            !activePreview.stopSignal.get() &&
            activePreview.currentSound != AmbientSound.SILENCE &&
            System.currentTimeMillis() < activePreview.previewDeadlineMs.get() - 1200L
        (sessionAudible || previewAudible) && ambientVolume > 0.05f
    }

    private fun isBellActivelyBlooming(): Boolean {
        if (System.currentTimeMillis() < bellPreDuckUntilMs.get()) return true
        val bloomLimitFrames = (bellSampleRate * BELL_BLOOM_DUCK_SEC).toInt()
        for (voice in activeBellVoices) {
            if (!voice.fadingOut &&
                voice.volume > 0.02f &&
                voice.frameCursor < minOf(voice.totalFrames, bloomLimitFrames)
            ) {
                return true
            }
        }
        return false
    }

    /**
     * Auditions [sound] in real time. If another preview is already active, crossfades seamlessly
     * over 40 ms inside the live 32-bit float audio buffer without restarting AudioTrack.
     */
    fun previewAmbient(sound: AmbientSound) {
        refreshOutputRouting()
        synchronized(ambientStreamLock) {
            if (sound == AmbientSound.SILENCE) {
                previewController?.stopSignal?.set(true)
                previewController = null
                previewAmbientJob = null
                _previewingAmbient.value = null
                return
            }

            val existing = previewController
            val existingJob = previewAmbientJob
            if (existing != null && existingJob?.isActive == true && !existing.stopSignal.get()) {
                // Extend preview window and trigger clickless 40 ms equal-power crossfade
                existing.previewDeadlineMs.set(System.currentTimeMillis() + PREVIEW_DURATION_MS)
                if (existing.currentSound != sound) {
                    existing.pendingSound.set(sound)
                }
                _previewingAmbient.value = sound
                return
            }

            existing?.stopSignal?.set(true)
            ambientController?.stopSignal?.set(true)
            val previousJob = lastAmbientStreamJob ?: existingJob
            val controller = ActiveAmbientController(
                initialSound = sound,
                isPreview = true,
                previewDurationMs = PREVIEW_DURATION_MS,
            )
            previewController = controller
            _previewingAmbient.value = sound
            val job = scope.launch(Dispatchers.Default) {
                if (previousJob != null && previousJob.isActive) {
                    withTimeoutOrNull(MANUAL_STOP_HANDOFF_TIMEOUT_MS) { previousJob.join() }
                    if (previousJob.isActive) {
                        previousJob.cancel()
                    }
                }
                if (controller.stopSignal.get() || !isActive) return@launch
                try {
                    withContext(ambientAudioDispatcher) {
                        if (controller.stopSignal.get() || !isActive) return@withContext
                        runAmbientStream(controller)
                    }
                } finally {
                    synchronized(ambientStreamLock) {
                        if (previewController === controller) {
                            previewController = null
                            previewAmbientJob = null
                            _previewingAmbient.value = null
                        }
                    }
                }
            }
            previewAmbientJob = job
            lastAmbientStreamJob = job
        }
    }

    fun stopPreviewAmbient() {
        synchronized(ambientStreamLock) {
            previewController?.stopSignal?.set(true)
            previewController = null
            previewAmbientJob = null
            _previewingAmbient.value = null
        }
    }

    fun startAmbient(sound: AmbientSound, keepAliveInSilence: Boolean = false) {
        refreshOutputRouting()
        synchronized(ambientStreamLock) {
            if (sound == AmbientSound.SILENCE && !keepAliveInSilence) {
                ambientEndingFadeMultiplier = 1.0f
                ambientController?.stopSignal?.set(true)
                ambientController = null
                ambientJob = null
                return
            }

            val existing = ambientController
            val existingJob = ambientJob
            if (existing != null &&
                existingJob?.isActive == true &&
                !existing.stopSignal.get() &&
                existing.keepAliveInSilence == keepAliveInSilence
            ) {
                if (existing.currentSound != sound) {
                    ambientEndingFadeMultiplier = 1.0f
                    existing.pendingSound.set(sound)
                }
                return
            }

            ambientEndingFadeMultiplier = 1.0f
            existing?.stopSignal?.set(true)
            previewController?.stopSignal?.set(true)
            previewController = null
            previewAmbientJob = null
            _previewingAmbient.value = null
            val previousJob = lastAmbientStreamJob ?: existingJob
            val controller = ActiveAmbientController(
                initialSound = sound,
                isPreview = false,
                previewDurationMs = null,
                keepAliveInSilence = keepAliveInSilence,
            )
            ambientController = controller
            val job = scope.launch(Dispatchers.Default) {
                if (previousJob != null && previousJob.isActive) {
                    withTimeoutOrNull(MANUAL_STOP_HANDOFF_TIMEOUT_MS) { previousJob.join() }
                    if (previousJob.isActive) {
                        previousJob.cancel()
                    }
                }
                if (controller.stopSignal.get() || !isActive) return@launch
                try {
                    withContext(ambientAudioDispatcher) {
                        if (controller.stopSignal.get() || !isActive) return@withContext
                        runAmbientStream(controller)
                    }
                } finally {
                    synchronized(ambientStreamLock) {
                        if (ambientController === controller) {
                            ambientController = null
                            ambientJob = null
                        }
                    }
                }
            }
            ambientJob = job
            lastAmbientStreamJob = job
        }
    }

    fun stopAmbient() {
        synchronized(ambientStreamLock) {
            breathHarmonicToneEnabled = false
            ambientController?.stopSignal?.set(true)
            ambientController = null
            ambientJob = null
            ambientEndingFadeMultiplier = 1.0f
        }
    }

    fun stopAll() {
        multiStrikeJob?.cancel()
        activeBellVoices.forEach { it.fadingOut = true }
        cancelBreathHaptic()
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

    private fun resolveVibrator(): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    /**
     * Immediately stops any ongoing amplitude-modulated breath haptic wave (called on pause/stop).
     */
    fun cancelBreathHaptic() {
        runCatching { resolveVibrator()?.cancel() }
    }

    /**
     * Somatic eyes-free tactile breath pacer:
     * - On devices with amplitude control (API 26+ `hasAmplitudeControl()`), renders a continuous
     *   amplitude-modulated waveform ramping 20 -> 135 on inhale, a distinct rising double-crest
     *   on cyclic sigh top-up, a soft 15 ms tick on holds, and a smooth 115 -> 15 fall on exhale.
     * - On non-amplitude motors, uses crisp 12 ms transition taps so hardware never buzzes harshly.
     */
    fun triggerBreathPhaseHaptic(
        phase: BreathPhase,
        phaseDurationMs: Long = 0L,
        isCyclicSigh: Boolean = false,
    ) {
        try {
            val vibrator = resolveVibrator() ?: return
            if (!vibrator.hasVibrator()) return

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val hasAmp = vibrator.hasAmplitudeControl()
                val effect = if (hasAmp && phaseDurationMs >= 500L) {
                    buildAmplitudeBreathWaveform(phase, phaseDurationMs, isCyclicSigh)
                } else if (hasAmp) {
                    when (phase) {
                        BreathPhase.INHALE -> VibrationEffect.createWaveform(
                            longArrayOf(0L, 24L, 60L, 36L),
                            intArrayOf(0, 48, 0, 88),
                            -1,
                        )
                        BreathPhase.INHALE_TOP_UP -> VibrationEffect.createWaveform(
                            longArrayOf(0L, 28L, 45L, 42L),
                            intArrayOf(0, 90, 0, 145),
                            -1,
                        )
                        BreathPhase.HOLD_IN -> VibrationEffect.createOneShot(15L, 45)
                        BreathPhase.EXHALE -> VibrationEffect.createWaveform(
                            longArrayOf(0L, 34L, 60L, 20L),
                            intArrayOf(0, 82, 0, 38),
                            -1,
                        )
                        BreathPhase.HOLD_OUT -> VibrationEffect.createOneShot(15L, 32)
                    }
                } else {
                    // Non-amplitude motor fallback: crisp 12 ms transition taps (no harsh buzzing)
                    when (phase) {
                        BreathPhase.INHALE_TOP_UP -> VibrationEffect.createWaveform(
                            longArrayOf(0L, 12L, 70L, 14L),
                            -1,
                        )
                        BreathPhase.INHALE, BreathPhase.EXHALE -> VibrationEffect.createOneShot(
                            12L,
                            VibrationEffect.DEFAULT_AMPLITUDE,
                        )
                        BreathPhase.HOLD_IN, BreathPhase.HOLD_OUT -> VibrationEffect.createOneShot(
                            10L,
                            VibrationEffect.DEFAULT_AMPLITUDE,
                        )
                    }
                }
                vibrator.vibrate(effect)
            } else {
                val legacyMs = when (phase) {
                    BreathPhase.INHALE, BreathPhase.INHALE_TOP_UP -> 14L
                    BreathPhase.EXHALE -> 12L
                    BreathPhase.HOLD_IN, BreathPhase.HOLD_OUT -> 10L
                }
                @Suppress("DEPRECATION")
                vibrator.vibrate(legacyMs)
            }
        } catch (_: Throwable) {
            // Gracefully ignore on devices without vibration support
        }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun buildAmplitudeBreathWaveform(
        phase: BreathPhase,
        phaseDurationMs: Long,
        isCyclicSigh: Boolean,
    ): VibrationEffect {
        return when (phase) {
            BreathPhase.INHALE -> {
                val activeMs = (phaseDurationMs - 140L).coerceIn(360L, 5200L)
                val steps = 10
                val stepMs = (activeMs / steps).coerceAtLeast(35L)
                val timings = LongArray(steps) { stepMs }
                val peakAmp = if (isCyclicSigh) 110 else 135
                val amps = IntArray(steps) { idx ->
                    val t = idx.toFloat() / (steps - 1).coerceAtLeast(1)
                    (20 + ((peakAmp - 20) * t)).toInt().coerceIn(1, 255)
                }
                VibrationEffect.createWaveform(timings, amps, -1)
            }
            BreathPhase.INHALE_TOP_UP -> {
                // Distinct 120 ms double-crest rising pulse for cyclic sigh second inhale
                val tailMs = (phaseDurationMs - 240L).coerceIn(180L, 1400L)
                val halfTail = (tailMs / 2L).coerceAtLeast(90L)
                VibrationEffect.createWaveform(
                    longArrayOf(0L, 60L, 55L, halfTail, halfTail),
                    intArrayOf(0, 95, 25, 130, 155),
                    -1,
                )
            }
            BreathPhase.HOLD_IN -> VibrationEffect.createOneShot(15L, 45)
            BreathPhase.EXHALE -> {
                val activeMs = (phaseDurationMs - 160L).coerceIn(420L, 6400L)
                val steps = 12
                val stepMs = (activeMs / steps).coerceAtLeast(35L)
                val timings = LongArray(steps) { stepMs }
                val amps = IntArray(steps) { idx ->
                    val t = idx.toFloat() / (steps - 1).coerceAtLeast(1)
                    (115 - (100 * t)).toInt().coerceIn(12, 255)
                }
                VibrationEffect.createWaveform(timings, amps, -1)
            }
            BreathPhase.HOLD_OUT -> VibrationEffect.createOneShot(15L, 32)
        }
    }

    private suspend fun runAmbientStream(controller: ActiveAmbientController) {
        val sr = nativeAmbientSampleRate
        var activeStream = AmbientSoundSynthesizer.createStream(
            sound = controller.currentSound,
            sampleRate = sr,
            config = currentDspConfig,
        )
        var crossfadingFrom: AmbientSoundSynthesizer.AmbientSoundStream? = null
        val crossfadeTotalFrames = (sr * CROSSFADE_SEC).toInt().coerceAtLeast(256)
        var crossfadeCursor = 0

        // Prefer 32-bit floating-point AudioTrack; fall back safely to TPDF-dithered 16-bit PCM
        val (track, isFloatTrack) = buildAmbientAudioTrack(sr, isPreview = controller.isPreview) ?: return

        try {
            // Use 1024 frames (~21 ms) for instant Settings preview responsiveness and 4096 frames
            // (~85 ms) during meditation sessions for 4x fewer CPU wakeups and deep underrun safety.
            val framesPerChunk = if (controller.isPreview) 1024 else 4096
            val floatOut = FloatArray(framesPerChunk * 2)
            val shortOut = ShortArray(framesPerChunk * 2)
            val bufL = DoubleArray(framesPerChunk)
            val bufR = DoubleArray(framesPerChunk)
            val fadeL = DoubleArray(framesPerChunk)
            val fadeR = DoubleArray(framesPerChunk)
            val ditherRng = Xoshiro256PlusPlus(System.nanoTime() xor 0x243F6A8885A308D3L)

            // Prime with silence before play() for click-free cold start
            track.setVolume(0f)
            val primeChunks = if (controller.isPreview) 2 else 1
            repeat(primeChunks) {
                if (!writeSilenceChunk(track, isFloatTrack, floatOut, shortOut)) return
            }
            track.play()
            track.setVolume(1.0f)
            repeat(primeChunks) {
                if (!writeSilenceChunk(track, isFloatTrack, floatOut, shortOut)) return
            }

            var currentGain = 0f
            var currentBellDuck = 1.0f
            var currentHarmonicGain = 0f
            var harmonicElapsedFrames = 0L
            var harmonicPhase1 = 0.0
            var harmonicPhase2 = 0.0
            val harmonicOmega1 = 2.0 * PI * 174.0 / sr.toDouble()
            val harmonicOmega2 = 2.0 * PI * 261.0 / sr.toDouble()
            // Sample-rate-invariant gain smoothing time constants
            val fadeInCoeff = computeExponentialFadeCoeff(if (controller.isPreview) 0.45 else 2.0, sr)
            val fadeOutCoeff = computeExponentialFadeCoeff(if (controller.isPreview) 0.55 else 0.85, sr)
            val fastStopCoeff = computeExponentialFadeCoeff(MANUAL_STOP_FADE_TAU_SEC, sr)
            val bellDuckAttackCoeff = computeExponentialFadeCoeff(0.055, sr)
            val bellDuckReleaseCoeff = computeExponentialFadeCoeff(2.20, sr)
            val harmonicSmoothCoeff = computeExponentialFadeCoeff(0.18, sr)

            while (scope.isActive && coroutineContextIsActive()) {
                // Check for seamless crossfade switch
                val requestedNext = controller.pendingSound.getAndSet(null)
                if (requestedNext != null && requestedNext != controller.currentSound) {
                    if (requestedNext == AmbientSound.SILENCE && !controller.keepAliveInSilence) {
                        controller.stopSignal.set(true)
                    } else {
                        crossfadingFrom = activeStream
                        activeStream = AmbientSoundSynthesizer.createStream(
                            sound = requestedNext,
                            sampleRate = sr,
                            config = currentDspConfig,
                        )
                        controller.currentSound = requestedNext
                        crossfadeCursor = 0
                    }
                }

                // Propagate live DSP settings (speaker mode, breath swell, Grey ISO 226 depth)
                val cfg = currentDspConfig
                activeStream.updateConfig(cfg)
                crossfadingFrom?.updateConfig(cfg)

                val manualStop = controller.stopSignal.get()
                val nowMs = System.currentTimeMillis()
                val previewExpiring = controller.isPreview && nowMs >= controller.previewDeadlineMs.get() - 1200L
                val isStopping = manualStop || previewExpiring

                val endingFade = if (controller.isPreview) 1.0f else ambientEndingFadeMultiplier
                val perceptualVolume = computePerceptualAmbientGain(ambientVolume) * AMBIENT_MONITOR_MAKEUP
                val targetGain = if (isStopping || controller.currentSound == AmbientSound.SILENCE) {
                    0f
                } else {
                    perceptualVolume * ambientDuckMultiplier * endingFade
                }
                val activeFadeOutCoeff = if (manualStop) fastStopCoeff else fadeOutCoeff
                val smoothing = if (targetGain < currentGain) activeFadeOutCoeff else fadeInCoeff

                activeStream.renderBlock(bufL, bufR, framesPerChunk)

                val oldStream = crossfadingFrom
                if (oldStream != null) {
                    oldStream.renderBlock(fadeL, fadeR, framesPerChunk)
                    for (i in 0 until framesPerChunk) {
                        val frac = (crossfadeCursor.toDouble() / crossfadeTotalFrames.toDouble()).coerceIn(0.0, 1.0)
                        val oldGain = cos(frac * PI * 0.5)
                        val newGain = sin(frac * PI * 0.5)
                        bufL[i] = fadeL[i] * oldGain + bufL[i] * newGain
                        bufR[i] = fadeR[i] * oldGain + bufR[i] * newGain
                        crossfadeCursor++
                    }
                    if (crossfadeCursor >= crossfadeTotalFrames) {
                        crossfadingFrom = null
                    }
                }

                val targetBellDuck = if (isBellActivelyBlooming()) BELL_DUCK_FLOOR else 1.0f
                val bellDuckCoeff = if (targetBellDuck < currentBellDuck) bellDuckAttackCoeff else bellDuckReleaseCoeff

                // Soft eyes-closed harmonic breath swell (174 Hz + gentle fifth 261 Hz)
                val harmonicActive = !controller.isPreview && !isStopping && breathHarmonicToneEnabled
                if (breathHarmonicResetSignal.getAndSet(false)) {
                    harmonicElapsedFrames = 0L
                }
                val targetHarmonicGain = if (harmonicActive) {
                    val elapsedMs = (harmonicElapsedFrames * 1000L) / sr.toLong()
                    val breathSample = breathHarmonicCadence.evaluateAt(elapsedMs)
                    val swell = 0.20f + 0.80f * breathSample.haloProgress
                    val baseLevel = 0.085f * computePerceptualAmbientGain(ambientVolume.coerceAtLeast(0.45f))
                    baseLevel * swell * ambientDuckMultiplier * endingFade
                } else {
                    0f
                }
                val renderHarmonic = harmonicActive || currentHarmonicGain > 0.0002f
                if (harmonicActive) {
                    harmonicElapsedFrames += framesPerChunk.toLong()
                }

                var g = currentGain
                var bd = currentBellDuck
                var hg = currentHarmonicGain
                if (isFloatTrack) {
                    for (i in 0 until framesPerChunk) {
                        g += (targetGain - g) * smoothing
                        bd += (targetBellDuck - bd) * bellDuckCoeff
                        val combinedGain = g * bd
                        var sampleL = (bufL[i] * combinedGain).toFloat()
                        var sampleR = (bufR[i] * combinedGain).toFloat()
                        if (renderHarmonic) {
                            hg += (targetHarmonicGain - hg) * harmonicSmoothCoeff
                            val tone = (sin(harmonicPhase1) * 0.72 + sin(harmonicPhase2) * 0.28).toFloat() * hg * bd
                            harmonicPhase1 += harmonicOmega1
                            harmonicPhase2 += harmonicOmega2
                            if (harmonicPhase1 > 2.0 * PI) harmonicPhase1 -= 2.0 * PI
                            if (harmonicPhase2 > 2.0 * PI) harmonicPhase2 -= 2.0 * PI
                            sampleL += tone
                            sampleR += tone
                        }
                        floatOut[i * 2] = softCeiling(sampleL)
                        floatOut[i * 2 + 1] = softCeiling(sampleR)
                    }
                    currentGain = g
                    currentBellDuck = bd
                    currentHarmonicGain = hg
                    val written = track.write(floatOut, 0, floatOut.size, AudioTrack.WRITE_BLOCKING)
                    if (written < 0) break
                } else {
                    for (i in 0 until framesPerChunk) {
                        g += (targetGain - g) * smoothing
                        bd += (targetBellDuck - bd) * bellDuckCoeff
                        val combinedGain = g * bd
                        var sampleL = (bufL[i] * combinedGain).toFloat()
                        var sampleR = (bufR[i] * combinedGain).toFloat()
                        if (renderHarmonic) {
                            hg += (targetHarmonicGain - hg) * harmonicSmoothCoeff
                            val tone = (sin(harmonicPhase1) * 0.72 + sin(harmonicPhase2) * 0.28).toFloat() * hg * bd
                            harmonicPhase1 += harmonicOmega1
                            harmonicPhase2 += harmonicOmega2
                            if (harmonicPhase1 > 2.0 * PI) harmonicPhase1 -= 2.0 * PI
                            if (harmonicPhase2 > 2.0 * PI) harmonicPhase2 -= 2.0 * PI
                            sampleL += tone
                            sampleR += tone
                        }
                        val sL = softCeiling(sampleL) * 32767.0 + ditherRng.nextTpdfDither()
                        val sR = softCeiling(sampleR) * 32767.0 + ditherRng.nextTpdfDither()
                        shortOut[i * 2] = sL.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                        shortOut[i * 2 + 1] = sR.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                    }
                    currentGain = g
                    currentBellDuck = bd
                    currentHarmonicGain = hg
                    val written = track.write(shortOut, 0, shortOut.size)
                    if (written < 0) break
                }

                if (isStopping && currentGain < STOP_SILENCE_THRESHOLD && currentHarmonicGain < STOP_SILENCE_THRESHOLD) {
                    writeSilenceChunk(track, isFloatTrack, floatOut, shortOut)
                    break
                }
            }
        } catch (_: Throwable) {
            // Gracefully handle audio stream interruption or cancellation
        } finally {
            runCatching {
                track.setVolume(0f)
                track.pause()
                track.flush()
                track.stop()
                track.release()
            }
        }
    }

    private fun softCeiling(x: Float): Float {
        val a = kotlin.math.abs(x)
        if (a <= 0.92f) return x
        val excess = a - 0.92f
        val limited = 0.92f + 0.07f * tanh((excess / 0.07f).toDouble()).toFloat()
        return if (x >= 0f) limited else -limited
    }

    private fun writeSilenceChunk(
        track: AudioTrack,
        isFloatTrack: Boolean,
        floatOut: FloatArray,
        shortOut: ShortArray,
    ): Boolean {
        return if (isFloatTrack) {
            floatOut.fill(0f)
            track.write(floatOut, 0, floatOut.size, AudioTrack.WRITE_BLOCKING) >= 0
        } else {
            shortOut.fill(0)
            track.write(shortOut, 0, shortOut.size) >= 0
        }
    }

    private fun buildAmbientAudioTrack(sampleRate: Int, isPreview: Boolean): Pair<AudioTrack, Boolean>? {
        // ~350 ms ring buffer during sessions protects low-end/older CPUs from underrun crackles
        val targetDurationSec = if (isPreview) 0.14 else 0.35

        // 1. Primary path: Native 32-bit Floating-Point AudioTrack (zero quantization floor on fades)
        runCatching {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_FLOAT,
            ).coerceAtLeast(16384)
            val bytesPerFrame = 8 // stereo 32-bit float
            val targetBytes = ((sampleRate * targetDurationSec).toInt() * bytesPerFrame)
            val bufferSizeBytes = maxOf(minBuf * 3, targetBytes, 49152)
            val format = AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
                .setSampleRate(sampleRate)
                .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                .build()
            val track = AudioTrack.Builder()
                .setAudioAttributes(audioAttributes)
                .setAudioFormat(format)
                .setBufferSizeInBytes(bufferSizeBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
            return track to true
        }

        // 2. Fallback path: 16-bit PCM with 1-LSB TPDF dither
        return runCatching {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(16384)
            val bytesPerFrame = 4 // stereo 16-bit PCM
            val targetBytes = ((sampleRate * targetDurationSec).toInt() * bytesPerFrame)
            val bufferSizeBytes = maxOf(minBuf * 3, targetBytes, 32768)
            val format = AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(sampleRate)
                .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                .build()
            val track = AudioTrack.Builder()
                .setAudioAttributes(audioAttributes)
                .setAudioFormat(format)
                .setBufferSizeInBytes(bufferSizeBytes)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
            track to false
        }.getOrNull()
    }

    private suspend fun coroutineContextIsActive(): Boolean = kotlin.coroutines.coroutineContext.isActive
}
