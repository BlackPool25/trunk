package dev.shreyas.storageauditor.jobs

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaMetadataRetriever
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import kotlin.coroutines.coroutineContext
import kotlin.math.max

/**
 * Lossless WAV → FLAC using the platform FLAC encoder in an OGG container. Only 16-bit PCM WAV
 * files with one or two channels are supported; anything else is skipped with a clear reason.
 * The output is verified (track present, duration close to the source) before being kept.
 */
class FlacEncoder {
    data class WavInfo(val sampleRate: Int, val channels: Int, val bitsPerSample: Int, val dataOffset: Long, val dataSize: Long)

    suspend fun encode(source: File, outputDir: File, root: File): ItemResult = withContext(Dispatchers.IO) {
        val before = source.length()
        val wav = runCatching { parseWav(source) }.getOrNull()
            ?: return@withContext ItemResult.Skipped("Not a PCM WAV file Trunk can read")
        if (wav.bitsPerSample != 16) {
            return@withContext ItemResult.Skipped("Only 16-bit PCM WAV is supported")
        }
        if (wav.channels !in 1..2) {
            return@withContext ItemResult.Skipped("Only mono and stereo WAV are supported")
        }
        if (wav.sampleRate !in 8000..192000 || wav.dataSize <= 0) {
            return@withContext ItemResult.Skipped("Unsupported WAV format")
        }
        val dest = dev.shreyas.storageauditor.archive.OutputFolders.targetFor(root, outputDir, source, "flac")
        dest.parentFile?.let { if (!it.exists()) it.mkdirs() }
        val tmp = File(dest.parentFile, ".${dest.name}.tmp")
        tmp.delete()
        try {
            encodeToFile(wav, source, tmp)
            val after = tmp.length()
            if (after <= 0) throw IOException("The FLAC encoder produced an empty file")
            if (after >= before * 0.97) {
                tmp.delete()
                return@withContext ItemResult.Skipped("FLAC copy would not be smaller")
            }
            verify(wav, tmp, expectedDurationMs(wav))
            if (dest.exists()) dest.delete()
            if (!tmp.renameTo(dest)) throw IOException("Couldn't save the FLAC file")
            ItemResult.Done(dest.absolutePath, before, after)
        } catch (cancelled: CancellationException) {
            runCatching { tmp.delete() }
            throw cancelled
        } catch (error: Exception) {
            runCatching { tmp.delete() }
            ItemResult.Failed(error.message ?: "Couldn't encode FLAC")
        }
    }

    private suspend fun encodeToFile(wav: WavInfo, source: File, dest: File) {
        val mime = MediaFormat.MIMETYPE_AUDIO_FLAC
        val codec = try {
            MediaCodec.createEncoderByType(mime)
        } catch (error: Exception) {
            throw IOException("This phone doesn't have a FLAC encoder")
        }
        var muxer: MediaMuxer? = null
        var started = false
        var muxerStarted = false
        try {
            val format = MediaFormat.createAudioFormat(mime, wav.sampleRate, wav.channels)
            format.setInteger(MediaFormat.KEY_BIT_RATE, 700_000)
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            muxer = MediaMuxer(dest.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_OGG)
            codec.start()
            started = true
            val frameSize = wav.channels * (wav.bitsPerSample / 8)
            val info = MediaCodec.BufferInfo()
            val chunk = ByteArray(64 * 1024)
            var bytesLeft = wav.dataSize - (wav.dataSize % frameSize)
            var ptsUs = 0L
            var trackIndex = -1
            var inputDone = false
            var outputDone = false
            var loops = 0
            RandomAccessFile(source, "r").use { raf ->
                raf.seek(wav.dataOffset)
                while (!outputDone) {
                    if (++loops > 5_000_000) throw IOException("FLAC encoder timed out")
                    coroutineContext.ensureActive()
                    if (!inputDone) {
                        val inIndex = codec.dequeueInputBuffer(10_000)
                        if (inIndex >= 0) {
                            val input = codec.getInputBuffer(inIndex) ?: throw IOException("No input buffer")
                            if (bytesLeft < frameSize) {
                                codec.queueInputBuffer(inIndex, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                val want = minOf(input.capacity().toLong(), chunk.size.toLong(), bytesLeft).let { (it / frameSize) * frameSize }.toInt()
                                if (want < frameSize) throw IOException("Input buffer too small")
                                input.clear()
                                var readTotal = 0
                                while (readTotal < want) {
                                    val read = raf.read(chunk, readTotal, want - readTotal)
                                    if (read <= 0) break
                                    readTotal += read
                                }
                                if (readTotal <= 0) {
                                    codec.queueInputBuffer(inIndex, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                    inputDone = true
                                } else {
                                    input.put(chunk, 0, readTotal)
                                    codec.queueInputBuffer(inIndex, 0, readTotal, ptsUs, 0)
                                    ptsUs += readTotal.toLong() * 1_000_000L / (wav.sampleRate.toLong() * frameSize)
                                    bytesLeft -= readTotal
                                }
                            }
                        }
                    }
                    val outIndex = codec.dequeueOutputBuffer(info, 10_000)
                    when {
                        outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (muxerStarted) throw IOException("FLAC output format changed twice")
                            trackIndex = muxer!!.addTrack(codec.outputFormat)
                            if (trackIndex < 0) throw IOException("The FLAC track couldn't be added")
                            muxer.start()
                            muxerStarted = true
                        }
                        outIndex >= 0 -> {
                            val output = codec.getOutputBuffer(outIndex) ?: throw IOException("No output buffer")
                            if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) info.size = 0
                            if (info.size > 0 && muxerStarted) {
                                output.position(info.offset)
                                output.limit(info.offset + info.size)
                                muxer!!.writeSampleData(trackIndex, output, info)
                            }
                            codec.releaseOutputBuffer(outIndex, false)
                            if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputDone = true
                        }
                        else -> Unit
                    }
                }
            }
            if (!muxerStarted) throw IOException("The FLAC encoder didn't produce audio")
        } finally {
            if (started) runCatching { codec.stop() }
            runCatching { codec.release() }
            if (muxer != null) {
                if (muxerStarted) runCatching { muxer.stop() }
                runCatching { muxer.release() }
            }
        }
    }

