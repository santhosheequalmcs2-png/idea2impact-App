package com.example.data.repository

import com.example.data.local.SavedMarketplaceItemDao
import com.example.data.local.SavedMarketplaceItemEntity
import com.example.data.local.toBackendInnovation
import com.example.data.local.toSavedMarketplaceItemEntity
import com.example.data.model.BackendInnovation
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Test

class SavedMarketplaceRepositoryTest {

    private class FakeSavedMarketplaceItemDao : SavedMarketplaceItemDao {
        private val itemsFlow = MutableStateFlow<Map<String, SavedMarketplaceItemEntity>>(emptyMap())

        override fun observeAllSavedItems(): Flow<List<SavedMarketplaceItemEntity>> =
            itemsFlow.map { map -> map.values.sortedByDescending { it.bookmarkedAt } }

        override fun observeFilteredSavedItems(
            search: String,
            category: String,
            stage: String
        ): Flow<List<SavedMarketplaceItemEntity>> = itemsFlow.map { map ->
            val q = search.lowercase()
            map.values
                .filter { item ->
                    (category.isEmpty() || category == "All" || item.category.equals(category, ignoreCase = true)) &&
                        (stage.isEmpty() || stage == "All" || item.stage.equals(stage, ignoreCase = true)) &&
                        (q.isEmpty() ||
                            item.title.lowercase().contains(q) ||
                            item.description.lowercase().contains(q) ||
                            item.category.lowercase().contains(q) ||
                            item.authorName.lowercase().contains(q))
                }
                .sortedByDescending { it.bookmarkedAt }
        }

        override fun observeSavedItemIds(): Flow<List<String>> =
            itemsFlow.map { it.keys.toList() }

        override fun observeSavedCount(): Flow<Int> =
            itemsFlow.map { it.size }

        override suspend fun getSavedItemById(id: String): SavedMarketplaceItemEntity? =
            itemsFlow.value[id]

        override suspend fun insertSavedItem(item: SavedMarketplaceItemEntity) {
            itemsFlow.value = itemsFlow.value + (item.id to item)
        }

        override suspend fun deleteSavedItemById(id: String) {
            itemsFlow.value = itemsFlow.value - id
        }

        override suspend fun clearAllSavedItems() {
            itemsFlow.value = emptyMap()
        }
    }

    private fun sampleItem(
        id: String,
        title: String,
        category: String = "Green Tech",
        stage: String = "Prototype",
        authorName: String = "Aarav Mehta"
    ) = BackendInnovation(
        id = id,
        title = title,
        description = "High-efficiency offline-ready innovation summary for $title",
        category = category,
        stage = stage,
        fundingGoal = 250_000.0,
        valuation = 1_500_000.0,
        imageUrl = "https://example.com/$id.jpg",
        authorId = "author-$id",
        authorName = authorName,
        authorTitle = "Founder",
        authorAvatar = null,
        isVerifiedCreator = true,
        likeCount = 42,
        commentCount = 7,
        isLiked = false,
        isBookmarked = false,
        ndaRequired = true,
        createdAt = "2026-11-27T00:00:00Z"
    )

    @Test
    fun entityMapping_roundTripsAllFieldsAndSetsBookmarkedTrue() {
        val original = sampleItem(id = "inn-42", title = "Solar Desalinator")
        val entity = original.toSavedMarketplaceItemEntity(bookmarkedAt = 123456L)
        val domain = entity.toBackendInnovation()

        assertThat(entity.bookmarkedAt).isEqualTo(123456L)
        assertThat(domain.id).isEqualTo(original.id)
        assertThat(domain.title).isEqualTo(original.title)
        assertThat(domain.description).isEqualTo(original.description)
        assertThat(domain.category).isEqualTo(original.category)
        assertThat(domain.stage).isEqualTo(original.stage)
        assertThat(domain.fundingGoal).isEqualTo(original.fundingGoal)
        assertThat(domain.valuation).isEqualTo(original.valuation)
        assertThat(domain.authorName).isEqualTo(original.authorName)
        assertThat(domain.ndaRequired).isTrue()
        assertThat(domain.isBookmarked).isTrue()
    }

    @Test
    fun toggleBookmark_persistsAndRemovesItemsReactively() {
        runBlocking {
            var now = 1000L
            val dao = FakeSavedMarketplaceItemDao()
            val repo = SavedMarketplaceRepository(dao = dao, clockMs = { now })

            val solar = sampleItem(id = "inn-1", title = "Solar Grid")
            val bio = sampleItem(id = "inn-2", title = "BioFilter", category = "HealthTech", stage = "MVP")

            assertThat(repo.toggleBookmark(solar)).isTrue()
            now = 2000L
            assertThat(repo.toggleBookmark(bio)).isTrue()

            assertThat(repo.observeSavedCount().first()).isEqualTo(2)
            assertThat(repo.observeSavedIds().first()).containsExactly("inn-1", "inn-2")
            assertThat(repo.observeAllSavedItems().first().map { it.id })
                .containsExactly("inn-2", "inn-1").inOrder()

            // Toggling again removes the item
            assertThat(repo.toggleBookmark(solar)).isFalse()
            assertThat(repo.isSaved("inn-1")).isFalse()
            assertThat(repo.observeSavedIds().first()).containsExactly("inn-2")
        }
    }

    @Test
    fun observeSavedItems_filtersBySearchCategoryAndStageOffline() {
        runBlocking {
            val dao = FakeSavedMarketplaceItemDao()
            val repo = SavedMarketplaceRepository(dao = dao)

            repo.saveItem(sampleItem(id = "1", title = "Zinc Membrane", category = "Green Tech", stage = "Prototype"))
            repo.saveItem(sampleItem(id = "2", title = "AI Diagnostics", category = "HealthTech", stage = "MVP"))
            repo.saveItem(sampleItem(id = "3", title = "Agri Drone", category = "Green Tech", stage = "MVP"))

            val greenTech = repo.observeSavedItems(category = "Green Tech").first()
            assertThat(greenTech.map { it.id }).containsExactly("1", "3")

            val greenTechMvp = repo.observeSavedItems(category = "Green Tech", stage = "MVP").first()
            assertThat(greenTechMvp.map { it.id }).containsExactly("3")

            val searchMatch = repo.observeSavedItems(search = "diagnostics").first()
            assertThat(searchMatch.map { it.id }).containsExactly("2")
        }
    }

    @Test
    fun refreshSavedSnapshotIfPresent_updatesFieldsWhilePreservingOriginalBookmarkedAt() {
        runBlocking {
            var now = 5_000L
            val dao = FakeSavedMarketplaceItemDao()
            val repo = SavedMarketplaceRepository(dao = dao, clockMs = { now })

            val item = sampleItem(id = "inn-9", title = "Quantum Sensor v1")
            repo.saveItem(item)

            now = 99_000L
            val updated = item.copy(title = "Quantum Sensor v2", likeCount = 99)
            repo.refreshSavedSnapshotIfPresent(updated)

            val stored = dao.getSavedItemById("inn-9")
            assertThat(stored).isNotNull()
            assertThat(stored?.title).isEqualTo("Quantum Sensor v2")
            assertThat(stored?.likeCount).isEqualTo(99)
            assertThat(stored?.bookmarkedAt).isEqualTo(5_000L)

            // Does not insert unsaved items
            repo.refreshSavedSnapshotIfPresent(sampleItem(id = "unsaved-1", title = "Should Not Insert"))
            assertThat(dao.getSavedItemById("unsaved-1")).isNull()
        }
    }
}
