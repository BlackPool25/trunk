package dev.shreyas.storageauditor.ui.jobs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.shreyas.storageauditor.R
import dev.shreyas.storageauditor.data.AppPreferences
import dev.shreyas.storageauditor.data.db.AppDatabase
import dev.shreyas.storageauditor.data.db.JobEntity
import dev.shreyas.storageauditor.data.db.JobItemEntity
import dev.shreyas.storageauditor.jobs.ActiveJob
import dev.shreyas.storageauditor.jobs.JobRunner
import dev.shreyas.storageauditor.model.JobItemState
import dev.shreyas.storageauditor.model.JobState
import dev.shreyas.storageauditor.model.JobType
import dev.shreyas.storageauditor.ui.clean.ScreenHeader
import dev.shreyas.storageauditor.ui.format.ByteFormat
import dev.shreyas.storageauditor.ui.format.CountFormat
import dev.shreyas.storageauditor.ui.theme.MonoStyle
import dev.shreyas.storageauditor.ui.theme.rememberAnimatedFractions
import kotlinx.coroutines.flow.flowOf

@Composable
fun JobRoute(jobId: Long?, onDone: () -> Unit) {
    val app = LocalContext.current.applicationContext
    val runner = remember { JobRunner.get(app) }
    val db = remember { AppDatabase.get(app) }
    val active by runner.active.collectAsStateWithLifecycle()
    val targetId = jobId ?: active?.id
    val jobFlow = remember(targetId) {
        if (targetId == null) flowOf<JobEntity?>(null) else db.jobDao().observeJob(targetId)
    }
    val itemsFlow = remember(targetId) {
        if (targetId == null) flowOf<List<JobItemEntity>>(emptyList()) else db.jobDao().observeItems(targetId)
    }
    val job by jobFlow.collectAsStateWithLifecycle(initialValue = null)
    val items by itemsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val live = if (jobId == null) active?.takeIf { it.id == targetId } else null
    val retentionDays = remember { AppPreferences(app).retentionDays }
    JobScreen(
        job = job,
        items = items,
        live = live,
        retentionDays = retentionDays,
        onDone = {
            if (jobId == null) runner.dismiss()
            onDone()
        },
        onCancel = { runner.cancel() },
    )
}

