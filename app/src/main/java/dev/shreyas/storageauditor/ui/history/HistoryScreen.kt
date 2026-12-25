package dev.shreyas.storageauditor.ui.history

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.shreyas.storageauditor.R
import dev.shreyas.storageauditor.data.db.ArchiveEntity
import dev.shreyas.storageauditor.data.db.JobEntity
import dev.shreyas.storageauditor.model.JobState
import dev.shreyas.storageauditor.model.TrashKind
import dev.shreyas.storageauditor.ui.format.ByteFormat
import dev.shreyas.storageauditor.ui.format.CountFormat
import dev.shreyas.storageauditor.ui.format.TimeFormat
import dev.shreyas.storageauditor.ui.jobs.jobTypeTitle
import dev.shreyas.storageauditor.ui.theme.GroveSectionTitle
import dev.shreyas.storageauditor.ui.theme.LocalGroveAccent
import dev.shreyas.storageauditor.ui.theme.MonoStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryRoute(
    onOpenArchives: () -> Unit = {},
    onOpenArchive: (String) -> Unit = {},
    onOpenJob: (Long) -> Unit = {},
    viewModel: HistoryViewModel = viewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    HistoryScreen(
        state = state,
        onRestore = viewModel::restore,
        onAskPurge = viewModel::askPurge,
        onAskEmptyTrash = viewModel::askEmptyTrash,
        onDismissConfirm = viewModel::dismissConfirm,
        onConfirmAction = viewModel::confirmAction,
        onDismissSnackbar = viewModel::dismissSnackbar,
        onOpenArchives = onOpenArchives,
        onOpenArchive = onOpenArchive,
        onOpenJob = onOpenJob,
    )
}

@Composable
fun HistoryScreen(
    state: HistoryUiState,
    onRestore: (TrashUiItem) -> Unit,
    onAskPurge: (TrashUiItem) -> Unit,
    onAskEmptyTrash: () -> Unit,
    onDismissConfirm: () -> Unit,
    onConfirmAction: () -> Unit,
    onDismissSnackbar: (Long) -> Unit,
    onOpenArchives: () -> Unit = {},
    onOpenArchive: (String) -> Unit = {},
    onOpenJob: (Long) -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.snackbar?.id) {
        val snackbar = state.snackbar ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(snackbar.message, withDismissAction = true)
        onDismissSnackbar(snackbar.id)
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().statusBarsPadding().displayCutoutPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        ) {
            item(key = "header") {
                Column {
                    Text("History", style = typography.headlineMedium, color = scheme.onBackground)
                    Text("Trash, reclaimed space, archives and jobs", style = typography.bodyMedium, color = scheme.onSurfaceVariant)
                    Spacer(Modifier.height(16.dp))
                }
            }
            item(key = "summary") { SummaryCard(state = state, onAskEmptyTrash = onAskEmptyTrash) }
            if (state.busy) {
                item(key = "busy") {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        color = scheme.primary,
                        trackColor = scheme.surfaceVariant,
                    )
                }
            }
            item(key = "trash_title") { SectionHeading("In Trash") }
            if (state.trash.isEmpty()) {
                item(key = "trash_empty") {
                    HintCard(
                        title = "Trash is empty",
                        body = "Files you move to Trash appear here. They can be restored for ${state.retentionDays} days; space is freed when you purge them.",
                    )
                }
            } else {
                items(state.trash, key = { "trash_${it.id}" }) { item ->
                    TrashRow(
                        item = item,
                        enabled = !state.busy,
                        onRestore = { onRestore(item) },
                        onPurge = { onAskPurge(item) },
                    )
                }
            }
            item(key = "archives_title") { SectionHeading("Archives") }
            if (state.archives.isEmpty()) {
                item(key = "archives_empty") {
                    HintCard(
                        title = "No archives yet",
                        body = "ZIPs you create from the Basket or with Archive by period on the Clean tab appear here to review, extract or delete.",
                    )
                }
            } else {
                items(state.archives.take(3), key = { "archive_${it.id}" }) { archive ->
                    ArchiveHistoryRow(archive = archive, onClick = { onOpenArchive(archive.zipPath) })
                }
                item(key = "archives_all") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = onOpenArchives) {
                            Text(
                                if (state.archives.size > 3) "View all ${state.archives.size} archives" else "Open Archives",
                                style = typography.labelLarge,
                                color = scheme.primary,
                            )
                        }
                    }
                }
            }
            item(key = "jobs_title") { SectionHeading("Recent jobs") }
            if (state.jobs.isEmpty()) {
                item(key = "jobs_empty") {
                    HintCard(
                        title = "No jobs yet",
                        body = "Compression and period-archive jobs appear here with how much they saved and whether any files were skipped.",
                    )
                }
            } else {
                items(state.jobs, key = { "job_${it.id}" }) { job ->
                    JobHistoryRow(job = job, onClick = { onOpenJob(job.id) })
                }
            }
            if (state.scans.isNotEmpty()) {
                item(key = "scans_title") { SectionHeading("Recent scans") }
                items(state.scans, key = { "scan_${it.id}" }) { scan -> ScanRow(scan) }
            }
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp),
        )
    }

    val prompt = state.confirm
    if (prompt != null) {
        AlertDialog(
            onDismissRequest = onDismissConfirm,
            shape = RoundedCornerShape(28.dp),
            containerColor = scheme.surface,
            titleContentColor = scheme.onSurface,
            textContentColor = scheme.onSurfaceVariant,
            title = { Text(prompt.title, style = typography.titleLarge) },
            text = { Text(prompt.body, style = typography.bodyMedium) },
            confirmButton = {
                Button(
                    onClick = onConfirmAction,
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = scheme.error, contentColor = scheme.onError),
                ) {
                    Text(prompt.confirmLabel, style = typography.labelLarge)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissConfirm) {
                    Text("Cancel", style = typography.labelLarge, color = scheme.primary)
                }
            },
        )
    }
}

