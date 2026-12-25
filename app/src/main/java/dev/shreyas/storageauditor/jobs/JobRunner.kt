package dev.shreyas.storageauditor.jobs

import android.annotation.SuppressLint
import android.content.Context
import android.media.MediaScannerConnection
import dev.shreyas.storageauditor.archive.ArchiveManager
import dev.shreyas.storageauditor.archive.ArchiveSource
import dev.shreyas.storageauditor.archive.OutputFolders
import dev.shreyas.storageauditor.archive.PeriodBucket
import dev.shreyas.storageauditor.core.StorageRoots
import dev.shreyas.storageauditor.data.AppPreferences
import dev.shreyas.storageauditor.data.db.AppDatabase
import dev.shreyas.storageauditor.data.db.ArchiveEntity
import dev.shreyas.storageauditor.data.db.BrowseFileRow
import dev.shreyas.storageauditor.data.db.JobEntity
import dev.shreyas.storageauditor.data.db.JobItemEntity
import dev.shreyas.storageauditor.model.JobItemKind
import dev.shreyas.storageauditor.model.JobItemState
import dev.shreyas.storageauditor.model.JobState
import dev.shreyas.storageauditor.model.JobType
import dev.shreyas.storageauditor.model.PeriodGranularity
import dev.shreyas.storageauditor.model.TrashOrigin
import dev.shreyas.storageauditor.scan.AndroidStatProvider
import dev.shreyas.storageauditor.scan.ScanCoordinator
import dev.shreyas.storageauditor.trash.TrashManager
import dev.shreyas.storageauditor.ui.format.ByteFormat
import dev.shreyas.storageauditor.ui.sound.Sfx
import dev.shreyas.storageauditor.ui.sound.SoundFx
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.coroutineContext

data class PeriodPlan(val bucket: PeriodBucket, val fileCount: Int, val bytes: Long)

data class ActiveJob(
    val id: Long,
    val type: JobType,
    val title: String,
    val state: JobState = JobState.RUNNING,
    val done: Int = 0,
    val total: Int = 0,
    val currentName: String = "",
    val bytesBefore: Long = 0,
    val bytesAfter: Long = 0,
    /** 0..100 progress of the item being processed (video encoding reports live progress). */
    val itemProgress: Int = 0,
    val note: String? = null,
) {
    val saved: Long get() = (bytesBefore - bytesAfter).coerceAtLeast(0)
    val finished: Boolean get() = state != JobState.RUNNING && state != JobState.PLANNED
}

/**
 * Runs compression and period-archive jobs one at a time in an application-wide coroutine scope, so
 * progress survives screen navigation. Results and per-item outcomes are recorded in the jobs tables.
 *
 * shortcut: jobs run inside the app process; if Android kills Trunk mid-job, the job is marked
 * failed on next launch and already-finished items remain safe (originals are only trashed after
 * each verified output). Upgrade to a foreground service if multi-hour video batches are needed.
 */
class JobRunner private constructor(appContext: Context) {
    private val context: Context = appContext.applicationContext
    private val db = AppDatabase.get(context)
    private val prefs = AppPreferences(context)
    private val trash = TrashManager(context, db)
    private val root = OutputFolders.root()
    private val photoCompressor = PhotoCompressor(root)
    private val flacEncoder = FlacEncoder()
    private val videoCompressor = VideoCompressor(context, root)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _active = MutableStateFlow<ActiveJob?>(null)
    val active: StateFlow<ActiveJob?> = _active.asStateFlow()
    private var running: Job? = null

    val busy: Boolean get() = running?.isActive == true

    init {
        scope.launch {
            runCatching { db.jobDao().failStale(System.currentTimeMillis()) }
        }
    }

    fun cancel() {
        running?.cancel()
    }

    /** Clears the finished job summary once the user leaves the result screen. */
    fun dismiss() {
        if (!busy) _active.value = null
    }

    fun startPhotoCompression(rows: List<BrowseFileRow>): Long {
        val items = rows.map { row ->
            JobItemEntity(
                jobId = 0,
                kind = JobItemKind.FILE,
                fileId = row.id,
                srcPath = row.path,
                state = JobItemState.PENDING,
                bytesBefore = row.size,
                bytesAfter = row.size,
            )
        }
        return launch(JobType.COMPRESS_IMAGES, "Compressing photos", "webp", items) { item, _ ->
            val outputDir = OutputFolders.resolve(prefs, context.packageName)
                ?: return@launch ItemResult.Failed("Default output folder is not available")
            val source = File(item.srcPath)
            if (!source.isFile) return@launch ItemResult.Failed("File is no longer there")
            when (val result = photoCompressor.compress(source, outputDir)) {
                is ItemResult.Done -> finishCompressed(item, result)
                else -> result
            }
        }
    }

