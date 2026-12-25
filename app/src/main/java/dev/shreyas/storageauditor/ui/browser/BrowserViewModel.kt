package dev.shreyas.storageauditor.ui.browser

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dev.shreyas.storageauditor.core.SafePaths
import dev.shreyas.storageauditor.core.StorageRoots
import dev.shreyas.storageauditor.data.AppPreferences
import dev.shreyas.storageauditor.data.BasketItem
import dev.shreyas.storageauditor.data.SelectionBasket
import dev.shreyas.storageauditor.data.db.AppDatabase
import dev.shreyas.storageauditor.data.db.BrowseFileRow
import dev.shreyas.storageauditor.model.Category
import dev.shreyas.storageauditor.scan.AndroidStatProvider
import dev.shreyas.storageauditor.scan.ScanCoordinator
import dev.shreyas.storageauditor.trash.TrashManager
import dev.shreyas.storageauditor.ui.dashboard.categoryLabel
import dev.shreyas.storageauditor.ui.format.ByteFormat
import dev.shreyas.storageauditor.ui.format.CountFormat
import dev.shreyas.storageauditor.ui.sound.Sfx
import dev.shreyas.storageauditor.ui.sound.SoundFx
import androidx.sqlite.db.SimpleSQLiteQuery
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface BrowserTarget {
    data class CategoryTarget(val category: Category) : BrowserTarget
    data class FolderTarget(val path: String) : BrowserTarget
    data object AllFiles : BrowserTarget
}

enum class BrowserViewMode { LIST, MAP }

enum class BrowserSort(val label: String) {
    SIZE_DESC("Largest first"),
    SIZE_ASC("Smallest first"),
    NEWEST("Newest first"),
    OLDEST("Oldest first"),
    NAME("Name A–Z"),
}

data class BrowserFile(
    val id: Long,
    val name: String,
    val path: String,
    val size: Long,
    val alloc: Long,
    val mtime: Long,
    val category: Category,
)

data class BrowserFolder(
    val id: Long,
    val name: String,
    val path: String,
    val alloc: Long,
    val fileCount: Int,
)

data class BrowserSnackbar(val id: Long, val message: String)

data class DeletePrompt(
    val title: String,
    val body: String,
    val confirmLabel: String,
    val fileIds: List<Long>,
    val folderPath: String?,
)

data class BrowserUiState(
    val title: String = "",
    val explanation: String = "",
    val totalCount: Int = 0,
    val totalAlloc: Long = 0,
    val largest: Long = 0,
    val oldest: Long = 0,
    val newest: Long = 0,
    val files: List<BrowserFile> = emptyList(),
    val folders: List<BrowserFolder> = emptyList(),
    val hasMore: Boolean = false,
    val loading: Boolean = true,
    val loadingMore: Boolean = false,
    val busy: Boolean = false,
    val query: String = "",
    val categoryFilter: Category? = null,
    val sort: BrowserSort = BrowserSort.SIZE_DESC,
    val viewMode: BrowserViewMode = BrowserViewMode.LIST,
    val busyAction: Boolean = false,
    val confirm: DeletePrompt? = null,
    val snackbar: BrowserSnackbar? = null,
    val canDeleteFolder: Boolean = false,
    val isProtected: Boolean = false,
    val canProtect: Boolean = false,
    val protectedIds: Set<Long> = emptySet(),
    val folderPath: String? = null,
    val deadFolder: Boolean = false,
    val navigateBack: Boolean = false,
    val loadError: String? = null,
)

