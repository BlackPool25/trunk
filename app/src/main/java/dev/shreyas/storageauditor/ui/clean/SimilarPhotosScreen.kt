package dev.shreyas.storageauditor.ui.clean

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.shreyas.storageauditor.R
import dev.shreyas.storageauditor.clean.BlurLevel
import dev.shreyas.storageauditor.clean.PhotoQuality
import dev.shreyas.storageauditor.clean.SimilarPhoto
import dev.shreyas.storageauditor.data.AppPreferences
import dev.shreyas.storageauditor.data.db.BrowseFileRow
import dev.shreyas.storageauditor.ui.browser.FileThumbnail
import dev.shreyas.storageauditor.ui.browser.PreviewDialog
import dev.shreyas.storageauditor.ui.format.ByteFormat

@Composable
fun SimilarPhotosRoute(onBack: () -> Unit) {
    val viewModel: SimilarViewModel = viewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    SimilarPhotosScreen(
        state = state,
        onBack = onBack,
        onSetKeeper = viewModel::setKeeper,
        onToggleExtraKeep = viewModel::toggleExtraKeep,
        onKeepAll = viewModel::keepAll,
        onAskTrash = viewModel::askTrash,
        onDismissConfirm = viewModel::dismissConfirm,
        onConfirmTrash = viewModel::confirmTrash,
        onUndo = viewModel::undo,
        onDismissSnackbar = viewModel::dismissSnackbar,
    )
}

