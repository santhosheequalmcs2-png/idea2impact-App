package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.CobaltBlue
import com.example.ui.theme.DeepCyan
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GoldAmber
import com.example.ui.theme.LightSecondaryBlue
import com.example.ui.theme.PurpleGlow
import com.example.ui.theme.RoseError
import com.example.util.SectorDistributionItem
import com.example.util.formatCompactUsd
import com.example.util.hitTestPieSlice
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

private val SectorChartPalette = listOf(
    PurpleGlow,
    CobaltBlue,
    EmeraldSuccess,
    GoldAmber,
    DeepCyan,
    RoseError,
    Color(0xFF06B6D4),
    Color(0xFFEC4899),
    LightSecondaryBlue,
    Color(0xFF84CC16)
)

fun sectorAccentColor(sectorName: String, index: Int): Color {
    return when (sectorName) {
        "AI & Robotics" -> PurpleGlow
        "Green Tech" -> EmeraldSuccess
        "Inventions" -> CobaltBlue
        "Physical Products" -> GoldAmber
        "Software" -> DeepCyan
        "Mobile Apps" -> Color(0xFFEC4899)
        "Websites" -> Color(0xFF06B6D4)
        "Ideas" -> RoseError
        else -> SectorChartPalette[index % SectorChartPalette.size]
    }
}

/**
 * Interactive animated Donut chart displaying marketplace sector distribution with Recharts-style
 * active slice expansion, center KPI readout, and tap-to-inspect hit-testing.
 */
