package dev.shreyas.storageauditor.ui.archives

import android.app.Application
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.shreyas.storageauditor.R
import dev.shreyas.storageauditor.archive.ArchiveManager
import dev.shreyas.storageauditor.core.SafePaths
import dev.shreyas.storageauditor.core.StorageRoots
import dev.shreyas.storageauditor.data.AppPreferences
import dev.shreyas.storageauditor.data.db.ArchiveEntity
import dev.shreyas.storageauditor.ui.clean.DestinationRow
import dev.shreyas.storageauditor.ui.clean.ScreenHeader
import dev.shreyas.storageauditor.ui.clean.SelectionActionBar
import dev.shreyas.storageauditor.ui.clean.TrunkCheckbox
import dev.shreyas.storageauditor.ui.format.ByteFormat
import dev.shreyas.storageauditor.ui.format.CountFormat
import dev.shreyas.storageauditor.ui.theme.MonoStyle
import dev.shreyas.storageauditor.ui.theme.rememberAnimatedFractions
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ArchivesRoute(onBack: () -> Unit, onOpenArchive: (String) -> Unit) {
    val app = LocalContext.current.applicationContext as Application
    val viewModel: ArchivesViewModel = viewModel()
    val archives by viewModel.archives.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val confirm by viewModel.confirm.collectAsStateWithLifecycle()
    val snackbar by viewModel.snackbar.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val retentionDays = remember { AppPreferences(context).retentionDays }
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(snackbar?.id) {
        val current = snackbar ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(current.message, withDismissAction = true, duration = SnackbarDuration.Short)
        viewModel.dismissSnackbar(current.id)
    }
    ArchivesScreen(
        archives = archives,
        busy = busy,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        onBack = onBack,
        onOpen = onOpenArchive,
        onAskDelete = viewModel::askDelete,
    )
    val pending = confirm
    if (pending != null) {
        ArchiveDeleteDialog(
            name = pending.zipPath.substringAfterLast('/'),
            retentionDays = retentionDays,
            onDismiss = viewModel::dismissConfirm,
            onConfirm = viewModel::confirmDelete,
        )
    }
}

