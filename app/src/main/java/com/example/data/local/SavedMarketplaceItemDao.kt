package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedMarketplaceItemDao {

    @Query("SELECT * FROM saved_marketplace_items ORDER BY bookmarkedAt DESC")
    fun observeAllSavedItems(): Flow<List<SavedMarketplaceItemEntity>>

    @Query(
        """
        SELECT * FROM saved_marketplace_items
        WHERE (:category = '' OR :category = 'All' OR LOWER(category) = LOWER(:category))
          AND (:stage = '' OR :stage = 'All' OR LOWER(stage) = LOWER(:stage))
          AND (:search = '' OR LOWER(title) LIKE '%' || LOWER(:search) || '%'
               OR LOWER(description) LIKE '%' || LOWER(:search) || '%'
               OR LOWER(category) LIKE '%' || LOWER(:search) || '%'
               OR LOWER(authorName) LIKE '%' || LOWER(:search) || '%')
        ORDER BY bookmarkedAt DESC
        """
    )
    fun observeFilteredSavedItems(
        search: String,
        category: String,
        stage: String
    ): Flow<List<SavedMarketplaceItemEntity>>

    @Query("SELECT id FROM saved_marketplace_items")
    fun observeSavedItemIds(): Flow<List<String>>

    @Query("SELECT COUNT(*) FROM saved_marketplace_items")
    fun observeSavedCount(): Flow<Int>

    @Query("SELECT * FROM saved_marketplace_items WHERE id = :id LIMIT 1")
    suspend fun getSavedItemById(id: String): SavedMarketplaceItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSavedItem(item: SavedMarketplaceItemEntity)

    @Query("DELETE FROM saved_marketplace_items WHERE id = :id")
    suspend fun deleteSavedItemById(id: String)

    @Query("DELETE FROM saved_marketplace_items")
    suspend fun clearAllSavedItems()
}
