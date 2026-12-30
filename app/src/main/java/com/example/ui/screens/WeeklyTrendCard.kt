package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.FoodScan
import com.example.data.HealthGrade
import com.example.data.UserProfile
import com.example.data.WeeklyDayPoint
import com.example.data.formatGrams
import com.example.data.toLast7DaysSeries
import com.example.ui.components.GradeBadge
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNutriColors
import com.example.ui.theme.OutfitFontFamily
import kotlin.math.max
import kotlin.math.roundToInt

private enum class TrendMetric(val label: String, val unit: String) {
    CALORIES("Calories", "kcal"),
    PROTEIN("Protein", "g"),
    CARBS("Carbs", "g"),
    FAT("Fat", "g");

    fun valueOf(point: WeeklyDayPoint): Double = when (this) {
        CALORIES -> point.calories.toDouble()
        PROTEIN -> point.proteinG
        CARBS -> point.carbsG
        FAT -> point.fatG
    }

    fun goalOf(profile: UserProfile): Double = when (this) {
        CALORIES -> profile.calorieGoal.toDouble()
        PROTEIN -> profile.proteinGoalG.toDouble()
        CARBS -> profile.carbsGoalG.toDouble()
        FAT -> profile.fatGoalG.toDouble()
    }

    fun formatValue(value: Double): String = when (this) {
        CALORIES -> "${value.roundToInt()} kcal"
        PROTEIN, CARBS, FAT -> value.formatGrams()
    }
}

