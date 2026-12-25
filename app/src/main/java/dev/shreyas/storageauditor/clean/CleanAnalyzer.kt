package dev.shreyas.storageauditor.clean

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.core.graphics.scale
import dev.shreyas.storageauditor.data.db.AppDatabase
import dev.shreyas.storageauditor.data.db.BrowseFileRow
import dev.shreyas.storageauditor.data.db.CleanDao
import dev.shreyas.storageauditor.data.db.EmptyFolderRow
import dev.shreyas.storageauditor.data.db.HashEntity
import dev.shreyas.storageauditor.data.db.ImageSignatureEntity
import dev.shreyas.storageauditor.data.db.SignatureFileRow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.RandomAccessFile
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.min

/** Local analysis: duplicate content hashes and picture fingerprints. Nothing leaves the device. */
class CleanAnalyzer(private val db: AppDatabase) {
    private val dao = db.cleanDao()

    suspend fun loadDuplicateGroups(): List<DuplicateGroup> = withContext(Dispatchers.IO) {
        buildDuplicateGroups(dao.confirmedHashFiles())
    }

    suspend fun loadSimilarGroups(): List<SimilarGroup> = withContext(Dispatchers.IO) {
        buildSimilarGroups(dao.signedImages())
    }

    /** Photos the focus score rates as soft or very blurry, blurriest first. */
    suspend fun loadBlurryPhotos(): List<BlurryPhoto> = withContext(Dispatchers.IO) {
        buildBlurryPhotos(dao.signedImages())
    }

    /**
     * Hashes size-collision candidates (head/tail first, full hash only for ties) and fingerprints
     * images. Results are cached in Room, so later loads are instant.
     */
    suspend fun analyze(onProgress: (AnalysisProgress) -> Unit = {}): AnalysisResult = withContext(Dispatchers.IO) {
        var duplicates = emptyList<DuplicateGroup>()
        var similar = emptyList<SimilarGroup>()
        val errors = ArrayList<String>()
        try {
            duplicates = computeDuplicates(onProgress)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            errors.add(error.message ?: "Duplicate check failed")
        }
        coroutineContext.ensureActive()
        try {
            similar = computeSimilar(onProgress)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            errors.add(error.message ?: "Photo comparison failed")
        }
        val blurry = buildBlurryPhotos(dao.signedImages())
        AnalysisResult(
            duplicates = duplicates.sumOf { it.files.size },
            duplicateGroups = duplicates.size,
            duplicateBytes = duplicates.sumOf { it.reclaimable },
            similarGroups = similar.size,
            similarBytes = similar.sumOf { it.reclaimable },
            blurryPhotos = blurry.size,
            veryBlurryPhotos = blurry.count { it.blur == BlurLevel.VERY_BLURRY },
            error = errors.firstOrNull(),
        )
    }

    private suspend fun computeDuplicates(onProgress: (AnalysisProgress) -> Unit): List<DuplicateGroup> {
        val sizes = dao.duplicateSizes(MAX_SIZE_BUCKETS)
        if (sizes.isEmpty()) return emptyList()
        val existing = dao.allHashes().associateBy { it.fileId }
        val filesBySize = sizes.associate { it.size to dao.filesWithSize(it.size) }
        val headCount = filesBySize.values.sumOf { it.size }

        var done = 0
        var lastEmit = 0L
        fun emit(name: String, total: Int) {
            val now = System.currentTimeMillis()
            if (now - lastEmit >= 90L || done >= total) {
                lastEmit = now
                onProgress(AnalysisProgress(AnalysisStage.DUPLICATES, done, total, name))
            }
        }

        val hashByFile = HashMap<Long, HashEntity>()
        val headBuckets = HashMap<String, MutableList<BrowseFileRow>>()
        for (bucket in sizes) {
            for (file in filesBySize[bucket.size].orEmpty()) {
                coroutineContext.ensureActive()
                val cached = existing[file.id]?.takeIf {
                    it.size == file.size && it.mtime == file.mtime && it.headHash != null && it.headAt != null
                }
                val entity = if (cached != null) {
                    cached
                } else {
                    val head = runCatching { digestHeadTail(File(file.path)) }.getOrNull()
                    if (head != null) {
                        HashEntity(
                            fileId = file.id,
                            algo = 1,
                            size = file.size,
                            mtime = file.mtime,
                            headHash = head,
                            headAt = System.currentTimeMillis(),
                        )
                    } else {
                        null
                    }
                }
                if (entity != null) {
                    if (cached == null) runCatching { dao.upsertHash(entity) }
                    hashByFile[file.id] = entity
                    entity.headHash?.let { head ->
                        headBuckets.getOrPut("${file.size}:${head.toHexKey()}") { ArrayList() }.add(file)
                    }
                }
                done++
                emit(file.name, headCount)
            }
        }

        val candidates = headBuckets.values.filter { it.size >= 2 }.flatten()
        if (candidates.isEmpty()) return emptyList()
        val total = headCount + candidates.size
        val fullBuckets = HashMap<String, MutableList<BrowseFileRow>>()
        for (file in candidates) {
            coroutineContext.ensureActive()
            var entity = hashByFile[file.id] ?: continue
            if (entity.fullHash == null || entity.fullAt == null) {
                val full = runCatching { digestFull(File(file.path)) }.getOrNull() ?: continue
                entity = entity.copy(fullHash = full, fullAt = System.currentTimeMillis())
                runCatching { dao.upsertHash(entity) }
            }
            val full = entity.fullHash ?: continue
            fullBuckets.getOrPut("${file.size}:${full.toHexKey()}") { ArrayList() }.add(file)
            done++
            emit(file.name, total)
        }
        onProgress(AnalysisProgress(AnalysisStage.DUPLICATES, total, total, ""))
        return fullBuckets.filterValues { it.size >= 2 }.map { (key, files) ->
            DuplicateGroup(
                key = key,
                size = files.first().size,
                allocEach = files.minOf { it.alloc },
                files = files.sortedWith(compareBy({ it.path })),
            )
        }.sortedByDescending { it.reclaimable }
    }

