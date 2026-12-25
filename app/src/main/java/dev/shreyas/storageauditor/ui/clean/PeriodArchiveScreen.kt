package dev.shreyas.storageauditor.ui.clean

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import dev.shreyas.storageauditor.data.AppPreferences
import dev.shreyas.storageauditor.model.PeriodGranularity
import dev.shreyas.storageauditor.ui.format.ByteFormat
import dev.shreyas.storageauditor.ui.format.CountFormat

@Composable
fun PeriodArchiveRoute(onBack: () -> Unit, onOpenSettings: () -> Unit, onOpenJob: () -> Unit) {
    val viewModel: PeriodArchiveViewModel = viewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.navigateToJob) {
        if (state.navigateToJob) {
            viewModel.consumeNavigateToJob()
            onOpenJob()
        }
    }
    PeriodArchiveScreen(
        state = state,
        onBack = onBack,
        onGranularity = viewModel::setGranularity,
        onCompressibleOnly = viewModel::setCompressibleOnly,
        onToggleGroup = viewModel::toggleGroup,
        onSelectAll = viewModel::selectAll,
        onClearSelection = viewModel::clearSelection,
        onAskArchive = viewModel::askArchive,
        onDismissConfirm = viewModel::dismissConfirm,
        onConfirmArchive = viewModel::confirmArchive,
        onDismissSnackbar = viewModel::dismissSnackbar,
        onOpenSettings = onOpenSettings,
    )
}

