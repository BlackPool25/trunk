package dev.shreyas.storageauditor.ui.basket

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.shreyas.storageauditor.R
import dev.shreyas.storageauditor.core.SafePaths
import dev.shreyas.storageauditor.core.StorageRoots
import dev.shreyas.storageauditor.data.AppPreferences
import dev.shreyas.storageauditor.data.BasketItem
import dev.shreyas.storageauditor.data.SelectionBasket
import dev.shreyas.storageauditor.ui.clean.TrunkInfoSheet
import dev.shreyas.storageauditor.ui.dashboard.categoryIcon
import dev.shreyas.storageauditor.ui.dashboard.categoryLabel
import dev.shreyas.storageauditor.ui.dashboard.toneFor
import dev.shreyas.storageauditor.ui.format.ByteFormat
import dev.shreyas.storageauditor.ui.format.CountFormat
import dev.shreyas.storageauditor.ui.savings.SavingsEstimator
import dev.shreyas.storageauditor.ui.theme.MonoStyle

/** Compact pill that summarises the app-wide basket and opens the review screen. */
@Composable
fun BasketSummaryBar(
    count: Int,
    bytes: Long,
    onReview: () -> Unit,
    modifier: Modifier = Modifier,
    onSelectAllShown: (() -> Unit)? = null,
    onDeselectShown: (() -> Unit)? = null,
    selectAllLabel: String = "Select all shown",
) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Surface(
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).clickable(onClick = onReview),
        shape = RoundedCornerShape(28.dp),
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.55f)),
        shadowElevation = 8.dp,
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier.size(36.dp).clip(CircleShape).background(scheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painterResource(R.drawable.ic_check),
                        contentDescription = null,
                        tint = scheme.onPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "$count in basket",
                        style = typography.titleMedium,
                        color = scheme.onSurface,
                    )
                    Text(
                        "${ByteFormat.format(bytes)} · tap to review",
                        style = typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                Button(
                    onClick = onReview,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.heightIn(min = 44.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = scheme.primary, contentColor = scheme.onPrimary),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                ) {
                    Text("Review", style = typography.labelLarge)
                }
            }
            if (onSelectAllShown != null || onDeselectShown != null) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 2.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onSelectAllShown != null) {
                        TextButton(
                            onClick = onSelectAllShown,
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier.heightIn(min = 36.dp),
                        ) {
                            Text(selectAllLabel, style = typography.labelLarge, color = scheme.primary)
                        }
                    }
                    if (onDeselectShown != null) {
                        TextButton(
                            onClick = onDeselectShown,
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier.heightIn(min = 36.dp),
                        ) {
                            Text("Deselect shown", style = typography.labelLarge, color = scheme.primary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BasketRoute(onBack: () -> Unit) {
    val viewModel: BasketViewModel = viewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    BasketScreen(
        state = state,
        onBack = onBack,
        onRemove = viewModel::remove,
        onClearAll = viewModel::clearAll,
        onAskDelete = viewModel::askDelete,
        onAskArchive = viewModel::askArchive,
        onDismissConfirm = viewModel::dismissConfirm,
        onConfirmAction = viewModel::confirmAction,
        onUndo = viewModel::undoDelete,
        onDismissSnackbar = viewModel::dismissSnackbar,
    )
}

@Composable
fun BasketScreen(
    state: BasketUiState,
    onBack: () -> Unit,
    onRemove: (BasketItem) -> Unit,
    onClearAll: () -> Unit,
    onAskDelete: () -> Unit,
    onAskArchive: () -> Unit,
    onDismissConfirm: () -> Unit,
    onConfirmAction: () -> Unit,
    onUndo: () -> Unit,
    onDismissSnackbar: (Long) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val prefs = remember { AppPreferences(context) }
    val retentionDays = remember { prefs.retentionDays }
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

    val totalBytes = state.items.sumOf { it.alloc }
    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (state.items.isNotEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
                    shape = RoundedCornerShape(28.dp),
                    color = scheme.surface,
                    shadowElevation = 10.dp,
                    border = BorderStroke(1.dp, scheme.outline.copy(alpha = 0.4f)),
                ) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(CountFormat.files(state.items.size.toLong()), style = typography.titleMedium, color = scheme.onSurface)
                                Text(
                                    buildString {
                                        append(ByteFormat.format(totalBytes))
                                        if (state.estimatedSaving > 0) append(" · est. save ${ByteFormat.format(state.estimatedSaving)}")
                                    },
                                    style = typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FilledTonalButton(
                                onClick = onAskArchive,
                                enabled = !state.busy,
                                shape = RoundedCornerShape(26.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            ) {
                                Icon(painterResource(R.drawable.ic_archive), contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Archive", style = typography.labelLarge, maxLines = 1)
                            }
                            Button(
                                onClick = onAskDelete,
                                enabled = !state.busy,
                                shape = RoundedCornerShape(26.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = scheme.error, contentColor = scheme.onError),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            ) {
                                Icon(painterResource(R.drawable.ic_delete), contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Trash", style = typography.labelLarge, maxLines = 1)
                            }
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        Column(Modifier.fillMaxSize().padding(innerPadding)) {
            Row(
                modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(start = 2.dp, end = 12.dp, top = 6.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back", tint = scheme.onBackground)
                }
                Text("Basket", style = typography.headlineMedium, color = scheme.onBackground, modifier = Modifier.weight(1f))
                if (state.items.isNotEmpty()) {
                    TextButton(onClick = onClearAll, enabled = !state.busy) {
                        Text("Clear all", style = typography.labelLarge, color = scheme.primary)
                    }
                }
                IconButton(onClick = { showInfo = true }) {
                    Icon(
                        painterResource(R.drawable.ic_info),
                        contentDescription = "About the basket",
                        tint = scheme.onSurfaceVariant,
                    )
                }
            }
            if (state.busy) {
                LinearProgressIndicator(Modifier.fillMaxWidth(), color = scheme.primary, trackColor = scheme.surfaceVariant)
            }
            if (state.items.isEmpty() && !state.busy) {
                EmptyBasket()
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().displayCutoutPadding(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                ) {
                    item(key = "intro") {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = scheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                        ) {
                            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                                Text(
                                    "${CountFormat.files(state.items.size.toLong())} · ${ByteFormat.format(totalBytes)}",
                                    style = typography.titleMedium,
                                    color = scheme.onSurface,
                                )
                                if (state.estimatedSaving > 0) {
                                    Text(
                                        "Estimated saving if archived or compressed: ${ByteFormat.format(state.estimatedSaving)}",
                                        style = typography.bodyMedium,
                                        color = scheme.primary,
                                    )
                                }
                            }
                        }
                    }
                    items(state.items, key = { "basket_${it.id}" }) { item ->
                        BasketRow(item = item, enabled = !state.busy, onRemove = { onRemove(item) })
                    }
                }
            }
        }
    }

    when (state.confirm) {
        BasketConfirm.DELETE -> AlertDialog(
            onDismissRequest = onDismissConfirm,
            shape = RoundedCornerShape(28.dp),
            containerColor = scheme.surface,
            titleContentColor = scheme.onSurface,
            textContentColor = scheme.onSurfaceVariant,
            title = {
                Text(
                    if (state.items.size == 1) "Move 1 item to Trash?" else "Move ${state.items.size} items to Trash?",
                    style = typography.titleLarge,
                )
            },
            text = {
                Text(
                    "They stay restorable from History for 30 days. Space is freed only after you purge the trash.",
                    style = typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = onConfirmAction,
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = scheme.error, contentColor = scheme.onError),
                ) {
                    Text("Move to Trash", style = typography.labelLarge)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissConfirm) {
                    Text("Cancel", style = typography.labelLarge, color = scheme.primary)
                }
            },
        )
        BasketConfirm.ARCHIVE -> {
            val estimatedZip = state.estimatedZipBytes.coerceAtMost(totalBytes)
            val estimatedSaving = (totalBytes - estimatedZip).coerceAtLeast(0)
            val lowSaving = estimatedSaving < totalBytes / 100
            AlertDialog(
                onDismissRequest = onDismissConfirm,
                shape = RoundedCornerShape(28.dp),
                containerColor = scheme.surface,
                titleContentColor = scheme.onSurface,
                textContentColor = scheme.onSurfaceVariant,
                title = {
                    Text(
                        if (state.items.size == 1) "Archive 1 item?" else "Archive ${state.items.size} items?",
                        style = typography.titleLarge,
                    )
                },
                text = {
                    Text(
                        buildString {
                            append("A ZIP will be saved to Internal storage / ${state.outputFolder}/. ")
                            append("Estimated zip size: ${ByteFormat.format(estimatedZip)}")
                            if (estimatedSaving > 0) {
                                append(" · estimated saving ${ByteFormat.format(estimatedSaving)}")
                            }
                            if (lowSaving) {
                                append(". Most of these files are already compressed, so the ZIP will save little space.")
                            }
                            append(" Originals move to Trash after the ZIP is verified; space is freed when you purge Trash.")
                        },
                        style = typography.bodyMedium,
                    )
                },
                confirmButton = {
                    Button(
                        onClick = onConfirmAction,
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = scheme.primary, contentColor = scheme.onPrimary),
                    ) {
                        Text(if (state.items.size == 1) "Archive item" else "Archive ${state.items.size} items", style = typography.labelLarge)
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismissConfirm) {
                        Text("Cancel", style = typography.labelLarge, color = scheme.primary)
                    }
                },
            )
        }
        null -> Unit
    }

    if (showInfo) {
        TrunkInfoSheet(
            title = "Basket",
            body = "Everything you pick from folders, categories, search and cleanup review waits here while you keep browsing — nothing moves until you confirm.\n\n" +
                "Archive saves a verified ZIP to Internal storage / ${prefs.defaultOutputFolder}/, then moves the originals to Trash. " +
                "Trash keeps items restorable for $retentionDays days; space is freed only when you purge Trash.\n\n" +
                "Savings estimates are guidance based on file type and size — each job verifies its own result. Compression runs from the Compress tools on the Clean tab.",
            onDismiss = { showInfo = false },
        )
    }
}

@Composable
private fun BasketRow(item: BasketItem, enabled: Boolean, onRemove: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val tone = toneFor(item.category)
    val root = remember { SafePaths.normalize(StorageRoots.primaryRoot()) }
    val parent = remember(item.path) {
        val parentPath = item.path.substringBeforeLast('/', "")
        if (parentPath.isEmpty()) "Internal storage" else runCatching { SafePaths.relativeTo(parentPath, root) }.getOrDefault(parentPath).ifEmpty { "Internal storage" }
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(tone.container),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(categoryIcon(item.category)),
                contentDescription = null,
                tint = tone.onContainer,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(item.name, style = typography.titleMedium, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "${categoryLabel(item.category)} · $parent",
                style = typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val estimate = remember(item.name, item.size) { SavingsEstimator.estimate(item.name, item.size) }
            if (estimate != null) {
                Text(
                    "Est. save ${ByteFormat.format(estimate.estimatedSavedBytes)} · ${estimate.method.label}",
                    style = typography.bodySmall,
                    color = scheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(ByteFormat.format(item.alloc), style = MonoStyle, color = scheme.onSurface, textAlign = TextAlign.End, maxLines = 1)
        IconButton(onClick = onRemove, enabled = enabled) {
            Icon(
                painterResource(R.drawable.ic_close),
                contentDescription = "Remove ${item.name} from basket",
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun EmptyBasket() {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(72.dp).clip(RoundedCornerShape(24.dp)).background(scheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.ic_folder), contentDescription = null, tint = scheme.onSecondaryContainer, modifier = Modifier.size(32.dp))
        }
        Spacer(Modifier.height(18.dp))
        Text("Your basket is empty", style = typography.titleLarge, color = scheme.onBackground)
        Spacer(Modifier.height(6.dp))
        Text(
            "Open a category, folder or search result and tap files to add them here. Your picks stay in the basket while you browse.",
            style = typography.bodyMedium,
            color = scheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
