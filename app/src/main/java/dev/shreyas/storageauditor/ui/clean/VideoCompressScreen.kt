package dev.shreyas.storageauditor.ui.clean

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.shreyas.storageauditor.core.SafePaths
import dev.shreyas.storageauditor.core.StorageRoots
import dev.shreyas.storageauditor.data.AppPreferences
import dev.shreyas.storageauditor.data.db.BrowseFileRow
import dev.shreyas.storageauditor.jobs.VideoPresets
import dev.shreyas.storageauditor.ui.browser.PreviewDialog
import dev.shreyas.storageauditor.ui.format.ByteFormat
import dev.shreyas.storageauditor.ui.format.CountFormat

@Composable
fun VideoCompressRoute(onBack: () -> Unit, onOpenSettings: () -> Unit, onOpenJob: () -> Unit) {
    val viewModel: VideoCompressViewModel = viewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.navigateToJob) {
        if (state.navigateToJob) {
            viewModel.consumeNavigateToJob()
            onOpenJob()
        }
    }
    VideoCompressScreen(
        state = state,
        onBack = onBack,
        onSetPreset = viewModel::setPreset,
        onToggle = viewModel::toggle,
        onSelectAll = viewModel::selectAll,
        onClearSelection = viewModel::clearSelection,
        onAskCompress = viewModel::askCompress,
        onDismissConfirm = viewModel::dismissConfirm,
        onConfirmCompress = viewModel::confirmCompress,
        onDismissSnackbar = viewModel::dismissSnackbar,
        onOpenSettings = onOpenSettings,
    )
}

