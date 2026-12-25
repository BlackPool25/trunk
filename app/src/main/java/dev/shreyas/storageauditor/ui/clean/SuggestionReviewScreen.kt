package dev.shreyas.storageauditor.ui.clean

import android.app.Application
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.shreyas.storageauditor.R
import dev.shreyas.storageauditor.clean.SuggestionKind
import dev.shreyas.storageauditor.core.SafePaths
import dev.shreyas.storageauditor.core.StorageRoots
import dev.shreyas.storageauditor.data.AppPreferences
import dev.shreyas.storageauditor.data.db.BrowseFileRow
import dev.shreyas.storageauditor.ui.browser.PreviewDialog
import dev.shreyas.storageauditor.ui.format.ByteFormat
import dev.shreyas.storageauditor.ui.format.CountFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SuggestionReviewRoute(kind: SuggestionKind, onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as Application
    val viewModel: SuggestionReviewViewModel = viewModel(
        key = "suggestion_${kind.name}",
        factory = remember(kind) { SuggestionReviewViewModelFactory(app, kind) },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    SuggestionReviewScreen(
        state = state,
        onBack = onBack,
        onToggleFile = viewModel::toggleFile,
        onToggleFolder = viewModel::toggleFolder,
        onSelectAll = viewModel::selectAllShown,
        onClearSelection = viewModel::clearSelection,
        onAskTrash = viewModel::askTrash,
        onDismissConfirm = viewModel::dismissConfirm,
        onConfirmTrash = viewModel::confirmTrash,
        onUndo = viewModel::undo,
        onDismissSnackbar = viewModel::dismissSnackbar,
    )
}

fun suggestionTitle(kind: SuggestionKind): String = when (kind) {
    SuggestionKind.LARGE_FILES -> "Large files"
    SuggestionKind.OLD_WHATSAPP -> "Old WhatsApp media"
    SuggestionKind.LEFTOVER_APKS -> "Leftover installers"
    SuggestionKind.THUMBNAIL_CACHES -> "Thumbnail caches"
    SuggestionKind.EMPTY_FOLDERS -> "Empty folders"
    SuggestionKind.ZERO_BYTE -> "Zero-byte files"
}

@Composable
fun SuggestionReviewScreen(
    state: ReviewUiState,
    onBack: () -> Unit,
    onToggleFile: (Long) -> Unit,
    onToggleFolder: (String) -> Unit,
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
    var previewFile by remember { mutableStateOf<BrowseFileRow?>(null) }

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

    val noun = if (state.kind == SuggestionKind.EMPTY_FOLDERS) {
        if (state.selectedCount == 1) "folder" else "folders"
    } else {
        if (state.selectedCount == 1) "item" else "items"
    }

    Scaffold(
        containerColor = scheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (!state.loading && state.hasItems) {
                SelectionActionBar(
                    summary = if (state.selectedCount == 0) {
                        "Nothing selected"
                    } else {
                        "${state.selectedCount} ${if (state.selectedCount == 1) "item" else "items"} selected · ${ByteFormat.format(state.selectedBytes)}"
                    },
                    note = if (state.selectedCount == 0) {
                        "Tick the items you want to move. Tap a row to preview it."
                    } else {
                        "Only the ticked items move to Trash."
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
                    title = suggestionTitle(state.kind),
                    onBack = onBack,
                    subtitle = if (state.totalCount > 0) "${CountFormat.format(state.totalCount.toLong())} found" else null,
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
                                suggestionExplanation(state.kind, state.recentGuardDays, retentionDays),
                                style = typography.bodyMedium,
                                color = scheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                when {
                                    state.kind == SuggestionKind.LARGE_FILES -> "Nothing is pre-selected — tick only what you no longer need."
                                    state.recentGuardDays > 0 && state.kind != SuggestionKind.EMPTY_FOLDERS ->
                                        "Safe picks are pre-selected. Files changed in the last ${state.recentGuardDays} days stay unticked."
                                    else -> "Everything is pre-selected — review and untick anything you want to keep."
                                },
                                style = typography.bodySmall,
                                color = scheme.primary,
                            )
                        }
                    }
                }
                if (state.loading) {
                    item(key = "loading") {
                        Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = scheme.primary)
                        }
                    }
                } else if (!state.hasItems) {
                    item(key = "empty") { NothingLeftCard(onBack = onBack) }
                } else {
                    item(key = "bulk") {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "${CountFormat.format(state.totalCount.toLong())} · ${ByteFormat.format(state.totalBytes)}",
                                    style = typography.titleMedium,
                                    color = scheme.onSurface,
                                )
                                if (state.totalCount > shownCount(state)) {
                                    Text(
                                        "Showing the first ${CountFormat.format(shownCount(state).toLong())}",
                                        style = typography.bodySmall,
                                        color = scheme.onSurfaceVariant,
                                    )
                                }
                            }
                            TextButton(
                                onClick = onSelectAll,
                                enabled = !state.busy,
                                contentPadding = PaddingValues(horizontal = 8.dp),
                            ) {
                                Text(if (state.totalCount > shownCount(state)) "Select shown" else "Select all", style = typography.labelLarge, color = scheme.primary)
                            }
                            TextButton(
                                onClick = onClearSelection,
                                enabled = !state.busy && state.selectedCount > 0,
                                contentPadding = PaddingValues(horizontal = 8.dp),
                            ) {
                                Text("Clear", style = typography.labelLarge, color = scheme.primary)
                            }
                        }
                    }
                    items(state.files, key = { "file_${it.id}" }) { row ->
                        val recent = state.recentCutoff > 0 && row.mtime >= state.recentCutoff
                        PickFileRow(
                            file = row.toBrowserFile(),
                            selected = row.id in state.selectedFileIds,
                            onToggle = { onToggleFile(row.id) },
                            onPreview = { previewFile = row },
                            meta = fileMeta(row, root),
                            trailingBadge = if (recent && state.kind != SuggestionKind.LARGE_FILES) {
                                "Recent — left unticked"
                            } else {
                                null
                            },
                            enabled = !state.busy,
                        )
                    }
                    items(state.folders, key = { "folder_${it.path}" }) { folder ->
                        FolderPickRow(
                            folder = folder,
                            root = root,
                            selected = folder.path in state.selectedFolders,
                            onToggle = { onToggleFolder(folder.path) },
                            enabled = !state.busy,
                        )
                    }
                }
            }
        }
    }

    val preview = previewFile
    if (preview != null) {
        val selected = preview.id in state.selectedFileIds
        PreviewDialog(
            file = preview.toBrowserFile(),
            actionLabel = if (selected) "Remove from selection" else "Select for cleanup",
            actionEmphasized = !selected,
            onAction = { onToggleFile(preview.id) },
            onDismiss = { previewFile = null },
        )
    }
    if (state.confirm) {
        TrashConfirmDialog(
            count = state.selectedCount,
            retentionDays = retentionDays,
            onDismiss = onDismissConfirm,
            onConfirm = onConfirmTrash,
            noun = noun,
            bodyExtra = when (state.kind) {
                SuggestionKind.EMPTY_FOLDERS -> "The selected empty folders move to Trash."
                SuggestionKind.THUMBNAIL_CACHES -> "Apps rebuild these preview caches automatically when needed."
                SuggestionKind.OLD_WHATSAPP -> "The selected WhatsApp media moves to Trash."
                else -> null
            },
        )
    }
}