    private fun verify(wav: WavInfo, file: File, expectedMs: Long) {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(file.absolutePath)
            var trackFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.equals(MediaFormat.MIMETYPE_AUDIO_FLAC, ignoreCase = true) || mime.contains("flac", ignoreCase = true)) {
                    trackFormat = format
                    break
                }
            }
            if (trackFormat == null) throw IOException("The FLAC copy didn't verify")
        } finally {
            runCatching { extractor.release() }
        }
        val retriever = MediaMetadataRetriever()
        val actualMs = try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
        if (actualMs > 0 && expectedMs > 0) {
            val tolerance = max(1500L, (expectedMs * 0.08).toLong())
            if (kotlin.math.abs(actualMs - expectedMs) > tolerance) {
                throw IOException("The FLAC copy didn't verify its length")
            }
        }
    }

    private fun expectedDurationMs(wav: WavInfo): Long {
        val bytesPerSecond = wav.sampleRate.toLong() * wav.channels * (wav.bitsPerSample / 8)
        return if (bytesPerSecond > 0) wav.dataSize * 1000L / bytesPerSecond else 0L
    }

    private fun parseWav(file: File): WavInfo? {
        RandomAccessFile(file, "r").use { raf ->
            val header = ByteArray(12)
            raf.readFully(header)
            if (String(header, 0, 4, Charsets.US_ASCII) != "RIFF" || String(header, 8, 4, Charsets.US_ASCII) != "WAVE") return null
            var sampleRate = 0
            var channels = 0
            var bits = 0
            var dataOffset = -1L
            var dataSize = 0L
            val chunkHeader = ByteArray(8)
            while (raf.filePointer + 8 <= raf.length()) {
                raf.readFully(chunkHeader)
                val id = String(chunkHeader, 0, 4, Charsets.US_ASCII)
                val size = (leInt(chunkHeader, 4).toLong() and 0xFFFFFFFFL)
                val bodyStart = raf.filePointer
                if (id == "fmt ") {
                    val fmt = ByteArray(minOf(size, 16L).toInt())
                    raf.readFully(fmt)
                    if (fmt.size >= 16) {
                        val audioFormat = leShort(fmt, 0)
                        if (audioFormat != 1) return null
                        channels = leShort(fmt, 2)
                        sampleRate = leInt(fmt, 4)
                        bits = leShort(fmt, 14)
                    }
                } else if (id == "data") {
                    dataOffset = bodyStart
                    dataSize = minOf(size, raf.length() - bodyStart)
                    break
                }
                val next = bodyStart + size + (size and 1L)
                if (next <= bodyStart || next > raf.length()) break
                raf.seek(next)
            }
            if (sampleRate <= 0 || channels <= 0 || bits <= 0 || dataOffset < 0) return null
            return WavInfo(sampleRate, channels, bits, dataOffset, dataSize)
        }
    }

    private fun leShort(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xFF) or ((bytes[offset + 1].toInt() and 0xFF) shl 8)

    private fun leInt(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 3].toInt() and 0xFF) shl 24)
}
