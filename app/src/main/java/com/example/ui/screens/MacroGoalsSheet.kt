package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.UserProfile
import com.example.ui.components.MacroSplitBar
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNutriColors
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class MacroPreset(
    val label: String,
    val proteinPct: Float,
    val carbsPct: Float,
    val fatPct: Float
) {
    BALANCED("Balanced", 0.30f, 0.40f, 0.30f),
    HIGH_PROTEIN("High Protein", 0.35f, 0.35f, 0.30f),
    LOW_CARB("Low Carb", 0.30f, 0.15f, 0.55f),
    ENDURANCE("Active", 0.25f, 0.50f, 0.25f);

    fun toGrams(calories: Int): Triple<Int, Int, Int> {
        val proteinG = ((calories * proteinPct) / 4f / 5f).roundToInt() * 5
        val carbsG = ((calories * carbsPct) / 4f / 5f).roundToInt() * 5
        val fatG = ((calories * fatPct) / 9f / 5f).roundToInt() * 5
        return Triple(
            proteinG.coerceIn(20, 400),
            carbsG.coerceIn(20, 700),
            fatG.coerceIn(15, 250)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MacroGoalsSheet(
    profile: UserProfile,
    isSaving: Boolean,
    onSave: (
        calorieGoal: Int,
        proteinGoalG: Int,
        carbsGoalG: Int,
        fatGoalG: Int,
        fiberGoalG: Int,
        dietaryTags: List<String>
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val nutri = LocalNutriColors.current

    var calorieGoal by remember(profile) { mutableIntStateOf(profile.calorieGoal.toInt().coerceIn(1000, 6000)) }
    var proteinGoal by remember(profile) { mutableIntStateOf(profile.proteinGoalG.toInt().coerceIn(20, 400)) }
    var carbsGoal by remember(profile) { mutableIntStateOf(profile.carbsGoalG.toInt().coerceIn(20, 700)) }
    var fatGoal by remember(profile) { mutableIntStateOf(profile.fatGoalG.toInt().coerceIn(15, 250)) }
    var fiberGoal by remember(profile) { mutableIntStateOf(profile.fiberGoalG.toInt().coerceIn(10, 100)) }

    val macroCalories = (proteinGoal * 4) + (carbsGoal * 4) + (fatGoal * 9)
    val calorieDiff = macroCalories - calorieGoal

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Customize Daily Goals",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Set your protein, carb, and fat limits. Changes sync instantly to your dashboard.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Live split preview
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MacroSplitBar(
                        proteinG = proteinGoal.toDouble(),
                        carbsG = carbsGoal.toDouble(),
                        fatG = fatGoal.toDouble(),
                        title = "Target macro split"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Macros total: $macroCalories kcal",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            color = if (abs(calorieDiff) > 100) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        if (abs(calorieDiff) > 40) {
                            TextButton(
                                onClick = {
                                    calorieGoal = ((macroCalories / 50f).roundToInt() * 50)
                                        .coerceIn(1000, 6000)
                                },
                                modifier = Modifier.testTag("match_calories_button")
                            ) {
                                Text("Match goal")
                            }
                        }
                    }
                }
            }

            // Quick presets
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Quick presets",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    MacroPreset.entries.forEach { preset ->
                        val (p, c, f) = preset.toGrams(calorieGoal)
                        val isSelected = proteinGoal == p && carbsGoal == c && fatGoal == f
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                proteinGoal = p
                                carbsGoal = c
                                fatGoal = f
                            },
                            label = { Text(preset.label) },
                            modifier = Modifier.testTag("preset_${preset.name.lowercase()}")
                        )
                    }
                }
            }

            MacroGoalControlRow(
                label = "Daily Calories",
                value = calorieGoal,
                unit = "kcal",
                range = 1000..6000,
                step = 50,
                accentColor = MaterialTheme.colorScheme.primary,
                onValueChange = { calorieGoal = it },
                tagPrefix = "sheet_goal_calories"
            )

            MacroGoalControlRow(
                label = "Protein limit",
                value = proteinGoal,
                unit = "g",
                range = 20..400,
                step = 5,
                accentColor = nutri.protein,
                onValueChange = { proteinGoal = it },
                tagPrefix = "sheet_goal_protein"
            )

            MacroGoalControlRow(
                label = "Carbohydrates limit",
                value = carbsGoal,
                unit = "g",
                range = 20..700,
                step = 5,
                accentColor = nutri.carbs,
                onValueChange = { carbsGoal = it },
                tagPrefix = "sheet_goal_carbs"
            )

            MacroGoalControlRow(
                label = "Fat limit",
                value = fatGoal,
                unit = "g",
                range = 15..250,
                step = 5,
                accentColor = nutri.fat,
                onValueChange = { fatGoal = it },
                tagPrefix = "sheet_goal_fat"
            )

            MacroGoalControlRow(
                label = "Fiber target",
                value = fiberGoal,
                unit = "g",
                range = 10..100,
                step = 2,
                accentColor = nutri.fiber,
                onValueChange = { fiberGoal = it },
                tagPrefix = "sheet_goal_fiber"
            )

            Button(
                onClick = {
                    onSave(
                        calorieGoal,
                        proteinGoal,
                        carbsGoal,
                        fatGoal,
                        fiberGoal,
                        profile.dietaryTags
                    )
                },
                enabled = !isSaving,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("sheet_save_macro_goals_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Save Macro Goals")
                }
            }
        }
    }
}

@Composable
private fun MacroGoalControlRow(
    label: String,
    value: Int,
    unit: String,
    range: IntRange,
    step: Int,
    accentColor: Color,
    onValueChange: (Int) -> Unit,
    tagPrefix: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onValueChange((value - step).coerceIn(range)) },
                        modifier = Modifier.testTag("${tagPrefix}_minus")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = "Decrease $label"
                        )
                    }
                    Text(
                        text = "$value $unit",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    IconButton(
                        onClick = { onValueChange((value + step).coerceIn(range)) },
                        modifier = Modifier.testTag("${tagPrefix}_plus")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Increase $label"
                        )
                    }
                }
            }
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { raw ->
                val snapped = (raw / step.toFloat()).roundToInt() * step
                onValueChange(snapped.coerceIn(range))
            },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor,
                inactiveTrackColor = accentColor.copy(alpha = 0.2f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("${tagPrefix}_slider")
        )
    }
}
