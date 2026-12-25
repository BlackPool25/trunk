package dev.shreyas.storageauditor.jobs

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Re-encodes JPEG and PNG photos to WebP. PNGs (often screenshots) use lossless WebP; JPEGs use
 * quality 80. Images wider or taller than [MAX_EDGE] are scaled down. A copy is only kept when it
 * is at least 3% smaller and decodes cleanly.
 */
class PhotoCompressor(private val root: File) {
    suspend fun compress(source: File, outputDir: File): ItemResult = withContext(Dispatchers.IO) {
        val before = source.length()
        if (before <= 0) return@withContext ItemResult.Skipped("Empty file")
        val ext = source.extension.lowercase()
        if (ext != "jpg" && ext != "jpeg" && ext != "png") {
            return@withContext ItemResult.Skipped("Only JPEG and PNG photos are re-encoded")
        }
        val lossless = ext == "png"
        val dest = dev.shreyas.storageauditor.archive.OutputFolders.targetFor(root, outputDir, source, "webp")
        dest.parentFile?.let { if (!it.exists()) it.mkdirs() }
        val tmp = File(dest.parentFile, ".${dest.name}.tmp")
        tmp.delete()
        var decoded: Bitmap? = null
        var oriented: Bitmap? = null
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(source.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext ItemResult.Skipped("Couldn't read this photo")
            val options = BitmapFactory.Options().apply {
                inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight, MAX_EDGE)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            decoded = BitmapFactory.decodeFile(source.absolutePath, options)
                ?: return@withContext ItemResult.Skipped("Couldn't read this photo")
            var working = decoded
            val maxEdge = max(working.width, working.height)
            if (maxEdge > MAX_EDGE) {
                val ratio = MAX_EDGE.toFloat() / maxEdge.toFloat()
                val scaled = Bitmap.createScaledBitmap(
                    working,
                    (working.width * ratio).roundToInt().coerceAtLeast(1),
                    (working.height * ratio).roundToInt().coerceAtLeast(1),
                    true,
                )
                if (scaled !== working) {
                    decoded.recycle()
                    decoded = scaled
                    working = scaled
                }
            }
            val orientation = runCatching {
                ExifInterface(source.absolutePath).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
            oriented = applyOrientation(working, orientation)
            val format = if (lossless) Bitmap.CompressFormat.WEBP_LOSSLESS else Bitmap.CompressFormat.WEBP_LOSSY
            FileOutputStream(tmp).use { stream ->
                val ok = oriented.compress(format, QUALITY, stream)
                stream.fd.sync()
                if (!ok) throw IOException("The WebP encoder failed")
            }
            val after = tmp.length()
            if (after <= 0) throw IOException("The compressed copy is empty")
            if (after >= before * (1.0 - MIN_SAVING)) {
                tmp.delete()
                return@withContext ItemResult.Skipped("WebP copy would not be smaller (${after} vs $before bytes)")
            }
            val check = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(tmp.absolutePath, check)
            if (check.outWidth <= 0 || check.outHeight <= 0) throw IOException("The compressed copy didn't verify")
            copyExif(source, tmp)
            if (dest.exists()) dest.delete()
            if (!tmp.renameTo(dest)) throw IOException("Couldn't save the compressed photo")
            ItemResult.Done(dest.absolutePath, before, after)
        } catch (cancelled: CancellationException) {
            runCatching { tmp.delete() }
            throw cancelled
        } catch (error: Exception) {
            runCatching { tmp.delete() }
            ItemResult.Failed(error.message ?: "Couldn't compress this photo")
        } finally {
            if (oriented != null && oriented !== decoded) oriented.recycle()
            decoded?.recycle()
        }
    }

    private fun applyOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun copyExif(source: File, dest: File) {
        runCatching {
            val from = ExifInterface(source.absolutePath)
            val to = ExifInterface(dest.absolutePath)
            for (tag in EXIF_TAGS) {
                from.getAttribute(tag)?.let { value -> to.setAttribute(tag, value) }
            }
            to.setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL.toString())
            to.saveAttributes()
        }
    }

    private fun sampleSizeFor(width: Int, height: Int, target: Int): Int {
        var sample = 1
        while (max(width, height) / (sample * 2) >= target) sample *= 2
        return sample
    }

    companion object {
        const val QUALITY = 80
        const val MAX_EDGE = 2560
        private const val MIN_SAVING = 0.03

        private val EXIF_TAGS = listOf(
            ExifInterface.TAG_DATETIME,
            ExifInterface.TAG_DATETIME_ORIGINAL,
            ExifInterface.TAG_DATETIME_DIGITIZED,
            ExifInterface.TAG_MAKE,
            ExifInterface.TAG_MODEL,
            ExifInterface.TAG_SOFTWARE,
            ExifInterface.TAG_ARTIST,
            ExifInterface.TAG_COPYRIGHT,
            ExifInterface.TAG_IMAGE_DESCRIPTION,
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.TAG_GPS_LATITUDE,
            ExifInterface.TAG_GPS_LATITUDE_REF,
            ExifInterface.TAG_GPS_LONGITUDE,
            ExifInterface.TAG_GPS_LONGITUDE_REF,
            ExifInterface.TAG_GPS_ALTITUDE,
            ExifInterface.TAG_GPS_ALTITUDE_REF,
            ExifInterface.TAG_GPS_TIMESTAMP,
            ExifInterface.TAG_GPS_DATESTAMP,
            ExifInterface.TAG_GPS_PROCESSING_METHOD,
            ExifInterface.TAG_FOCAL_LENGTH,
            ExifInterface.TAG_F_NUMBER,
            ExifInterface.TAG_EXPOSURE_TIME,
            ExifInterface.TAG_ISO_SPEED,
        )
    }
}
