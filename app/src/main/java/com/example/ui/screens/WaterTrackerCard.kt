package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DailyHydration
import com.example.data.formatWaterVolume
import com.example.ui.DataUiState
import com.example.ui.components.InlineErrorBanner
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNutriColors
import com.example.ui.theme.OutfitFontFamily
import kotlin.math.max
import kotlin.math.roundToInt

private val QUICK_ADD_OPTIONS_ML = listOf(
    250 to "Glass",
    500 to "Bottle",
    750 to "Large"
)

private val WATER_GOAL_PRESETS_ML = listOf(2000, 2500, 3000, 3500)

@Composable
fun WaterTrackerCard(
    hydrationState: DataUiState<DailyHydration>,
    isSaving: Boolean,
    onAddWater: (Int) -> Unit,
    onSaveGoal: (Int, onComplete: () -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    val hydration = (hydrationState as? DataUiState.Success)?.data ?: DailyHydration()
    val intakeMl = hydration.intakeMl.toInt().coerceAtLeast(0)
    val goalMl = max(hydration.goalMl.toInt(), 500)
    val rawRatio = intakeMl.toFloat() / goalMl.toFloat()
    val animatedProgress by animateFloatAsState(
        targetValue = rawRatio.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "water_progress_bar"
    )
    val percent = (rawRatio * 100f).roundToInt().coerceAtLeast(0)
    val remainingMl = (goalMl - intakeMl).coerceAtLeast(0)
    val goalReached = intakeMl >= goalMl

    val nutriColors = LocalNutriColors.current
    val waterColor = if (goalReached) MaterialTheme.colorScheme.primary else nutriColors.water
    val waterContainer = if (goalReached) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
    } else {
        nutriColors.waterContainer
    }

    var showGoalDialog by remember { mutableStateOf(false) }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("water_tracker_card"),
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
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(waterContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WaterDrop,
                            contentDescription = "Water intake",
                            tint = waterColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Water Intake",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "${intakeMl.formatWaterVolume()} / ${goalMl.formatWaterVolume()}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = waterContainer
                            ) {
                                Text(
                                    text = "$percent%",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 10.sp,
                                    color = waterColor,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
                TextButton(
                    onClick = { showGoalDialog = true },
                    modifier = Modifier.testTag("water_goal_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Customize water goal",
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Goal")
                }
            }

            if (hydrationState is DataUiState.Error) {
                InlineErrorBanner(message = hydrationState.message)
            }

            // Progress bar & 8-cup droplet strip
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(waterColor.copy(alpha = 0.14f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedProgress)
                            .height(12.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(waterColor)
                    )
                }

                val filledCups = ((intakeMl.toFloat() / goalMl.toFloat()) * 8f).toInt().coerceIn(0, 8)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        repeat(8) { index ->
                            val filled = index < filledCups
                            Icon(
                                imageVector = Icons.Rounded.WaterDrop,
                                contentDescription = null,
                                tint = if (filled) waterColor else MaterialTheme.colorScheme.outlineVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (goalReached) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Water goal reached",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Goal reached",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        } else {
                            Text(
                                text = "${remainingMl.formatWaterVolume()} left",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Quick add buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QUICK_ADD_OPTIONS_ML.forEach { (amountMl, label) ->
                    OutlinedButton(
                        onClick = { onAddWater(amountMl) },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, waterColor.copy(alpha = 0.45f)),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("water_add_${amountMl}_button")
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "+$amountMl ml",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                color = waterColor,
                                maxLines = 1
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Undo button when > 0
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Synced daily with your account",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(
                    onClick = { onAddWater(-250) },
                    enabled = intakeMl > 0,
                    modifier = Modifier.testTag("water_undo_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = "Subtract 250 ml",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("250 ml")
                }
            }
        }
    }

    if (showGoalDialog) {
        WaterGoalDialog(
            currentGoalMl = goalMl,
            isSaving = isSaving,
            onSave = { newGoal ->
                onSaveGoal(newGoal) { showGoalDialog = false }
            },
            onDismiss = { showGoalDialog = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WaterGoalDialog(
    currentGoalMl: Int,
    isSaving: Boolean,
    onSave: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var draftGoalMl by remember(currentGoalMl) {
        mutableIntStateOf(currentGoalMl.coerceIn(500, 10000))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Daily Water Goal") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    text = "Adjust your daily hydration target.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { draftGoalMl = (draftGoalMl - 250).coerceAtLeast(500) },
                                modifier = Modifier.testTag("water_goal_minus")
                            ) {
                                Icon(Icons.Rounded.Remove, contentDescription = "Decrease water goal")
                            }
                            Text(
                                text = draftGoalMl.formatWaterVolume(),
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 22.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                            IconButton(
                                onClick = { draftGoalMl = (draftGoalMl + 250).coerceAtMost(10000) },
                                modifier = Modifier.testTag("water_goal_plus")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "Increase water goal")
                            }
                        }
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    WATER_GOAL_PRESETS_ML.forEach { presetMl ->
                        FilterChip(
                            selected = draftGoalMl == presetMl,
                            onClick = { draftGoalMl = presetMl },
                            label = { Text(presetMl.formatWaterVolume()) },
                            modifier = Modifier.testTag("water_preset_$presetMl")
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(draftGoalMl) },
                enabled = !isSaving,
                modifier = Modifier.testTag("water_goal_save_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
