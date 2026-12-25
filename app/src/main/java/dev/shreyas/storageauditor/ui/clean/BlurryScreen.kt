package dev.shreyas.storageauditor.ui.clean

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.shreyas.storageauditor.clean.BlurLevel
import dev.shreyas.storageauditor.clean.BlurryPhoto
import dev.shreyas.storageauditor.clean.PhotoQuality
import dev.shreyas.storageauditor.core.SafePaths
import dev.shreyas.storageauditor.core.StorageRoots
import dev.shreyas.storageauditor.data.AppPreferences
import dev.shreyas.storageauditor.data.db.BrowseFileRow
import dev.shreyas.storageauditor.ui.browser.PreviewDialog
import dev.shreyas.storageauditor.ui.format.ByteFormat
import dev.shreyas.storageauditor.ui.format.CountFormat
import kotlin.math.roundToInt

@Composable
fun BlurryRoute(onBack: () -> Unit) {
    val viewModel: BlurryViewModel = viewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    BlurryScreen(
        state = state,
        onBack = onBack,
        onToggle = viewModel::toggle,
        onSelectAll = viewModel::selectAllShown,
        onClearSelection = viewModel::clearSelection,
        onAskTrash = viewModel::askTrash,
        onDismissConfirm = viewModel::dismissConfirm,
        onConfirmTrash = viewModel::confirmTrash,
        onUndo = viewModel::undo,
        onDismissSnackbar = viewModel::dismissSnackbar,
    )
}

