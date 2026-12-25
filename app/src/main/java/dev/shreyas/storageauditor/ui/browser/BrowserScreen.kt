package dev.shreyas.storageauditor.ui.browser

import android.app.Application
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.shreyas.storageauditor.R
import dev.shreyas.storageauditor.data.SelectionBasket
import dev.shreyas.storageauditor.model.Category
import dev.shreyas.storageauditor.ui.basket.BasketSummaryBar
import dev.shreyas.storageauditor.ui.clean.ActiveFilterChips
import dev.shreyas.storageauditor.ui.clean.OptionDropdown
import dev.shreyas.storageauditor.ui.clean.TrunkInfoSheet
import dev.shreyas.storageauditor.ui.dashboard.categoryLabel
import dev.shreyas.storageauditor.ui.format.ByteFormat
import dev.shreyas.storageauditor.ui.format.CountFormat
import dev.shreyas.storageauditor.ui.theme.GroveSectionTitle
import dev.shreyas.storageauditor.ui.theme.LocalGroveAccent
import dev.shreyas.storageauditor.ui.theme.LocalGroveOutlineStrong
import dev.shreyas.storageauditor.ui.treemap.ExploreMapPane
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
        onToggleProtect = viewModel::toggleProtectFolder,
        onConfirmDelete = viewModel::confirmDelete,
        onDismissConfirm = viewModel::dismissConfirm,
        onLoadMore = viewModel::loadMore,
        onDismissSnackbar = viewModel::dismissSnackbar,
        onNavigateBack = viewModel::consumeNavigateBack,
        onQueryChange = viewModel::setQuery,
        onCategoryFilter = viewModel::setCategoryFilter,
        onSort = viewModel::setSort,
        onSelectAllShown = viewModel::selectAllShown,
        onDeselectShown = viewModel::deselectShown,
        onViewMode = viewModel::setViewMode,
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
    onToggleProtect: () -> Unit = {},
    onConfirmDelete: () -> Unit,
    onDismissConfirm: () -> Unit,
    onLoadMore: () -> Unit,
    onDismissSnackbar: (Long) -> Unit,
    onNavigateBack: () -> Unit,
    onQueryChange: (String) -> Unit,
    onCategoryFilter: (Category?) -> Unit,
    onSort: (BrowserSort) -> Unit,
    onSelectAllShown: () -> Unit = {},
    onDeselectShown: () -> Unit = {},
    onViewMode: (BrowserViewMode) -> Unit = {},
) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val snackbarHostState = remember { SnackbarHostState() }
    var previewFile by remember { mutableStateOf<BrowserFile?>(null) }
    var showInfo by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }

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

    val activeFilters: List<Pair<String, () -> Unit>> = buildList {
        if (showSearch) {
            state.categoryFilter?.let { category ->
                add(categoryLabel(category) to { onCategoryFilter(null) })
            }
            if (state.sort != BrowserSort.SIZE_DESC) {
                add("Sort: ${state.sort.label}" to { onSort(BrowserSort.SIZE_DESC) })
            }
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (basketIds.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    BasketSummaryBar(
                        count = basketIds.size,
                        bytes = basketBytes,
                        onReview = onOpenBasket,
                        onSelectAllShown = onSelectAllShown,
                        onDeselectShown = onDeselectShown,
                        selectAllLabel = if (state.totalCount > SELECT_CAP) "Select top 3,000" else "Select all shown",
                    )
                }
            }
        },
    ) { innerPadding ->
        Column(Modifier.fillMaxSize().padding(innerPadding)) {
            // One compact title row: title, optional List/Map switch (Explore), and ⓘ for details/actions.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = if (canGoBack) 2.dp else 16.dp, end = 6.dp, top = 4.dp, bottom = 2.dp),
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
                if (showSearch) {
                    ViewToggleCompact(mode = state.viewMode, onMode = onViewMode)
                }
                IconButton(onClick = { showInfo = true }) {
                    Icon(
                        painter = painterResource(R.drawable.ic_info),
                        contentDescription = "About ${state.title.ifEmpty { "this list" }}",
                        tint = scheme.onSurfaceVariant,
                    )
                }
            }
            if (state.loading || state.busy) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().height(2.dp),
                    color = scheme.primary,
                    trackColor = Color.Transparent,
                )
            }

            when {
                showSearch && state.viewMode == BrowserViewMode.MAP -> {
                    Column(Modifier.fillMaxSize().displayCutoutPadding().verticalScroll(rememberScrollState())) {
                        ExploreMapPane(onOpenFile = { previewFile = it })
                    }
                }
                state.loading && state.files.isEmpty() && state.folders.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = scheme.primary)
                    }
                }
                else -> {
                    if (showSearch) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            GroveSearchField(
                                value = state.query,
                                onValueChange = onQueryChange,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(2.dp))
                            // Filter + sort live in one bottom sheet; the badge shows how many options are active.
                            Box(contentAlignment = Alignment.TopEnd) {
                                IconButton(onClick = { showFilterSheet = true }, modifier = Modifier.size(48.dp)) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_sort),
                                        contentDescription = "Filter and sort",
                                        tint = if (activeFilters.isNotEmpty()) scheme.primary else scheme.onSurfaceVariant,
                                    )
                                }
                                if (activeFilters.isNotEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 6.dp, end = 4.dp)
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(scheme.primary),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            activeFilters.size.toString(),
                                            style = typography.labelSmall,
                                            color = scheme.onPrimary,
                                        )
                                    }
                                }
                            }
                        }
                        ActiveFilterChips(
                            filters = activeFilters,
                            onClearAll = {
                                onCategoryFilter(null)
                                onSort(BrowserSort.SIZE_DESC)
                            },
                        )
                    }
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize().displayCutoutPadding(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 0.dp, bottom = 24.dp),
                    ) {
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
                        if (state.totalCount > 0 || state.totalAlloc > 0) {
                            item(key = "meta") {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        metaText(state),
                                        style = typography.bodySmall,
                                        color = scheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (state.isProtected) {
                                        Icon(
                                            painterResource(R.drawable.ic_shield),
                                            contentDescription = null,
                                            tint = scheme.primary,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Spacer(Modifier.width(3.dp))
                                        Text("Protected", style = typography.labelSmall, color = scheme.primary)
                                    }
                                }
                            }
                        }
                        if (state.folders.isNotEmpty()) {
                            item(key = "folders_title") {
                                GroveSectionTitle(
                                    text = "Folders",
                                    accent = LocalGroveAccent.current,
                                    modifier = Modifier.padding(top = 14.dp, bottom = 6.dp),
                                )
                            }
                            items(state.folders, key = { "folder_${it.id}" }) { folder ->
                                FolderBrowserRow(folder = folder, onClick = { onOpenFolder(folder.path) })
                            }
                        }
                        if (!state.deadFolder) {
                            item(key = "files_title") {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    GroveSectionTitle(
                                        text = if (state.folders.isNotEmpty()) "Files in this folder" else "Files",
                                        accent = scheme.tertiary,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (!showSearch) {
                                        OptionDropdown(
                                            label = state.sort.label,
                                            options = BrowserSort.entries.map { it to it.label },
                                            selected = state.sort,
                                            onSelect = onSort,
                                        )
                                    }
                                }
                            }
                            if (state.files.isEmpty() && !state.loading && state.loadError == null) {
                                item(key = "empty") { EmptyFilesState(state = state) }
                            }
                            items(state.files, key = { "file_${it.id}" }) { file ->
                                FileBrowserRow(
                                    file = file,
                                    selected = file.id in basketIds,
                                    onToggle = { onToggleBasket(file) },
                                    onPreview = { previewFile = file },
                                    isProtected = file.id in state.protectedIds,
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

    val preview = previewFile
    if (preview != null) {
        val inBasket = preview.id in basketIds
        val locked = preview.id in state.protectedIds
        PreviewDialog(
            file = preview,
            actionLabel = when {
                locked -> "Protected backup"
                inBasket -> "Remove from basket"
                else -> "Add to basket"
            },
            actionEmphasized = !inBasket && !locked,
            actionEnabled = !locked,
            onAction = { onToggleBasket(preview) },
            onDismiss = { previewFile = null },
        )
    }

    if (showInfo) {
        TrunkInfoSheet(
            title = state.title.ifEmpty { "About this list" },
            body = state.explanation.ifEmpty { "Browse files here. Tap a row to preview it, and tick the circle to add it to your basket." },
            stats = infoStats(state),
            onDismiss = { showInfo = false },
            actions = {
                if (state.canProtect) {
                    OutlinedButton(
                        onClick = {
                            onToggleProtect()
                            showInfo = false
                        },
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                    ) {
                        Icon(painterResource(R.drawable.ic_shield), contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (state.isProtected) "Unprotect folder" else "Protect folder", style = typography.labelLarge)
                    }
                }
                if (state.canDeleteFolder) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            showInfo = false
                            onAskDeleteFolder()
                        },
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                        border = BorderStroke(1.dp, scheme.error.copy(alpha = 0.65f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = scheme.error),
                    ) {
                        Icon(painterResource(R.drawable.ic_delete), contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Move folder to Trash", style = typography.labelLarge)
                    }
                }
            },
        )
    }
    if (showFilterSheet) {
        BrowserFilterSheet(
            state = state,
            onCategoryFilter = onCategoryFilter,
            onSort = onSort,
            onDismiss = { showFilterSheet = false },
        )
    }
}

private const val SELECT_CAP = 3000

private fun metaText(state: BrowserUiState): String = buildString {
    append(ByteFormat.format(state.totalAlloc))
    append(" · ")
    append(CountFormat.files(state.totalCount.toLong()))
    if (state.largest > 0) {
        append(" · largest ")
        append(ByteFormat.format(state.largest))
    }
    if (state.oldest > 0 && state.newest > 0) {
        append(" · ")
        append(monthYearLabel(state.oldest))
        append(" – ")
        append(monthYearLabel(state.newest))
    }
}

private fun infoStats(state: BrowserUiState): List<Pair<String, String>> = buildList {
    if (state.totalCount > 0 || state.totalAlloc > 0) {
        add("Size" to ByteFormat.format(state.totalAlloc))
        add("Files" to CountFormat.files(state.totalCount.toLong()))
        if (state.largest > 0) add("Largest" to ByteFormat.format(state.largest))
        if (state.oldest > 0 && state.newest > 0) {
            add("Dates" to "${monthYearLabel(state.oldest)} – ${monthYearLabel(state.newest)}")
        }
    }
}

private fun monthYearLabel(ms: Long): String =
    SimpleDateFormat("MMM yyyy", Locale.getDefault()).format(Date(ms))

/** Compact two-icon List / Map switch that lives in the Explore title row. */
@Composable
private fun ViewToggleCompact(mode: BrowserViewMode, onMode: (BrowserViewMode) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = scheme.surface.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, scheme.outline.copy(alpha = 0.6f)),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(2.dp)) {
            ViewToggleItem(
                selected = mode == BrowserViewMode.LIST,
                icon = R.drawable.ic_list,
                label = "List view",
                onClick = { onMode(BrowserViewMode.LIST) },
            )
            ViewToggleItem(
                selected = mode == BrowserViewMode.MAP,
                icon = R.drawable.ic_grid,
                label = "Map view",
                onClick = { onMode(BrowserViewMode.MAP) },
            )
        }
    }
}