@Composable
fun PeriodArchiveScreen(
    state: PeriodArchiveUiState,
    onBack: () -> Unit,
    onGranularity: (PeriodGranularity) -> Unit,
    onCompressibleOnly: (Boolean) -> Unit,
    onToggleGroup: (String) -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onAskArchive: () -> Unit,
    onDismissConfirm: () -> Unit,
    onConfirmArchive: () -> Unit,
    onDismissSnackbar: (Long) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val context = LocalContext.current
    val prefs = remember { AppPreferences(context) }
    val retentionDays = remember { prefs.retentionDays }
    val outputFolder = prefs.defaultOutputFolder
    val snackbarHostState = remember { SnackbarHostState() }
    var showInfo by remember { mutableStateOf(false) }

    LaunchedEffect(state.snackbar?.id) {
        val snackbar = state.snackbar ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(snackbar.message, withDismissAction = true, duration = SnackbarDuration.Short)
        onDismissSnackbar(snackbar.id)
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (!state.loading && state.groups.isNotEmpty()) {
                SelectionActionBar(
                    summary = if (state.selectedGroups.isEmpty()) "No periods selected" else "${state.selectedGroups.size} ${if (state.selectedGroups.size == 1) "period" else "periods"} · ${CountFormat.files(state.selectedFiles.toLong())} · ${ByteFormat.format(state.selectedBytes)}",
                    note = if (state.selectedGroups.isEmpty()) {
                        "Tick the periods you want as ZIP archives."
                    } else {
                        "One ZIP per period in Internal storage / $outputFolder/. Originals move to Trash after each ZIP is verified."
                    },
                    actionLabel = if (state.selectedGroups.isEmpty()) "Create archives" else "Create ${state.selectedGroups.size} ${if (state.selectedGroups.size == 1) "archive" else "archives"}",
                    enabled = state.selectedGroups.isNotEmpty(),
                    busy = state.busy,
                    destructive = false,
                    onAction = onAskArchive,
                )
            }
        },
    ) { innerPadding ->
        Column(Modifier.fillMaxSize().padding(innerPadding)) {
            Column(Modifier.statusBarsPadding()) {
                ScreenHeader(title = "Archive by period", onBack = onBack, onInfo = { showInfo = true })
            }
            if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = scheme.primary, trackColor = scheme.surfaceVariant)
            CompactDestinationLine(text = "Saves to Internal storage / $outputFolder/", onChange = onOpenSettings)
            LazyColumn(
                modifier = Modifier.fillMaxSize().displayCutoutPadding(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            ) {
                item(key = "options") {
                    Column(Modifier.padding(top = 4.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("Group by", style = typography.titleMedium, color = scheme.onSurface, modifier = Modifier.weight(1f))
                            OptionDropdown(
                                label = when (state.granularity) {
                                    PeriodGranularity.YEAR -> "Year"
                                    PeriodGranularity.QUARTER -> "Quarter"
                                    PeriodGranularity.MONTH -> "Month"
                                    PeriodGranularity.CUSTOM -> "Custom"
                                },
                                options = listOf(
                                    PeriodGranularity.YEAR to "Year",
                                    PeriodGranularity.QUARTER to "Quarter",
                                    PeriodGranularity.MONTH to "Month",
                                ),
                                selected = state.granularity,
                                onSelect = onGranularity,
                                enabled = !state.busy,
                            )
                        }
                        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Compressible files only", style = typography.titleMedium, color = scheme.onSurface)
                                Text(
                                    "Text, documents, PDF, WAV and similar. Turn off to include everything.",
                                    style = typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Switch(checked = state.compressibleOnly, onCheckedChange = onCompressibleOnly, enabled = !state.busy)
                        }
                    }
                }
                when {
                    state.loading -> item(key = "loading") {
                        Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = scheme.primary)
                        }
                    }
                    state.groups.isEmpty() -> item(key = "empty") {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = scheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
                        ) {
                            Column(Modifier.padding(18.dp)) {
                                Text("Nothing to archive with these options", style = typography.titleMedium, color = scheme.onSurface)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    if (state.compressibleOnly) "No compressible files are indexed. Turn off “Compressible files only” to archive photos, videos and other files."
                                    else "No dated files are indexed yet. Re-index from the Clean tab, then try again.",
                                    style = typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    else -> {
                        item(key = "bulk") {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    "${state.groups.size} ${if (state.groups.size == 1) "period" else "periods"} found",
                                    style = typography.titleMedium,
                                    color = scheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = onSelectAll, enabled = !state.busy, contentPadding = PaddingValues(horizontal = 8.dp)) {
                                    Text("Select all", style = typography.labelLarge, color = scheme.primary)
                                }
                                TextButton(onClick = onClearSelection, enabled = state.selectedKeys.isNotEmpty() && !state.busy, contentPadding = PaddingValues(horizontal = 8.dp)) {
                                    Text("Clear", style = typography.labelLarge, color = scheme.primary)
                                }
                            }
                        }
                        items(state.groups, key = { "period_${it.bucket.key}" }) { group ->
                            val selected = group.bucket.key in state.selectedKeys
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(if (selected) scheme.primaryContainer.copy(alpha = 0.55f) else scheme.surface)
                                    .clickable(enabled = !state.busy, onClickLabel = if (selected) "Deselect ${group.bucket.label}" else "Select ${group.bucket.label}") { onToggleGroup(group.bucket.key) }
                                    .padding(start = 8.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier.width(4.dp).height(40.dp).clip(RoundedCornerShape(2.dp)).background(if (selected) scheme.primary else scheme.outline),
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(group.bucket.label, style = typography.titleMedium, color = scheme.onSurface)
                                    Text(
                                        "${CountFormat.files(group.fileCount.toLong())} · ${ByteFormat.format(group.bytes)} → ${group.bucket.zipBaseName}.zip",
                                        style = typography.bodySmall,
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                TrunkCheckbox(
                                    checked = selected,
                                    onCheckedChange = { onToggleGroup(group.bucket.key) },
                                    contentDescription = if (selected) "Deselect ${group.bucket.label}" else "Select ${group.bucket.label}",
                                    enabled = !state.busy,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showInfo) {
        TrunkInfoSheet(
            title = "Archive by period",
            body = "Group files into one ZIP per time period and save them to your output folder. Each ZIP is verified (entries and sizes) before its originals move to Trash. Handy for months of documents, notes, recordings and WhatsApp documents.\n\n" +
                "Choose Year, Quarter or Month as the period. Compressible files only is on by default and covers text, documents, PDF, WAV and similar; turn it off to include photos, videos and everything else. ZIPs are named Trunk-2026.zip, Trunk-2026-Q4.zip or Trunk-2026-11.zip and saved in Internal storage / $outputFolder/. Originals stay restorable for $retentionDays days; space is freed when you purge Trash.",
            onDismiss = { showInfo = false },
        )
    }

    if (state.confirm) {
        val count = state.selectedGroups.size
        AlertDialog(
            onDismissRequest = onDismissConfirm,
            shape = RoundedCornerShape(28.dp),
            containerColor = scheme.surface,
            titleContentColor = scheme.onSurface,
            textContentColor = scheme.onSurfaceVariant,
            title = { Text("Create $count ZIP ${if (count == 1) "archive" else "archives"}?", style = typography.titleLarge) },
            text = {
                Text(
                    buildString {
                        append("${CountFormat.files(state.selectedFiles.toLong())} (${ByteFormat.format(state.selectedBytes)}) will be split into ${state.selectedGroups.joinToString(", ") { "${it.bucket.zipBaseName}.zip" }} in Internal storage / $outputFolder/. ")
                        append("Each ZIP is verified before its originals move to Trash. Originals stay restorable for $retentionDays days; space is freed when you purge Trash.")
                    },
                    style = typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = onConfirmArchive,
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = scheme.primary, contentColor = scheme.onPrimary),
                ) {
                    Text(if (count == 1) "Create archive" else "Create $count archives", style = typography.labelLarge)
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
