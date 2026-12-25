package dev.shreyas.storageauditor.ui.basket

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.shreyas.storageauditor.core.StorageRoots
import dev.shreyas.storageauditor.data.BasketItem
import dev.shreyas.storageauditor.data.SelectionBasket
import dev.shreyas.storageauditor.data.db.AppDatabase
import dev.shreyas.storageauditor.scan.AndroidStatProvider
import dev.shreyas.storageauditor.scan.ScanCoordinator
import dev.shreyas.storageauditor.ui.savings.SavingsEstimator
import dev.shreyas.storageauditor.trash.TrashManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class BasketSnackbar(val id: Long, val message: String, val canUndo: Boolean)

data class BasketUiState(
    val items: List<BasketItem> = emptyList(),
    val estimatedSaving: Long = 0,
    val busy: Boolean = false,
    val confirm: Boolean = false,
    val snackbar: BasketSnackbar? = null,
)

class BasketViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.get(application)
    private val trash = TrashManager(application, db)
    private val coordinator = ScanCoordinator(
        db = db,
        statProvider = AndroidStatProvider(),
        root = StorageRoots.primaryRoot(),
        appPackage = application.packageName,
    )

    private val _state = MutableStateFlow(BasketUiState())
    val state: StateFlow<BasketUiState> = _state.asStateFlow()
    private var snackbarSeq = 0L
    private var lastMovedIds: List<Long> = emptyList()
    private var lastMovedItems: List<BasketItem> = emptyList()

    init {
        viewModelScope.launch {
            SelectionBasket.items.collect { map ->
                val list = map.values.toList()
                val estimated = list.sumOf { item ->
                    SavingsEstimator.estimate(item.name, item.size)?.estimatedSavedBytes ?: 0L
                }
                _state.update { it.copy(items = list, estimatedSaving = estimated) }
            }
        }
    }

    fun remove(item: BasketItem) = SelectionBasket.remove(item.id)

    fun clearAll() = SelectionBasket.clear()

    fun askDelete() {
        if (_state.value.items.isNotEmpty()) _state.update { it.copy(confirm = true) }
    }

    fun dismissConfirm() = _state.update { it.copy(confirm = false) }

    fun confirmDelete() {
        val items = _state.value.items
        if (items.isEmpty()) return
        _state.update { it.copy(confirm = false, busy = true) }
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
            lastMovedItems = items
            if (outcome.movedIds.isNotEmpty()) {
                SelectionBasket.clear()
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