@Composable
fun ArchivesScreen(
    archives: List<ArchiveEntity>,
    busy: Boolean,
    snackbarHost: @Composable () -> Unit,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onAskDelete: (ArchiveEntity) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val context = LocalContext.current
    val root = remember { SafePaths.normalize(StorageRoots.primaryRoot()) }
    Scaffold(
        containerColor = scheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = snackbarHost,
    ) { innerPadding ->
        Column(Modifier.fillMaxSize().padding(innerPadding)) {
            Column(Modifier.statusBarsPadding()) {
                ScreenHeader(
                    title = "Archives",
                    onBack = onBack,
                    subtitle = if (archives.isNotEmpty()) "${archives.size} ${if (archives.size == 1) "archive" else "archives"}" else null,
                )
            }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = scheme.primary, trackColor = scheme.surfaceVariant)
            LazyColumn(
                modifier = Modifier.fillMaxSize().displayCutoutPadding(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            ) {
                if (archives.isEmpty()) {
                    item(key = "empty") {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = scheme.surface,
                            border = BorderStroke(1.dp, scheme.outline.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    modifier = Modifier.size(64.dp).clip(RoundedCornerShape(22.dp)).background(scheme.secondaryContainer),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(painterResource(R.drawable.ic_archive), contentDescription = null, tint = scheme.onSecondaryContainer, modifier = Modifier.size(30.dp))
                                }
                                Spacer(Modifier.height(14.dp))
                                Text("No archives yet", style = typography.titleLarge, color = scheme.onSurface)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "ZIPs you create appear here. Open a file basket and choose Archive, or use Archive by period on the Clean tab.",
                                    style = typography.bodyMedium,
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    return@LazyColumn
                }
                item(key = "summary") {
                    val sourceBytes = archives.sumOf { it.sourceBytes }
                    val zipBytes = archives.sumOf { it.zipBytes }
                    val saved = (sourceBytes - zipBytes).coerceAtLeast(0)
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = scheme.surface,
                        border = BorderStroke(1.dp, scheme.outline.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(18.dp)) {
                            Text("ARCHIVED", style = typography.labelSmall, color = scheme.onSurfaceVariant)
                            Spacer(Modifier.height(4.dp))
                            Text(ByteFormat.format(sourceBytes), style = typography.headlineMedium, color = scheme.onSurface)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                "${archives.size} ${if (archives.size == 1) "ZIP takes" else "ZIPs take"} ${ByteFormat.format(zipBytes)} · ${ByteFormat.format(saved)} smaller than the originals",
                                style = typography.bodySmall,
                                color = scheme.primary,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Tap an archive to see what’s inside, extract files, or move it to Trash. Originals that were archived are in Trash — restorable from History.",
                                style = typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                items(archives, key = { "arc_${it.id}" }) { archive ->
                    ArchiveRow(
                        archive = archive,
                        root = root,
                        onClick = { onOpen(archive.zipPath) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ArchiveRow(archive: ArchiveEntity, root: String, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val name = archive.zipPath.substringAfterLast('/')
    val parent = archive.zipPath.substringBeforeLast('/', "")
    val location = if (parent.isEmpty()) "Internal storage" else {
        runCatching { SafePaths.relativeTo(parent, root) }.getOrDefault(parent).ifEmpty { "Internal storage" }
    }
    val saved = (archive.sourceBytes - archive.zipBytes).coerceAtLeast(0)
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outline.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(22.dp)).clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(scheme.secondaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(R.drawable.ic_archive), contentDescription = null, tint = scheme.onSecondaryContainer, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(name, style = typography.titleMedium, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${CountFormat.files(archive.entryCount.toLong())} · ${ByteFormat.format(archive.zipBytes)}" +
                        (if (saved > 0) " · saved ${ByteFormat.format(saved)}" else ""),
                    style = typography.bodySmall,
                    color = scheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${dateLabel(archive.createdAt)} · in $location",
                    style = typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
fun ArchiveDetailRoute(zipPath: String, onBack: () -> Unit, onOpenSettings: () -> Unit) {
    val app = LocalContext.current.applicationContext as Application
    val viewModel: ArchiveDetailViewModel = viewModel(
        key = "archive_$zipPath",
        factory = remember(zipPath, app) { ArchiveDetailViewModelFactory(app, zipPath) },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val prefs = remember { AppPreferences(context) }
    val retentionDays = remember { prefs.retentionDays }
    val outputFolder = prefs.defaultOutputFolder
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.snackbar?.id) {
        val snackbar = state.snackbar ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(snackbar.message, withDismissAction = true, duration = SnackbarDuration.Long)
        viewModel.dismissSnackbar(snackbar.id)
    }
    LaunchedEffect(state.navigateBack) {
        if (state.navigateBack) {
            viewModel.consumeNavigateBack()
            onBack()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (!state.loading && state.entries.isNotEmpty()) {
                SelectionActionBar(
                    summary = if (state.selectedNames.isEmpty()) "No entries selected" else "${state.selectedNames.size} ${if (state.selectedNames.size == 1) "entry" else "entries"} · ${ByteFormat.format(state.selectedBytes)} uncompressed",
                    note = if (state.selectedNames.isEmpty()) "Tick entries to extract them." else "Extracted files keep their paths inside ${zipPath.substringAfterLast('/').removeSuffix(".zip")}/.",
                    actionLabel = if (state.selectedNames.isEmpty()) "Extract selected" else "Extract ${state.selectedNames.size} selected",
                    enabled = state.selectedNames.isNotEmpty(),
                    busy = state.busy,
                    destructive = false,
                    onAction = { viewModel.extract(all = false) },
                )
            }
        },
    ) { innerPadding ->
        Column(Modifier.fillMaxSize().padding(innerPadding)) {
            Column(Modifier.statusBarsPadding()) {
                ScreenHeader(
                    title = zipPath.substringAfterLast('/'),
                    onBack = onBack,
                    subtitle = if (state.archive != null) {
                        "${CountFormat.files((state.archive?.entryCount ?: 0).toLong())} · ${ByteFormat.format(state.archive?.zipBytes ?: 0)}"
                    } else null,
                )
            }
            if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primary, trackColor = MaterialTheme.colorScheme.surfaceVariant)
            LazyColumn(
                modifier = Modifier.fillMaxSize().displayCutoutPadding(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            ) {
                item(key = "dest") {
                    Column {
                        val archive = state.archive
                        if (archive != null) {
                            val saved = (archive.sourceBytes - archive.zipBytes).coerceAtLeast(0)
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(painterResource(R.drawable.ic_shield), contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            "Verified ZIP · created ${dateLabel(archive.createdAt)}",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            "${ByteFormat.format(archive.sourceBytes)} of files → ${ByteFormat.format(archive.zipBytes)}" + if (saved > 0) " · saved ${ByteFormat.format(saved)}" else "",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                        }
                        DestinationRow(outputFolder = outputFolder, onOpenSettings = onOpenSettings)
                    }
                }
                when {
                    state.loading -> item(key = "loading") {
                        Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    state.entries.isEmpty() -> item(key = "empty") {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        ) {
                            Column(Modifier.padding(18.dp)) {
                                Text("This archive can’t be read", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "It may have been moved, deleted or changed outside Trunk. Move it to Trash to clear this record.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    else -> {
                        item(key = "bulk") {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "${state.entries.size} ${if (state.entries.size == 1) "entry" else "entries"} · ${ByteFormat.format(state.totalBytes)} uncompressed",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text("Tick what to extract", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                TextButton(onClick = viewModel::selectAll, enabled = !state.busy, contentPadding = PaddingValues(horizontal = 8.dp)) {
                                    Text("Select all", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                }
                                TextButton(onClick = viewModel::clearSelection, enabled = state.selectedNames.isNotEmpty() && !state.busy, contentPadding = PaddingValues(horizontal = 8.dp)) {
                                    Text("Clear", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                        items(state.entries, key = { "entry_${it.name}" }) { entry ->
                            val selected = entry.name in state.selectedNames
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surface)
                                    .clickable(enabled = !state.busy, onClickLabel = if (selected) "Deselect ${entry.name}" else "Select ${entry.name}") { viewModel.toggle(entry.name) }
                                    .padding(start = 14.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(entry.name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${ByteFormat.format(entry.size)} · ${ByteFormat.format(entry.compressedSize)} zipped",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                TrunkCheckbox(
                                    checked = selected,
                                    onCheckedChange = { viewModel.toggle(entry.name) },
                                    contentDescription = if (selected) "Deselect ${entry.name}" else "Select ${entry.name}",
                                    enabled = !state.busy,
                                )
                            }
                        }
                        item(key = "extract_all") {
                            Column {
                                Spacer(Modifier.height(16.dp))
                                OutlinedButton(
                                    onClick = { viewModel.extract(all = true) },
                                    enabled = !state.busy,
                                    shape = RoundedCornerShape(24.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                                ) {
                                    Text("Extract whole archive", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                                }
                                Spacer(Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = viewModel::askDelete,
                                    enabled = !state.busy,
                                    shape = RoundedCornerShape(24.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                                ) {
                                    Icon(painterResource(R.drawable.ic_delete), contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Move archive to Trash", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (state.confirmDelete) {
        ArchiveDeleteDialog(
            name = zipPath.substringAfterLast('/'),
            retentionDays = retentionDays,
            onDismiss = viewModel::dismissDelete,
            onConfirm = viewModel::confirmDeleteArchive,
        )
    }
}

@Composable
private fun ArchiveDeleteDialog(name: String, retentionDays: Int, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = scheme.surface,
        titleContentColor = scheme.onSurface,
        textContentColor = scheme.onSurfaceVariant,
        title = { Text("Move archive to Trash?", style = typography.titleLarge) },
        text = {
            Text(
                "$name moves to Trash and its record leaves Archives. Files already extracted from it stay where they are. It stays restorable in History for $retentionDays days.",
                style = typography.bodyMedium,
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(containerColor = scheme.error, contentColor = scheme.onError),
            ) {
                Text("Move to Trash", style = typography.labelLarge)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", style = typography.labelLarge, color = scheme.primary)
            }
        },
    )
}

private fun dateLabel(ms: Long): String =
    SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(ms))