@Composable
fun SectorDonutChart(
    sectors: List<SectorDistributionItem>,
    totalInnovations: Int,
    selectedSector: String?,
    onSelectSector: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    var targetProgress by remember(sectors) { mutableFloatStateOf(0f) }
    LaunchedEffect(sectors) {
        targetProgress = 1f
    }
    val animProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "donut_sweep"
    )

    val sweepAngles = remember(sectors) {
        sectors.map { (it.sharePercent / 100f) * 360f }
    }
    val selectedItem = remember(sectors, selectedSector) {
        sectors.firstOrNull { it.sector == selectedSector }
    }
    val trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    val surfaceColor = MaterialTheme.colorScheme.surface
    val chartCd = stringResource(R.string.market_analytics_cd_donut_chart)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(256.dp)
            .semantics { contentDescription = chartCd }
            .testTag("market_analytics_donut_chart"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .size(240.dp)
                .pointerInput(sectors, sweepAngles, selectedSector) {
                    detectTapGestures { offset ->
                        val minDim = minOf(size.width, size.height).toFloat()
                        val strokeWidth = minDim * 0.20f
                        val outerRadius = (minDim / 2f) - 10f
                        val innerRadius = (outerRadius - strokeWidth * 1.35f).coerceAtLeast(18f)
                        val hitIndex = hitTestPieSlice(
                            touchX = offset.x,
                            touchY = offset.y,
                            centerX = size.width / 2f,
                            centerY = size.height / 2f,
                            outerRadius = outerRadius + 14f,
                            innerRadius = innerRadius,
                            sweepAngles = sweepAngles
                        )
                        if (hitIndex in sectors.indices) {
                            val tappedSector = sectors[hitIndex].sector
                            onSelectSector(if (tappedSector == selectedSector) null else tappedSector)
                        } else {
                            onSelectSector(null)
                        }
                    }
                }
        ) {
            val minDim = minOf(size.width, size.height)
            val strokePx = minDim * 0.19f
            val baseDiameter = minDim - strokePx - 24f
            val baseTopLeft = Offset(
                x = (size.width - baseDiameter) / 2f,
                y = (size.height - baseDiameter) / 2f
            )

            // Subtle background ring track
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = baseTopLeft,
                size = Size(baseDiameter, baseDiameter),
                style = Stroke(width = strokePx)
            )

            var startAngle = -90f
            val gapDeg = if (sectors.size > 1) 2.2f else 0f

            sectors.forEachIndexed { index, item ->
                val fullSweep = sweepAngles.getOrElse(index) { 0f } * animProgress
                val drawSweep = (fullSweep - gapDeg).coerceAtLeast(if (fullSweep > 0f) 1.5f else 0f)
                val baseColor = sectorAccentColor(item.sector, index)
                val isSelected = selectedSector == item.sector
                val isDimmed = selectedSector != null && !isSelected

                val midAngleRad = Math.toRadians((startAngle + fullSweep / 2f).toDouble())
                val popOffsetPx = if (isSelected) 9.dp.toPx() else 0f
                val sliceTopLeft = Offset(
                    x = baseTopLeft.x + (cos(midAngleRad) * popOffsetPx).toFloat(),
                    y = baseTopLeft.y + (sin(midAngleRad) * popOffsetPx).toFloat()
                )

                val sliceColor = if (isDimmed) baseColor.copy(alpha = 0.34f) else baseColor
                val activeStroke = if (isSelected) strokePx * 1.14f else strokePx

                if (isSelected) {
                    drawArc(
                        color = baseColor.copy(alpha = 0.24f),
                        startAngle = startAngle + gapDeg / 2f,
                        sweepAngle = drawSweep,
                        useCenter = false,
                        topLeft = sliceTopLeft,
                        size = Size(baseDiameter, baseDiameter),
                        style = Stroke(width = activeStroke + 10.dp.toPx(), cap = StrokeCap.Butt)
                    )
                }

                drawArc(
                    color = sliceColor,
                    startAngle = startAngle + gapDeg / 2f,
                    sweepAngle = drawSweep,
                    useCenter = false,
                    topLeft = sliceTopLeft,
                    size = Size(baseDiameter, baseDiameter),
                    style = Stroke(width = activeStroke, cap = StrokeCap.Butt)
                )

                startAngle += fullSweep
            }

            // Crisp inner ring edge
            drawCircle(
                color = surfaceColor,
                radius = (baseDiameter - strokePx) / 2f - 1.dp.toPx(),
                center = center
            )
        }

        // Center donut readout
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .width(124.dp)
                .padding(horizontal = 4.dp)
        ) {
            if (selectedItem != null) {
                Text(
                    text = String.format(Locale.US, "%.0f%%", selectedItem.sharePercent),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = selectedItem.sector,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "${selectedItem.count} listing${if (selectedItem.count == 1) "" else "s"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text(
                    text = totalInnovations.toString(),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.market_analytics_center_total_label),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "${sectors.size} sectors",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

/**
 * Interactive Recharts-inspired vertical Bar Chart with Cartesian dashed gridlines, Y-axis ticks,
 * animated rounded bars, and tap-to-inspect selection.
 */
@Composable
fun SectorBarChart(
    sectors: List<SectorDistributionItem>,
    selectedSector: String?,
    onSelectSector: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    var targetProgress by remember(sectors) { mutableFloatStateOf(0f) }
    LaunchedEffect(sectors) {
        targetProgress = 1f
    }
    val animProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "bar_rise"
    )

    val maxCount = remember(sectors) {
        (sectors.maxOfOrNull { it.count } ?: 1).coerceAtLeast(1)
    }
    val gridSteps = remember(maxCount) {
        val ceil = if (maxCount <= 4) 4 else ((maxCount + 3) / 4) * 4
        listOf(ceil, (ceil * 3) / 4, ceil / 2, ceil / 4, 0)
    }
    val chartMax = gridSteps.first().toFloat().coerceAtLeast(1f)
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val highlightColor = MaterialTheme.colorScheme.onSurface
    val chartCd = stringResource(R.string.market_analytics_cd_bar_chart)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = chartCd }
            .testTag("market_analytics_bar_chart"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(216.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            // Y-Axis ticks column
            Column(
                modifier = Modifier
                    .width(28.dp)
                    .fillMaxSize()
                    .padding(top = 6.dp, bottom = 6.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                gridSteps.forEach { tick ->
                    Text(
                        text = tick.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        color = labelColor
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Cartesian Canvas with bars + dashed horizontal gridlines
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .pointerInput(sectors, selectedSector) {
                        detectTapGestures { offset ->
                            if (sectors.isEmpty()) return@detectTapGestures
                            val slotWidth = size.width.toFloat() / sectors.size
                            val idx = (offset.x / slotWidth).toInt().coerceIn(0, sectors.lastIndex)
                            val tapped = sectors[idx].sector
                            onSelectSector(if (tapped == selectedSector) null else tapped)
                        }
                    }
            ) {
                val topPad = 12.dp.toPx()
                val bottomPad = 8.dp.toPx()
                val plotHeight = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)

                // Horizontal Cartesian gridlines
                val lineCount = gridSteps.size - 1
                for (i in 0..lineCount) {
                    val y = topPad + (plotHeight * i / lineCount.coerceAtLeast(1))
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = if (i == lineCount) 1.5.dp.toPx() else 1.dp.toPx(),
                        pathEffect = if (i == lineCount) null else dashEffect
                    )
                }

                // Vertical bars
                val slotWidth = size.width / sectors.size.coerceAtLeast(1)
                val barWidth = (slotWidth * 0.56f).coerceIn(14.dp.toPx(), 34.dp.toPx())
                val corner = CornerRadius(7.dp.toPx(), 7.dp.toPx())

                sectors.forEachIndexed { index, item ->
                    val ratio = (item.count.toFloat() / chartMax).coerceIn(0f, 1f) * animProgress
                    val barHeight = (plotHeight * ratio).coerceAtLeast(4.dp.toPx())
                    val left = index * slotWidth + (slotWidth - barWidth) / 2f
                    val top = topPad + (plotHeight - barHeight)

                    val baseColor = sectorAccentColor(item.sector, index)
                    val isSelected = selectedSector == item.sector
                    val isDimmed = selectedSector != null && !isSelected

                    if (isSelected) {
                        drawRoundRect(
                            color = baseColor.copy(alpha = 0.14f),
                            topLeft = Offset(index * slotWidth + 2.dp.toPx(), topPad),
                            size = Size(slotWidth - 4.dp.toPx(), plotHeight),
                            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                        )
                    }

                    val brush = Brush.verticalGradient(
                        colors = if (isDimmed) {
                            listOf(baseColor.copy(alpha = 0.35f), baseColor.copy(alpha = 0.20f))
                        } else {
                            listOf(baseColor, baseColor.copy(alpha = 0.72f))
                        },
                        startY = top,
                        endY = top + barHeight
                    )

                    drawRoundRect(
                        brush = brush,
                        topLeft = Offset(left, top),
                        size = Size(barWidth, barHeight),
                        cornerRadius = corner
                    )

                    if (isSelected) {
                        drawRoundRect(
                            color = highlightColor.copy(alpha = 0.65f),
                            topLeft = Offset(left, top),
                            size = Size(barWidth, barHeight),
                            cornerRadius = corner,
                            style = Stroke(width = 1.5.dp.toPx())
                        )
                    }
                }
            }
        }

        // X-Axis abbreviated labels row aligned with bar slots
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 36.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            sectors.forEachIndexed { index, item ->
                val isSelected = selectedSector == item.sector
                val shortLabel = abbreviateSectorLabel(item.sector)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            onSelectSector(if (isSelected) null else item.sector)
                        }
                        .padding(vertical = 4.dp)
                ) {
                    Text(
                        text = item.count.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color = if (isSelected) sectorAccentColor(item.sector, index) else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else labelColor
                    )
                }
            }
        }
    }
}

