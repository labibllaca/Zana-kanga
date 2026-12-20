package com.labix.navirom.player

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import com.labix.navirom.data.api.HttpClientProvider
import com.labix.navirom.data.model.NaviromTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.nio.ByteOrder
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Builds a waveform from the decoded audio of a track.
 *
 * The audio is decoded to PCM and reduced to short RMS windows, then resampled
 * to a fixed number of bars. Results are kept in a small in-memory cache so
 * returning to the player does not decode the same song again.
 */
object AudioWaveformExtractor {
    private const val TAG = "AudioWaveform"
    private const val DEFAULT_BARS = 96
    private const val WINDOW_SECONDS = 0.02
    private const val DECODE_TIMEOUT_MS = 30_000L
    private const val MAX_CACHE_ENTRIES = 32

    private val cache = object : LinkedHashMap<String, List<Float>>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<Float>>?): Boolean =
            size > MAX_CACHE_ENTRIES
    }

    suspend fun load(
        context: Context,
        track: NaviromTrack,
        resolveStreamUrl: (String) -> String = { it },
        bars: Int = DEFAULT_BARS
    ): List<Float>? = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val key = listOf(
            track.id,
            track.localFilePath.orEmpty(),
            track.path,
            track.streamUrl
        ).joinToString("|")

        synchronized(cache) { cache[key] }?.let { return@withContext it }

        val waveform = try {
            extract(appContext, track, resolveStreamUrl, bars)
        } catch (e: Exception) {
            Log.w(TAG, "Waveform extraction failed for track ${track.id}: ${e.message}")
            null
        } ?: return@withContext null

        if (waveform.isNotEmpty()) {
            synchronized(cache) { cache[key] = waveform }
            waveform
        } else {
            null
        }
    }

    private sealed interface WaveformSource {
        data class FileSource(val path: String) : WaveformSource
        data class UriSource(val uri: Uri) : WaveformSource
        data class RemoteSource(val url: String) : WaveformSource
    }

    private fun extract(
        context: Context,
        track: NaviromTrack,
        resolveStreamUrl: (String) -> String,
        bars: Int
    ): List<Float>? {
        val sources = buildSources(track, resolveStreamUrl)
        if (sources.isEmpty()) return null

        val remotes = mutableListOf<WaveformSource.RemoteSource>()
        for (source in sources) {
            if (source is WaveformSource.RemoteSource) {
                remotes += source
            } else {
                decodeSource(context, source, bars)?.let { return it }
            }
        }

        for (remote in remotes) {
            decodeSource(context, remote, bars)?.let { return it }
        }

        // Self-signed servers and redirects can defeat the platform extractor's
        // HTTP stack. Fall back to the app's OkHttp client and decode a temp file.
        for (remote in remotes) {
            val tempFile = downloadToTemp(context, track.id, remote.url) ?: continue
            try {
                decodeSource(context, WaveformSource.FileSource(tempFile.absolutePath), bars)?.let { return it }
            } finally {
                tempFile.delete()
            }
        }
        return null
    }

    private fun buildSources(
        track: NaviromTrack,
        resolveStreamUrl: (String) -> String
    ): List<WaveformSource> {
        val sources = LinkedHashSet<WaveformSource>()

        fun addLocal(raw: String?) {
            if (raw.isNullOrBlank()) return
            when {
                raw.startsWith("content://") -> sources += WaveformSource.UriSource(Uri.parse(raw))
                raw.startsWith("file://") -> {
                    val path = Uri.parse(raw).path
                    if (!path.isNullOrBlank() && File(path).exists()) {
                        sources += WaveformSource.FileSource(path)
                    } else {
                        sources += WaveformSource.UriSource(Uri.parse(raw))
                    }
                }
                File(raw).exists() -> sources += WaveformSource.FileSource(raw)
            }
        }

        addLocal(track.localFilePath)
        addLocal(track.path)
        addLocal(track.streamUrl)

        val rawStream = track.streamUrl
        if (rawStream.isNotBlank() && !rawStream.startsWith("content://") && !rawStream.startsWith("file://")) {
            val resolved = try {
                resolveStreamUrl(rawStream)
            } catch (_: Exception) {
                rawStream
            }.ifBlank { rawStream }
            if (resolved.startsWith("/") && File(resolved).exists()) {
                sources += WaveformSource.FileSource(resolved)
            } else if (resolved.startsWith("content://") || resolved.startsWith("file://")) {
                addLocal(resolved)
            } else {
                sources += WaveformSource.RemoteSource(resolved)
            }
        }

        return sources.toList()
    }

    private fun decodeSource(context: Context, source: WaveformSource, bars: Int): List<Float>? {
        val extractor = MediaExtractor()
        return try {
            when (source) {
                is WaveformSource.FileSource -> extractor.setDataSource(source.path)
                is WaveformSource.UriSource -> extractor.setDataSource(context, source.uri, null)
                is WaveformSource.RemoteSource -> extractor.setDataSource(source.url, null)
            }
            decodeExtractor(extractor, bars)
        } catch (e: Exception) {
            Log.w(TAG, "Could not decode waveform source: ${e.message}")
            null
        } finally {
            try {
                extractor.release()
            } catch (_: Exception) {}
        }
    }

    private fun decodeExtractor(extractor: MediaExtractor, bars: Int): List<Float>? {
        var audioTrack = -1
        var inputFormat: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(i)
            val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
            if (mime.startsWith("audio/")) {
                audioTrack = i
                inputFormat = format
                break
            }
        }
        if (audioTrack < 0 || inputFormat == null) return null
        extractor.selectTrack(audioTrack)

        val mime = inputFormat.getString(MediaFormat.KEY_MIME) ?: return null
        val decoder = try {
            MediaCodec.createDecoderByType(mime)
        } catch (_: Exception) {
            return null
        }
        return try {
            decoder.configure(inputFormat, null, null, 0)
            decoder.start()
            decodePcm(extractor, decoder, inputFormat, bars)
        } finally {
            try {
                decoder.stop()
            } catch (_: Exception) {}
            try {
                decoder.release()
            } catch (_: Exception) {}
        }
    }

    private fun decodePcm(
        extractor: MediaExtractor,
        decoder: MediaCodec,
        inputFormat: MediaFormat,
        bars: Int
    ): List<Float>? {
        val bufferInfo = MediaCodec.BufferInfo()
        var inputDone = false
        var outputDone = false
        var sampleRate = inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE, 44_100).coerceAtLeast(1)
        var channels = inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT, 1).coerceAtLeast(1)
        var windowSamples = max(1, (sampleRate * WINDOW_SECONDS * channels).toInt())

        val envelope = ArrayList<Float>(4096)
        var sumSquares = 0.0
        var windowSampleCount = 0
        val startedAtMs = SystemClock.elapsedRealtime()

        while (!outputDone && SystemClock.elapsedRealtime() - startedAtMs < DECODE_TIMEOUT_MS) {
            if (!inputDone) {
                val inputIndex = decoder.dequeueInputBuffer(10_000L)
                if (inputIndex >= 0) {
                    val inputBuffer = decoder.getInputBuffer(inputIndex)
                    if (inputBuffer == null) {
                        inputDone = true
                    } else {
                        val sampleSize = extractor.readSampleData(inputBuffer, 0)
                        if (sampleSize < 0) {
                            decoder.queueInputBuffer(
                                inputIndex,
                                0,
                                0,
                                0,
                                MediaCodec.BUFFER_FLAG_END_OF_STREAM
                            )
                            inputDone = true
                        } else {
                            decoder.queueInputBuffer(
                                inputIndex,
                                0,
                                sampleSize,
                                extractor.sampleTime,
                                0
                            )
                            extractor.advance()
                        }
                    }
                }
            }

            val outputIndex = decoder.dequeueOutputBuffer(bufferInfo, 10_000L)
            when {
                outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    val outputFormat = decoder.outputFormat
                    sampleRate = outputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE, sampleRate)
                        .coerceAtLeast(1)
                    channels = outputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT, channels)
                        .coerceAtLeast(1)
                    windowSamples = max(1, (sampleRate * WINDOW_SECONDS * channels).toInt())
                }
                outputIndex >= 0 -> {
                    if (bufferInfo.size > 0) {
                        val outputBuffer = decoder.getOutputBuffer(outputIndex)
                        if (outputBuffer != null) {
                            outputBuffer.position(bufferInfo.offset)
                            outputBuffer.limit(bufferInfo.offset + bufferInfo.size)
                            val samples = outputBuffer.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                            while (samples.hasRemaining()) {
                                val value = samples.get() / 32768f
                                sumSquares += value * value
                                windowSampleCount++
                                if (windowSampleCount >= windowSamples) {
                                    envelope += sqrt(sumSquares / windowSampleCount).toFloat()
                                    sumSquares = 0.0
                                    windowSampleCount = 0
                                }
                            }
                        }
                    }
                    decoder.releaseOutputBuffer(outputIndex, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        outputDone = true
                    }
                }
                outputIndex == MediaCodec.INFO_TRY_AGAIN_LATER && inputDone -> {
                    // Keep polling; the decoder will signal EOS or the timeout ends the loop.
                }
            }
        }

        if (windowSampleCount > 0) {
            envelope += sqrt(sumSquares / windowSampleCount).toFloat()
        }
        if (envelope.isEmpty()) return null

        return resample(normalize(envelope), bars)
    }

    private fun normalize(values: List<Float>): List<Float> {
        val sorted = values.sorted()
        val peakIndex = ((sorted.size - 1) * 0.98f).toInt().coerceIn(0, sorted.lastIndex)
        val peak = sorted[peakIndex].coerceAtLeast(0.0001f)
        return values.map { (it / peak).coerceIn(0f, 1f).coerceAtLeast(0.04f) }
    }

    private fun resample(values: List<Float>, bars: Int): List<Float> {
        if (bars <= 0) return emptyList()
        if (values.size == bars) return values
        val result = ArrayList<Float>(bars)
        for (i in 0 until bars) {
            val start = (i * values.size) / bars
            val end = max(start + 1, ((i + 1) * values.size) / bars).coerceAtMost(values.size)
            var sum = 0f
            var count = 0
            for (j in start until min(end, values.size)) {
                sum += values[j]
                count++
            }
            val fallbackIndex = ((i + 0.5f) * values.size / bars).toInt().coerceIn(0, values.lastIndex)
            result += if (count > 0) sum / count else values[fallbackIndex]
        }
        return result
    }

    private fun downloadToTemp(context: Context, trackId: String, url: String): File? {
        val dir = File(context.cacheDir, "waveform_audio").apply { mkdirs() }
        val target = File.createTempFile("waveform_${trackId.hashCode().toUInt()}_", ".audio", dir)
        return try {
            val request = Request.Builder().url(url).build()
            HttpClientProvider.client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body ?: return null
                body.byteStream().use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                }
            }
            target.takeIf { it.length() > 0L } ?: run {
                target.delete()
                null
            }
        } catch (e: Exception) {
            target.delete()
            Log.w(TAG, "Could not download track for waveform: ${e.message}")
            null
        }
    }
}