    private suspend fun computeSimilar(onProgress: (AnalysisProgress) -> Unit): List<SimilarGroup> {
        val images = dao.allImages()
        if (images.size < 2) return emptyList()
        val existing = dao.allSignatures().associateBy { it.fileId }
        val total = images.size
        var lastEmit = 0L
        for ((index, file) in images.withIndex()) {
            coroutineContext.ensureActive()
            val cached = existing[file.id]?.takeIf { it.size == file.size && it.mtime == file.mtime }
            if (cached == null) {
                val signature = runCatching { computeSignature(file) }.getOrNull()
                if (signature != null) runCatching { dao.upsertSignature(signature) }
            }
            val now = System.currentTimeMillis()
            if (index == total - 1 || now - lastEmit >= 90L) {
                lastEmit = now
                onProgress(AnalysisProgress(AnalysisStage.PHOTOS, index + 1, total, file.name))
            }
        }
        return buildSimilarGroups(dao.signedImages())
    }

    private fun computeSignature(file: BrowseFileRow): ImageSignatureEntity? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        val width = bounds.outWidth
        val height = bounds.outHeight
        if (width <= 0 || height <= 0) return null
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(width, height, SIGNATURE_DECODE_PX)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeFile(file.path, options) ?: return null
        var working: Bitmap? = null
        try {
            // Fixed working resolution so focus/exposure scores are comparable between photos.
            val longEdge = max(decoded.width, decoded.height).coerceAtLeast(1)
            val scale = ANALYSIS_LONG_EDGE.toFloat() / longEdge.toFloat()
            val targetW = (decoded.width * scale).roundToInt().coerceAtLeast(8)
            val targetH = (decoded.height * scale).roundToInt().coerceAtLeast(8)
            working = if (decoded.width == targetW && decoded.height == targetH) {
                decoded
            } else {
                decoded.scale(targetW, targetH)
            }
            val w = working.width
            val h = working.height
            val pixels = IntArray(w * h)
            working.getPixels(pixels, 0, w, 0, 0, w, h)
            val gray = IntArray(w * h) { luma(pixels[it]) }

            val dHash = PhotoHash.dHashFromGray(gray, w, h)
            val pHash = PhotoHash.pHashFromLuma(PhotoHash.luma32(gray, w, h))
            val metrics = PhotoQuality.analyze(gray, w, h)
            val resolution = PhotoQuality.resolutionScore(width, height)
            val detail = PhotoQuality.detailScore(file.size, width, height)
            val quality = PhotoQuality.qualityScore(metrics.focus, metrics.exposure, resolution, detail)
            return ImageSignatureEntity(
                fileId = file.id,
                size = file.size,
                mtime = file.mtime,
                dhash = dHash,
                phash = pHash,
                sharpness = metrics.focus,
                globalSharpness = metrics.globalFocus,
                exposure = metrics.exposure,
                contrast = metrics.contrast,
                quality = quality,
                width = width,
                height = height,
                scanBatch = System.currentTimeMillis(),
            )
        } finally {
            if (working != null && working !== decoded) working.recycle()
            decoded.recycle()
        }
    }

    private fun buildDuplicateGroups(rows: List<dev.shreyas.storageauditor.data.db.HashFileRow>): List<DuplicateGroup> =
        rows.groupBy { it.size to it.fullHash.toHexKey() }
            .filterValues { it.size >= 2 }
            .map { (key, files) ->
                DuplicateGroup(
                    key = "${key.first}:${key.second}",
                    size = key.first,
                    allocEach = files.minOf { it.alloc },
                    files = files.map { it.toBrowseRow() }.sortedWith(compareBy({ it.path })),
                )
            }
            .sortedByDescending { it.reclaimable }

    private fun buildSimilarGroups(rows: List<SignatureFileRow>): List<SimilarGroup> {
        if (rows.size < 2) return emptyList()
        val points = rows.map { PhotoPoint(it.id, it.mtime, it.dhash, it.phash, it.width, it.height) }
        val byId = rows.associateBy { it.id }
        return Similarity.cluster(points).mapNotNull { indices ->
            val photos = indices.mapNotNull { byId[points[it].id] }.map { row ->
                SimilarPhoto(
                    file = row.toBrowseRow(),
                    focus = row.sharpness,
                    exposure = row.exposure,
                    quality = row.quality,
                    width = row.width,
                    height = row.height,
                    blur = PhotoQuality.blurLevel(row.sharpness, row.contrast),
                )
            }.sortedWith(
                compareByDescending<SimilarPhoto> { it.quality }
                    .thenByDescending { it.focus }
                    .thenByDescending { it.width.toLong() * it.height }
                    .thenByDescending { it.file.size }
                    .thenBy { it.file.mtime }
                    .thenBy { it.file.id },
            )
            if (photos.size < 2) return@mapNotNull null
            val keeper = photos.first()
            val others = photos.drop(1)
            val secondFocus = others.maxOf { it.focus }
            val secondExposure = others.maxOf { it.exposure }
            val ownPixels = keeper.width.toLong() * keeper.height
            val secondPixels = others.maxOf { it.width.toLong() * it.height }
            val reason = when {
                keeper.focus > secondFocus + FOCUS_MARGIN -> "Sharpest of the group"
                keeper.exposure > secondExposure + EXPOSURE_MARGIN -> "Best exposed"
                ownPixels > secondPixels -> "Highest resolution"
                else -> "Best overall"
            }
            SimilarGroup(
                key = "sim:${photos.minOf { it.file.id }}",
                photos = photos,
                keepId = keeper.file.id,
                keeperReason = reason,
            )
        }.sortedByDescending { it.reclaimable }
    }

    private fun buildBlurryPhotos(rows: List<SignatureFileRow>): List<BlurryPhoto> = rows.mapNotNull { row ->
        val blur = PhotoQuality.blurLevel(row.sharpness, row.contrast)
        if (blur == BlurLevel.SHARP) return@mapNotNull null
        val name = row.name.lowercase()
        if (name.contains("screenshot") || name.contains("screen_shot") || name.contains("screen-shot")) return@mapNotNull null
        if (min(row.width, row.height) < MIN_BLUR_EDGE) return@mapNotNull null
        BlurryPhoto(
            file = row.toBrowseRow(),
            focus = row.sharpness,
            exposure = row.exposure,
            quality = row.quality,
            blur = blur,
            width = row.width,
            height = row.height,
        )
    }.sortedWith(compareBy<BlurryPhoto> { it.focus }.thenByDescending { it.file.alloc }.thenBy { it.file.path })

    private fun luma(pixel: Int): Int {
        val r = (pixel shr 16) and 0xFF
        val g = (pixel shr 8) and 0xFF
        val b = pixel and 0xFF
        return (r * 299 + g * 587 + b * 114) / 1000
    }

    private fun sampleSize(width: Int, height: Int, target: Int): Int {
        var sample = 1
        while (max(width, height) / (sample * 2) >= target) sample *= 2
        return sample
    }

    private fun digestHeadTail(file: File): ByteArray {
        val digest = MessageDigest.getInstance("SHA-256")
        val length = file.length()
        val buffer = ByteArray(HEAD_LEN.toInt())
        RandomAccessFile(file, "r").use { raf ->
            val first = min(length, HEAD_LEN).toInt()
            if (first > 0) {
                raf.readFully(buffer, 0, first)
                digest.update(buffer, 0, first)
            }
            if (length > HEAD_LEN) {
                val tailStart = max(HEAD_LEN, length - HEAD_LEN)
                val tailLength = (length - tailStart).toInt()
                raf.seek(tailStart)
                raf.readFully(buffer, 0, tailLength)
                digest.update(buffer, 0, tailLength)
            }
        }
        return digest.digest()
    }

    private fun digestFull(file: File): ByteArray {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(FULL_BUFFER)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest()
    }

    private fun dev.shreyas.storageauditor.data.db.HashFileRow.toBrowseRow() = BrowseFileRow(
        id = id, name = name, path = path, size = size, alloc = alloc, mtime = mtime, category = category,
    )

    private fun SignatureFileRow.toBrowseRow() = BrowseFileRow(
        id = id, name = name, path = path, size = size, alloc = alloc, mtime = mtime, category = category,
    )

    companion object {
        const val HEAD_LEN = 65_536L
        private const val FULL_BUFFER = 256 * 1024
        private const val SIGNATURE_DECODE_PX = 320
        private const val ANALYSIS_LONG_EDGE = 256
        private const val MIN_BLUR_EDGE = 480
        private const val FOCUS_MARGIN = 0.005
        private const val EXPOSURE_MARGIN = 0.005
        private const val MAX_SIZE_BUCKETS = 80
    }
}

