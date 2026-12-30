package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.HealthGrade

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = OnEmeraldPrimary,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = OnEmeraldContainer,
    secondary = SageSecondary,
    onSecondary = OnSageSecondary,
    secondaryContainer = SageContainer,
    onSecondaryContainer = OnSageContainer,
    tertiary = AmberTertiary,
    onTertiary = OnAmberTertiary,
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = OnAmberContainer,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightSurfaceSubtle,
    surfaceContainer = LightSurfaceVariant,
    surfaceContainerHigh = Color(0xFFE5EDE7),
    surfaceContainerHighest = Color(0xFFDCE6DF),
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = LightError,
    onError = Color.White,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightOnErrorContainer
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkEmeraldPrimary,
    onPrimary = DarkOnEmeraldPrimary,
    primaryContainer = DarkEmeraldContainer,
    onPrimaryContainer = DarkOnEmeraldContainer,
    secondary = DarkSageSecondary,
    onSecondary = DarkOnSageSecondary,
    secondaryContainer = DarkSageContainer,
    onSecondaryContainer = DarkOnSageContainer,
    tertiary = DarkAmberTertiary,
    onTertiary = DarkOnAmberTertiary,
    tertiaryContainer = DarkAmberContainer,
    onTertiaryContainer = DarkOnAmberContainer,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = Color(0xFF0A100D),
    surfaceContainerLow = DarkSurfaceSubtle,
    surfaceContainer = DarkSurfaceVariant,
    surfaceContainerHigh = Color(0xFF22312A),
    surfaceContainerHighest = Color(0xFF293B32),
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = DarkError,
    onError = Color(0xFF4C0D07),
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer
)

@Immutable
data class NutriExtendedColors(
    val protein: Color,
    val carbs: Color,
    val fat: Color,
    val fiber: Color,
    val water: Color,
    val waterContainer: Color,
    val gradeABg: Color,
    val gradeAFg: Color,
    val gradeBBg: Color,
    val gradeBFg: Color,
    val gradeCBg: Color,
    val gradeCFg: Color,
    val gradeDBg: Color,
    val gradeDFg: Color,
    val gradeFBg: Color,
    val gradeFFg: Color
) {
    fun gradeColors(grade: HealthGrade): Pair<Color, Color> = when (grade) {
        HealthGrade.A -> gradeABg to gradeAFg
        HealthGrade.B -> gradeBBg to gradeBFg
        HealthGrade.C -> gradeCBg to gradeCFg
        HealthGrade.D -> gradeDBg to gradeDFg
        HealthGrade.F -> gradeFBg to gradeFFg
    }
}

private val LightNutriColors = NutriExtendedColors(
    protein = MacroProteinLight,
    carbs = MacroCarbsLight,
    fat = MacroFatLight,
    fiber = MacroFiberLight,
    water = WaterAccentLight,
    waterContainer = WaterContainerLight,
    gradeABg = GradeABgLight,
    gradeAFg = GradeAFgLight,
    gradeBBg = GradeBBgLight,
    gradeBFg = GradeBFgLight,
    gradeCBg = GradeCBgLight,
    gradeCFg = GradeCFgLight,
    gradeDBg = GradeDBgLight,
    gradeDFg = GradeDFgLight,
    gradeFBg = GradeFBgLight,
    gradeFFg = GradeFFgLight
)

private val DarkNutriColors = NutriExtendedColors(
    protein = MacroProteinDark,
    carbs = MacroCarbsDark,
    fat = MacroFatDark,
    fiber = MacroFiberDark,
    water = WaterAccentDark,
    waterContainer = WaterContainerDark,
    gradeABg = GradeABgDark,
    gradeAFg = GradeAFgDark,
    gradeBBg = GradeBBgDark,
    gradeBFg = GradeBFgDark,
    gradeCBg = GradeCBgDark,
    gradeCFg = GradeCFgDark,
    gradeDBg = GradeDBgDark,
    gradeDFg = GradeDFgDark,
    gradeFBg = GradeFBgDark,
    gradeFFg = GradeFFgDark
)

val LocalNutriColors = staticCompositionLocalOf { LightNutriColors }

private val NutriShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun NutriScanTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) DarkNutriColors else LightNutriColors

    CompositionLocalProvider(LocalNutriColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = NutriShapes,
            content = content
        )
    }
}
