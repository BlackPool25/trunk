package dev.shreyas.storageauditor.ui.clean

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.shreyas.storageauditor.R
import dev.shreyas.storageauditor.core.SafePaths
import dev.shreyas.storageauditor.core.StorageRoots
import dev.shreyas.storageauditor.data.AppPreferences
import dev.shreyas.storageauditor.data.db.BrowseFileRow
import dev.shreyas.storageauditor.ui.browser.PreviewDialog
import dev.shreyas.storageauditor.ui.browser.FileThumbnail
import dev.shreyas.storageauditor.ui.format.ByteFormat
import dev.shreyas.storageauditor.ui.format.CountFormat
import dev.shreyas.storageauditor.ui.theme.MonoStyle

@Composable
fun DuplicatesRoute(onBack: () -> Unit) {
    val viewModel: DuplicatesViewModel = viewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    DuplicatesScreen(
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
fun DuplicatesScreen(
    state: DuplicatesUiState,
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
    val root = remember { SafePaths.normalize(StorageRoots.primaryRoot()) }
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
                        "Keeping every copy"
                    } else {
                        "${state.selectedCount} duplicate ${if (state.selectedCount == 1) "copy" else "copies"} · ${ByteFormat.format(state.selectedBytes)}"
                    },
                    note = if (state.selectedCount == 0) {
                        "Nothing will move. Pick another copy to keep, or leave the group as it is."
                    } else {
                        "One copy in each group is kept. Ticked copies move to Trash."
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
                    title = "Duplicate files",
                    onBack = onBack,
                    subtitle = if (state.groups.isNotEmpty()) {
                        "${state.groups.size} ${if (state.groups.size == 1) "group" else "groups"} · ${ByteFormat.format(state.duplicateBytes)} freeable"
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
                                Text("No duplicate files", style = typography.titleLarge, color = scheme.onSurface)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "Nothing identical is stored twice. Run the check on the Clean tab again after adding new files.",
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
                        items(state.groups, key = { it.group.key }) { group ->
                            DuplicateGroupCard(
                                state = group,
                                root = root,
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
    }

    if (showInfo) {
        TrunkInfoSheet(
            title = "Duplicate files",
            body = "Exact copies, grouped by identical content (size and SHA-256 hash). One copy per group is labelled Kept; the other copies are ticked for Trash. Tap a row to preview it, choose which copy to keep, or untick any copy you want to keep too. Copies changed within your recent-file guard window are left unticked in new groups. Space is freed only after you purge Trash.",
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
            PreviewDialog(
                file = file.toBrowserFile(),
                actionLabel = if (isKeeper) "Kept copy" else "Keep this copy instead",
                actionEmphasized = false,
                actionEnabled = !isKeeper,
                onAction = { onSetKeeper(group.group.key, file.id) },
                onDismiss = { preview = null },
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
            noun = if (count == 1) "duplicate copy" else "duplicate copies",
            titleOverride = "Move $count duplicate ${if (count == 1) "copy" else "copies"} to Trash?",
            bodyExtra = "One copy of each group stays where it is. Only the ticked extra copies move.",
        )
    }
}

@Composable
private fun DuplicateGroupCard(
    state: DupGroupState,
    root: String,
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
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
    ) {
        Column(Modifier.padding(start = 10.dp, end = 8.dp, top = 12.dp, bottom = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 6.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "${state.group.files.size} copies · ${ByteFormat.format(state.group.size)} each",
                        style = typography.titleMedium,
                        color = scheme.onSurface,
                    )
                    Text(
                        if (state.keepingAll) "Keeping every copy" else "Keep 1 · free ${ByteFormat.format(state.reclaimable)}",
                        style = typography.bodySmall,
                        color = scheme.primary,
                    )
                }
                TextButton(onClick = onKeepAll, enabled = enabled && !state.keepingAll, contentPadding = PaddingValues(horizontal = 10.dp)) {
                    Text("Keep all", style = typography.labelLarge, color = scheme.primary)
                }
            }
            Spacer(Modifier.height(4.dp))
            state.group.files.forEach { file ->
                val keeper = file.id == state.keepId
                val selectedForTrash = !keeper && file.id !in state.extraKeepIds
                val recentLeftUnticked = recentCutoff > 0 && file.mtime > 0 && file.mtime >= recentCutoff &&
                    !keeper && file.id in state.extraKeepIds
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (keeper) scheme.primaryContainer.copy(alpha = 0.5f) else Color.Transparent)
                        .clickable(enabled = enabled, onClickLabel = "Preview ${file.name}", onClick = { onPreview(file) })
                        .padding(start = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FileThumbnail(file = file.toBrowserFile(), sizeDp = 46.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            file.name,
                            style = typography.bodyLarge.copy(fontWeight = FontWeight.W500),
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            fileMeta(file, root) + if (recentLeftUnticked) " · Recent — left unticked" else "",
                            style = typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!keeper) {
                            TextButton(
                                onClick = { onSetKeeper(file.id) },
                                enabled = enabled,
                                contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp),
                                modifier = Modifier.height(32.dp),
                            ) {
                                Text("Keep this copy instead", style = typography.labelMedium, color = scheme.primary)
                            }
                        }
                    }
                    Spacer(Modifier.width(4.dp))
                    Text(ByteFormat.format(file.alloc), style = MonoStyle, color = scheme.onSurface, maxLines = 1)
                    if (keeper) {
                        Spacer(Modifier.width(8.dp))
                        Surface(shape = RoundedCornerShape(14.dp), color = scheme.primary) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = scheme.onPrimary, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Kept", style = typography.labelMedium, color = scheme.onPrimary)
                            }
                        }
                        Spacer(Modifier.width(6.dp))
                    } else {
                        TrunkCheckbox(
                            checked = selectedForTrash,
                            onCheckedChange = { onToggleExtraKeep(file.id) },
                            contentDescription = if (selectedForTrash) "Keep ${file.name} too instead of moving it to Trash" else "Move ${file.name} to Trash",
                            enabled = enabled,
                        )
                    }
                }
            }
        }
    }
}
