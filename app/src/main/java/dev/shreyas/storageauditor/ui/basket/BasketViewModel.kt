package dev.shreyas.storageauditor.ui.basket

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.shreyas.storageauditor.archive.ArchiveManager
import dev.shreyas.storageauditor.core.StorageRoots
import dev.shreyas.storageauditor.data.AppPreferences
import dev.shreyas.storageauditor.data.BasketItem
import dev.shreyas.storageauditor.data.SelectionBasket
import dev.shreyas.storageauditor.data.db.AppDatabase
import dev.shreyas.storageauditor.scan.AndroidStatProvider
import dev.shreyas.storageauditor.scan.ScanCoordinator
import dev.shreyas.storageauditor.trash.TrashManager
import dev.shreyas.storageauditor.ui.format.ByteFormat
import dev.shreyas.storageauditor.ui.savings.SavingsEstimator
import dev.shreyas.storageauditor.ui.sound.Sfx
import dev.shreyas.storageauditor.ui.sound.SoundFx
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class BasketConfirm { DELETE, ARCHIVE }

data class BasketSnackbar(val id: Long, val message: String, val canUndo: Boolean)

data class BasketUiState(
    val items: List<BasketItem> = emptyList(),
    val estimatedSaving: Long = 0,
    val estimatedZipBytes: Long = 0,
    val outputFolder: String = AppPreferences.DEFAULT_OUTPUT_FOLDER,
    val busy: Boolean = false,
    val confirm: BasketConfirm? = null,
    val snackbar: BasketSnackbar? = null,
)

class BasketViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.get(application)
    private val preferences = AppPreferences(application)
    private val trash = TrashManager(application, db)
    private val archiveManager = ArchiveManager(application, db, trash, preferences)
    private val coordinator = ScanCoordinator(
        db = db,
        statProvider = AndroidStatProvider(),
        root = StorageRoots.primaryRoot(),
        appPackage = application.packageName,
    )

    private val _state = MutableStateFlow(BasketUiState(outputFolder = preferences.defaultOutputFolder))
    val state: StateFlow<BasketUiState> = _state.asStateFlow()
    private var snackbarSeq = 0L
    private var lastMovedIds: List<Long> = emptyList()

    init {
        viewModelScope.launch {
            SelectionBasket.items.collect { map ->
                val list = map.values.toList()
                val estimated = list.sumOf { item ->
                    SavingsEstimator.estimate(item.name, item.size)?.estimatedSavedBytes ?: 0L
                }
                val zipEstimate = list.sumOf { item ->
                    SavingsEstimator.estimatedZipBytes(item.name, item.size)
                }
                _state.update {
                    it.copy(items = list, estimatedSaving = estimated, estimatedZipBytes = zipEstimate)
                }
            }
        }
    }

    fun remove(item: BasketItem) = SelectionBasket.remove(item.id)

    fun clearAll() = SelectionBasket.clear()

    fun askDelete() {
        if (_state.value.items.isNotEmpty()) {
            _state.update { it.copy(confirm = BasketConfirm.DELETE) }
        }
    }

    fun askArchive() {
        if (_state.value.items.isNotEmpty()) {
            _state.update {
                it.copy(confirm = BasketConfirm.ARCHIVE, outputFolder = preferences.defaultOutputFolder)
            }
        }
    }

    fun dismissConfirm() = _state.update { it.copy(confirm = null) }

    fun confirmAction() {
        when (_state.value.confirm) {
            BasketConfirm.DELETE -> performDelete()
            BasketConfirm.ARCHIVE -> performArchive()
            null -> Unit
        }
    }

    private fun performDelete() {
        val items = _state.value.items
        if (items.isEmpty()) return
        _state.update { it.copy(confirm = null, busy = true) }
        viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching { trash.moveToTrash(items.map { it.path }) }.getOrNull()
            }
            if (outcome == null) {
                _state.update {
                    it.copy(busy = false, snackbar = nextSnackbar("Couldn’t move to Trash. Try again.", false))
                }
                return@launch
            }
            lastMovedIds = outcome.movedIds
            if (outcome.movedIds.isNotEmpty()) {
                SoundFx.play(getApplication(), Sfx.TRASH)
                // Only truly moved items leave the basket; skipped (protected/missing) items stay for review.
                val movedPaths = outcome.movedPaths.toSet()
                SelectionBasket.removeAll(items.filter { it.path in movedPaths }.map { it.id })
                withContext(Dispatchers.IO) { runCatching { coordinator.scan() } }
            }
            val message = when {
                outcome.movedIds.isEmpty() ->
                    outcome.errors.firstOrNull()?.let { "Couldn’t move: $it" } ?: "Nothing was moved"
                outcome.errors.isNotEmpty() ->
                    "Moved ${outcome.movedCount} to Trash · ${outcome.errors.size} skipped"
                else -> "Moved ${outcome.movedCount} ${if (outcome.movedCount == 1) "item" else "items"} to Trash"
            }
            _state.update {
                it.copy(busy = false, snackbar = nextSnackbar(message, canUndo = outcome.movedIds.isNotEmpty()))
            }
        }
    }

    private fun performArchive() {
        val items = _state.value.items
        if (items.isEmpty()) return
        _state.update { it.copy(confirm = null, busy = true) }
        viewModelScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching { archiveManager.archive(items) }.getOrNull()
            }
            if (outcome == null || outcome.zipPath == null) {
                val reason = outcome?.errors?.firstOrNull()
                val message = if (reason != null) "Couldn’t archive: $reason" else "Couldn’t create the archive. Try again."
                _state.update { it.copy(busy = false, snackbar = nextSnackbar(message, false)) }
                return@launch
            }
            val trashed = outcome.archivedPaths.toSet()
            if (trashed.isNotEmpty()) SoundFx.play(getApplication(), Sfx.CONFIRM)
            items.filter { it.path in trashed }.forEach { SelectionBasket.remove(it.id) }
            if (trashed.isNotEmpty()) {
                withContext(Dispatchers.IO) { runCatching { coordinator.scan() } }
            }
            val zipName = File(outcome.zipPath).name
            val archivedCount = outcome.archivedPaths.size
            val skipped = (items.size - archivedCount).coerceAtLeast(0)
            val base = "Archived $archivedCount ${if (archivedCount == 1) "item" else "items"} → $zipName (${ByteFormat.format(outcome.zipBytes)})"
            val message = if (skipped > 0) "$base · $skipped skipped" else base
            lastMovedIds = emptyList()
            _state.update { it.copy(busy = false, snackbar = nextSnackbar(message, false)) }
        }
    }

    fun undoDelete() {
        val ids = lastMovedIds
        if (ids.isEmpty()) return
        _state.update { it.copy(busy = true, snackbar = null) }
        viewModelScope.launch {
            val restored = withContext(Dispatchers.IO) {
                ids.count { id -> runCatching { trash.restore(id) }.getOrDefault(false) }
            }
            withContext(Dispatchers.IO) { runCatching { coordinator.scan() } }
            lastMovedIds = emptyList()
            val message = if (restored > 0) {
                "Restored $restored ${if (restored == 1) "item" else "items"}"
            } else {
                "Couldn’t restore"
            }
            _state.update { it.copy(busy = false, snackbar = nextSnackbar(message, canUndo = false)) }
        }
    }

    fun dismissSnackbar(id: Long) {
        _state.update { if (it.snackbar?.id == id) it.copy(snackbar = null) else it }
    }

    private fun nextSnackbar(message: String, canUndo: Boolean): BasketSnackbar =
        BasketSnackbar(++snackbarSeq, message, canUndo)
}
