package com.example.data.repository

import com.example.data.local.SavedMarketplaceItemDao
import com.example.data.local.SavedMarketplaceItemEntity
import com.example.data.local.toBackendInnovation
import com.example.data.local.toSavedMarketplaceItemEntity
import com.example.data.model.BackendInnovation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * Repository abstracting Room storage for bookmarked Marketplace items so saved items
 * remain reliably accessible offline.
 */
class SavedMarketplaceRepository(
    private val dao: SavedMarketplaceItemDao,
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {
    fun observeAllSavedItems(): Flow<List<BackendInnovation>> =
        dao.observeAllSavedItems().map { entities -> entities.map { it.toBackendInnovation() } }

    fun observeSavedItems(
        search: String = "",
        category: String = "All",
        stage: String = "All"
    ): Flow<List<BackendInnovation>> {
        val cleanSearch = search.trim()
        val catParam = if (category.isBlank() || category == "All") "" else category.trim()
        val stageParam = if (stage.isBlank() || stage == "All") "" else stage.trim()
        return dao.observeFilteredSavedItems(
            search = cleanSearch,
            category = catParam,
            stage = stageParam
        ).map { entities -> entities.map { it.toBackendInnovation() } }
    }

    fun observeSavedIds(): Flow<Set<String>> =
        dao.observeSavedItemIds().map { it.toSet() }

    fun observeSavedCount(): Flow<Int> =
        dao.observeSavedCount()

    suspend fun isSaved(id: String): Boolean = withContext(Dispatchers.IO) {
        dao.getSavedItemById(id) != null
    }

    suspend fun saveItem(item: BackendInnovation): SavedMarketplaceItemEntity = withContext(Dispatchers.IO) {
        val existing = dao.getSavedItemById(item.id)
        val entity = item.toSavedMarketplaceItemEntity(
            bookmarkedAt = existing?.bookmarkedAt ?: clockMs()
        )
        dao.insertSavedItem(entity)
        entity
    }

    suspend fun removeItem(id: String) = withContext(Dispatchers.IO) {
        dao.deleteSavedItemById(id)
    }

    /**
     * Toggles the saved state of [item] in Room.
     * @return `true` if the item is now bookmarked locally, `false` if removed.
     */
    suspend fun toggleBookmark(item: BackendInnovation): Boolean = withContext(Dispatchers.IO) {
        val existing = dao.getSavedItemById(item.id)
        if (existing != null) {
            dao.deleteSavedItemById(item.id)
            false
        } else {
            val entity = item.toSavedMarketplaceItemEntity(bookmarkedAt = clockMs())
            dao.insertSavedItem(entity)
            true
        }
    }

    /**
     * Keeps the offline Room snapshot fresh when updated server details arrive for an already-bookmarked item.
     */
    suspend fun refreshSavedSnapshotIfPresent(item: BackendInnovation) = withContext(Dispatchers.IO) {
        val existing = dao.getSavedItemById(item.id) ?: return@withContext
        dao.insertSavedItem(item.toSavedMarketplaceItemEntity(bookmarkedAt = existing.bookmarkedAt))
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        dao.clearAllSavedItems()
    }
}
