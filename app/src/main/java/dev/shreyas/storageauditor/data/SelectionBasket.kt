package dev.shreyas.storageauditor.data

import dev.shreyas.storageauditor.model.Category
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class BasketItem(
    val id: Long,
    val name: String,
    val path: String,
    val size: Long,
    val alloc: Long,
    val category: Category,
)

/**
 * App-wide selection basket. Items picked from categories, folders or search stay here while the
 * user navigates around, until they are removed, cleared or moved to Trash.
 */
object SelectionBasket {
    private val _items = MutableStateFlow<Map<Long, BasketItem>>(emptyMap())
    val items: StateFlow<Map<Long, BasketItem>> = _items.asStateFlow()

    fun toggle(item: BasketItem) {
        _items.update { current ->
            if (current.containsKey(item.id)) current - item.id else current + (item.id to item)
        }
    }

    fun addAll(items: Collection<BasketItem>) {
        _items.update { current -> current + items.associateBy { it.id } }
    }

    fun removeAll(ids: Collection<Long>) {
        _items.update { current -> current - ids.toSet() }
    }

    fun remove(id: Long) {
        _items.update { it - id }
    }

    fun clear() {
        _items.value = emptyMap()
    }

    fun restore(items: Collection<BasketItem>) {
        _items.value = items.associateBy { it.id }
    }
}