    fun startAudioCompression(rows: List<BrowseFileRow>): Long {
        val items = rows.map { row ->
            JobItemEntity(
                jobId = 0,
                kind = JobItemKind.FILE,
                fileId = row.id,
                srcPath = row.path,
                state = JobItemState.PENDING,
                bytesBefore = row.size,
                bytesAfter = row.size,
            )
        }
        return launch(JobType.COMPRESS_WAV_FLAC, "Compressing audio to FLAC", "flac", items) { item, _ ->
            val outputDir = OutputFolders.resolve(prefs, context.packageName)
                ?: return@launch ItemResult.Failed("Default output folder is not available")
            val source = File(item.srcPath)
            if (!source.isFile) return@launch ItemResult.Failed("File is no longer there")
            when (val result = flacEncoder.encode(source, outputDir, root)) {
                is ItemResult.Done -> finishCompressed(item, result)
                else -> result
            }
        }
    }

    fun startVideoCompression(rows: List<BrowseFileRow>, preset: VideoPreset): Long {
        val items = rows.map { row ->
            JobItemEntity(
                jobId = 0,
                kind = JobItemKind.FILE,
                fileId = row.id,
                srcPath = row.path,
                state = JobItemState.PENDING,
                bytesBefore = row.size,
                bytesAfter = row.size,
            )
        }
        return launch(JobType.TRANSCODE_VIDEOS, "Compressing videos", preset.id, items) { item, onProgress ->
            val source = File(item.srcPath)
            if (!source.isFile) return@launch ItemResult.Failed("File is no longer there")
            val probe = videoCompressor.probe(source)
                ?: return@launch ItemResult.Skipped("Couldn't read this video")
            when (val result = videoCompressor.compress(source, probe, preset, onProgress)) {
                is ItemResult.Done -> finishCompressed(item, result)
                else -> result
            }
        }
    }

    fun startPeriodArchive(
        plans: List<PeriodPlan>,
        granularity: PeriodGranularity,
        compressibleOnly: Boolean,
    ): Long {
        val items = plans.map { plan ->
            JobItemEntity(
                jobId = 0,
                kind = JobItemKind.FILE,
                srcPath = plan.bucket.label,
                state = JobItemState.PENDING,
                bytesBefore = plan.bytes,
                bytesAfter = plan.bytes,
                meta = plan.bucket.key,
            )
        }
        return launch(
            type = JobType.ARCHIVE,
            title = "Archiving by period",
            params = "${granularity.name}:$compressibleOnly",
            initialItems = items,
        ) { item, _ ->
            val bucket = plans.firstOrNull { it.bucket.key == item.meta }?.bucket
                ?: return@launch ItemResult.Failed("Period is no longer available")
            val outputDir = OutputFolders.resolve(prefs, context.packageName)
                ?: return@launch ItemResult.Failed("Default output folder is not available")
            val rows = db.cleanDao().filesInPeriod(bucket.startMs, bucket.endMs, compressibleOnly)
            if (rows.isEmpty()) return@launch ItemResult.Skipped("No files left in ${bucket.label}")
            val archiveManager = ArchiveManager(context, db, trash, prefs)
            val build = archiveManager.buildZip(outputDir, bucket.zipBaseName, rows.map { ArchiveSource(it.path, it.name) })
            val zip = build.file
                ?: return@launch ItemResult.Failed(build.errors.firstOrNull() ?: "Couldn't create the archive")
            trash.moveToTrash(build.sources.map { it.absolutePath }, TrashOrigin.ARCHIVE)
            val now = System.currentTimeMillis()
            runCatching {
                db.archiveDao().insert(
                    ArchiveEntity(
                        zipPath = zip.absolutePath,
                        sourceRoot = root.absolutePath,
                        periodStart = bucket.startMs,
                        periodEnd = bucket.endMs,
                        periodGranularity = granularity,
                        entryCount = build.sources.size,
                        sourceBytes = build.sourceBytes,
                        zipBytes = build.zipBytes,
                        createdAt = now,
                        jobId = item.jobId,
                        verified = true,
                    ),
                )
            }
            runCatching { MediaScannerConnection.scanFile(context, arrayOf(zip.absolutePath), null, null) }
            ItemResult.Done(zip.absolutePath, build.sourceBytes, build.zipBytes)
        }
    }

    /** Moves the verified original to Trash; if that fails the compressed copy is removed. */
    private suspend fun finishCompressed(item: JobItemEntity, result: ItemResult.Done): ItemResult {
        val trashOutcome = trash.moveToTrash(listOf(item.srcPath), TrashOrigin.REPLACE)
        if (trashOutcome.movedIds.isEmpty()) {
            runCatching { File(result.destPath).delete() }
            return ItemResult.Skipped(trashOutcome.errors.firstOrNull() ?: "The original couldn't move to Trash")
        }
        return ItemResult.Done(result.destPath, item.bytesBefore, result.bytesAfter)
    }