class BrowserViewModel(
    application: Application,
    private val target: BrowserTarget,
) : AndroidViewModel(application) {
    private val db = AppDatabase.get(application)
    private val fileDao = db.fileDao()
    private val folderDao = db.folderDao()
    private val trash = TrashManager(application, db)
    private val prefs = AppPreferences(application)
    private val coordinator = ScanCoordinator(
        db = db,
        statProvider = AndroidStatProvider(),
        root = StorageRoots.primaryRoot(),
        appPackage = application.packageName,
    )
    private val root = SafePaths.normalize(StorageRoots.primaryRoot())

    private val _state = MutableStateFlow(BrowserUiState())
    val state: StateFlow<BrowserUiState> = _state.asStateFlow()

    private var snackbarSeq = 0L
    private var searchJob: Job? = null
    private var currentFolderId: Long? = null

    init {
        loadInitial()
        // Any finished scan (auto-refresh, cleanup elsewhere) refreshes the visible list.
        viewModelScope.launch {
            ScanCoordinator.dataVersion.drop(1).collect {
                if (!_state.value.busy) loadInitialInternal()
            }
        }
    }

    fun loadInitial() {
        viewModelScope.launch { loadInitialInternal() }
    }

    fun loadMore() {
        val current = _state.value
        if (current.loading || current.loadingMore || !current.hasMore) return
        _state.update { it.copy(loadingMore = true) }
        viewModelScope.launch {
            val next = withContext(Dispatchers.IO) {
                runCatching { fetchFiles(current.sort, current.query, current.categoryFilter, current.files.size) }.getOrNull()
            }
            if (next == null) {
                _state.update { it.copy(loadingMore = false) }
                return@launch
            }
            _state.update {
                it.copy(
                    files = it.files + next,
                    hasMore = next.size >= PAGE,
                    loadingMore = false,
                )
            }
        }
    }

    fun toggleBasket(file: BrowserFile) {
        SelectionBasket.toggle(
            BasketItem(
                id = file.id,
                name = file.name,
                path = file.path,
                size = file.size,
                alloc = file.alloc,
                category = file.category,
            ),
        )
    }

    /** Protects or unprotects the folder currently shown (folder screens only). */
    fun toggleProtectFolder() {
        val current = _state.value
        val folderPath = current.folderPath ?: return
        if (!current.canProtect) return
        val protect = !current.isProtected
        if (protect) prefs.protectFolder(folderPath) else prefs.unprotectFolder(folderPath)
        SoundFx.play(getApplication(), if (protect) Sfx.CONFIRM else Sfx.DESELECT)
        val normalized = SafePaths.normalize(folderPath)
        _state.update {
            it.copy(
                isProtected = protect,
                canDeleteFolder = !protect && trash.isAllowedFolderForWholeDelete(normalized),
                snackbar = nextSnackbar(
                    if (protect) "Folder protected — Trash is blocked for it and everything inside it"
                    else "Folder unprotected — it can move to Trash again",
                ),
            )
        }
    }

    fun askDeleteFolder() {
        val current = _state.value
        val folderPath = current.folderPath ?: return
        if (!current.canDeleteFolder) return
        _state.update {
            it.copy(
                confirm = DeletePrompt(
                    title = "Move “${current.title}” to Trash?",
                    body = "The folder and everything inside it moves to Trash. You can restore it for ${prefs.retentionDays} days. Space is freed only after you purge the trash.",
                    confirmLabel = "Move folder to Trash",
                    fileIds = emptyList(),
                    folderPath = folderPath,
                ),
            )
        }
    }

    fun dismissConfirm() {
        _state.update { it.copy(confirm = null) }
    }

    fun confirmDelete() {
        val prompt = _state.value.confirm ?: return
        val folderPath = prompt.folderPath ?: run {
            _state.update { it.copy(confirm = null) }
            return
        }
        _state.update { it.copy(confirm = null, busy = true) }
        viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching { trash.moveToTrash(listOf(folderPath)) }.getOrNull()
            }
            if (outcome == null || outcome.movedIds.isEmpty()) {
                val message = outcome?.errors?.firstOrNull()?.let { "Couldn’t move: $it" }
                    ?: "Couldn’t move the folder to Trash. Try again."
                _state.update { it.copy(busy = false, snackbar = nextSnackbar(message)) }
                return@launch
            }
            withContext(Dispatchers.IO) { runCatching { coordinator.scan() } }
            _state.update {
                it.copy(
                    busy = false,
                    snackbar = nextSnackbar("Folder moved to Trash"),
                    navigateBack = true,
                )
            }
        }
    }

    fun dismissSnackbar(id: Long) {
        _state.update { if (it.snackbar?.id == id) it.copy(snackbar = null) else it }
    }

    fun consumeNavigateBack() {
        _state.update { it.copy(navigateBack = false) }
    }

    fun setQuery(query: String) {
        if (target != BrowserTarget.AllFiles) return
        _state.update { it.copy(query = query) }
        scheduleReload()
    }

    fun setCategoryFilter(category: Category?) {
        if (target != BrowserTarget.AllFiles) return
        _state.update { it.copy(categoryFilter = category) }
        scheduleReload()
    }

    fun setSort(sort: BrowserSort) {
        if (_state.value.sort == sort) return
        _state.update { it.copy(sort = sort) }
        searchJob?.cancel()
        viewModelScope.launch { loadInitialInternal() }
    }

    fun setViewMode(mode: BrowserViewMode) {
        if (target != BrowserTarget.AllFiles) return
        _state.update { it.copy(viewMode = mode) }
    }

    /** Adds every file currently matching this screen's filter (up to [SELECT_CAP]) to the basket. */
    fun selectAllShown() {
        if (_state.value.busyAction) return
        _state.update { it.copy(busyAction = true) }
        viewModelScope.launch {
            val rows = withContext(Dispatchers.IO) {
                runCatching { matchingRows(SELECT_CAP) }.getOrDefault(emptyList())
            }
            SelectionBasket.addAll(rows.map {
                BasketItem(id = it.id, name = it.name, path = it.path, size = it.size, alloc = it.alloc, category = it.category)
            })
            _state.update {
                it.copy(
                    busyAction = false,
                    snackbar = nextSnackbar(
                        if (rows.isEmpty()) "Nothing to select here" else "Added ${rows.size} ${if (rows.size == 1) "file" else "files"} to the basket",
                    ),
                )
            }
        }
    }

    /** Removes the files matching this screen's filter from the basket. */
    fun deselectShown() {
        if (_state.value.busyAction) return
        _state.update { it.copy(busyAction = true) }
        viewModelScope.launch {
            val ids = withContext(Dispatchers.IO) {
                runCatching { matchingIds() }.getOrDefault(emptyList())
            }
            val before = SelectionBasket.items.value.size
            SelectionBasket.removeAll(ids)
            val removed = before - SelectionBasket.items.value.size
            _state.update {
                it.copy(
                    busyAction = false,
                    snackbar = nextSnackbar(
                        if (removed == 0) "No files from this list were in the basket" else "Removed $removed ${if (removed == 1) "file" else "files"} from the basket",
                    ),
                )
            }
        }
    }

    /** WHERE clause shared by paging, Select all and Deselect shown. */
    private fun buildFilter(): Pair<String, List<Any?>> {
        val sql = StringBuilder(" WHERE 1 = 1")
        val args = ArrayList<Any?>()
        when (target) {
            is BrowserTarget.CategoryTarget -> {
                sql.append(" AND category = ?")
                args.add(target.category.name)
            }
            is BrowserTarget.FolderTarget -> {
                val folderId = currentFolderId
                if (folderId == null) {
                    sql.append(" AND 0 = 1")
                } else {
                    sql.append(" AND folder_id = ?")
                    args.add(folderId)
                }
            }
            BrowserTarget.AllFiles -> {
                val current = _state.value
                if (current.categoryFilter != null) {
                    sql.append(" AND category = ?")
                    args.add(current.categoryFilter.name)
                }
                if (current.query.isNotEmpty()) {
                    sql.append(" AND (name LIKE '%' || ? || '%' OR path LIKE '%' || ? || '%')")
                    args.add(current.query)
                    args.add(current.query)
                }
            }
        }
        return sql.toString() to args
    }

    private suspend fun matchingRows(limit: Int): List<BrowseFileRow> {
        val (where, filterArgs) = buildFilter()
        // Bulk selection never includes protected backups (msgstore etc.).
        val sql = "SELECT id, name, path, size, alloc, mtime, category FROM files$where AND protected_kind = 'NONE' ORDER BY alloc DESC, id ASC LIMIT ?"
        return fileDao.browseRaw(SimpleSQLiteQuery(sql, (filterArgs + limit).toTypedArray()))
    }

    private suspend fun matchingIds(): List<Long> = withContext(Dispatchers.IO) {
        val (where, filterArgs) = buildFilter()
        val sql = "SELECT id FROM files$where AND protected_kind = 'NONE'"
        val ids = ArrayList<Long>()
        db.openHelper.readableDatabase.query(SimpleSQLiteQuery(sql, filterArgs.toTypedArray())).use { cursor ->
            while (cursor.moveToNext()) ids.add(cursor.getLong(0))
        }
        ids
    }

    private suspend fun protectedBackupIds(): Set<Long> = withContext(Dispatchers.IO) {
        val ids = HashSet<Long>()
        runCatching {
            db.openHelper.readableDatabase.query("SELECT id FROM files WHERE protected_kind != 'NONE'").use { cursor ->
                while (cursor.moveToNext()) ids.add(cursor.getLong(0))
            }
        }
        ids
    }

    private fun scheduleReload() {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(250)
            loadInitialInternal()
        }
    }

    private suspend fun loadInitialInternal() {
        _state.update { it.copy(loading = true, loadingMore = false, loadError = null) }
        val snapshot = _state.value
        val loaded = withContext(Dispatchers.IO) {
            runCatching { buildLoadedState(snapshot.sort, snapshot.query, snapshot.categoryFilter) }.getOrNull()
        }
        if (loaded == null) {
            _state.update { it.copy(loading = false, loadError = "Couldn’t load files. Try again.") }
            return
        }
        _state.update { current ->
            loaded.copy(
                busy = current.busy,
                busyAction = current.busyAction,
                snackbar = current.snackbar,
                navigateBack = current.navigateBack,
                viewMode = current.viewMode,
            )
        }
    }

    private suspend fun buildLoadedState(sort: BrowserSort, query: String, categoryFilter: Category?): BrowserUiState {
        return when (target) {
            is BrowserTarget.CategoryTarget -> {
                val category = target.category
                val stats = fileDao.browseStats(category, "")
                val totalStorageFiles = fileDao.totalAlloc()
                val files = fetchFiles(sort, "", null, 0)
                val share = if (totalStorageFiles > 0) {
                    CountFormat.percent(stats.totalAlloc.toFloat() / totalStorageFiles.toFloat())
                } else {
                    "0%"
                }
                BrowserUiState(
                    title = categoryLabel(category),
                    explanation = "${categoryExplanation(category)} They take ${ByteFormat.format(stats.totalAlloc)}, $share of your files’ space. Tap a file to add it to your basket; tap its thumbnail to preview.",
                    totalCount = stats.count,
                    totalAlloc = stats.totalAlloc,
                    largest = stats.largest,
                    oldest = stats.oldest,
                    newest = stats.newest,
                    files = files,
                    hasMore = files.size >= PAGE,
                    loading = false,
                    query = "",
                    categoryFilter = null,
                    sort = sort,
                    protectedIds = protectedBackupIds(),
                )
            }
            is BrowserTarget.FolderTarget -> {
                val normalized = SafePaths.normalize(target.path)
                val folder = folderDao.findByPath(normalized)
                if (folder == null) {
                    currentFolderId = null
                    BrowserUiState(
                        title = normalized.substringAfterLast('/').ifEmpty { "Folder" },
                        explanation = "This folder is no longer in the index. Scan storage again to refresh.",
                        loading = false,
                        deadFolder = true,
                        folderPath = normalized,
                    )
                } else {
                    currentFolderId = folder.id
                    val children = folderDao.childrenWithStats(folder.id)
                    val files = fetchFiles(sort, "", null, 0)
                    val relative = SafePaths.relativeTo(normalized, root)
                    val protectedFolder = prefs.isProtected(normalized)
                    BrowserUiState(
                        title = if (normalized == root) "Internal storage" else folder.name,
                        explanation = if (relative.isEmpty()) {
                            "Everything indexed on shared storage. Open folders below, tap files to add them to your basket, or tap a thumbnail to preview."
                        } else {
                            "Everything stored in this folder, including its subfolders (${relative}). Open folders, tap files to add them to your basket, tap a thumbnail to preview, or move the whole folder to Trash."
                        },
                        totalCount = folder.fileCount,
                        totalAlloc = folder.alloc,
                        files = files,
                        folders = children.map { BrowserFolder(it.id, it.name, it.path, it.alloc, it.fileCount) },
                        hasMore = files.size >= PAGE,
                        loading = false,
                        sort = sort,
                        protectedIds = protectedBackupIds(),
                        canDeleteFolder = !protectedFolder && trash.isAllowedFolderForWholeDelete(normalized),
                        isProtected = protectedFolder,
                        canProtect = normalized != root,
                        folderPath = normalized,
                    )
                }
            }
            BrowserTarget.AllFiles -> {
                val stats = fileDao.browseStats(categoryFilter, query)
                val files = fetchFiles(sort, query, categoryFilter, 0)
                BrowserUiState(
                    title = "Explore",
                    explanation = "Search and browse everything Trunk indexed on shared storage. Tap files to add them to your basket; tap a thumbnail to preview.",
                    totalCount = stats.count,
                    totalAlloc = stats.totalAlloc,
                    largest = stats.largest,
                    oldest = stats.oldest,
                    newest = stats.newest,
                    files = files,
                    hasMore = files.size >= PAGE,
                    loading = false,
                    query = query,
                    categoryFilter = categoryFilter,
                    sort = sort,
                    protectedIds = protectedBackupIds(),
                )
            }
        }
    }

    private suspend fun fetchFiles(sort: BrowserSort, query: String, categoryFilter: Category?, offset: Int): List<BrowserFile> {
        val (where, filterArgs) = buildFilter()
        val order = when (sort) {
            BrowserSort.SIZE_DESC -> "alloc DESC, id ASC"
            BrowserSort.SIZE_ASC -> "alloc ASC, id ASC"
            BrowserSort.NEWEST -> "mtime DESC, id ASC"
            BrowserSort.OLDEST -> "mtime ASC, id ASC"
            BrowserSort.NAME -> "name COLLATE NOCASE ASC, id ASC"
        }
        val sql = "SELECT id, name, path, size, alloc, mtime, category FROM files$where ORDER BY $order LIMIT ? OFFSET ?"
        val args = filterArgs + PAGE + offset
        val rows: List<BrowseFileRow> = fileDao.browseRaw(SimpleSQLiteQuery(sql, args.toTypedArray()))
        return rows.map { BrowserFile(it.id, it.name, it.path, it.size, it.alloc, it.mtime, it.category) }
    }

    private fun nextSnackbar(message: String): BrowserSnackbar = BrowserSnackbar(++snackbarSeq, message)

    companion object {
        private const val PAGE = 80
        private const val SELECT_CAP = 3000
    }
}

fun categoryExplanation(category: Category): String = when (category) {
    Category.IMAGE -> "Photos, screenshots, saved pictures and stickers. Sizes show the allocated space they take on disk."
    Category.VIDEO -> "Videos and screen recordings. Old camera clips are often the largest files on the phone."
    Category.AUDIO -> "Music, recordings, voice notes and ringtones."
    Category.DOCUMENT -> "Documents, PDFs, text files and office files."
    Category.APK -> "Installed app packages and leftover installer files."
    Category.ARCHIVE -> "ZIP and other compressed archives."
    Category.OTHER -> "Files that don’t match a known type — often app data, logs, caches or unknown formats."
}

class BrowserViewModelFactory(
    private val application: Application,
    private val target: BrowserTarget,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = BrowserViewModel(application, target) as T
}
