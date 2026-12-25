package dev.shreyas.storageauditor.ui.treemap

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.shreyas.storageauditor.core.SafePaths
import dev.shreyas.storageauditor.core.StorageRoots
import dev.shreyas.storageauditor.data.db.AppDatabase
import dev.shreyas.storageauditor.data.db.BrowseFileRow
import dev.shreyas.storageauditor.scan.ScanCoordinator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class MapItem(
    val name: String,
    val bytes: Long,
    val folderPath: String? = null,
    val file: BrowseFileRow? = null,
    val isFolder: Boolean = folderPath != null,
)

data class MapCrumb(val label: String, val path: String)

data class TreemapUiState(
    val loading: Boolean = true,
    val path: String = "",
    val crumbs: List<MapCrumb> = emptyList(),
    val items: List<MapItem> = emptyList(),
    val totalBytes: Long = 0,
    val childFolders: Int = 0,
    val directFiles: Int = 0,
    val shownItems: Int = 0,
    val atRoot: Boolean = true,
)

/** Folder map for Explore: blocks sized by allocated bytes, tap a folder block to zoom in. */
class TreemapViewModel(app: Application) : AndroidViewModel(app) {
    private val db = AppDatabase.get(app)
    private val folderDao = db.folderDao()
    private val cleanDao = db.cleanDao()
    private val root = SafePaths.normalize(StorageRoots.primaryRoot())

    private val _state = MutableStateFlow(TreemapUiState())
    val state: StateFlow<TreemapUiState> = _state.asStateFlow()
    private var currentPath = root

    init {
        load(root)
        viewModelScope.launch {
            ScanCoordinator.dataVersion.drop(1).collect { load(currentPath) }
        }
    }

    fun openFolder(path: String) {
        load(SafePaths.normalize(path))
    }

    fun openRoot() = load(root)

    fun goUp() {
        if (currentPath == root) return
        val parent = currentPath.substringBeforeLast('/', "")
        if (parent.length >= root.length) load(parent)
    }

    fun refresh() = load(currentPath)

    private fun load(path: String) {
        val normalized = if (SafePaths.isUnderRoot(path, root)) SafePaths.normalize(path) else root
        currentPath = normalized
        _state.update { it.copy(loading = true) }
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    val folder = folderDao.findByPath(normalized)
                        ?: (if (normalized != root) folderDao.findByPath(root) else null)
                        ?: return@runCatching null
                    val folders = folderDao.childrenWithStats(folder.id)
                        .filter { it.alloc > 0 }
                        .sortedByDescending { it.alloc }
                        .take(MAX_ITEMS)
                        .map { MapItem(name = it.name, bytes = it.alloc, folderPath = it.path) }
                    val files = cleanDao.directFiles(folder.id, MAX_ITEMS)
                        .filter { it.alloc > 0 }
                        .map { MapItem(name = it.name, bytes = it.alloc, file = it) }
                    val items = (folders + files).sortedByDescending { it.bytes }.take(MAX_ITEMS)
                    val actualPath = folder.path
                    LoadedMap(
                        folderId = folder.id,
                        items = items,
                        actualPath = actualPath,
                        crumbs = crumbsFor(actualPath),
                        totalBytes = folder.alloc,
                        childFolders = folder.childDirCount,
                        directFiles = folder.directFileCount,
                    )
                }.getOrNull()
            }
            if (loaded == null) {
                // Empty index or no root row yet: show an empty map instead of an endless spinner.
                currentPath = root
                _state.update {
                    it.copy(
                        loading = false,
                        path = root,
                        crumbs = crumbsFor(root),
                        items = emptyList(),
                        totalBytes = 0,
                        childFolders = 0,
                        directFiles = 0,
                        shownItems = 0,
                        atRoot = true,
                    )
                }
                return@launch
            }
            _state.update {
                it.copy(
                    loading = false,
                    path = loaded.actualPath,
                    crumbs = loaded.crumbs,
                    items = loaded.items,
                    totalBytes = loaded.totalBytes,
                    childFolders = loaded.childFolders,
                    directFiles = loaded.directFiles,
                    shownItems = loaded.items.size,
                    atRoot = loaded.actualPath == root,
                )
            }
        }
    }

    private fun crumbsFor(path: String): List<MapCrumb> {
        val crumbs = ArrayList<MapCrumb>()
        crumbs.add(MapCrumb("Internal storage", root))
        val relative = runCatching { SafePaths.relativeTo(path, root) }.getOrDefault("")
        if (relative.isNotEmpty()) {
            var accumulated = root
            for (part in relative.split('/')) {
                accumulated = "$accumulated/$part"
                crumbs.add(MapCrumb(part, accumulated))
            }
        }
        return crumbs
    }

    private data class LoadedMap(
        val folderId: Long,
        val items: List<MapItem>,
        val actualPath: String,
        val crumbs: List<MapCrumb>,
        val totalBytes: Long,
        val childFolders: Int,
        val directFiles: Int,
    )

    companion object {
        const val MAX_ITEMS = 48
    }
}
