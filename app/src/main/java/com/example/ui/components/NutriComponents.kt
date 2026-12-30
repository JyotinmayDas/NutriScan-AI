package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.core.ThumbnailCodec
import com.example.data.FoodScan
import com.example.data.HealthGrade
import com.example.data.ScanMode
import com.example.data.formatGrams
import com.example.data.formatServings
import com.example.data.formatTimestampTime
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNutriColors
import com.example.ui.theme.OutfitFontFamily
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun CalorieProgressRing(
    consumed: Int,
    goal: Int,
    modifier: Modifier = Modifier,
    ringSize: Dp = 148.dp,
    strokeWidth: Dp = 13.dp
) {
    val safeGoal = max(goal, 1)
    val rawProgress = (consumed.toFloat() / safeGoal.toFloat()).coerceIn(0f, 1.2f)
    val animatedSweep by animateFloatAsState(
        targetValue = (rawProgress.coerceAtMost(1f)) * 270f,
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "calorie_ring"
    )
    val remaining = goal - consumed
    val isOver = remaining < 0
    val primaryColor = MaterialTheme.colorScheme.primary
    val overColor = MaterialTheme.colorScheme.error
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val activeColor = if (isOver) overColor else primaryColor

    Box(
        modifier = modifier.size(ringSize),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(ringSize)) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            val topLeft = Offset(inset, inset)
            drawArc(
                color = trackColor,
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            if (animatedSweep > 0.5f) {
                drawArc(
                    color = activeColor,
                    startAngle = 135f,
                    sweepAngle = animatedSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (isOver) "+${-remaining}" else remaining.toString(),
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 30.sp,
                lineHeight = 32.sp,
                color = if (isOver) overColor else MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (isOver) "kcal over" else "kcal left",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "$consumed / $goal",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun MacroProgressBar(
    label: String,
    valueG: Double,
    goalG: Int,
    color: Color,
    modifier: Modifier = Modifier,
    showRemaining: Boolean = false
) {
    val safeGoal = max(goalG, 1)
    val rawRatio = valueG.toFloat() / safeGoal.toFloat()
    val progress by animateFloatAsState(
        targetValue = rawRatio.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "macro_bar_$label"
    )
    val isOver = valueG > safeGoal.toDouble() + 0.05
    val barColor = if (isOver) MaterialTheme.colorScheme.error else color
    val delta = safeGoal.toDouble() - valueG
    val percent = (rawRatio * 100f).roundToInt().coerceAtLeast(0)

    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(barColor)
                )
                Text(
                    text = label,
                    style = if (showRemaining) MaterialTheme.typography.titleSmall else MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (showRemaining) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (isOver) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            barColor.copy(alpha = 0.14f)
                        }
                    ) {
                        Text(
                            text = "$percent%",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 10.sp,
                            color = if (isOver) MaterialTheme.colorScheme.onErrorContainer else barColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Text(
                text = "${valueG.formatGrams()} / ${safeGoal}g",
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = if (showRemaining) 12.sp else 11.sp,
                color = if (isOver) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (showRemaining) 9.dp else 7.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(barColor.copy(alpha = 0.15f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress)
                    .height(if (showRemaining) 9.dp else 7.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(barColor)
            )
        }
        if (showRemaining) {
            Spacer(modifier = Modifier.height(3.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Text(
                    text = if (isOver) {
                        "${(-delta).formatGrams()} over limit"
                    } else {
                        "${delta.formatGrams()} left"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isOver) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun GradeBadge(
    grade: HealthGrade,
    modifier: Modifier = Modifier,
    score: Int? = null,
    compact: Boolean = false
) {
    val (bg, fg) = LocalNutriColors.current.gradeColors(grade)
    Surface(
        modifier = modifier,
        color = bg,
        contentColor = fg,
        shape = RoundedCornerShape(if (compact) 10.dp else 14.dp)
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 9.dp else 12.dp,
                vertical = if (compact) 4.dp else 6.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = grade.label,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = if (compact) 14.sp else 18.sp
            )
            if (score != null) {
                Text(
                    text = "$score",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = if (compact) 11.sp else 12.sp
                )
            }
        }
    }
}

@Composable
fun ScanEntryCard(
    scan: FoodScan,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val nutriColors = LocalNutriColors.current
    Card(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .testTag("scan_item_card_${scan.id}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val thumbnail = remember(scan.id, scan.thumbnailBase64) {
                ThumbnailCodec.decodeThumbnailBitmap(scan.thumbnailBase64)
            }
            if (thumbnail != null) {
                Image(
                    bitmap = thumbnail.asImageBitmap(),
                    contentDescription = scan.foodName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
            } else {
                GradeBadge(
                    grade = scan.parsedGrade,
                    score = scan.healthScore.toInt(),
                    compact = true
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = scan.foodName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                val timeLabel = formatTimestampTime(scan.createdAt)
                val sourceIcon = when (scan.parsedScanMode) {
                    ScanMode.MEAL_PHOTO -> Icons.Rounded.CameraAlt
                    ScanMode.LABEL_SCAN -> Icons.Rounded.QrCodeScanner
                    ScanMode.TEXT_LOG -> Icons.Rounded.Description
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = sourceIcon,
                        contentDescription = scan.parsedScanMode.label,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = buildString {
                            append(scan.parsedMealType.label)
                            if (timeLabel != null) {
                                append(" · ")
                                append(timeLabel)
                            }
                            append(" · ")
                            append(scan.servings.formatServings())
                            append(" × ")
                            append(scan.servingSize)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MiniMacroDot("P", scan.totalProteinG.formatGrams(), nutriColors.protein)
                    MiniMacroDot("C", scan.totalCarbsG.formatGrams(), nutriColors.carbs)
                    MiniMacroDot("F", scan.totalFatG.formatGrams(), nutriColors.fat)
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${scan.totalCalories}",
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "kcal",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MiniMacroDot(label: String, value: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = "$label $value",
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun NutritionFactsGrid(
    proteinG: Double,
    carbsG: Double,
    fatG: Double,
    fiberG: Double,
    sugarG: Double,
    sodiumMg: Int,
    modifier: Modifier = Modifier
) {
    val nutri = LocalNutriColors.current
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NutrientTile("Protein", proteinG.formatGrams(), nutri.protein, Modifier.weight(1f))
            NutrientTile("Carbs", carbsG.formatGrams(), nutri.carbs, Modifier.weight(1f))
            NutrientTile("Fat", fatG.formatGrams(), nutri.fat, Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NutrientTile("Fiber", fiberG.formatGrams(), nutri.fiber, Modifier.weight(1f))
            NutrientTile("Sugar", sugarG.formatGrams(), MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
            NutrientTile("Sodium", "${sodiumMg}mg", MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
        }
    }
}

@Composable
fun MacroSplitBar(
    proteinG: Double,
    carbsG: Double,
    fatG: Double,
    modifier: Modifier = Modifier,
    title: String = "Calorie split"
) {
    val nutri = LocalNutriColors.current
    val proteinCal = proteinG * 4.0
    val carbsCal = carbsG * 4.0
    val fatCal = fatG * 9.0
    val totalCal = (proteinCal + carbsCal + fatCal).coerceAtLeast(0.0)
    if (totalCal <= 0.0) return

    val pShare = (proteinCal / totalCal).toFloat()
    val cShare = (carbsCal / totalCal).toFloat()
    val fShare = (fatCal / totalCal).toFloat()

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${(pShare * 100).roundToInt()}% P · ${(cShare * 100).roundToInt()}% C · ${(fShare * 100).roundToInt()}% F",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(6.dp)),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (pShare > 0.005f) {
                Box(
                    modifier = Modifier
                        .weight(pShare)
                        .height(10.dp)
                        .background(nutri.protein)
                )
            }
            if (cShare > 0.005f) {
                Box(
                    modifier = Modifier
                        .weight(cShare)
                        .height(10.dp)
                        .background(nutri.carbs)
                )
            }
            if (fShare > 0.005f) {
                Box(
                    modifier = Modifier
                        .weight(fShare)
                        .height(10.dp)
                        .background(nutri.fat)
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            MiniMacroDot("Protein", proteinG.formatGrams(), nutri.protein)
            MiniMacroDot("Carbs", carbsG.formatGrams(), nutri.carbs)
            MiniMacroDot("Fat", fatG.formatGrams(), nutri.fat)
        }
    }
}

@Composable
private fun NutrientTile(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
fun InsightListSection(
    title: String,
    items: List<String>,
    isWarning: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    val iconColor = if (isWarning) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
    val icon = if (isWarning) Icons.Rounded.WarningAmber else Icons.Rounded.CheckCircle

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        items.forEach { item ->
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(16.dp)
                )
                Text(
                    text = item,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun EmptyJournalCard(
    drawableRes: Int,
    title: String,
    subtitle: String,
    ctaLabel: String,
    onCtaClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val previewPainter = if (LocalInspectionMode.current) painterResource(drawableRes) else null
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AsyncImage(
                model = drawableRes,
                contentDescription = title,
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(124.dp)
                    .clip(RoundedCornerShape(20.dp))
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onCtaClick,
                modifier = Modifier.testTag("empty_state_scan_cta")
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(ctaLabel)
            }
        }
    }
}

@Composable
fun InlineErrorBanner(
    message: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = "Error",
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}