@Composable
fun SimilarPhotosScreen(
    state: SimilarUiState,
    onBack: () -> Unit,
    onSetKeeper: (String, Long) -> Unit,
    onToggleExtraKeep: (String, Long) -> Unit,
    onKeepAll: (String) -> Unit,
    onAskTrash: () -> Unit,
    onDismissConfirm: () -> Unit,
    onConfirmTrash: () -> Unit,
    onUndo: () -> Unit,
    onDismissSnackbar: (Long) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val context = LocalContext.current
    val retentionDays = remember { AppPreferences(context).retentionDays }
    val snackbarHostState = remember { SnackbarHostState() }
    var preview by remember { mutableStateOf<Pair<String, BrowseFileRow>?>(null) }
    var showInfo by remember { mutableStateOf(false) }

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
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (!state.loading && state.groups.isNotEmpty()) {
                SelectionActionBar(
                    summary = if (state.selectedCount == 0) {
                        "Keeping every photo"
                    } else {
                        "${state.selectedCount} ${if (state.selectedCount == 1) "photo" else "photos"} · ${ByteFormat.format(state.selectedBytes)}"
                    },
                    note = if (state.selectedCount == 0) {
                        "Nothing will move. Leave a group as it is or tick photos to move to Trash."
                    } else {
                        "Each group keeps its Kept photo. Ticked photos move to Trash."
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
                    title = "Similar photos",
                    onBack = onBack,
                    subtitle = if (state.groups.isNotEmpty()) {
                        "${state.groups.size} ${if (state.groups.size == 1) "group" else "groups"} · ${ByteFormat.format(state.freeableBytes)} freeable"
                    } else null,
                    onInfo = { showInfo = true },
                )
            }
            if (state.busy) {
                LinearProgressIndicator(Modifier.fillMaxWidth(), color = scheme.primary, trackColor = scheme.surfaceVariant)
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize().displayCutoutPadding(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            ) {
                when {
                    state.loading -> item(key = "loading") {
                        Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = scheme.primary)
                        }
                    }
                    state.groups.isEmpty() -> item(key = "empty") {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = scheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
                        ) {
                            Column(Modifier.padding(20.dp)) {
                                Text("No similar photos found", style = typography.titleLarge, color = scheme.onSurface)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "No burst shots or lookalike photos were grouped. Run the check on the Clean tab again after adding new photos.",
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
                    else -> items(state.groups, key = { it.group.key }) { group ->
                        SimilarGroupCard(
                            state = group,
                            recentCutoff = state.recentCutoff,
                            enabled = !state.busy,
                            onSetKeeper = { id -> onSetKeeper(group.group.key, id) },
                            onToggleExtraKeep = { id -> onToggleExtraKeep(group.group.key, id) },
                            onKeepAll = { onKeepAll(group.group.key) },
                            onPreview = { file -> preview = group.group.key to file },
                        )
                    }
                }
            }
        }
    }

    if (showInfo) {
        TrunkInfoSheet(
            title = "Similar photos",
            body = "Lookalike and burst photos taken within a day of each other, grouped by a combined gradient (dHash) and structure (pHash) fingerprint. Every frame is rated at a fixed size for sharpness where detail should be (the clearest tiles, plus overall Laplacian variance and Tenengrad edge energy), lighting and resolution. The best-scoring photo is labelled Kept with the reason it won. Photos changed within your recent-file guard window are left unticked in new groups. Keep any other photo instead, tap one to preview it, or tick extras to move to Trash. Space is freed only after you purge Trash.",
            onDismiss = { showInfo = false },
        )
    }

    val previewPair = preview
    if (previewPair != null) {
        val group = state.groups.firstOrNull { it.group.key == previewPair.first }
        val file = previewPair.second
        if (group == null) {
            preview = null
        } else {
            val isKeeper = group.keepId == file.id
            val photo = group.group.photos.firstOrNull { it.file.id == file.id }
            PreviewDialog(
                file = file.toBrowserFile(),
                actionLabel = if (isKeeper) "Kept photo" else "Keep this photo instead",
                actionEmphasized = false,
                actionEnabled = !isKeeper,
                onAction = { onSetKeeper(group.group.key, file.id) },
                onDismiss = { preview = null },
                extraDetails = if (photo == null) emptyList() else listOf(
                    "Sharpness" to "${(photo.focus * 100).toInt()}% · ${PhotoQuality.blurLabelText(photo.blur)}",
                    "Lighting" to "${PhotoQuality.lightingLabel(photo.exposure)} (${(photo.exposure * 100).toInt()}%)",
                    "Quality score" to "${photo.quality.toInt()}/100 · ${PhotoQuality.qualityLabel(photo.quality)}",
                    "Kept copy" to if (isKeeper) "Yes — ${group.group.keeperReason.lowercase()}" else "No — suggested keeper is another frame",
                ),
            )
        }
    }

    if (state.confirm) {
        val count = state.selectedCount
        TrashConfirmDialog(
            count = count,
            retentionDays = retentionDays,
            onDismiss = onDismissConfirm,
            onConfirm = onConfirmTrash,
            noun = if (count == 1) "photo" else "photos",
            titleOverride = "Move $count similar ${if (count == 1) "photo" else "photos"} to Trash?",
            bodyExtra = "The Kept photo of each group stays where it is. Only the ticked photos move.",
        )
    }
}