private fun shownCount(state: ReviewUiState): Int = state.files.size + state.folders.size

private fun suggestionExplanation(kind: SuggestionKind, guardDays: Int, retentionDays: Int): String = when (kind) {
    SuggestionKind.LARGE_FILES ->
        "Files that take 100 MB or more on disk. They aren’t necessarily junk, so nothing is ticked for you — tap a file to preview it, then tick only what you no longer need."
    SuggestionKind.OLD_WHATSAPP ->
        "WhatsApp photos, videos, voice notes and documents older than 6 months, largest first. Old chats keep working; recently changed files are never pre-selected."
    SuggestionKind.LEFTOVER_APKS ->
        "Installer files (.apk) downloaded more than 30 days ago. After an app is installed the installer is no longer needed."
    SuggestionKind.THUMBNAIL_CACHES ->
        "Hidden preview caches (.thumbnails folders and thumbdata files) that gallery and chat apps rebuild automatically."
    SuggestionKind.EMPTY_FOLDERS ->
        "Folders with no files anywhere inside them. They move to Trash like files and can be restored for $retentionDays days."
    SuggestionKind.ZERO_BYTE ->
        "Files that hold 0 bytes of content, such as failed downloads. .nomedia markers are kept because gallery apps rely on them."
}

@Composable
fun FolderPickRow(
    folder: dev.shreyas.storageauditor.data.db.EmptyFolderRow,
    root: String,
    selected: Boolean,
    onToggle: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val parent = remember(folder.path, root) {
        val parentPath = folder.path.substringBeforeLast('/', "")
        if (parentPath.isEmpty()) "Internal storage" else {
            runCatching { SafePaths.relativeTo(parentPath, root) }.getOrDefault(parentPath).ifEmpty { "Internal storage" }
        }
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) scheme.primaryContainer.copy(alpha = 0.55f) else androidx.compose.ui.graphics.Color.Transparent)
            .clickable(enabled = enabled, onClickLabel = if (selected) "Deselect ${folder.name}" else "Select ${folder.name}", onClick = onToggle)
            .padding(start = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(13.dp)).background(scheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.ic_folder), contentDescription = null, tint = scheme.onSecondaryContainer, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(folder.name, style = typography.bodyLarge, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("Empty folder · in $parent", style = typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        TrunkCheckbox(
            checked = selected,
            onCheckedChange = { onToggle() },
            contentDescription = if (selected) "Remove ${folder.name} from selection" else "Select ${folder.name}",
            enabled = enabled,
        )
    }
}

@Composable
private fun NothingLeftCard(onBack: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
    ) {
        Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier.size(64.dp).clip(RoundedCornerShape(22.dp)).background(scheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = scheme.onPrimaryContainer, modifier = Modifier.size(30.dp))
            }
            Spacer(Modifier.height(14.dp))
            Text("Nothing left here", style = typography.titleLarge, color = scheme.onSurface)
            Spacer(Modifier.height(4.dp))
            Text(
                "Everything in this list has been reviewed or moved to Trash. It stays restorable in History for 30 days.",
                style = typography.bodyMedium,
                color = scheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onBack,
                shape = RoundedCornerShape(26.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp),
                colors = ButtonDefaults.buttonColors(containerColor = scheme.primary, contentColor = scheme.onPrimary),
            ) {
                Text("Back to Clean", style = typography.labelLarge)
            }
        }
    }
}

fun fileMeta(row: BrowseFileRow, root: String): String {
    val parent = row.path.substringBeforeLast('/', "")
    val location = if (parent.isEmpty()) {
        "Internal storage"
    } else {
        runCatching { SafePaths.relativeTo(parent, root) }.getOrDefault(parent).ifEmpty { "Internal storage" }
    }
    val date = if (row.mtime > 0) SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(row.mtime)) else ""
    return if (date.isEmpty()) location else "$location · $date"
}