@Composable
fun JobScreen(
    job: JobEntity?,
    items: List<JobItemEntity>,
    live: ActiveJob?,
    retentionDays: Int,
    onDone: () -> Unit,
    onCancel: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val state = live?.state ?: job?.state ?: JobState.PLANNED
    val type = job?.type ?: live?.type ?: JobType.COMPRESS_IMAGES
    val running = state == JobState.RUNNING || state == JobState.PLANNED || state == JobState.PAUSED
    val title = jobTypeTitle(type)

    Column(
        Modifier
            .fillMaxSize()
            .background(scheme.background)
            .statusBarsPadding(),
    ) {
        ScreenHeader(title = title, onBack = onDone)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
        ) {
            if (job == null && live == null) {
                Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                    Text("Preparing job…", style = typography.bodyMedium, color = scheme.onSurfaceVariant)
                }
                return@Column
            }

            if (running) {
                val done = live?.done ?: job?.itemsDone ?: 0
                val total = live?.total ?: job?.itemsTotal ?: 0
                val itemProgress = live?.itemProgress ?: 0
                val fraction = if (total > 0) ((done + itemProgress / 100f) / total).coerceIn(0f, 1f) else 0f
                val animated = rememberAnimatedFractions(listOf(fraction), 450).firstOrNull() ?: 0f
                val currentName = live?.currentName.orEmpty()
                val saved = ((live?.bytesBefore ?: 0L) - (live?.bytesAfter ?: 0L)).coerceAtLeast(0)

                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = scheme.surface,
                    border = BorderStroke(1.dp, scheme.outline.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(22.dp)) {
                        Text("Working…", style = typography.labelSmall, color = scheme.primary)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            if (total > 0) "$done of $total done" else "Getting ready",
                            style = typography.headlineMedium,
                            color = scheme.onSurface,
                        )
                        if (currentName.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                currentName + if (itemProgress in 1..99) " · $itemProgress%" else "",
                                style = typography.bodyMedium,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        LinearProgressIndicator(
                            progress = { animated },
                            modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)),
                            color = scheme.primary,
                            trackColor = scheme.surfaceVariant,
                        )
                        if (saved > 0) {
                            Spacer(Modifier.height(12.dp))
                            Text("Saved so far: ${ByteFormat.format(saved)}", style = MonoStyle, color = scheme.primary)
                        }
                        Spacer(Modifier.height(18.dp))
                        OutlinedButton(
                            onClick = onCancel,
                            shape = RoundedCornerShape(24.dp),
                            border = BorderStroke(1.dp, scheme.error.copy(alpha = 0.6f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = scheme.error),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                        ) {
                            Text("Cancel job", style = typography.labelLarge)
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "You can leave this screen — the job keeps running and the Clean tab shows its progress. Finished files stay; unchecked ones are left untouched. Originals are only moved to Trash after each verified copy is complete.",
                            style = typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                val saved = job?.let { (it.bytesBefore - it.bytesAfter).coerceAtLeast(0) } ?: (live?.saved ?: 0L)
                val finishedAt = job?.finishedAt
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = scheme.surface,
                    border = BorderStroke(1.dp, scheme.outline.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(22.dp)) {
                        Box(
                            modifier = Modifier.size(56.dp).clip(RoundedCornerShape(18.dp))
                                .background(if (state == JobState.DONE) scheme.primaryContainer else scheme.surfaceVariant),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(
                                    when (state) {
                                        JobState.DONE -> R.drawable.ic_check
                                        JobState.CANCELLED -> R.drawable.ic_close
                                        else -> R.drawable.ic_warning
                                    },
                                ),
                                contentDescription = null,
                                tint = if (state == JobState.DONE) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(
                            when (state) {
                                JobState.DONE -> jobDoneTitle(type)
                                JobState.CANCELLED -> "Job cancelled"
                                else -> "The job didn’t finish"
                            },
                            style = typography.headlineMedium,
                            color = scheme.onSurface,
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            if (saved > 0) "Saved ${ByteFormat.format(saved)}" else "No space saved this time",
                            style = typography.titleLarge,
                            color = if (saved > 0) scheme.primary else scheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            if (saved > 0) {
                                "Freed once you purge Trash — originals stay restorable there for $retentionDays days."
                            } else {
                                "Files that wouldn't get smaller, were unreadable or aren't supported are left exactly as they were."
                            },
                            style = typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(14.dp))
                        val done = items.count { it.state == JobItemState.DONE }.let { if (items.isEmpty()) (job?.itemsDone ?: 0) else it }
                        val skipped = items.count { it.state == JobItemState.SKIPPED }
                        val failed = items.count { it.state == JobItemState.FAILED }
                        Row(Modifier.fillMaxWidth()) {
                            StatColumn("Done", done, Modifier.weight(1f))
                            StatColumn("Skipped", skipped, Modifier.weight(1f))
                            StatColumn("Failed", failed, Modifier.weight(1f))
                            if (state == JobState.CANCELLED) {
                                StatColumn("Not started", items.count { it.state == JobItemState.PENDING }, Modifier.weight(1f))
                            }
                        }
                        if (job?.params == "webp" || job?.params == "flac" || job?.type == JobType.TRANSCODE_VIDEOS) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "Compressed copies are in Internal storage / ${AppPreferences(LocalContext.current).defaultOutputFolder}/. Browse them from Archives or any folder.",
                                style = typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                val notes = items.filter { it.state != JobItemState.DONE }.take(30)
                if (notes.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    Text("Skipped and failed files", style = typography.titleMedium, color = scheme.onSurface)
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = scheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            notes.forEachIndexed { index, item ->
                                if (index > 0) Spacer(Modifier.height(10.dp))
                                val label = when (item.state) {
                                    JobItemState.SKIPPED -> "Skipped"
                                    JobItemState.FAILED -> "Failed"
                                    JobItemState.PENDING -> "Not started"
                                    JobItemState.DONE -> "Done"
                                }
                                Text(
                                    "${item.srcPath.substringAfterLast('/')} · $label",
                                    style = typography.bodyMedium,
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    item.error ?: if (item.state == JobItemState.PENDING) "Stopped before this file" else "No details",
                                    style = typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                            if (items.count { it.state != JobItemState.DONE } > notes.size) {
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "${items.count { it.state != JobItemState.DONE } - notes.size} more not shown",
                                    style = typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = onDone,
                    shape = RoundedCornerShape(26.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = scheme.primary, contentColor = scheme.onPrimary),
                ) {
                    Text("Done", style = typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun StatColumn(label: String, value: Int, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Column(modifier) {
        Text(CountFormat.format(value.toLong()), style = typography.titleLarge, color = scheme.onSurface)
        Text(label, style = typography.bodySmall, color = scheme.onSurfaceVariant)
    }
}

fun jobTypeTitle(type: JobType): String = when (type) {
    JobType.COMPRESS_IMAGES -> "Compressing photos"
    JobType.COMPRESS_WAV_FLAC -> "Compressing audio to FLAC"
    JobType.TRANSCODE_VIDEOS -> "Compressing videos"
    JobType.ARCHIVE -> "Archiving by period"
    JobType.EXTRACT_ARCHIVE -> "Extracting archive"
    JobType.PURGE_TRASH -> "Emptying Trash"
    JobType.PURGE_VERIFIED -> "Purging originals"
    JobType.DELETE -> "Moving to Trash"
}

fun jobDoneTitle(type: JobType): String = when (type) {
    JobType.COMPRESS_IMAGES, JobType.COMPRESS_WAV_FLAC, JobType.TRANSCODE_VIDEOS -> "Compression finished"
    JobType.ARCHIVE -> "Archives created"
    JobType.EXTRACT_ARCHIVE -> "Extraction finished"
    else -> "Job finished"
}