@Composable
private fun SimilarGroupCard(
    state: SimGroupState,
    recentCutoff: Long,
    enabled: Boolean,
    onSetKeeper: (Long) -> Unit,
    onToggleExtraKeep: (Long) -> Unit,
    onKeepAll: () -> Unit,
    onPreview: (BrowseFileRow) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
    ) {
        Column(Modifier.padding(vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 16.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "${state.group.photos.size} similar photos",
                        style = typography.titleMedium,
                        color = scheme.onSurface,
                    )
                    Text(
                        if (state.keepingAll) {
                            "Keeping every photo"
                        } else {
                            "Kept: ${state.group.keeperReason.lowercase()} · moving ${state.selectedIds.size} · frees ${ByteFormat.format(state.reclaimable)}"
                        },
                        style = typography.bodySmall,
                        color = scheme.primary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                TextButton(onClick = onKeepAll, enabled = enabled && !state.keepingAll, contentPadding = PaddingValues(horizontal = 10.dp)) {
                    Text("Keep all", style = typography.labelLarge, color = scheme.primary)
                }
            }
            Spacer(Modifier.height(8.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
            ) {
                items(state.group.photos, key = { it.file.id }) { photo ->
                    val keeper = photo.file.id == state.keepId
                    val selectedForTrash = !keeper && photo.file.id !in state.extraKeepIds
                    val recentLeftUnticked = recentCutoff > 0 && photo.file.mtime > 0 && photo.file.mtime >= recentCutoff &&
                        !keeper && photo.file.id in state.extraKeepIds
                    SimilarPhotoTile(
                        photo = photo,
                        keeper = keeper,
                        keeperReason = state.group.keeperReason,
                        selectedForTrash = selectedForTrash,
                        recentLeftUnticked = recentLeftUnticked,
                        enabled = enabled,
                        onSetKeeper = { onSetKeeper(photo.file.id) },
                        onToggleDelete = { onToggleExtraKeep(photo.file.id) },
                        onPreview = { onPreview(photo.file) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SimilarPhotoTile(
    photo: SimilarPhoto,
    keeper: Boolean,
    keeperReason: String,
    selectedForTrash: Boolean,
    recentLeftUnticked: Boolean,
    enabled: Boolean,
    onSetKeeper: () -> Unit,
    onToggleDelete: () -> Unit,
    onPreview: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val borderColor = when {
        keeper -> scheme.primary
        selectedForTrash -> scheme.error.copy(alpha = 0.85f)
        else -> scheme.outline.copy(alpha = 0.6f)
    }
    Column(Modifier.width(156.dp)) {
        Box(
            modifier = Modifier
                .size(156.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(scheme.surfaceVariant)
                .border(2.dp, borderColor, RoundedCornerShape(20.dp))
                .clickable(enabled = enabled, onClickLabel = "Preview ${photo.file.name}", onClick = onPreview),
        ) {
            FileThumbnail(
                file = photo.file.toBrowserFile(),
                sizeDp = 156.dp,
                px = 360,
            )
            if (keeper) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = scheme.primary,
                    modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = scheme.onPrimary, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("Kept", style = typography.labelMedium, color = scheme.onPrimary)
                    }
                }
            } else {
                if (photo.blur != BlurLevel.SHARP) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (photo.blur == BlurLevel.VERY_BLURRY) scheme.error else scheme.surface.copy(alpha = 0.92f),
                        modifier = Modifier.align(Alignment.BottomStart).padding(8.dp),
                    ) {
                        Text(
                            photo.blur.label,
                            style = typography.labelSmall,
                            color = if (photo.blur == BlurLevel.VERY_BLURRY) scheme.onError else scheme.onSurface,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = scheme.surface.copy(alpha = 0.92f),
                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
                ) {
                    TrunkCheckbox(
                        checked = selectedForTrash,
                        onCheckedChange = { onToggleDelete() },
                        contentDescription = if (selectedForTrash) "Keep ${photo.file.name} too instead of moving it to Trash" else "Move ${photo.file.name} to Trash",
                        enabled = enabled,
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            photo.file.name,
            style = typography.bodyMedium,
            color = scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            "${photo.width} × ${photo.height} · ${ByteFormat.format(photo.file.size)}",
            style = typography.bodySmall,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            "Sharp ${(photo.focus * 100).toInt()}% · ${PhotoQuality.lightingLabel(photo.exposure)} · ${photo.quality.toInt()}/100",
            style = typography.bodySmall,
            color = scheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (recentLeftUnticked) {
            Text(
                "Recent — left unticked",
                style = typography.labelSmall,
                color = scheme.tertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        if (keeper) {
            Text(
                "Kept · ${keeperReason.lowercase()}",
                style = typography.labelSmall,
                color = scheme.primary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp, bottom = 4.dp),
            )
        } else {
            TextButton(
                onClick = onSetKeeper,
                enabled = enabled,
                contentPadding = PaddingValues(horizontal = 0.dp),
                modifier = Modifier.height(36.dp),
            ) {
                Text("Keep this instead", style = typography.labelMedium, color = scheme.primary)
            }
        }
    }
}
