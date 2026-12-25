package dev.shreyas.storageauditor.ui.clean

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.derivedStateOf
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
import dev.shreyas.storageauditor.archive.Periods
import dev.shreyas.storageauditor.core.SafePaths
import dev.shreyas.storageauditor.core.StorageRoots
import dev.shreyas.storageauditor.data.AppPreferences
import dev.shreyas.storageauditor.data.db.BrowseFileRow
import dev.shreyas.storageauditor.model.Source
import dev.shreyas.storageauditor.model.SubSource
import dev.shreyas.storageauditor.ui.browser.PreviewDialog
import dev.shreyas.storageauditor.ui.format.ByteFormat
import dev.shreyas.storageauditor.ui.format.CountFormat
import dev.shreyas.storageauditor.ui.theme.MonoStyle

@Composable
fun WhatsAppRoute(onBack: () -> Unit) {
    val viewModel: WhatsAppViewModel = viewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    WhatsAppScreen(
        state = state,
        onBack = onBack,
        onFilter = viewModel::setFilter,
        onToggle = viewModel::toggle,
        onSelectAll = viewModel::selectAllLoaded,
        onClearSelection = viewModel::clearSelection,
        onLoadMore = viewModel::loadMore,
        onAskTrash = viewModel::askTrash,
        onDismissConfirm = viewModel::dismissConfirm,
        onConfirmTrash = viewModel::confirmTrash,
        onUndo = viewModel::undo,
        onDismissSnackbar = viewModel::dismissSnackbar,
    )
}