private fun ByteArray.toHexKey(): String = joinToString("") { "%02x".format(it) }

/** Loaders for the instant suggestions shown on the Clean hub. */
class CleanRepository(private val db: AppDatabase) {
    private val dao: CleanDao = db.cleanDao()

    suspend fun suggestions(now: Long = System.currentTimeMillis(), rootPath: String): List<SuggestionSummary> {
        val oldCutoff = now - OLD_WHATSAPP_DAYS * DAY_MS
        val apkCutoff = now - LEFTOVER_APK_DAYS * DAY_MS
        return listOf(
            SuggestionSummary(SuggestionKind.LARGE_FILES, dao.largeFilesCount(LARGE_FILE_BYTES), dao.largeFilesBytes(LARGE_FILE_BYTES)),
            SuggestionSummary(SuggestionKind.OLD_WHATSAPP, dao.oldWhatsAppCount(oldCutoff), dao.oldWhatsAppBytes(oldCutoff)),
            SuggestionSummary(SuggestionKind.LEFTOVER_APKS, dao.leftoverApksCount(apkCutoff), dao.leftoverApksBytes(apkCutoff)),
            SuggestionSummary(SuggestionKind.THUMBNAIL_CACHES, dao.thumbnailCachesCount(), dao.thumbnailCachesBytes()),
            SuggestionSummary(SuggestionKind.EMPTY_FOLDERS, dao.emptyFoldersCount(rootPath), 0),
            SuggestionSummary(SuggestionKind.ZERO_BYTE, dao.zeroByteCount(), 0),
        )
    }