@Composable
private fun ViewToggleItem(selected: Boolean, icon: Int, label: String, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val background by animateColorAsState(
        targetValue = if (selected) scheme.primary else Color.Transparent,
        animationSpec = tween(180),
        label = "viewToggleBg",
    )
    val tint by animateColorAsState(
        targetValue = if (selected) scheme.onPrimary else scheme.onSurfaceVariant,
        animationSpec = tween(180),
        label = "viewToggleTint",
    )
    Box(
        modifier = Modifier
            .size(width = 46.dp, height = 42.dp)
            .clip(RoundedCornerShape(17.dp))
            .background(background)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
    }
}

/** One bottom sheet holds all Explore filters and sort choices; the list stays visible behind it. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun BrowserFilterSheet(
    state: BrowserUiState,
    onCategoryFilter: (Category?) -> Unit,
    onSort: (BrowserSort) -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = scheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Text("Filter & sort", style = typography.titleLarge, color = scheme.onSurface)
            Spacer(Modifier.height(14.dp))
            Text("Category", style = typography.titleMedium, color = scheme.onSurface)
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                FilterChip(
                    selected = state.categoryFilter == null,
                    onClick = { onCategoryFilter(null) },
                    label = { Text("All", style = typography.labelLarge) },
                    shape = RoundedCornerShape(20.dp),
                )
                Category.entries.forEach { category ->
                    FilterChip(
                        selected = state.categoryFilter == category,
                        onClick = { onCategoryFilter(if (state.categoryFilter == category) null else category) },
                        label = { Text(categoryLabel(category), style = typography.labelLarge) },
                        shape = RoundedCornerShape(20.dp),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("Sort by", style = typography.titleMedium, color = scheme.onSurface)
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                BrowserSort.entries.forEach { sort ->
                    FilterChip(
                        selected = state.sort == sort,
                        onClick = { onSort(sort) },
                        label = { Text(sort.label, style = typography.labelLarge) },
                        shape = RoundedCornerShape(20.dp),
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = {
                        onCategoryFilter(null)
                        onSort(BrowserSort.SIZE_DESC)
                    },
                ) {
                    Text("Reset", style = typography.labelLarge, color = scheme.primary)
                }
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = scheme.primary, contentColor = scheme.onPrimary),
                ) {
                    Text(
                        if (state.loading) "Show results" else "Show ${CountFormat.format(state.totalCount.toLong())} ${if (state.totalCount == 1) "file" else "files"}",
                        style = typography.labelLarge,
                    )
                }
            }
        }
    }
}

/** Compact filled search bar with a soft border — lighter than a full outlined field. */
@Composable
private fun GroveSearchField(value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    val shape = RoundedCornerShape(26.dp)
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(scheme.surface.copy(alpha = 0.9f))
            .border(1.dp, scheme.outline.copy(alpha = 0.75f), shape)
            .padding(start = 14.dp, end = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_search),
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(
                    "Search files or folders",
                    style = typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = typography.bodyMedium.copy(color = scheme.onSurface),
                cursorBrush = SolidColor(scheme.primary),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (value.isNotEmpty()) {
            IconButton(onClick = { onValueChange("") }, modifier = Modifier.size(40.dp)) {
                Icon(
                    painter = painterResource(R.drawable.ic_close),
                    contentDescription = "Clear search",
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