@Composable
fun WhatsAppScreen(
    state: WhatsAppUiState,
    onBack: () -> Unit,
    onFilter: (SubSource?) -> Unit,
    onToggle: (Long) -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onLoadMore: () -> Unit,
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
    var showInfo by remember { mutableStateOf(false) }
    var showBreakdown by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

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

    val shouldLoadMore by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            last >= info.totalItemsCount - 6
        }
    }
    LaunchedEffect(shouldLoadMore, state.hasMore, state.loadingFiles) {
        if (shouldLoadMore && state.hasMore && !state.loadingFiles) onLoadMore()
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (state.files.isNotEmpty()) {
                SelectionActionBar(
                    summary = if (state.selectedCount == 0) {
                        "Nothing selected"
                    } else {
                        "${state.selectedCount} ${if (state.selectedCount == 1) "item" else "items"} · ${ByteFormat.format(state.selectedBytes)}"
                    },
                    note = if (state.selectedCount == 0) {
                        "Tick the WhatsApp media you want to move to Trash."
                    } else {
                        "Only the ticked items move. Chat backups never move."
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
                    title = "WhatsApp files",
                    onBack = onBack,
                    subtitle = if (state.totalCount > 0) {
                        "${CountFormat.files(state.totalCount.toLong())} · ${ByteFormat.format(state.totalBytes)} of media"
                    } else null,
                    onInfo = { showInfo = true },
                )
            }
            if (state.busy) {
                LinearProgressIndicator(Modifier.fillMaxWidth(), color = scheme.primary, trackColor = scheme.surfaceVariant)
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().displayCutoutPadding(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            ) {
                if (!state.loading && state.bySource.isNotEmpty() && state.backups.isNotEmpty()) {
                    item(key = "backups") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable(onClickLabel = "Open WhatsApp breakdown", onClick = { showBreakdown = true })
                                .padding(vertical = 6.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(painterResource(R.drawable.ic_shield), contentDescription = null, tint = scheme.primary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Chat backups protected · ${ByteFormat.format(state.backupBytes)} · ${state.backups.size} ${if (state.backups.size == 1) "file" else "files"} — never moved to Trash",
                                style = typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        }
                    }
                }
                if (state.loading) {
                    item(key = "loading") {
                        Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = scheme.primary)
                        }
                    }
                } else if (state.bySource.isEmpty()) {
                    item(key = "empty") {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = scheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        ) {
                            Column(Modifier.padding(18.dp)) {
                                Text("No WhatsApp media found", style = typography.titleMedium, color = scheme.onSurface)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "Nothing from WhatsApp folders is in the index. If WhatsApp is new on this phone, re-index from the Clean tab.",
                                    style = typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else {
                    item(key = "filters") {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                            FilterChip(
                                selected = state.filter == null,
                                onClick = { onFilter(null) },
                                label = { Text("All", style = typography.labelMedium) },
                                shape = RoundedCornerShape(20.dp),
                            )
                            state.bySubSource.forEach { sub ->
                                if (sub.subSource == SubSource.NONE || sub.subSource == SubSource.BACKUP) return@forEach
                                FilterChip(
                                    selected = state.filter == sub.subSource,
                                    onClick = { onFilter(if (state.filter == sub.subSource) null else sub.subSource) },
                                    label = { Text(subSourceLabel(sub.subSource), style = typography.labelMedium) },
                                    shape = RoundedCornerShape(20.dp),
                                )
                            }
                            }
                            IconButton(onClick = { showBreakdown = true }) {
                                Icon(painterResource(R.drawable.ic_grid), contentDescription = "Folder and month breakdown", tint = scheme.onSurfaceVariant)
                            }
                        }
                    }
                    item(key = "bulk") {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "${CountFormat.format(state.filesTotal.toLong())} · ${if (state.files.isEmpty()) "0 B" else ByteFormat.format(state.files.sumOf { it.alloc })}",
                                    style = typography.titleMedium,
                                    color = scheme.onSurface,
                                )
                                if (state.filesTotal > state.files.size) {
                                    Text(
                                        "Showing ${CountFormat.format(state.files.size.toLong())} of ${CountFormat.format(state.filesTotal.toLong())}",
                                        style = typography.bodySmall,
                                        color = scheme.onSurfaceVariant,
                                    )
                                }
                            }
                            TextButton(
                                onClick = onSelectAll,
                                enabled = state.files.isNotEmpty(),
                                contentPadding = PaddingValues(horizontal = 8.dp),
                            ) {
                                Text("Select shown", style = typography.labelLarge, color = scheme.primary)
                            }
                            TextButton(
                                onClick = onClearSelection,
                                enabled = state.selectedCount > 0,
                                contentPadding = PaddingValues(horizontal = 8.dp),
                            ) {
                                Text("Clear", style = typography.labelLarge, color = scheme.primary)
                            }
                        }
                    }
                    if (state.files.isEmpty() && state.loadingFiles) {
                        item(key = "files_loading") {
                            Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = scheme.primary, modifier = Modifier.size(26.dp), strokeWidth = 2.dp)
                            }
                        }
                    }
                    items(state.files, key = { "wa_${it.id}" }) { row ->
                        PickFileRow(
                            file = row.toBrowserFile(),
                            selected = row.id in state.selectedIds,
                            onToggle = { onToggle(row.id) },
                            onPreview = { previewFile = row },
                            meta = fileMeta(row, root),
                            enabled = !state.busy,
                        )
                    }
                    if (state.loadingFiles && state.files.isNotEmpty()) {
                        item(key = "loading_more") {
                            Box(Modifier.fillMaxWidth().padding(18.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = scheme.primary, modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showInfo) {
        TrunkInfoSheet(
            title = "WhatsApp files",
            body = "Media WhatsApp keeps on this phone, grouped by folder and month. Tap a row to preview it and tick what you no longer need. The filter chips (All, Sent, Statuses, Thumbnails) narrow the list and clearing them also clears your ticked items so nothing hidden gets moved.\n\n" +
                "Chat backups (msgstore and Databases files) are protected: they are never moved to Trash from here. Space is freed only after you purge Trash.",
            onDismiss = { showInfo = false },
        )
    }
    if (showBreakdown) {
        TrunkInfoSheet(
            title = "WhatsApp breakdown",
            body = "What WhatsApp stores, by folder and by month. Tap Close to go back to the list.",
            onDismiss = { showBreakdown = false },
            content = {
                val mediaSources = state.bySource.filter { it.source != Source.WHATSAPP_BACKUP }
                if (state.backups.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 6.dp)) {
                        Icon(painterResource(R.drawable.ic_shield), contentDescription = null, tint = scheme.primary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Chat backups protected · ${ByteFormat.format(state.backupBytes)} (${state.backups.size} ${if (state.backups.size == 1) "file" else "files"})",
                            style = typography.bodySmall,
                            color = scheme.primary,
                        )
                    }
                }
                if (mediaSources.isNotEmpty()) {
                    Text("By folder", style = typography.titleMedium, color = scheme.onSurface, modifier = Modifier.padding(top = 6.dp, bottom = 2.dp))
                    mediaSources.forEach { item ->
                        BreakdownRow(
                            label = sourceLabel(item.source),
                            detail = CountFormat.files(item.count.toLong()),
                            bytes = item.totalAlloc,
                        )
                    }
                }
                if (state.byMonth.isNotEmpty()) {
                    Text("By month", style = typography.titleMedium, color = scheme.onSurface, modifier = Modifier.padding(top = 12.dp, bottom = 2.dp))
                    state.byMonth.forEach { item ->
                        BreakdownRow(
                            label = Periods.label(item.month),
                            detail = CountFormat.files(item.count.toLong()),
                            bytes = item.totalAlloc,
                        )
                    }
                }
            },
        )
    }

    val preview = previewFile
    if (preview != null) {
        val selected = preview.id in state.selectedIds
        PreviewDialog(
            file = preview.toBrowserFile(),
            actionLabel = if (selected) "Remove from selection" else "Select for cleanup",
            actionEmphasized = !selected,
            onAction = { onToggle(preview.id) },
            onDismiss = { previewFile = null },
        )
    }
    if (state.confirm) {
        TrashConfirmDialog(
            count = state.selectedCount,
            retentionDays = retentionDays,
            onDismiss = onDismissConfirm,
            onConfirm = onConfirmTrash,
            bodyExtra = "The selected WhatsApp media moves to Trash. Chat backups stay untouched.",
        )
    }
}

@Composable
private fun BreakdownRow(label: String, detail: String, bytes: Long) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = typography.bodyLarge, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(detail, style = typography.bodySmall, color = scheme.onSurfaceVariant)
        }
        Text(ByteFormat.format(bytes), style = MonoStyle, color = scheme.onSurface, maxLines = 1)
    }
}

fun sourceLabel(source: Source): String = when (source) {
    Source.WHATSAPP_IMAGE -> "WhatsApp Images"
    Source.WHATSAPP_VIDEO -> "WhatsApp Video"
    Source.WHATSAPP_VOICE -> "Voice notes"
    Source.WHATSAPP_AUDIO -> "WhatsApp Audio"
    Source.WHATSAPP_DOC -> "WhatsApp Documents"
    Source.WHATSAPP_STICKER -> "Stickers"
    Source.WHATSAPP_STATUS -> "Statuses"
    Source.WHATSAPP_GIF -> "Animated GIFs"
    Source.WHATSAPP_BACKUP -> "Chat backups"
    Source.WHATSAPP_OTHER -> "Other WhatsApp files"
    Source.OTHER -> "Other files"
}

fun subSourceLabel(sub: SubSource): String = when (sub) {
    SubSource.SENT -> "Sent by you"
    SubSource.STATUSES -> "Statuses"
    SubSource.THUMBNAILS -> "Thumbnails"
    SubSource.BACKUP -> "Backups"
    SubSource.NONE -> "All"
}