    private fun launch(
        type: JobType,
        title: String,
        params: String?,
        initialItems: List<JobItemEntity>,
        scanAfter: Boolean = true,
        onEach: suspend (JobItemEntity, (Int) -> Unit) -> ItemResult,
    ): Long {
        if (busy) return -1L
        val jobId = System.currentTimeMillis()
        val items = initialItems.map { it.copy(jobId = jobId) }
        val job = scope.launch {
            db.jobDao().insertJob(
                JobEntity(
                    id = jobId,
                    type = type,
                    state = JobState.RUNNING,
                    createdAt = jobId,
                    startedAt = jobId,
                    itemsTotal = items.size,
                    params = params,
                ),
            )
            db.jobDao().insertItems(items)
            val stored = db.jobDao().items(jobId)
            _active.value = ActiveJob(
                id = jobId,
                type = type,
                title = title,
                total = stored.size,
                currentName = stored.firstOrNull()?.srcPath?.substringAfterLast('/').orEmpty(),
            )
            var done = 0
            var skipped = 0
            var failed = 0
            var beforeSum = 0L
            var afterSum = 0L
            var cancelled = false
            try {
                stored.forEachIndexed { index, item ->
                    coroutineContext.ensureActive()
                    _active.update {
                        it?.copy(
                            done = index,
                            currentName = File(item.srcPath).name,
                            itemProgress = 0,
                            bytesBefore = beforeSum,
                            bytesAfter = afterSum,
                        )
                    }
                    val result = try {
                        onEach(item) { progress ->
                            _active.update { it?.copy(itemProgress = progress.coerceIn(0, 100)) }
                        }
                    } catch (cancelledItem: CancellationException) {
                        throw cancelledItem
                    } catch (error: Exception) {
                        ItemResult.Failed(error.message ?: "Couldn't process this item")
                    }
                    when (result) {
                        is ItemResult.Done -> {
                            done++
                            beforeSum += result.bytesBefore
                            afterSum += result.bytesAfter
                            runCatching {
                                db.jobDao().updateItem(
                                    item.copy(
                                        state = JobItemState.DONE,
                                        dstPath = result.destPath,
                                        bytesBefore = result.bytesBefore,
                                        bytesAfter = result.bytesAfter,
                                        error = null,
                                    ),
                                )
                            }
                        }
                        is ItemResult.Skipped -> {
                            skipped++
                            beforeSum += item.bytesBefore
                            afterSum += item.bytesBefore
                            runCatching {
                                db.jobDao().updateItem(
                                    item.copy(state = JobItemState.SKIPPED, bytesAfter = item.bytesBefore, error = result.reason),
                                )
                            }
                        }
                        is ItemResult.Failed -> {
                            failed++
                            beforeSum += item.bytesBefore
                            afterSum += item.bytesBefore
                            runCatching {
                                db.jobDao().updateItem(
                                    item.copy(state = JobItemState.FAILED, bytesAfter = item.bytesBefore, error = result.reason),
                                )
                            }
                        }
                    }
                    _active.update {
                        it?.copy(done = index + 1, itemProgress = 0, bytesBefore = beforeSum, bytesAfter = afterSum)
                    }
                }
            } catch (cancelledJob: CancellationException) {
                cancelled = true
            }
            withContext(NonCancellable) {
                val saved = (beforeSum - afterSum).coerceAtLeast(0)
                val finalState = if (cancelled) JobState.CANCELLED else JobState.DONE
                val note = buildString {
                    if (cancelled) append("Cancelled · ") else append("Saved ")
                    append(ByteFormat.format(saved))
                    if (skipped > 0) append(" · $skipped skipped")
                    if (failed > 0) append(" · $failed failed")
                }
                runCatching {
                    db.jobDao().updateJob(
                        JobEntity(
                            id = jobId,
                            type = type,
                            state = finalState,
                            createdAt = jobId,
                            startedAt = jobId,
                            finishedAt = System.currentTimeMillis(),
                            bytesBefore = beforeSum,
                            bytesAfter = afterSum,
                            itemsTotal = stored.size,
                            itemsDone = done,
                            params = params,
                            note = note,
                        ),
                    )
                }
                _active.update {
                    it?.copy(
                        state = finalState,
                        done = stored.size,
                        bytesBefore = beforeSum,
                        bytesAfter = afterSum,
                        itemProgress = 0,
                        currentName = "",
                        note = note,
                    )
                }
                runCatching { SoundFx.play(context, if (finalState == JobState.DONE) Sfx.DONE else Sfx.ERROR) }
                if (scanAfter && done > 0) {
                    val coordinator = ScanCoordinator(
                        db = db,
                        statProvider = AndroidStatProvider(),
                        root = StorageRoots.primaryRoot(),
                        appPackage = context.packageName,
                    )
                    runCatching { coordinator.scan() }
                }
            }
        }
        running = job
        return jobId
    }

    companion object {
        @SuppressLint("StaticFieldLeak") // holds only applicationContext, which outlives the process
        @Volatile
        private var instance: JobRunner? = null

        fun get(context: Context): JobRunner =
            instance ?: synchronized(this) {
                instance ?: JobRunner(context.applicationContext).also { instance = it }
            }
    }
}
