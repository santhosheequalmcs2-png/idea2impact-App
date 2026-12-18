package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.BackendInnovation

/**
 * Local Room table storing bookmarked Marketplace innovations for reliable offline viewing.
 *
 * Stored independently from [CachedInnovationEntity] so saved bookmarks survive catalog cache
 * refreshes, app restarts, and completely offline sessions.
 */
@Entity(
    tableName = "saved_marketplace_items",
    indices = [
        Index(value = ["category"]),
        Index(value = ["stage"]),
        Index(value = ["bookmarkedAt"])
    ]
)
data class SavedMarketplaceItemEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val category: String,
    val stage: String,
    val fundingGoal: Double,
    val valuation: Double,
    val imageUrl: String?,
    val authorId: String,
    val authorName: String,
    val authorTitle: String,
    val authorAvatar: String?,
    val isVerifiedCreator: Boolean,
    val likeCount: Int,
    val commentCount: Int,
    val isLiked: Boolean,
    val ndaRequired: Boolean,
    val createdAt: String,
    val bookmarkedAt: Long = System.currentTimeMillis()
)

fun SavedMarketplaceItemEntity.toBackendInnovation(): BackendInnovation = BackendInnovation(
    id = id,
    title = title,
    description = description,
    category = category,
    stage = stage,
    fundingGoal = fundingGoal,
    valuation = valuation,
    imageUrl = imageUrl,
    authorId = authorId,
    authorName = authorName,
    authorTitle = authorTitle,
    authorAvatar = authorAvatar,
    isVerifiedCreator = isVerifiedCreator,
    likeCount = likeCount,
    commentCount = commentCount,
    isLiked = isLiked,
    isBookmarked = true,
    ndaRequired = ndaRequired,
    createdAt = createdAt
)

fun BackendInnovation.toSavedMarketplaceItemEntity(
    bookmarkedAt: Long = System.currentTimeMillis()
): SavedMarketplaceItemEntity = SavedMarketplaceItemEntity(
    id = id,
    title = title,
    description = description,
    category = category,
    stage = stage,
    fundingGoal = fundingGoal,
    valuation = valuation,
    imageUrl = imageUrl,
    authorId = authorId,
    authorName = authorName,
    authorTitle = authorTitle,
    authorAvatar = authorAvatar,
    isVerifiedCreator = isVerifiedCreator,
    likeCount = likeCount,
    commentCount = commentCount,
    isLiked = isLiked,
    ndaRequired = ndaRequired,
    createdAt = createdAt,
    bookmarkedAt = bookmarkedAt
)