    suspend fun suggestionFiles(kind: SuggestionKind, now: Long, limit: Int = 1000): List<BrowseFileRow> {
        val oldCutoff = now - OLD_WHATSAPP_DAYS * DAY_MS
        val apkCutoff = now - LEFTOVER_APK_DAYS * DAY_MS
        return when (kind) {
            SuggestionKind.LARGE_FILES -> dao.largeFiles(LARGE_FILE_BYTES, limit)
            SuggestionKind.OLD_WHATSAPP -> dao.oldWhatsApp(oldCutoff, limit)
            SuggestionKind.LEFTOVER_APKS -> dao.leftoverApks(apkCutoff, limit)
            SuggestionKind.THUMBNAIL_CACHES -> dao.thumbnailCaches(limit)
            SuggestionKind.ZERO_BYTE -> dao.zeroByte(limit)
            SuggestionKind.EMPTY_FOLDERS -> emptyList()
        }
    }

    suspend fun emptyFolders(rootPath: String, limit: Int = 1000): List<EmptyFolderRow> =
        dao.emptyFolders(rootPath, limit)

    companion object {
        const val LARGE_FILE_BYTES = 100L * 1024 * 1024
        const val OLD_WHATSAPP_DAYS = 180L
        const val LEFTOVER_APK_DAYS = 30L
        private const val DAY_MS = 24L * 60 * 60 * 1000
    }
}
