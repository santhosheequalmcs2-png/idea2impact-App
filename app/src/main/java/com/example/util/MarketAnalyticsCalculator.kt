package com.example.util

import com.example.data.model.BackendInnovation
import com.example.data.model.ExactCategories
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.hypot

data class SectorDistributionItem(
    val sector: String,
    val count: Int,
    val sharePercent: Float,
    val totalFundingGoal: Double,
    val averageValuation: Double,
    val totalLikes: Int,
    val verifiedCount: Int,
    val stageBreakdown: Map<String, Int>,
    val topInnovationTitle: String?
)

data class MarketAnalyticsSnapshot(
    val totalInnovations: Int = 0,
    val activeSectorCount: Int = 0,
    val totalSectorCatalogCount: Int = ExactCategories.defaultItems.size,
    val totalFundingDemand: Double = 0.0,
    val totalLikes: Int = 0,
    val totalVerifiedCount: Int = 0,
    val leadingSector: SectorDistributionItem? = null,
    val sectors: List<SectorDistributionItem> = emptyList(),
    val stageCounts: Map<String, Int> = emptyMap()
)

/**
 * Computes real-time innovation sector distribution metrics from the live marketplace catalog.
 */
fun computeMarketAnalytics(
    innovations: List<BackendInnovation>,
    stageFilter: String = "All"
): MarketAnalyticsSnapshot {
    val stageCounts = buildMap {
        put("All", innovations.size)
        ExactCategories.stages.filter { it != "All" }.forEach { stage ->
            put(stage, innovations.count { it.stage.equals(stage, ignoreCase = true) })
        }
    }

    val scoped = if (stageFilter.equals("All", ignoreCase = true)) {
        innovations
    } else {
        innovations.filter { it.stage.equals(stageFilter, ignoreCase = true) }
    }

    if (scoped.isEmpty()) {
        return MarketAnalyticsSnapshot(
            totalInnovations = 0,
            activeSectorCount = 0,
            totalSectorCatalogCount = ExactCategories.defaultItems.size,
            stageCounts = stageCounts
        )
    }

    val totalCount = scoped.size
    val grouped = scoped.groupBy { item ->
        item.category.trim().ifBlank { "Uncategorized" }
    }

    val sectors = grouped.map { (sectorName, items) ->
        val fundingSum = items.sumOf { it.fundingGoal.coerceAtLeast(0.0) }
        val valuedItems = items.filter { it.valuation > 0.0 }
        val avgVal = if (valuedItems.isNotEmpty()) {
            valuedItems.sumOf { it.valuation } / valuedItems.size
        } else {
            0.0
        }
        val stageMap = items.groupingBy { it.stage.ifBlank { "Idea" } }.eachCount()
        val topItem = items.maxWithOrNull(
            compareBy<BackendInnovation> { it.likeCount }
                .thenBy { it.fundingGoal }
                .thenBy { it.title }
        )

        SectorDistributionItem(
            sector = sectorName,
            count = items.size,
            sharePercent = (items.size.toFloat() / totalCount.toFloat()) * 100f,
            totalFundingGoal = fundingSum,
            averageValuation = avgVal,
            totalLikes = items.sumOf { it.likeCount.coerceAtLeast(0) },
            verifiedCount = items.count { it.isVerifiedCreator },
            stageBreakdown = stageMap,
            topInnovationTitle = topItem?.title
        )
    }.sortedWith(
        compareByDescending<SectorDistributionItem> { it.count }
            .thenByDescending { it.totalFundingGoal }
            .thenBy { it.sector }
    )

    return MarketAnalyticsSnapshot(
        totalInnovations = totalCount,
        activeSectorCount = sectors.size,
        totalSectorCatalogCount = maxOf(ExactCategories.defaultItems.size, sectors.size),
        totalFundingDemand = scoped.sumOf { it.fundingGoal.coerceAtLeast(0.0) },
        totalLikes = scoped.sumOf { it.likeCount.coerceAtLeast(0) },
        totalVerifiedCount = scoped.count { it.isVerifiedCreator },
        leadingSector = sectors.firstOrNull(),
        sectors = sectors,
        stageCounts = stageCounts
    )
}

/**
 * Formats USD funding / valuation amounts compactly for charts and KPI tiles.
 */
fun formatCompactUsd(amount: Double): String {
    val safe = amount.coerceAtLeast(0.0)
    return when {
        safe >= 1_000_000_000.0 -> String.format(Locale.US, "$%.1fB", safe / 1_000_000_000.0)
        safe >= 1_000_000.0 -> String.format(Locale.US, "$%.1fM", safe / 1_000_000.0)
        safe >= 1_000.0 -> String.format(Locale.US, "$%.0fK", safe / 1_000.0)
        safe > 0.0 -> String.format(Locale.US, "$%.0f", safe)
        else -> "$0"
    }
}

/**
 * Hit-tests a touch point against a donut/pie chart whose slices start at -90 degrees (12 o'clock)
 * and advance clockwise. Returns the matched slice index or -1 if outside the ring.
 */
fun hitTestPieSlice(
    touchX: Float,
    touchY: Float,
    centerX: Float,
    centerY: Float,
    outerRadius: Float,
    innerRadius: Float,
    sweepAngles: List<Float>
): Int {
    if (sweepAngles.isEmpty() || outerRadius <= 0f) return -1
    val dx = touchX - centerX
    val dy = touchY - centerY
    val distance = hypot(dx.toDouble(), dy.toDouble()).toFloat()
    if (distance < innerRadius || distance > outerRadius) return -1

    // Convert atan2 (-180..180, 0 at 3 o'clock) to clockwise angle starting from -90 deg (12 o'clock)
    var angleDeg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat() + 90f
    while (angleDeg < 0f) angleDeg += 360f
    while (angleDeg >= 360f) angleDeg -= 360f

    var accumulated = 0f
    sweepAngles.forEachIndexed { index, sweep ->
        val next = accumulated + sweep.coerceAtLeast(0f)
        if (angleDeg >= accumulated && angleDeg <= next) {
            return index
        }
        accumulated = next
    }
    return sweepAngles.lastIndex
}
