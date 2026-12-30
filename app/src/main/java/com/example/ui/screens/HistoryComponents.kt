package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DailyHistoryPoint
import com.example.data.DailyNutritionTotals
import com.example.data.HealthGrade
import com.example.data.HistorySummary
import com.example.data.SyncStatus
import com.example.data.formatDateHeading
import com.example.data.formatGrams
import com.example.ui.components.GradeBadge
import com.example.ui.components.MacroSplitBar
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNutriColors
import com.example.ui.theme.OutfitFontFamily
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun SyncStatusBadge(
    status: SyncStatus,
    modifier: Modifier = Modifier
) {
    val (icon, containerColor, contentColor) = when (status) {
        SyncStatus.SYNCED -> Triple(
            Icons.Rounded.CloudDone,
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
            MaterialTheme.colorScheme.onPrimaryContainer
        )
        SyncStatus.SYNCING -> Triple(
            Icons.Rounded.Sync,
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer
        )
        SyncStatus.OFFLINE_CACHE -> Triple(
            Icons.Rounded.CloudOff,
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer
        )
    }

    Surface(
        modifier = modifier.testTag("history_sync_badge"),
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        contentColor = contentColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = status.label,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = status.label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
fun HistoryBreakdownCard(
    summary: HistorySummary,
    dailyCalorieGoal: Int?,
    modifier: Modifier = Modifier
) {
    val avgPerDay = summary.activeDays > 1
    val primaryLabel = if (avgPerDay) "Avg daily intake" else "Total intake"
    val primaryCalories = if (avgPerDay) summary.avgDailyCalories else summary.totalCalories
    val avgFiber = summary.totalFiberG / summary.activeDays.coerceAtLeast(1)
    val avgSugar = summary.totalSugarG / summary.activeDays.coerceAtLeast(1)
    val avgSodium = (summary.totalSodiumMg.toDouble() / summary.activeDays.coerceAtLeast(1)).roundToInt()

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("history_breakdown_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = primaryLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = "$primaryCalories",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 30.sp,
                            lineHeight = 32.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (avgPerDay) "kcal / day" else "kcal",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${summary.totalMeals} ${if (summary.totalMeals == 1) "meal" else "meals"} across ${summary.activeDays} ${if (summary.activeDays == 1) "day" else "days"} · ${summary.totalCalories} kcal total",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                GradeBadge(
                    grade = HealthGrade.fromScore(summary.averageScore),
                    score = summary.averageScore
                )
            }

            MacroSplitBar(
                proteinG = summary.totalProteinG,
                carbsG = summary.totalCarbsG,
                fatG = summary.totalFatG,
                title = if (avgPerDay) "Macro balance (total logged)" else "Macro balance"
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MiniBreakdownTile(
                    label = if (avgPerDay) "Fiber / day" else "Fiber",
                    value = avgFiber.formatGrams(),
                    modifier = Modifier.weight(1f)
                )
                MiniBreakdownTile(
                    label = if (avgPerDay) "Sugar / day" else "Sugar",
                    value = avgSugar.formatGrams(),
                    modifier = Modifier.weight(1f)
                )
                MiniBreakdownTile(
                    label = if (avgPerDay) "Sodium / day" else "Sodium",
                    value = "${avgSodium}mg",
                    modifier = Modifier.weight(1f)
                )
            }

            if (summary.recentDailyPoints.size >= 2) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                CalorieTrendBarChart(
                    points = summary.recentDailyPoints,
                    dailyGoal = dailyCalorieGoal
                )
            }
        }
    }
}

@Composable
private fun MiniBreakdownTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CalorieTrendBarChart(
    points: List<DailyHistoryPoint>,
    dailyGoal: Int?,
    modifier: Modifier = Modifier
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val overGoalColor = MaterialTheme.colorScheme.tertiary
    val goalLineColor = MaterialTheme.colorScheme.outline
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    val peakValue = max(
        points.maxOfOrNull { it.calories } ?: 1,
        dailyGoal ?: 0
    ).coerceAtLeast(1)

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Daily calorie trend",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (dailyGoal != null && dailyGoal > 0) {
                Text(
                    text = "Goal $dailyGoal kcal",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(84.dp)
        ) {
            val count = points.size
            val gap = 10.dp.toPx()
            val totalGap = gap * (count - 1).coerceAtLeast(0)
            val barWidth = ((size.width - totalGap) / count).coerceAtLeast(10.dp.toPx())
            val maxBarHeight = size.height - 6.dp.toPx()

            if (dailyGoal != null && dailyGoal > 0) {
                val goalRatio = (dailyGoal.toFloat() / peakValue.toFloat()).coerceIn(0f, 1f)
                val goalY = size.height - (maxBarHeight * goalRatio)
                drawLine(
                    color = goalLineColor,
                    start = Offset(0f, goalY),
                    end = Offset(size.width, goalY),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                )
            }

            points.forEachIndexed { index, point ->
                val x = index * (barWidth + gap)
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(x, size.height - maxBarHeight),
                    size = Size(barWidth, maxBarHeight),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
                val ratio = (point.calories.toFloat() / peakValue.toFloat()).coerceIn(0f, 1f)
                val barHeight = (maxBarHeight * ratio).coerceAtLeast(4.dp.toPx())
                val barColor = if (dailyGoal != null && dailyGoal > 0 && point.calories > dailyGoal) {
                    overGoalColor
                } else {
                    primaryColor
                }
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(x, size.height - barHeight),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            points.forEach { point ->
                Text(
                    text = point.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun DaySectionHeader(
    dateKey: String,
    totals: DailyNutritionTotals,
    modifier: Modifier = Modifier
) {
    val nutri = LocalNutriColors.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 2.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = formatDateHeading(dateKey),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${totals.mealCount} ${if (totals.mealCount == 1) "meal" else "meals"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "P ${totals.proteinG.formatGrams()}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = nutri.protein
                    )
                    Text(
                        text = "C ${totals.carbsG.formatGrams()}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = nutri.carbs
                    )
                    Text(
                        text = "F ${totals.fatG.formatGrams()}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        color = nutri.fat
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = "${totals.calories} kcal",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Medium,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                GradeBadge(
                    grade = HealthGrade.fromScore(totals.averageScore),
                    score = totals.averageScore,
                    compact = true
                )
            }
        }
    }
}