@Composable
private fun HintCard(title: String, body: String) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = scheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = typography.titleMedium, color = scheme.onSurface)
            Spacer(Modifier.height(4.dp))
            Text(body, style = typography.bodySmall, color = scheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SummaryCard(state: HistoryUiState, onAskEmptyTrash: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(22.dp)) {
            Text(
                "RECLAIMED",
                style = typography.labelSmall.copy(letterSpacing = 0.12.em, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
                color = LocalGroveAccent.current,
            )
            Spacer(Modifier.height(4.dp))
            Text(ByteFormat.format(state.freed), style = typography.headlineMedium, color = scheme.primary)
            Spacer(Modifier.height(4.dp))
            Text(
                "Freed by purging Trash. Space held in Trash counts only after you purge it.",
                style = typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "${ByteFormat.format(state.trashBytes)} in Trash",
                        style = typography.titleMedium,
                        color = scheme.onSurface,
                    )
                    Text(
                        if (state.trash.isEmpty()) {
                            "No items waiting"
                        } else {
                            "${CountFormat.files(state.trash.size.toLong())} · restorable for ${state.retentionDays} days"
                        },
                        style = typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                if (state.trash.isNotEmpty()) {
                    TextButton(onClick = onAskEmptyTrash, enabled = !state.busy) {
                        Text("Empty Trash", style = typography.labelLarge, color = scheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeading(text: String) {
    GroveSectionTitle(
        text = text,
        accent = MaterialTheme.colorScheme.tertiary,
        modifier = Modifier.padding(top = 20.dp, bottom = 8.dp),
    )
}

@Composable
private fun ArchiveHistoryRow(archive: ArchiveEntity, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(20.dp)).clickable(onClick = onClick),
    ) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(scheme.secondaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(R.drawable.ic_archive), contentDescription = null, tint = scheme.onSecondaryContainer, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    archive.zipPath.substringAfterLast('/'),
                    style = typography.titleMedium,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${CountFormat.files(archive.entryCount.toLong())} · ${ByteFormat.format(archive.zipBytes)} · ${date(archive.createdAt)}",
                    style = typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun JobHistoryRow(job: JobEntity, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(jobTypeTitle(job.type), style = typography.titleMedium, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                buildString {
                    val whenMs = job.finishedAt ?: job.createdAt
                    append(date(whenMs))
                    append(" · ")
                    append(job.note ?: "${job.itemsDone} of ${job.itemsTotal} done")
                },
                style = typography.bodySmall,
                color = if (job.state == JobState.DONE) scheme.onSurfaceVariant else scheme.error,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun TrashRow(item: TrashUiItem, enabled: Boolean, onRestore: () -> Unit, onPurge: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(scheme.secondaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painterResource(if (item.kind == TrashKind.FOLDER) R.drawable.ic_folder else R.drawable.ic_other),
                        contentDescription = null,
                        tint = scheme.onSecondaryContainer,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.name, style = typography.titleMedium, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "From ${item.location}",
                        style = typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "Deleted ${date(item.deletedAt)} · expires ${date(item.expiresAt)}",
                        style = typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(ByteFormat.format(item.size), style = MonoStyle, color = scheme.onSurface, maxLines = 1)
            }
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onRestore, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(painterResource(R.drawable.ic_restore), contentDescription = null, modifier = Modifier.size(18.dp), tint = scheme.primary)
                    Spacer(Modifier.width(6.dp))
                    Text("Restore", style = typography.labelLarge, color = scheme.primary)
                }
                TextButton(onClick = onPurge, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Purge", style = typography.labelLarge, color = scheme.error)
                }
                IconButton(onClick = onPurge, enabled = enabled) {
                    Icon(
                        painterResource(R.drawable.ic_delete),
                        contentDescription = "Purge ${item.name} permanently",
                        tint = scheme.error,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ScanRow(scan: ScanHistoryItem) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                "${CountFormat.files(scan.files.toLong())} · ${TimeFormat.duration(scan.durationMs)}",
                style = typography.bodyMedium,
                color = scheme.onSurface,
            )
            Text(
                "${CountFormat.folders(scan.dirs.toLong())} · ${TimeFormat.relative((System.currentTimeMillis() - scan.finishedAt).coerceAtLeast(0))}",
                style = typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}

private fun date(ms: Long): String =
    SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(ms))
