package com.example.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor

/**
 * Local-only Storage Access Framework (SAF) custom bell importer and normalized PCM store.
 *
 * Imports user-chosen `.wav`, `.ogg`, `.flac`, or standard Android-decodable audio files
 * without requiring any storage permissions, converts them to 44.1 kHz stereo 16-bit PCM
 * (capped at 15 seconds, DC-blocked, and peak-normalized to match Quiesce's built-in bells),
 * and persists the decoded buffer privately in [Context.getFilesDir].
 */
object CustomBellAudioStore {

    const val SAMPLE_RATE = BellSynthesizer.SAMPLE_RATE
    const val MAX_DURATION_SEC = 15.0
    const val MAX_FRAMES = (SAMPLE_RATE * MAX_DURATION_SEC).toInt()
    const val MAX_FILE_BYTES = 25 * 1024 * 1024 // 25 MB safety ceiling
    private const val TARGET_PEAK = 0.50
    private const val FILE_NAME = "custom_bell_v1.pcm"

    data class ImportBellResult(
        val displayName: String,
        val durationSec: Double,
    )

    private fun storeFile(context: Context): File = File(context.filesDir, FILE_NAME)

    fun hasCustomBell(context: Context): Boolean {
        val file = storeFile(context)
        return file.exists() && file.length() >= 400L
    }

    fun durationSec(context: Context): Double {
        val file = storeFile(context)
        if (!file.exists()) return 0.0
        val frames = file.length() / 4L // 2 channels * 2 bytes per sample
        return (frames.toDouble() / SAMPLE_RATE.toDouble()).coerceIn(0.0, MAX_DURATION_SEC)
    }

    fun deleteCustomBell(context: Context) {
        runCatching { storeFile(context).delete() }
    }

    /**
     * Loads the stored custom bell PCM and applies either a 42 ms startle-free half-cosine
     * onset ramp (when [gentleOnset] is true) or a click-free 4 ms attack, plus a smooth
     * tail fade so the ring melts cleanly into silence.
     */
    fun loadStereoPcm(context: Context, gentleOnset: Boolean = true): ShortArray? {
        val file = storeFile(context)
        if (!file.exists() || file.length() < 400L) return null
        val bytes = runCatching { file.readBytes() }.getOrNull() ?: return null
        val sampleCount = bytes.size / 2
        if (sampleCount < 2) return null
        val pcm = ShortArray(sampleCount)
        ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(pcm)
        return applyEnvelopeToInterleavedStereo(pcm, gentleOnset = gentleOnset)
    }

    /**
     * Imports a user-selected audio document via SAF [uri], decodes and normalizes it off
     * the main thread, and persists the resulting 44.1 kHz stereo PCM buffer.
     */
    suspend fun importFromUri(
        context: Context,
        uri: Uri,
    ): Result<ImportBellResult> = withContext(Dispatchers.IO) {
        runCatching {
            val displayName = resolveDisplayName(context, uri)
            val decoded = tryDecodeWavFastPath(context, uri)
                ?: decodeViaMediaCodec(context, uri)
                ?: error("Unsupported or unreadable audio format. Choose a .wav, .ogg, or .flac bell.")

            require(decoded.size >= SAMPLE_RATE / 10 * 2) {
                "Audio clip is too short to use as a bell."
            }

            val bytes = ByteArray(decoded.size * 2)
            ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(decoded)

            val dest = storeFile(context)
            val tmp = File(context.filesDir, "$FILE_NAME.tmp")
            tmp.writeBytes(bytes)
            if (!tmp.renameTo(dest)) {
                dest.writeBytes(bytes)
                tmp.delete()
            }

            val durSec = (decoded.size / 2).toDouble() / SAMPLE_RATE.toDouble()
            ImportBellResult(displayName = displayName, durationSec = durSec)
        }
    }

