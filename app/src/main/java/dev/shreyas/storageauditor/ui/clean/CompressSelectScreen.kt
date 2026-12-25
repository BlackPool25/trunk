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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.shreyas.storageauditor.R
import dev.shreyas.storageauditor.core.SafePaths
import dev.shreyas.storageauditor.core.StorageRoots
import dev.shreyas.storageauditor.data.AppPreferences
import dev.shreyas.storageauditor.data.db.BrowseFileRow
import dev.shreyas.storageauditor.ui.browser.PreviewDialog
import dev.shreyas.storageauditor.ui.format.ByteFormat
import dev.shreyas.storageauditor.ui.format.CountFormat

@Composable
fun CompressSelectRoute(
    kind: CompressKind,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenJob: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as android.app.Application
    val viewModel: CompressSelectViewModel = viewModel(
        key = "compress_${kind.name}",
        factory = remember(kind, app) {
            object : androidx.lifecycle.ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T =
                    CompressSelectViewModel(app, kind) as T
            }
        },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.navigateToJob) {
        if (state.navigateToJob) {
            viewModel.consumeNavigateToJob()
            onOpenJob()
        }
    }
    CompressSelectScreen(
        state = state,
        onBack = onBack,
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
fun CompressSelectScreen(
    state: CompressSelectUiState,
    onBack: () -> Unit,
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
    val photos = state.kind == CompressKind.PHOTOS
    val title = if (photos) "Compress photos" else "Compress audio"
    val noun = if (photos) (if (state.selectedCount == 1) "photo" else "photos") else (if (state.selectedCount == 1) "recording" else "recordings")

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
            if (!state.loading && state.files.isNotEmpty()) {
                SelectionActionBar(
                    summary = if (state.selectedCount == 0) "Nothing selected" else "${state.selectedCount} $noun · ${ByteFormat.format(state.selectedBytes)}",
                    note = if (state.selectedCount == 0) {
                        "Tick the files you want to compress."
                    } else {
                        "Estimated saving ${ByteFormat.format(state.estimatedSaving)}. Each copy is verified and must be smaller."
                    },
                    actionLabel = if (state.selectedCount == 0) "Compress" else "Compress ${state.selectedCount} $noun",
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
                ScreenHeader(title = title, onBack = onBack)
            }
            if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = scheme.primary, trackColor = scheme.surfaceVariant)
            LazyColumn(
                modifier = Modifier.fillMaxSize().displayCutoutPadding(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            ) {
                item(key = "explain") {
                    Column {
                        InfoCard(
                            if (photos) {
                                "JPEG photos are re-encoded to WebP at quality 80, capped at 2560 px. PNG and screenshot images use lossless WebP. Each copy is checked for size and readability before the original moves to Trash. Photos that wouldn't get at least 3% smaller are left alone."
                            } else {
                                "WAV recordings are converted to lossless FLAC (16-bit mono or stereo). Each copy is verified for length and readability before the original moves to Trash. Other audio formats and multichannel WAV files are left alone."
                            },
                        )
                        Spacer(Modifier.height(10.dp))
                        DestinationRow(outputFolder = outputFolder, onOpenSettings = onOpenSettings)
                    }
                }
                when {
                    state.loading -> item(key = "loading") {
                        Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = scheme.primary)
                        }
                    }
                    state.files.isEmpty() -> item(key = "empty") {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = scheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        ) {
                            Column(Modifier.padding(18.dp)) {
                                Text(if (photos) "No photos eligible for compression" else "No WAV recordings found", style = typography.titleMedium, color = scheme.onSurface)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    if (photos) {
                                        "Eligible photos are JPEG or PNG files of 100 KB or more. Everything here is already compressed or too small to benefit."
                                    } else {
                                        "Eligible recordings are 16-bit PCM WAV files of 32 KB or more. Other audio is already compressed."
                                    },
                                    style = typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    else -> {
                        item(key = "bulk") {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "${CountFormat.format(state.totalCount.toLong())} · ${ByteFormat.format(state.totalBytes)}",
                                        style = typography.titleMedium,
                                        color = scheme.onSurface,
                                    )
                                    if (state.totalCount > state.files.size) {
                                        Text(
                                            "Showing the largest ${state.files.size}",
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
                        items(state.files, key = { "cf_${it.id}" }) { row ->
                            PickFileRow(
                                file = row.toBrowserFile(),
                                selected = row.id in state.selectedIds,
                                onToggle = { onToggle(row.id) },
                                onPreview = { previewFile = row },
                                meta = fileMeta(row, root),
                                trailingBadge = "Est. save ${ByteFormat.format(estimateFor(state.kind, row))}",
                                enabled = !state.busy,
                            )
                        }
                    }
                }
            }
        }
    }

    val preview = previewFile
    if (preview != null) {
        val selected = preview.id in state.selectedIds
        PreviewDialog(
            file = preview.toBrowserFile(),
            actionLabel = if (selected) "Remove from compression" else "Include in compression",
            actionEmphasized = !selected,
            onAction = { onToggle(preview.id) },
            onDismiss = { previewFile = null },
        )
    }

    if (state.confirm) {
        AlertDialog(
            onDismissRequest = onDismissConfirm,
            shape = RoundedCornerShape(28.dp),
            containerColor = scheme.surface,
            titleContentColor = scheme.onSurface,
            textContentColor = scheme.onSurfaceVariant,
            title = { Text("Compress ${state.selectedCount} $noun?", style = typography.titleLarge) },
            text = {
                Text(
                    buildString {
                        append("Smaller copies will be saved to Internal storage / $outputFolder/ before originals move to Trash. ")
                        append("Originals stay restorable for $retentionDays days; files that can't be made smaller are skipped. ")
                        append("Estimated saving: ${ByteFormat.format(state.estimatedSaving)}.")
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
                    Text("Compress ${state.selectedCount} $noun", style = typography.labelLarge)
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
fun InfoCard(text: String) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurfaceVariant,
            modifier = Modifier.padding(18.dp),
        )
    }
}

@Composable
fun DestinationRow(outputFolder: String, onOpenSettings: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = scheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(R.drawable.ic_folder), contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Saves to", style = typography.bodySmall, color = scheme.onSurfaceVariant)
                Text("Internal storage / $outputFolder/", style = typography.bodyMedium, color = scheme.onSurface)
            }
            TextButton(onClick = onOpenSettings, contentPadding = PaddingValues(horizontal = 10.dp)) {
                Text("Change", style = typography.labelLarge, color = scheme.primary)
            }
        }
    }
}
