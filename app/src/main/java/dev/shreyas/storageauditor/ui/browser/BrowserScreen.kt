package dev.shreyas.storageauditor.ui.browser

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.shreyas.storageauditor.R
import dev.shreyas.storageauditor.data.SelectionBasket
import dev.shreyas.storageauditor.ui.basket.BasketSummaryBar

@Composable
fun BrowserRoute(
    target: BrowserTarget,
    onBack: (() -> Unit)? = null,
    onOpenFolder: (String) -> Unit = {},
    onOpenBasket: () -> Unit = {},
) {
    val app = LocalContext.current.applicationContext as Application
    val key = when (target) {
        is BrowserTarget.CategoryTarget -> "category_${target.category.name}"
        is BrowserTarget.FolderTarget -> "folder_${target.path}"
        BrowserTarget.AllFiles -> "all_files"
    }
    val viewModel: BrowserViewModel = viewModel(
        key = key,
        factory = remember(target) { BrowserViewModelFactory(app, target) },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    val basket by SelectionBasket.items.collectAsStateWithLifecycle()
    BrowserScreen(
        state = state,
        basketIds = basket.keys,
        basketBytes = basket.values.sumOf { it.alloc },
        showSearch = target == BrowserTarget.AllFiles,
        canGoBack = onBack != null,
        onBack = { onBack?.invoke() },
        onOpenFolder = onOpenFolder,
        onOpenBasket = onOpenBasket,
        onToggleBasket = viewModel::toggleBasket,
        onAskDeleteFolder = viewModel::askDeleteFolder,
        onConfirmDelete = viewModel::confirmDelete,
        onDismissConfirm = viewModel::dismissConfirm,
        onLoadMore = viewModel::loadMore,
        onDismissSnackbar = viewModel::dismissSnackbar,
        onNavigateBack = viewModel::consumeNavigateBack,
        onQueryChange = viewModel::setQuery,
        onCategoryFilter = viewModel::setCategoryFilter,
    )
}

@Composable
fun BrowserScreen(
    state: BrowserUiState,
    basketIds: Set<Long>,
    basketBytes: Long,
    showSearch: Boolean,
    canGoBack: Boolean,
    onBack: () -> Unit,
    onOpenFolder: (String) -> Unit,
    onOpenBasket: () -> Unit,
    onToggleBasket: (BrowserFile) -> Unit,
    onAskDeleteFolder: () -> Unit,
    onConfirmDelete: () -> Unit,
    onDismissConfirm: () -> Unit,
    onLoadMore: () -> Unit,
    onDismissSnackbar: (Long) -> Unit,
    onNavigateBack: () -> Unit,
    onQueryChange: (String) -> Unit,
    onCategoryFilter: (dev.shreyas.storageauditor.model.Category?) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.snackbar?.id) {
        val snackbar = state.snackbar ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(
            message = snackbar.message,
            actionLabel = null,
            withDismissAction = true,
            duration = SnackbarDuration.Short,
        )
        onDismissSnackbar(snackbar.id)
    }

    LaunchedEffect(state.navigateBack) {
        if (state.navigateBack) {
            onNavigateBack()
            onBack()
        }
    }

    val listState = rememberLazyListState()
    val shouldLoadMore by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            last >= info.totalItemsCount - 6
        }
    }
    LaunchedEffect(shouldLoadMore, state.hasMore, state.loadingMore, state.loading) {
        if (shouldLoadMore && state.hasMore && !state.loadingMore && !state.loading) onLoadMore()
    }

    Scaffold(
        containerColor = scheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (basketIds.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    BasketSummaryBar(
                        count = basketIds.size,
                        bytes = basketBytes,
                        onReview = onOpenBasket,
                    )
                }
            }
        },
    ) { innerPadding ->
        Column(Modifier.fillMaxSize().padding(innerPadding)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = if (canGoBack) 2.dp else 16.dp, end = 12.dp, top = 6.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (canGoBack) {
                    IconButton(onClick = onBack) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = "Back",
                            tint = scheme.onBackground,
                        )
                    }
                }
                Text(
                    text = state.title.ifEmpty { "Trunk" },
                    style = typography.headlineMedium,
                    color = scheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
            if (state.busy) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = scheme.primary,
                    trackColor = scheme.surfaceVariant,
                )
            }
            when {
                state.loading && state.files.isEmpty() && state.folders.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = scheme.primary)
                    }
                }
                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize().displayCutoutPadding(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                    ) {
                        item(key = "header") {
                            HeaderCard(state = state, onAskDeleteFolder = onAskDeleteFolder)
                        }
                        if (state.loadError != null) {
                            item(key = "load_error") {
                                Text(
                                    state.loadError,
                                    style = typography.bodyMedium,
                                    color = scheme.error,
                                    modifier = Modifier.padding(vertical = 12.dp),
                                )
                            }
                        }
                        if (showSearch) {
                            item(key = "search") {
                                BrowseSearch(
                                    query = state.query,
                                    selectedCategory = state.categoryFilter,
                                    onQueryChange = onQueryChange,
                                    onCategoryFilter = onCategoryFilter,
                                )
                            }
                        }
                        if (state.folders.isNotEmpty()) {
                            item(key = "folders_title") { SectionHeading("Folders") }
                            items(state.folders, key = { "folder_${it.id}" }) { folder ->
                                FolderBrowserRow(folder = folder, onClick = { onOpenFolder(folder.path) })
                            }
                        }
                        if (!state.deadFolder) {
                            item(key = "files_title") {
                                SectionHeading(
                                    when {
                                        state.folders.isNotEmpty() -> "Files in this folder"
                                        showSearch -> "Files"
                                        else -> "Files, largest first"
                                    },
                                )
                            }
                            if (state.files.isEmpty() && !state.loading && state.loadError == null) {
                                item(key = "empty") { EmptyFilesState(state = state) }
                            }
                            items(state.files, key = { "file_${it.id}" }) { file ->
                                FileBrowserRow(
                                    file = file,
                                    selected = file.id in basketIds,
                                    onClick = { onToggleBasket(file) },
                                )
                            }
                            if (state.loadingMore) {
                                item(key = "loading_more") {
                                    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(24.dp),
                                            strokeWidth = 2.dp,
                                            color = scheme.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val prompt = state.confirm
    if (prompt != null) {
        AlertDialog(
            onDismissRequest = onDismissConfirm,
            shape = RoundedCornerShape(28.dp),
            containerColor = scheme.surface,
            titleContentColor = scheme.onSurface,
            textContentColor = scheme.onSurfaceVariant,
            title = { Text(prompt.title, style = typography.titleLarge) },
            text = { Text(prompt.body, style = typography.bodyMedium) },
            confirmButton = {
                Button(
                    onClick = onConfirmDelete,
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = scheme.error, contentColor = scheme.onError),
                ) {
                    Text(prompt.confirmLabel, style = typography.labelLarge)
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