@Composable
fun WeeklyTrendCard(
    allScans: List<FoodScan>,
    profile: UserProfile,
    modifier: Modifier = Modifier
) {
    val nutri = LocalNutriColors.current
    val weeklySeries = remember(allScans) { allScans.toLast7DaysSeries() }
    var selectedMetric by remember { mutableStateOf(TrendMetric.CALORIES) }
    val defaultSelectedKey = remember(weeklySeries) {
        weeklySeries.lastOrNull { it.mealCount > 0 }?.dateKey ?: weeklySeries.last().dateKey
    }
    var selectedDateKey by remember(defaultSelectedKey) { mutableStateOf(defaultSelectedKey) }

    val selectedPoint = weeklySeries.firstOrNull { it.dateKey == selectedDateKey } ?: weeklySeries.last()
    val loggedDays = weeklySeries.filter { it.mealCount > 0 }
    val goalValue = selectedMetric.goalOf(profile).coerceAtLeast(1.0)
    val avgLogged = if (loggedDays.isEmpty()) 0.0 else {
        loggedDays.map { selectedMetric.valueOf(it) }.average()
    }
    val deltaPct = if (loggedDays.isEmpty()) 0 else {
        (((avgLogged - goalValue) / goalValue) * 100.0).roundToInt()
    }

    val accentColor: Color = when (selectedMetric) {
        TrendMetric.CALORIES -> MaterialTheme.colorScheme.primary
        TrendMetric.PROTEIN -> nutri.protein
        TrendMetric.CARBS -> nutri.carbs
        TrendMetric.FAT -> nutri.fat
    }
    val overLimitColor = MaterialTheme.colorScheme.tertiary

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("weekly_trend_card"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ShowChart,
                            contentDescription = "Weekly nutrition trend",
                            tint = accentColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "7-Day Trend",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${loggedDays.size} of 7 days logged",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (loggedDays.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (deltaPct > 5) {
                            MaterialTheme.colorScheme.tertiaryContainer
                        } else {
                            accentColor.copy(alpha = 0.14f)
                        }
                    ) {
                        val sign = if (deltaPct > 0) "+" else ""
                        Text(
                            text = "$sign$deltaPct% vs goal",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            color = if (deltaPct > 5) {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            } else {
                                accentColor
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            // Metric selector chips
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(TrendMetric.entries) { metric ->
                    val selected = metric == selectedMetric
                    FilterChip(
                        selected = selected,
                        onClick = { selectedMetric = metric },
                        label = { Text(metric.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accentColor.copy(alpha = 0.16f),
                            selectedLabelColor = accentColor
                        ),
                        modifier = Modifier.testTag("trend_metric_${metric.name.lowercase()}")
                    )
                }
            }

            // Average summary row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = if (loggedDays.isEmpty()) "No data yet" else "Daily average (${selectedMetric.label.lowercase()})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = selectedMetric.formatValue(avgLogged),
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 26.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = "Goal ${selectedMetric.formatValue(goalValue)}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Interactive 7-day native Compose Canvas bar + trend line chart
            val peakValue = max(
                weeklySeries.maxOfOrNull { selectedMetric.valueOf(it) } ?: 0.0,
                goalValue
            ).coerceAtLeast(1.0) * 1.12

            val animatedGoalRatio by animateFloatAsState(
                targetValue = (goalValue / peakValue).toFloat().coerceIn(0f, 1f),
                animationSpec = spring(stiffness = Spring.StiffnessLow),
                label = "trend_goal_line"
            )

            val trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
            val outlineColor = MaterialTheme.colorScheme.outline
            val gridLineColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            val surfaceColor = MaterialTheme.colorScheme.surface

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp)
                        .testTag("weekly_trend_chart_canvas")
                ) {
                    val count = weeklySeries.size
                    val topPad = 10.dp.toPx()
                    val bottomPad = 6.dp.toPx()
                    val chartHeight = size.height - topPad - bottomPad
                    val gap = 10.dp.toPx()
                    val totalGap = gap * (count - 1).coerceAtLeast(0)
                    val barWidth = ((size.width - totalGap) / count).coerceAtLeast(12.dp.toPx())

                    // Subtle horizontal gridlines (25%, 50%, 75%)
                    listOf(0.25f, 0.5f, 0.75f).forEach { fraction ->
                        val gy = topPad + chartHeight * (1f - fraction)
                        drawLine(
                            color = gridLineColor,
                            start = Offset(0f, gy),
                            end = Offset(size.width, gy),
                            strokeWidth = 1.dp.toPx()
                        )
                    }

                    // Dashed daily goal line
                    val goalY = topPad + chartHeight * (1f - animatedGoalRatio)
                    drawLine(
                        color = outlineColor,
                        start = Offset(0f, goalY),
                        end = Offset(size.width, goalY),
                        strokeWidth = 1.25.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                    )

                    val dotCenters = mutableListOf<Offset>()

                    weeklySeries.forEachIndexed { index, point ->
                        val value = selectedMetric.valueOf(point)
                        val x = index * (barWidth + gap)
                        val isSelected = point.dateKey == selectedDateKey
                        val isOverGoal = value > goalValue + 0.5

                        // Background track
                        drawRoundRect(
                            color = trackColor,
                            topLeft = Offset(x, topPad),
                            size = Size(barWidth, chartHeight),
                            cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx())
                        )

                        if (value > 0.0) {
                            val ratio = (value / peakValue).toFloat().coerceIn(0f, 1f)
                            val barH = (chartHeight * ratio).coerceAtLeast(6.dp.toPx())
                            val barTop = topPad + chartHeight - barH
                            val baseColor = if (isOverGoal) overLimitColor else accentColor
                            val barColor = if (isSelected) baseColor else baseColor.copy(alpha = 0.55f)

                            drawRoundRect(
                                color = barColor,
                                topLeft = Offset(x, barTop),
                                size = Size(barWidth, barH),
                                cornerRadius = CornerRadius(7.dp.toPx(), 7.dp.toPx())
                            )
                            dotCenters.add(Offset(x + barWidth / 2f, barTop))
                        }
                    }

                    // Overlay trend line across logged days
                    if (dotCenters.size >= 2) {
                        val linePath = Path().apply {
                            moveTo(dotCenters.first().x, dotCenters.first().y)
                            for (i in 1 until dotCenters.size) {
                                val prev = dotCenters[i - 1]
                                val curr = dotCenters[i]
                                val controlX = (prev.x + curr.x) / 2f
                                cubicTo(controlX, prev.y, controlX, curr.y, curr.x, curr.y)
                            }
                        }
                        drawPath(
                            path = linePath,
                            color = accentColor.copy(alpha = 0.9f),
                            style = Stroke(
                                width = 2.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                        dotCenters.forEach { center ->
                            drawCircle(
                                color = surfaceColor,
                                radius = 4.dp.toPx(),
                                center = center
                            )
                            drawCircle(
                                color = accentColor,
                                radius = 2.6.dp.toPx(),
                                center = center
                            )
                        }
                    }
                }

                // Tappable day selector labels (>= 48dp touch height)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    weeklySeries.forEach { point ->
                        val isSelected = point.dateKey == selectedDateKey
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isSelected) accentColor.copy(alpha = 0.12f) else Color.Transparent
                                )
                                .clickable(
                                    role = Role.Button,
                                    onClickLabel = "Inspect ${point.headingLabel}"
                                ) {
                                    selectedDateKey = point.dateKey
                                }
                                .testTag("trend_day_${point.dateKey}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = point.shortDayLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Selected day detail strip
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("weekly_trend_selected_day")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = selectedPoint.headingLabel,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (selectedPoint.mealCount == 0) {
                            Text(
                                text = "No meals logged on this day",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Text(
                                text = "${selectedPoint.calories} kcal · ${selectedPoint.mealCount} ${if (selectedPoint.mealCount == 1) "meal" else "meals"}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "P ${selectedPoint.proteinG.formatGrams()} · C ${selectedPoint.carbsG.formatGrams()} · F ${selectedPoint.fatG.formatGrams()}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (selectedPoint.mealCount > 0) {
                        Spacer(modifier = Modifier.width(8.dp))
                        GradeBadge(
                            grade = HealthGrade.fromScore(selectedPoint.averageScore),
                            score = selectedPoint.averageScore,
                            compact = true
                        )
                    }
                }
            }
        }
    }
}