/**
 * Interactive Horizontal Funding Demand Distribution Chart comparing total capital sought per sector.
 */
@Composable
fun SectorFundingBarChart(
    sectors: List<SectorDistributionItem>,
    selectedSector: String?,
    onSelectSector: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val rankedByFunding = remember(sectors) {
        sectors.sortedByDescending { it.totalFundingGoal }
    }
    val maxFunding = remember(rankedByFunding) {
        (rankedByFunding.maxOfOrNull { it.totalFundingGoal } ?: 1.0).coerceAtLeast(1.0)
    }

    var targetProgress by remember(rankedByFunding) { mutableFloatStateOf(0f) }
    LaunchedEffect(rankedByFunding) {
        targetProgress = 1f
    }
    val animProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "funding_bar_grow"
    )
    val chartCd = stringResource(R.string.market_analytics_cd_funding_chart)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = chartCd }
            .testTag("market_analytics_funding_chart"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        rankedByFunding.forEachIndexed { idx, item ->
            val color = sectorAccentColor(item.sector, idx)
            val isSelected = selectedSector == item.sector
            val ratio = ((item.totalFundingGoal / maxFunding).toFloat()).coerceIn(0f, 1f) * animProgress

            Surface(
                onClick = { onSelectSector(if (isSelected) null else item.sector) },
                shape = RoundedCornerShape(12.dp),
                color = if (isSelected) {
                    color.copy(alpha = 0.14f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(color)
                            )
                            Text(
                                text = item.sector,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = formatCompactUsd(item.totalFundingGoal),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = color
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fraction = ratio.coerceAtLeast(if (item.totalFundingGoal > 0) 0.04f else 0f))
                                .height(8.dp)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(color.copy(alpha = 0.78f), color)
                                    )
                                )
                        )
                    }
                }
            }
        }
    }
}

private fun abbreviateSectorLabel(sector: String): String {
    return when (sector) {
        "AI & Robotics" -> "AI"
        "Physical Products" -> "Hardware"
        "Green Tech" -> "Green"
        "Mobile Apps" -> "Mobile"
        "Inventions" -> "Invent"
        "Websites" -> "Web"
        "Software" -> "Soft"
        "Ideas" -> "Ideas"
        else -> sector.take(7)
    }
}