    fun resolveDisplayName(context: Context, uri: Uri): String {
        val queried = runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else {
                    null
                }
            }
        }.getOrNull()

        val raw = queried?.takeIf { it.isNotBlank() }
            ?: uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            ?: "Custom Bell"
        val withoutExt = raw.substringBeforeLast('.').ifBlank { raw }
        return withoutExt.replace('_', ' ').trim().take(28).ifEmpty { "Custom Bell" }
    }

    private fun tryDecodeWavFastPath(context: Context, uri: Uri): ShortArray? {
        val rawBytes = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                readBoundedBytes(stream, MAX_FILE_BYTES)
            }
        }.getOrNull() ?: return null
        if (rawBytes.size < 44) return null
        val isRiffWave = rawBytes[0] == 'R'.code.toByte() &&
            rawBytes[1] == 'I'.code.toByte() &&
            rawBytes[2] == 'F'.code.toByte() &&
            rawBytes[3] == 'F'.code.toByte() &&
            rawBytes[8] == 'W'.code.toByte() &&
            rawBytes[9] == 'A'.code.toByte() &&
            rawBytes[10] == 'V'.code.toByte() &&
            rawBytes[11] == 'E'.code.toByte()
        if (!isRiffWave) return null
        return parseWavToStereo44100(rawBytes)
    }

    private fun readBoundedBytes(input: InputStream, maxBytes: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val read = input.read(buf)
            if (read < 0) break
            total += read
            if (total > maxBytes) {
                throw IllegalArgumentException("Audio file is too large (max 25 MB)")
            }
            out.write(buf, 0, read)
        }
        return out.toByteArray()
    }

    /**
     * Pure-Kotlin uncompressed PCM / IEEE-float RIFF WAV parser and 44.1 kHz stereo resampler.
     * Supports 8/16/24/32-bit PCM and 32-bit float WAV files, mono or stereo/multi-channel.
     */
    internal fun parseWavToStereo44100(bytes: ByteArray): ShortArray? {
        if (bytes.size < 44) return null
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        if (readFourCc(bytes, 0) != "RIFF" || readFourCc(bytes, 8) != "WAVE") return null

        var audioFormat = -1
        var numChannels = 0
        var sampleRate = 0
        var bitsPerSample = 0
        var dataOffset = -1
        var dataSize = 0

        var offset = 12
        while (offset + 8 <= bytes.size) {
            val chunkId = readFourCc(bytes, offset)
            val chunkSize = bb.getInt(offset + 4)
            if (chunkSize < 0) break
            val payloadStart = offset + 8
            val available = (bytes.size - payloadStart).coerceAtLeast(0)
            val safeChunkSize = chunkSize.coerceAtMost(available)

            when (chunkId) {
                "fmt " -> {
                    if (safeChunkSize >= 16) {
                        audioFormat = bb.getShort(payloadStart).toInt() and 0xFFFF
                        numChannels = bb.getShort(payloadStart + 2).toInt() and 0xFFFF
                        sampleRate = bb.getInt(payloadStart + 4)
                        bitsPerSample = bb.getShort(payloadStart + 14).toInt() and 0xFFFF
                        if (audioFormat == 0xFFFE && safeChunkSize >= 40) {
                            // WAVE_FORMAT_EXTENSIBLE: subformat GUID starts with 2-byte format tag
                            audioFormat = bb.getShort(payloadStart + 24).toInt() and 0xFFFF
                        }
                    }
                }
                "data" -> {
                    dataOffset = payloadStart
                    dataSize = safeChunkSize
                    break
                }
            }
            val paddedSize = chunkSize + (chunkSize and 1)
            offset = payloadStart + paddedSize
        }

        if (dataOffset < 0 || dataSize <= 0) return null
        if (audioFormat != 1 && audioFormat != 3) return null // 1 = PCM, 3 = IEEE float
        if (numChannels <= 0 || sampleRate !in 8000..192000) return null
        val bytesPerSample = bitsPerSample / 8
        if (bytesPerSample !in 1..4) return null

        val blockAlign = numChannels * bytesPerSample
        val totalInputFrames = dataSize / blockAlign
        if (totalInputFrames <= 0) return null
        val maxInputFrames = ((sampleRate * MAX_DURATION_SEC).toInt()).coerceAtLeast(1)
        val inputFrames = totalInputFrames.coerceAtMost(maxInputFrames)

        val srcL = DoubleArray(inputFrames)
        val srcR = DoubleArray(inputFrames)

        for (frame in 0 until inputFrames) {
            val framePos = dataOffset + frame * blockAlign
            val ch0 = readWavSample(bytes, framePos, bitsPerSample, isFloat = audioFormat == 3)
            val ch1 = if (numChannels >= 2) {
                readWavSample(bytes, framePos + bytesPerSample, bitsPerSample, isFloat = audioFormat == 3)
            } else {
                ch0
            }
            srcL[frame] = ch0
            srcR[frame] = ch1
        }

        return finalizeNormalizedStereoPcm(srcL, srcR, sampleRate)
    }

    private fun readFourCc(bytes: ByteArray, offset: Int): String =
        String(bytes, offset, 4, Charsets.US_ASCII)

    private fun readWavSample(
        bytes: ByteArray,
        pos: Int,
        bitsPerSample: Int,
        isFloat: Boolean,
    ): Double {
        return when {
            isFloat && bitsPerSample == 32 -> {
                val bits = (bytes[pos].toInt() and 0xFF) or
                    ((bytes[pos + 1].toInt() and 0xFF) shl 8) or
                    ((bytes[pos + 2].toInt() and 0xFF) shl 16) or
                    ((bytes[pos + 3].toInt() and 0xFF) shl 24)
                java.lang.Float.intBitsToFloat(bits).toDouble().coerceIn(-1.0, 1.0)
            }
            bitsPerSample == 8 -> {
                val unsigned = bytes[pos].toInt() and 0xFF
                (unsigned - 128) / 128.0
            }
            bitsPerSample == 16 -> {
                val low = bytes[pos].toInt() and 0xFF
                val high = bytes[pos + 1].toInt()
                ((high shl 8) or low) / 32768.0
            }
            bitsPerSample == 24 -> {
                val b0 = bytes[pos].toInt() and 0xFF
                val b1 = bytes[pos + 1].toInt() and 0xFF
                val b2 = bytes[pos + 2].toInt()
                val signed = (b2 shl 16) or (b1 shl 8) or b0
                signed / 8388608.0
            }
            bitsPerSample == 32 -> {
                val signed = (bytes[pos].toInt() and 0xFF) or
                    ((bytes[pos + 1].toInt() and 0xFF) shl 8) or
                    ((bytes[pos + 2].toInt() and 0xFF) shl 16) or
                    (bytes[pos + 3].toInt() shl 24)
                signed / 2147483648.0
            }
            else -> 0.0
        }
    }

    /**
     * Decodes `.ogg`, `.flac`, `.m4a`, `.mp3`, or other compressed Android audio via
     * [MediaExtractor] + [MediaCodec] into normalized 44.1 kHz stereo PCM.
     */
    private fun decodeViaMediaCodec(context: Context, uri: Uri): ShortArray? {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            val afd = context.contentResolver.openAssetFileDescriptor(uri, "r") ?: return null
            afd.use { fd ->
                if (fd.declaredLength >= 0L) {
                    extractor.setDataSource(fd.fileDescriptor, fd.startOffset, fd.declaredLength)
                } else {
                    extractor.setDataSource(fd.fileDescriptor)
                }
            }

            var audioTrackIndex = -1
            var inputFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    inputFormat = fmt
                    break
                }
            }
            if (audioTrackIndex < 0 || inputFormat == null) return null

            val mime = inputFormat.getString(MediaFormat.KEY_MIME) ?: return null
            extractor.selectTrack(audioTrackIndex)

            var outSampleRate = inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var outChannels = inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(inputFormat, null, null, 0)
            codec.start()

            val bufferInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            val rawL = ArrayList<Double>(outSampleRate * 4)
            val rawR = ArrayList<Double>(outSampleRate * 4)

            while (!outputDone) {
                if (!inputDone) {
                    val inIndex = codec.dequeueInputBuffer(10_000L)
                    if (inIndex >= 0) {
                        val inBuf = codec.getInputBuffer(inIndex) ?: continue
                        val sampleSize = extractor.readSampleData(inBuf, 0)
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(
                                inIndex,
                                0,
                                0,
                                0L,
                                MediaCodec.BUFFER_FLAG_END_OF_STREAM,
                            )
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(
                                inIndex,
                                0,
                                sampleSize,
                                extractor.sampleTime,
                                0,
                            )
                            extractor.advance()
                        }
                    }
                }

                val outIndex = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                when {
                    outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val fmt = codec.outputFormat
                        if (fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            outSampleRate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            outChannels = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                        }
                    }
                    outIndex >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIndex)
                        if (outBuf != null && bufferInfo.size > 0) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            val shortBuf = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                            val sampleCount = shortBuf.remaining()
                            val frames = sampleCount / outChannels
                            val maxFramesForRate = (outSampleRate * MAX_DURATION_SEC).toInt()
                            for (f in 0 until frames) {
                                if (rawL.size >= maxFramesForRate) {
                                    outputDone = true
                                    break
                                }
                                val c0 = shortBuf.get(f * outChannels) / 32768.0
                                val c1 = if (outChannels >= 2) {
                                    shortBuf.get(f * outChannels + 1) / 32768.0
                                } else {
                                    c0
                                }
                                rawL.add(c0)
                                rawR.add(c1)
                            }
                        }
                        codec.releaseOutputBuffer(outIndex, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }

            if (rawL.isEmpty()) return null
            val srcL = DoubleArray(rawL.size) { rawL[it] }
            val srcR = DoubleArray(rawR.size) { rawR[it] }
            return finalizeNormalizedStereoPcm(srcL, srcR, outSampleRate)
        } catch (_: Throwable) {
            return null
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    internal fun finalizeNormalizedStereoPcm(
        srcL: DoubleArray,
        srcR: DoubleArray,
        srcSampleRate: Int,
    ): ShortArray {
        val ratio = srcSampleRate.toDouble() / SAMPLE_RATE.toDouble()
        val dstFrames = ((srcL.size / ratio).toInt()).coerceIn(1, MAX_FRAMES)
        val left = DoubleArray(dstFrames)
        val right = DoubleArray(dstFrames)

        if (srcSampleRate == SAMPLE_RATE) {
            val copyLen = minOf(srcL.size, dstFrames)
            srcL.copyInto(left, 0, 0, copyLen)
            srcR.copyInto(right, 0, 0, copyLen)
        } else {
            val lastIdx = (srcL.size - 1).coerceAtLeast(0)
            for (i in 0 until dstFrames) {
                val srcPos = i * ratio
                val idx0 = floor(srcPos).toInt().coerceIn(0, lastIdx)
                val idx1 = (idx0 + 1).coerceAtMost(lastIdx)
                val frac = srcPos - idx0
                left[i] = srcL[idx0] + (srcL[idx1] - srcL[idx0]) * frac
                right[i] = srcR[idx0] + (srcR[idx1] - srcR[idx0]) * frac
            }
        }

        // Remove DC offset
        applyDcBlocker(left)
        applyDcBlocker(right)

        // Peak-normalize to match built-in bell loudness calibration
        var peak = 0.0
        for (i in 0 until dstFrames) {
            val aL = abs(left[i])
            val aR = abs(right[i])
            if (aL > peak) peak = aL
            if (aR > peak) peak = aR
        }
        if (peak > 1e-6) {
            val scale = TARGET_PEAK / peak
            for (i in 0 until dstFrames) {
                left[i] *= scale
                right[i] *= scale
            }
        }

        val out = ShortArray(dstFrames * 2)
        val scale = Short.MAX_VALUE.toDouble()
        for (i in 0 until dstFrames) {
            out[i * 2] = (left[i] * scale).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            out[i * 2 + 1] = (right[i] * scale).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    /**
     * Applies a non-destructive raised-cosine onset ramp (42 ms when [gentleOnset] is enabled
     * to prevent acoustic startle, or 4 ms click-free onset when disabled) and a smooth tail
     * fade so any imported recording begins and ends without clicks.
     */
    internal fun applyEnvelopeToInterleavedStereo(
        pcm: ShortArray,
        gentleOnset: Boolean,
    ): ShortArray {
        val frames = pcm.size / 2
        if (frames <= 0) return ShortArray(0)
        val out = pcm.copyOf()

        val onsetSec = if (gentleOnset) 0.042 else 0.004
        val onsetFrames = (onsetSec * SAMPLE_RATE).toInt().coerceAtMost(frames / 2)
        for (i in 0 until onsetFrames) {
            val gain = 0.5 * (1.0 - cos(PI * i.toDouble() / onsetFrames.coerceAtLeast(1)))
            out[i * 2] = (out[i * 2] * gain).toInt().toShort()
            out[i * 2 + 1] = (out[i * 2 + 1] * gain).toInt().toShort()
        }
        out[0] = 0
        out[1] = 0

        val tailFrames = (0.25 * SAMPLE_RATE).toInt().coerceAtMost(frames / 3)
        val tailStart = frames - tailFrames
        for (i in tailStart until frames) {
            val frac = (i - tailStart).toDouble() / tailFrames.coerceAtLeast(1)
            val gain = 0.5 * (1.0 + cos(PI * frac))
            out[i * 2] = (out[i * 2] * gain).toInt().toShort()
            out[i * 2 + 1] = (out[i * 2 + 1] * gain).toInt().toShort()
        }
        out[(frames - 1) * 2] = 0
        out[(frames - 1) * 2 + 1] = 0
        return out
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
}