@Composable
fun BlurryScreen(
    state: BlurryUiState,
    onBack: () -> Unit,
    onToggle: (Long) -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onAskTrash: () -> Unit,
    onDismissConfirm: () -> Unit,
    onConfirmTrash: () -> Unit,
    onUndo: () -> Unit,
    onDismissSnackbar: (Long) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val context = LocalContext.current
    val root = remember { SafePaths.normalize(StorageRoots.primaryRoot()) }
    val retentionDays = remember { AppPreferences(context).retentionDays }
    val snackbarHostState = remember { SnackbarHostState() }
    var previewPhoto by remember { mutableStateOf<BlurryPhoto?>(null) }

    LaunchedEffect(state.snackbar?.id) {
        val snackbar = state.snackbar ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = snackbar.message,
            actionLabel = if (snackbar.canUndo) "Undo" else null,
            withDismissAction = true,
            duration = if (snackbar.canUndo) SnackbarDuration.Long else SnackbarDuration.Short,
        )
        if (result == SnackbarResult.ActionPerformed) onUndo()
        onDismissSnackbar(snackbar.id)
    }

    Scaffold(
        containerColor = scheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (!state.loading && state.photos.isNotEmpty()) {
                SelectionActionBar(
                    summary = if (state.selectedCount == 0) {
                        "Nothing selected"
                    } else {
                        "${state.selectedCount} ${if (state.selectedCount == 1) "photo" else "photos"} selected · ${ByteFormat.format(state.selectedBytes)}"
                    },
                    note = if (state.selectedCount == 0) {
                        "Tick the photos you want to move to Trash. Tap a photo to preview it first."
                    } else {
                        "Only the ticked photos move to Trash; unticked soft ones stay."
                    },
                    actionLabel = if (state.selectedCount == 0) "Move to Trash" else "Move ${state.selectedCount} to Trash",
                    enabled = state.selectedCount > 0,
                    busy = state.busy,
                    onAction = onAskTrash,
                )
            }
        },
    ) { innerPadding ->
        Column(Modifier.fillMaxSize().padding(innerPadding)) {
            Column(Modifier.statusBarsPadding()) {
                ScreenHeader(
                    title = "Blurry photos",
                    onBack = onBack,
                    subtitle = if (state.photos.isNotEmpty()) {
                        "${state.veryBlurry.size} very blurry · ${state.softCount} soft"
                    } else null,
                )
            }
            if (state.busy) {
                LinearProgressIndicator(Modifier.fillMaxWidth(), color = scheme.primary, trackColor = scheme.surfaceVariant)
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize().displayCutoutPadding(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            ) {
                item(key = "explain") {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = scheme.surface,
                        border = BorderStroke(1.dp, scheme.outline.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(18.dp)) {
                            Text(
                                "Photos whose sharpness score is low, blurriest first. Focus is measured where detail should be sharp — the clearest tiles plus overall edge strength at a fixed size — so a softly blurred background doesn’t count against a portrait. Lighting and resolution are rated too. Screenshots, tiny images and low-contrast scenes are skipped.",
                                style = typography.bodyMedium,
                                color = scheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Very blurry photos are ticked for you (unless changed in the last ${state.recentGuardDays} days); soft ones are left unticked. Scores are guidance, not a verdict — preview before removing.",
                                style = typography.bodySmall,
                                color = scheme.primary,
                            )
                        }
                    }
                }
                when {
                    state.loading -> item(key = "loading") {
                        Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = scheme.primary)
                        }
                    }
                    state.photos.isEmpty() -> item(key = "empty") {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = scheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
                        ) {
                            Column(Modifier.padding(20.dp)) {
                                Text("No blurry photos found", style = typography.titleLarge, color = scheme.onSurface)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "No photos scored as very blurry or soft. Run the check on the Clean tab again after adding new photos.",
                                    style = typography.bodyMedium,
                                    color = scheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(14.dp))
                                Button(
                                    onClick = onBack,
                                    shape = RoundedCornerShape(26.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = scheme.primary, contentColor = scheme.onPrimary),
                                ) {
                                    Text("Back to Clean", style = typography.labelLarge)
                                }
                            }
                        }
                    }
                    else -> {
                        item(key = "bulk") {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "${CountFormat.format(state.photos.size.toLong())} photos · ${ByteFormat.format(state.photos.sumOf { it.file.alloc })}",
                                        style = typography.titleMedium,
                                        color = scheme.onSurface,
                                    )
                                    Text(
                                        "${state.veryBlurry.size} very blurry · ${ByteFormat.format(state.veryBlurryBytes)}",
                                        style = typography.bodySmall,
                                        color = scheme.onSurfaceVariant,
                                    )
                                }
                                TextButton(onClick = onSelectAll, enabled = !state.busy, contentPadding = PaddingValues(horizontal = 8.dp)) {
                                    Text("Select all shown", style = typography.labelLarge, color = scheme.primary)
                                }
                                TextButton(onClick = onClearSelection, enabled = state.selectedCount > 0 && !state.busy, contentPadding = PaddingValues(horizontal = 8.dp)) {
                                    Text("Clear", style = typography.labelLarge, color = scheme.primary)
                                }
                            }
                        }
                        items(state.photos, key = { "blur_${it.file.id}" }) { photo ->
                            val recent = state.recentCutoff > 0 && photo.file.mtime >= state.recentCutoff
                            val selected = photo.file.id in state.selectedIds
                            PickFileRow(
                                file = photo.file.toBrowserFile(),
                                selected = selected,
                                onToggle = { onToggle(photo.file.id) },
                                onPreview = { previewPhoto = photo },
                                meta = fileMeta(photo.file, root),
                                trailingBadge = buildString {
                                    append(photo.blur.label)
                                    append(" · sharpness ${(photo.focus * 100).roundToInt()}%")
                                    append(" · ${PhotoQuality.lightingLabel(photo.exposure).lowercase()}")
                                    if (recent && !selected) append(" · recent, left unticked")
                                },
                                enabled = !state.busy,
                            )
                        }
                    }
                }
            }
        }
    }

    val preview = previewPhoto
    if (preview != null) {
        val selected = preview.file.id in state.selectedIds
        PreviewDialog(
            file = preview.file.toBrowserFile(),
            actionLabel = if (selected) "Remove from selection" else "Select for cleanup",
            actionEmphasized = !selected,
            onAction = { onToggle(preview.file.id) },
            onDismiss = { previewPhoto = null },
            extraDetails = listOf(
                "Sharpness" to "${(preview.focus * 100).roundToInt()}% · ${PhotoQuality.blurLabelText(preview.blur)}",
                "Lighting" to "${PhotoQuality.lightingLabel(preview.exposure)} (${(preview.exposure * 100).roundToInt()}%)",
                "Quality score" to "${preview.quality.roundToInt()}/100 · ${PhotoQuality.qualityLabel(preview.quality)}",
            ),
        )
    }
    if (state.confirm) {
        val count = state.selectedCount
        TrashConfirmDialog(
            count = count,
            retentionDays = retentionDays,
            onDismiss = onDismissConfirm,
            onConfirm = onConfirmTrash,
            noun = if (count == 1) "photo" else "photos",
            titleOverride = "Move $count blurry ${if (count == 1) "photo" else "photos"} to Trash?",
            bodyExtra = "The ticked photos move to Trash. Soft or sharp photos stay where they are.",
        )
    }
}
