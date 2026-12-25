package dev.shreyas.storageauditor.jobs

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.transformer.AudioEncoderSettings
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import dev.shreyas.storageauditor.archive.OutputFolders
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * H.264/AAC video compression with Media3 Transformer. Output goes to the default output folder
 * preserving the source's relative path. A file is only kept when it verifies (duration within
 * tolerance) and is smaller than the original; HDR and 10-bit sources are skipped.
 */
@OptIn(UnstableApi::class)
class VideoCompressor(private val context: Context, private val root: File) {
    data class Probe(
        val durationMs: Long,
        val width: Int,
        val height: Int,
        val rotation: Int,
        val bitrate: Long,
        val hdr: Boolean,
    )

    /** Reads duration, display dimensions and HDR metadata; null when the file isn't a readable video. */
    fun probe(file: File): Probe? = runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(file.absolutePath)
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            val bitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull() ?: 0L
            val transfer = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_COLOR_TRANSFER)?.toIntOrNull()
            val standard = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_COLOR_STANDARD)?.toIntOrNull()
            // ST2084 (PQ) = 6, HLG = 7, BT2020 standard = 6
            val hdr = transfer == 6 || transfer == 7 || standard == 6
            if (duration <= 0 || width <= 0 || height <= 0) null
            else Probe(duration, width, height, rotation, bitrate, hdr)
        } finally {
            runCatching { retriever.release() }
        }
    }.getOrNull()

    suspend fun compress(
        source: File,
        probe: Probe,
        preset: VideoPreset,
        onProgress: (Int) -> Unit,
    ): ItemResult = withContext(Dispatchers.Main.immediate) {
        val before = source.length()
        if (before <= 0) return@withContext ItemResult.Skipped("Empty file")
        if (probe.hdr) return@withContext ItemResult.Skipped("HDR video left as is")

        val outputDir = OutputFolders.resolve(dev.shreyas.storageauditor.data.AppPreferences(context), context.packageName)
            ?: return@withContext ItemResult.Failed("Default output folder is not available")
        val dest = OutputFolders.targetFor(root, outputDir, source, "mp4")
        dest.parentFile?.let { if (!it.exists()) it.mkdirs() }
        val tmp = File(dest.parentFile, ".${dest.name}.part")
        tmp.delete()

        val (capShortEdge, bitrateBps) = VideoPresets.resolve(preset, probe.durationMs)
        val sourceShort = min(probe.width, probe.height).coerceAtLeast(1)
        val targetShort = min(sourceShort, capShortEdge)
        val scale = targetShort.toFloat() / sourceShort.toFloat()

        try {
            coroutineScope {
                val transformerRef = arrayOfNulls<Transformer>(1)
                var lastProgress = -1
                val hold = ProgressHolder()
                val poller = launch {
                    while (isActive) {
                        delay(300)
                        val transformer = transformerRef[0] ?: continue
                        val state = runCatching { transformer.getProgress(hold) }.getOrNull()
                        if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                            val progress = hold.progress.coerceIn(0, 99)
                            if (progress != lastProgress) {
                                lastProgress = progress
                                onProgress(progress)
                            }
                        }
                    }
                }
                try {
                    suspendCancellableCoroutine<Unit> { continuation ->
                        var finished = false
                        val listener = object : Transformer.Listener {
                            override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                                if (!finished) {
                                    finished = true
                                    continuation.resume(Unit)
                                }
                            }

                            override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                                if (!finished) {
                                    finished = true
                                    continuation.resumeWithException(exportException)
                                }
                            }
                        }
                        val encoderFactory = DefaultEncoderFactory.Builder(context)
                            .setRequestedVideoEncoderSettings(
                                VideoEncoderSettings.Builder().setBitrate(bitrateBps.coerceAtLeast(180_000)).build(),
                            )
                            .setRequestedAudioEncoderSettings(
                                AudioEncoderSettings.Builder().setBitrate(128_000).build(),
                            )
                            .setEnableFallback(true)
                            .build()
                        val builder = Transformer.Builder(context)
                            .setVideoMimeType(MimeTypes.VIDEO_H264)
                            .setAudioMimeType(MimeTypes.AUDIO_AAC)
                            .setEncoderFactory(encoderFactory)
                            .addListener(listener)
                        val editedBuilder = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(source)))
                        if (scale < 0.999f) {
                            editedBuilder.setEffects(
                                Effects(
                                    emptyList(),
                                    listOf(ScaleAndRotateTransformation.Builder().setScale(scale, scale).build()),
                                ),
                            )
                        }
                        val edited = editedBuilder.build()
                        val transformer = builder.build()
                        transformerRef[0] = transformer
                        continuation.invokeOnCancellation {
                            runCatching { transformer.cancel() }
                        }
                        try {
                            transformer.start(edited, tmp.absolutePath)
                        } catch (error: Exception) {
                            if (!finished) {
                                finished = true
                                continuation.resumeWithException(error)
                            }
                        }
                    }
                } finally {
                    poller.cancel()
                }
            }
            val after = tmp.length()
            if (after <= 0) throw IOException("The compressed video is empty")
            if (after >= before) {
                tmp.delete()
                return@withContext ItemResult.Skipped("Compressed copy would not be smaller")
            }
            verifyOutput(source, tmp, probe.durationMs)
            if (dest.exists()) dest.delete()
            if (!tmp.renameTo(dest)) throw IOException("Couldn't save the compressed video")
            onProgress(100)
            ItemResult.Done(dest.absolutePath, before, after)
        } catch (cancelled: CancellationException) {
            runCatching { tmp.delete() }
            throw cancelled
        } catch (error: Exception) {
            runCatching { tmp.delete() }
            val message = error.message?.takeIf { it.isNotBlank() } ?: "Couldn't compress this video"
            ItemResult.Failed(message)
        }
    }

    private fun verifyOutput(source: File, output: File, expectedMs: Long) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(output.absolutePath)
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val hasVideo = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) == "yes"
            if (!hasVideo) throw IOException("The compressed video didn't verify")
            if (duration > 0 && expectedMs > 0) {
                val tolerance = max(2000L, (expectedMs * 0.06).toLong())
                if (abs(duration - expectedMs) > tolerance) throw IOException("The compressed video's length changed")
            }
        } catch (error: IOException) {
            throw error
        } catch (error: Exception) {
            throw IOException("The compressed video didn't verify")
        } finally {
            runCatching { retriever.release() }
        }
    }
}
