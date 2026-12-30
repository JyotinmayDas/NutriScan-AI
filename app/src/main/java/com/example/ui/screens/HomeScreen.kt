package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.width
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFontFamily
import coil.compose.AsyncImage
import com.example.R
import com.example.data.DailyHydration
import com.example.data.FoodScan
import com.example.data.HealthGrade
import com.example.data.ScanMode
import com.example.data.UserProfile
import com.example.data.toDailyTotals
import com.example.data.todayDateKey
import com.example.ui.DataUiState
import com.example.ui.components.CalorieProgressRing
import com.example.ui.components.EmptyJournalCard
import com.example.ui.components.GradeBadge
import com.example.ui.components.InlineErrorBanner
import com.example.ui.components.MacroProgressBar
import com.example.ui.components.ScanEntryCard
import com.example.ui.theme.LocalNutriColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    scansState: DataUiState<List<FoodScan>>,
    profileState: DataUiState<UserProfile>,
    hydrationState: DataUiState<DailyHydration>,
    userDisplayName: String?,
    isSaving: Boolean,
    onSaveGoals: (
        calorieGoal: Int,
        proteinGoalG: Int,
        carbsGoalG: Int,
        fatGoalG: Int,
        fiberGoalG: Int,
        dietaryTags: List<String>,
        onComplete: () -> Unit
    ) -> Unit,
    onAddWater: (Int) -> Unit,
    onSaveWaterGoal: (Int, () -> Unit) -> Unit,
    onLaunchScan: (ScanMode) -> Unit,
    onOpenJournal: () -> Unit,
    onScanClick: (FoodScan) -> Unit,
    modifier: Modifier = Modifier
) {
    var showCustomizeGoalsSheet by remember { mutableStateOf(false) }
    val profile = (profileState as? DataUiState.Success)?.data ?: UserProfile()
    val todayKey = remember { todayDateKey() }
    val allScans = (scansState as? DataUiState.Success)?.data.orEmpty()
    val todayScans = remember(allScans, todayKey) {
        allScans.filter { it.dateKey == todayKey }
    }
    val totals = remember(todayScans) { todayScans.toDailyTotals() }
    val nutriColors = LocalNutriColors.current
    val firstName = userDisplayName?.trim()?.substringBefore(" ")?.ifEmpty { null }
    val formattedDate = remember {
        SimpleDateFormat("EEEE, MMM d", Locale.getDefault()).format(Date())
    }
    val bannerPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_home_banner_1798534156746)
    } else null

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.fillMaxWidth().height(126.dp)) {
                        AsyncImage(
                            model = R.drawable.img_home_banner_1798534156746,
                            contentDescription = "Fresh morning produce",
                            placeholder = bannerPainter,
                            error = bannerPainter,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                                            MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 20.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = formattedDate,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = if (firstName != null) "Hello, $firstName" else "Daily Balance",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (totals.mealCount == 0) {
                                        "Ready for your first scan today."
                                    } else {
                                        "${totals.mealCount} meal${if (totals.mealCount == 1) "" else "s"} logged · Avg grade ${HealthGrade.fromScore(totals.averageScore).label}"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            item {
                val overLimits = buildList {
                    if (totals.proteinG > profile.proteinGoalG.toDouble() + 0.05) add("Protein")
                    if (totals.carbsG > profile.carbsGoalG.toDouble() + 0.05) add("Carbs")
                    if (totals.fatG > profile.fatGoalG.toDouble() + 0.05) add("Fat")
                }

                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_macro_goals_card")
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Today's Nutrition",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Daily macro goals & limits",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (totals.mealCount > 0) {
                                    GradeBadge(
                                        grade = HealthGrade.fromScore(totals.averageScore),
                                        score = totals.averageScore,
                                        compact = true
                                    )
                                }
                                TextButton(
                                    onClick = { showCustomizeGoalsSheet = true },
                                    modifier = Modifier.testTag("customize_macro_goals_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Tune,
                                        contentDescription = "Customize macro goals",
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("Goals")
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(20.dp)
                        ) {
                            CalorieProgressRing(
                                consumed = totals.calories,
                                goal = profile.calorieGoal.toInt()
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                val targetProteinCal = profile.proteinGoalG * 4.0
                                val targetCarbsCal = profile.carbsGoalG * 4.0
                                val targetFatCal = profile.fatGoalG * 9.0
                                val targetSum = (targetProteinCal + targetCarbsCal + targetFatCal).coerceAtLeast(1.0)
                                val pPct = ((targetProteinCal / targetSum) * 100).toInt()
                                val cPct = ((targetCarbsCal / targetSum) * 100).toInt()
                                val fPct = ((targetFatCal / targetSum) * 100).toInt()

                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "Target split",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "P $pPct% · C $cPct% · F $fPct%",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "Logged today",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "${totals.mealCount} ${if (totals.mealCount == 1) "meal" else "meals"} · ${totals.sodiumMg}mg Na",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }

                        if (overLimits.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.WarningAmber,
                                        contentDescription = "Macro limit exceeded",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Over daily limit: ${overLimits.joinToString(", ")}",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            MacroProgressBar(
                                label = "Protein",
                                valueG = totals.proteinG,
                                goalG = profile.proteinGoalG.toInt(),
                                color = nutriColors.protein,
                                showRemaining = true
                            )
                            MacroProgressBar(
                                label = "Carbohydrates",
                                valueG = totals.carbsG,
                                goalG = profile.carbsGoalG.toInt(),
                                color = nutriColors.carbs,
                                showRemaining = true
                            )
                            MacroProgressBar(
                                label = "Fat",
                                valueG = totals.fatG,
                                goalG = profile.fatGoalG.toInt(),
                                color = nutriColors.fat,
                                showRemaining = true
                            )
                            MacroProgressBar(
                                label = "Fiber",
                                valueG = totals.fiberG,
                                goalG = profile.fiberGoalG.toInt(),
                                color = nutriColors.fiber,
                                showRemaining = true
                            )
                        }
                    }
                }
            }

            item(key = "water_tracker_item") {
                WaterTrackerCard(
                    hydrationState = hydrationState,
                    isSaving = isSaving,
                    onAddWater = onAddWater,
                    onSaveGoal = onSaveWaterGoal
                )
            }

            item(key = "weekly_trend_item") {
                WeeklyTrendCard(
                    allScans = allScans,
                    profile = profile
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionTile(
                        title = "Scan Meal",
                        subtitle = "Photo AI",
                        icon = Icons.Rounded.CameraAlt,
                        highlighted = true,
                        onClick = { onLaunchScan(ScanMode.MEAL_PHOTO) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_scan_meal_button")
                    )
                    QuickActionTile(
                        title = "Scan Label",
                        subtitle = "Nutrition facts",
                        icon = Icons.Rounded.DocumentScanner,
                        highlighted = false,
                        onClick = { onLaunchScan(ScanMode.LABEL_SCAN) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_scan_label_button")
                    )
                    QuickActionTile(
                        title = "Quick Log",
                        subtitle = "Describe food",
                        icon = Icons.Rounded.EditNote,
                        highlighted = false,
                        onClick = { onLaunchScan(ScanMode.TEXT_LOG) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_log_text_button")
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Today's Meals",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (allScans.isNotEmpty()) {
                        TextButton(
                            onClick = onOpenJournal,
                            modifier = Modifier.testTag("view_all_journal_button")
                        ) {
                            Text("View journal")
                        }
                    }
                }
            }

            when (scansState) {
                is DataUiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(strokeWidth = 2.5.dp)
                        }
                    }
                }
                is DataUiState.Error -> {
                    item {
                        InlineErrorBanner(message = scansState.message)
                    }
                }
                is DataUiState.Success -> {
                    if (todayScans.isEmpty()) {
                        item {
                            EmptyJournalCard(
                                drawableRes = R.drawable.img_empty_journal_1798534155443,
                                title = "No meals logged today",
                                subtitle = "Snap a meal, read a nutrition label, or describe what you ate for instant AI macros.",
                                ctaLabel = "Scan Your First Meal",
                                onCtaClick = { onLaunchScan(ScanMode.MEAL_PHOTO) }
                            )
                        }
                    } else {
                        items(todayScans, key = { it.id }) { scan ->
                            ScanEntryCard(
                                scan = scan,
                                onClick = { onScanClick(scan) }
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(8.dp)) }
        }
    }

    if (showCustomizeGoalsSheet) {
        MacroGoalsSheet(
            profile = profile,
            isSaving = isSaving,
            onSave = { calorieGoal, proteinGoalG, carbsGoalG, fatGoalG, fiberGoalG, dietaryTags ->
                onSaveGoals(
                    calorieGoal,
                    proteinGoalG,
                    carbsGoalG,
                    fatGoalG,
                    fiberGoalG,
                    dietaryTags
                ) {
                    showCustomizeGoalsSheet = false
                }
            },
            onDismiss = { showCustomizeGoalsSheet = false }
        )
    }
}

@Composable
private fun QuickActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = if (highlighted) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = if (highlighted) {
            null
        } else {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        }
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(
                        if (highlighted) {
                            MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.18f)
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = if (highlighted) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    },
                    modifier = Modifier.size(20.dp)
                )
            }
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (highlighted) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (highlighted) {
                        MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1
                )
            }
        }
    }
}