@Composable
fun VideoCompressScreen(
    state: VideoCompressUiState,
    onBack: () -> Unit,
    onSetPreset: (dev.shreyas.storageauditor.jobs.VideoPreset) -> Unit,
    onToggle: (Long) -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onAskCompress: () -> Unit,
    onDismissConfirm: () -> Unit,
    onConfirmCompress: () -> Unit,
    onDismissSnackbar: (Long) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val context = LocalContext.current
    val prefs = remember { AppPreferences(context) }
    val root = remember { SafePaths.normalize(StorageRoots.primaryRoot()) }
    val retentionDays = remember { prefs.retentionDays }
    val outputFolder = prefs.defaultOutputFolder
    val snackbarHostState = remember { SnackbarHostState() }
    var previewFile by remember { mutableStateOf<BrowseFileRow?>(null) }

    LaunchedEffect(state.snackbar?.id) {
        val snackbar = state.snackbar ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(snackbar.message, withDismissAction = true, duration = SnackbarDuration.Short)
        onDismissSnackbar(snackbar.id)
    }

    Scaffold(
        containerColor = scheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (!state.loading && state.videos.isNotEmpty()) {
                SelectionActionBar(
                    summary = if (state.selectedCount == 0) "Nothing selected" else "${state.selectedCount} ${if (state.selectedCount == 1) "video" else "videos"} · ${ByteFormat.format(state.selectedBytes)}",
                    note = if (state.selectedCount == 0) {
                        "Pick a preset and tick the videos to compress."
                    } else {
                        "Estimated saving ${ByteFormat.format(state.estimatedSaving)}. Each result is verified and must get smaller."
                    },
                    actionLabel = if (state.selectedCount == 0) "Compress videos" else "Compress ${state.selectedCount} ${if (state.selectedCount == 1) "video" else "videos"}",
                    enabled = state.selectedCount > 0,
                    busy = state.busy,
                    destructive = false,
                    onAction = onAskCompress,
                )
            }
        },
    ) { innerPadding ->
        Column(Modifier.fillMaxSize().padding(innerPadding)) {
            Column(Modifier.statusBarsPadding()) {
                ScreenHeader(title = "Compress videos", onBack = onBack)
            }
            if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = scheme.primary, trackColor = scheme.surfaceVariant)
            LazyColumn(
                modifier = Modifier.fillMaxSize().displayCutoutPadding(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            ) {
                item(key = "explain") {
                    Column {
                        InfoCard(
                            "Videos are re-encoded to H.264 video with AAC audio. Each compressed copy is checked for length and readability and must be smaller than the original before the original moves to Trash. HDR videos are left as they are. Long videos can take a while — keep Trunk open while it works.",
                        )
                        Spacer(Modifier.height(10.dp))
                        DestinationRow(outputFolder = outputFolder, onOpenSettings = onOpenSettings)
                    }
                }
                item(key = "preset_title") {
                    Text(
                        "Choose a preset",
                        style = typography.titleLarge,
                        color = scheme.onBackground,
                        modifier = Modifier.padding(top = 20.dp, bottom = 8.dp),
                    )
                }
                item(key = "presets") {
                    Column(Modifier.fillMaxWidth().selectableGroup()) {
                        VideoPresets.ALL.forEach { preset ->
                            val selected = state.preset.id == preset.id
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = if (selected) scheme.primaryContainer.copy(alpha = 0.6f) else scheme.surface,
                                border = BorderStroke(1.dp, if (selected) scheme.primary.copy(alpha = 0.6f) else scheme.outline.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .selectable(selected = selected, enabled = !state.busy, role = Role.RadioButton, onClick = { onSetPreset(preset) }),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    RadioButton(selected = selected, onClick = null, enabled = !state.busy)
                                    Spacer(Modifier.width(6.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(preset.label, style = typography.titleMedium, color = scheme.onSurface)
                                        Text(preset.blurb, style = typography.bodySmall, color = scheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
                when {
                    state.loading -> item(key = "loading") {
                        Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = scheme.primary)
                        }
                    }
                    state.videos.isEmpty() -> item(key = "empty") {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = scheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        ) {
                            Column(Modifier.padding(18.dp)) {
                                Text("No videos large enough to compress", style = typography.titleMedium, color = scheme.onSurface)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "Videos of 5 MB or more appear here, largest first. Smaller clips rarely get meaningfully smaller.",
                                    style = typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    else -> {
                        item(key = "bulk") {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "${CountFormat.format(state.totalCount.toLong())} · ${ByteFormat.format(state.totalBytes)}",
                                        style = typography.titleMedium,
                                        color = scheme.onSurface,
                                    )
                                    if (state.totalCount > state.videos.size) {
                                        Text(
                                            "Showing the largest ${state.videos.size}",
                                            style = typography.bodySmall,
                                            color = scheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                TextButton(onClick = onSelectAll, enabled = !state.busy, contentPadding = PaddingValues(horizontal = 8.dp)) {
                                    Text("Select all shown", style = typography.labelLarge, color = scheme.primary)
                                }
                                TextButton(onClick = onClearSelection, enabled = state.selectedCount > 0 && !state.busy, contentPadding = PaddingValues(horizontal = 8.dp)) {
                                    Text("Clear", style = typography.labelLarge, color = scheme.primary)
                                }
                            }
                        }
                        items(state.videos, key = { "vid_${it.file.id}" }) { row ->
                            val estimated = VideoPresets.estimateSaved(row.file.size, row.durationMs, state.preset)
                            val badge = when {
                                row.hdr -> "HDR video — left as is"
                                !row.selectable -> "Couldn't read this video — skipped"
                                estimated > 0 -> "Est. save ${ByteFormat.format(estimated)} · ${state.preset.label}"
                                else -> "Probably won't get smaller with ${state.preset.label.lowercase()}"
                            }
                            PickFileRow(
                                file = row.file.toBrowserFile(),
                                selected = row.file.id in state.selectedIds,
                                onToggle = { onToggle(row.file.id) },
                                onPreview = { previewFile = row.file },
                                meta = if (row.readable) "${formatVideoDuration(row.durationMs)} · ${fileMeta(row.file, root)}" else fileMeta(row.file, root),
                                trailingBadge = badge,
                                enabled = row.selectable && !state.busy,
                            )
                        }
                    }
                }
            }
        }
    }

    val preview = previewFile
    if (preview != null) {
        val row = state.videos.firstOrNull { it.file.id == preview.id }
        val selected = preview.id in state.selectedIds
        PreviewDialog(
            file = preview.toBrowserFile(),
            actionLabel = when {
                row?.hdr == true -> "HDR video — skipped"
                row?.selectable != true -> "Can't compress this video"
                selected -> "Remove from compression"
                else -> "Include in compression"
            },
            actionEmphasized = !selected && row?.selectable == true,
            actionEnabled = row?.selectable == true,
            onAction = { onToggle(preview.id) },
            onDismiss = { previewFile = null },
        )
    }

    if (state.confirm) {
        val preset = state.preset
        AlertDialog(
            onDismissRequest = onDismissConfirm,
            shape = RoundedCornerShape(28.dp),
            containerColor = scheme.surface,
            titleContentColor = scheme.onSurface,
            textContentColor = scheme.onSurfaceVariant,
            title = {
                Text(
                    "Compress ${state.selectedCount} ${if (state.selectedCount == 1) "video" else "videos"} with ${preset.label}?",
                    style = typography.titleLarge,
                )
            },
            text = {
                Text(
                    buildString {
                        append("Compressed MP4 copies will be saved to Internal storage / $outputFolder/ and originals move to Trash after each copy verifies. ")
                        append("Originals stay restorable for $retentionDays days. HDR videos and anything that wouldn't get smaller are left untouched. ")
                        append("Estimated saving: ${ByteFormat.format(state.estimatedSaving)}. This can take a while for long clips.")
                    },
                    style = typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = onConfirmCompress,
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = scheme.primary, contentColor = scheme.onPrimary),
                ) {
                    Text("Start compressing", style = typography.labelLarge)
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

private fun formatVideoDuration(ms: Long): String {
    if (ms <= 0) return "0:00"
    val totalSeconds = ms / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return if (minutes >= 60) {
        val hours = minutes / 60
        "%d:%02d:%02d".format(hours, minutes % 60, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}
