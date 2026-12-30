package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

enum class ScanMode(val label: String, val subtitle: String) {
    MEAL_PHOTO("Meal Photo", "Point at a plate or bowl"),
    LABEL_SCAN("Nutrition Label", "Capture facts & ingredients"),
    TEXT_LOG("Describe Food", "Type what you ate");

    companion object {
        fun fromRaw(raw: String): ScanMode =
            entries.firstOrNull { it.name == raw } ?: MEAL_PHOTO
    }
}

enum class MealType(val label: String) {
    BREAKFAST("Breakfast"),
    LUNCH("Lunch"),
    DINNER("Dinner"),
    SNACK("Snack");

    companion object {
        fun fromRaw(raw: String): MealType =
            entries.firstOrNull { it.name == raw } ?: LUNCH
    }
}

enum class HealthGrade(val label: String, val summary: String) {
    A("A", "Excellent choice"),
    B("B", "Great balance"),
    C("C", "Enjoy mindfully"),
    D("D", "Limit frequency"),
    F("F", "Occasional treat");

    companion object {
        fun fromRaw(raw: String, score: Int = 70): HealthGrade =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
                ?: fromScore(score)

        fun fromScore(score: Int): HealthGrade = when {
            score >= 80 -> A
            score >= 65 -> B
            score >= 45 -> C
            score >= 25 -> D
            else -> F
        }
    }
}

val AVAILABLE_DIETARY_TAGS = listOf(
    "High Protein",
    "Low Sodium",
    "Low Sugar",
    "Vegetarian",
    "Vegan",
    "Gluten-Free",
    "Dairy-Free",
    "Nut Allergy",
    "Keto",
    "Heart Healthy"
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val calorieGoal: Long = 2000L,
    val proteinGoalG: Long = 120L,
    val carbsGoalG: Long = 220L,
    val fatGoalG: Long = 65L,
    val fiberGoalG: Long = 30L,
    val dietaryTags: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DailyHydration(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateKey: String = todayDateKey(),
    val intakeMl: Long = 0L,
    val goalMl: Long = 2500L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

fun Int.formatWaterVolume(): String {
    return if (this >= 1000 && this % 100 == 0) {
        String.format(Locale.US, "%.1f L", this / 1000.0).replace(".0 L", " L")
    } else {
        "${String.format(Locale.US, "%,d", this)} ml"
    }
}

@Keep
@IgnoreExtraProperties
data class FoodScan(
    @DocumentId val id: String = "",
    val userId: String = "",
    val foodName: String = "",
    val scanMode: String = ScanMode.MEAL_PHOTO.name,
    val mealType: String = MealType.LUNCH.name,
    val servingSize: String = "1 serving",
    val servings: Double = 1.0,
    val calories: Long = 0L,
    val proteinG: Double = 0.0,
    val carbsG: Double = 0.0,
    val fatG: Double = 0.0,
    val fiberG: Double = 0.0,
    val sugarG: Double = 0.0,
    val sodiumMg: Long = 0L,
    val healthScore: Long = 50L,
    val healthGrade: String = "C",
    val aiSummary: String = "",
    val highlights: List<String> = emptyList(),
    val warnings: List<String> = emptyList(),
    val allergens: List<String> = emptyList(),
    val ingredients: List<String> = emptyList(),
    val dateKey: String = todayDateKey(),
    val thumbnailBase64: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedScanMode: ScanMode get() = ScanMode.fromRaw(scanMode)
    val parsedMealType: MealType get() = MealType.fromRaw(mealType)
    val parsedGrade: HealthGrade get() = HealthGrade.fromRaw(healthGrade, healthScore.toInt())

    val totalCalories: Int get() = (calories * servings).roundToInt()
    val totalProteinG: Double get() = proteinG * servings
    val totalCarbsG: Double get() = carbsG * servings
    val totalFatG: Double get() = fatG * servings
    val totalFiberG: Double get() = fiberG * servings
    val totalSugarG: Double get() = sugarG * servings
    val totalSodiumMg: Int get() = (sodiumMg * servings).roundToInt()
}

data class AiAnalysisDraft(
    val foodName: String,
    val scanMode: ScanMode,
    val servingSize: String,
    val calories: Int,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
    val fiberG: Double,
    val sugarG: Double,
    val sodiumMg: Int,
    val healthScore: Int,
    val healthGrade: HealthGrade,
    val aiSummary: String,
    val highlights: List<String>,
    val warnings: List<String>,
    val allergens: List<String>,
    val ingredients: List<String>,
    val confidenceNote: String
)

data class DailyNutritionTotals(
    val calories: Int = 0,
    val proteinG: Double = 0.0,
    val carbsG: Double = 0.0,
    val fatG: Double = 0.0,
    val fiberG: Double = 0.0,
    val sugarG: Double = 0.0,
    val sodiumMg: Int = 0,
    val averageScore: Int = 0,
    val mealCount: Int = 0
)

enum class SyncStatus(val label: String) {
    SYNCING("Syncing…"),
    SYNCED("Synced"),
    OFFLINE_CACHE("Offline cache")
}

data class ScansSnapshot(
    val scans: List<FoodScan>,
    val syncStatus: SyncStatus
)

enum class HistoryRangeFilter(val label: String, val days: Int?) {
    ALL("All Time", null),
    WEEK("7 Days", 7),
    MONTH("30 Days", 30)
}

data class DailyHistoryPoint(
    val dateKey: String,
    val label: String,
    val calories: Int,
    val averageScore: Int
)

data class WeeklyDayPoint(
    val dateKey: String,
    val shortDayLabel: String,
    val headingLabel: String,
    val calories: Int,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
    val fiberG: Double,
    val mealCount: Int,
    val averageScore: Int
)

fun List<FoodScan>.toLast7DaysSeries(): List<WeeklyDayPoint> {
    val byDay = groupBy { it.dateKey }
    return (6 downTo 0).map { daysAgo ->
        val key = dateKeyDaysAgo(daysAgo)
        val dayScans = byDay[key].orEmpty()
        WeeklyDayPoint(
            dateKey = key,
            shortDayLabel = if (daysAgo == 0) "Today" else formatWeekdayShortLabel(key),
            headingLabel = formatDateHeading(key),
            calories = dayScans.sumOf { it.totalCalories },
            proteinG = dayScans.sumOf { it.totalProteinG },
            carbsG = dayScans.sumOf { it.totalCarbsG },
            fatG = dayScans.sumOf { it.totalFatG },
            fiberG = dayScans.sumOf { it.totalFiberG },
            mealCount = dayScans.size,
            averageScore = if (dayScans.isEmpty()) 0 else dayScans.map { it.healthScore.toInt() }.average().roundToInt()
        )
    }
}

fun formatWeekdayShortLabel(dateKey: String): String {
    return try {
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val parsed = parser.parse(dateKey) ?: return dateKey.takeLast(5)
        SimpleDateFormat("EEE", Locale.getDefault()).format(parsed)
    } catch (_: Exception) {
        dateKey.takeLast(5)
    }
}

data class HistorySummary(
    val totalMeals: Int = 0,
    val activeDays: Int = 0,
    val totalCalories: Int = 0,
    val avgDailyCalories: Int = 0,
    val totalProteinG: Double = 0.0,
    val totalCarbsG: Double = 0.0,
    val totalFatG: Double = 0.0,
    val totalFiberG: Double = 0.0,
    val totalSugarG: Double = 0.0,
    val totalSodiumMg: Int = 0,
    val avgProteinG: Double = 0.0,
    val avgCarbsG: Double = 0.0,
    val avgFatG: Double = 0.0,
    val proteinShare: Float = 0f,
    val carbsShare: Float = 0f,
    val fatShare: Float = 0f,
    val averageScore: Int = 0,
    val recentDailyPoints: List<DailyHistoryPoint> = emptyList()
)

fun FoodScan.toAnalysisDraft(): AiAnalysisDraft = AiAnalysisDraft(
    foodName = foodName,
    scanMode = parsedScanMode,
    servingSize = servingSize,
    calories = calories.toInt(),
    proteinG = proteinG,
    carbsG = carbsG,
    fatG = fatG,
    fiberG = fiberG,
    sugarG = sugarG,
    sodiumMg = sodiumMg.toInt(),
    healthScore = healthScore.toInt(),
    healthGrade = parsedGrade,
    aiSummary = aiSummary,
    highlights = highlights,
    warnings = warnings,
    allergens = allergens,
    ingredients = ingredients,
    confidenceNote = ""
)

fun List<FoodScan>.toDailyTotals(): DailyNutritionTotals {
    if (isEmpty()) return DailyNutritionTotals()
    return DailyNutritionTotals(
        calories = sumOf { it.totalCalories },
        proteinG = sumOf { it.totalProteinG },
        carbsG = sumOf { it.totalCarbsG },
        fatG = sumOf { it.totalFatG },
        fiberG = sumOf { it.totalFiberG },
        sugarG = sumOf { it.totalSugarG },
        sodiumMg = sumOf { it.totalSodiumMg },
        averageScore = map { it.healthScore.toInt() }.average().roundToInt(),
        mealCount = size
    )
}

fun List<FoodScan>.toHistorySummary(): HistorySummary {
    if (isEmpty()) return HistorySummary()
    val byDay = groupBy { it.dateKey }.toSortedMap()
    val activeDays = byDay.size.coerceAtLeast(1)
    val totalCalories = sumOf { it.totalCalories }
    val totalProtein = sumOf { it.totalProteinG }
    val totalCarbs = sumOf { it.totalCarbsG }
    val totalFat = sumOf { it.totalFatG }
    val totalFiber = sumOf { it.totalFiberG }
    val totalSugar = sumOf { it.totalSugarG }
    val totalSodium = sumOf { it.totalSodiumMg }

    val proteinCal = totalProtein * 4.0
    val carbsCal = totalCarbs * 4.0
    val fatCal = totalFat * 9.0
    val macroCalSum = (proteinCal + carbsCal + fatCal).coerceAtLeast(0.0)

    val pShare = if (macroCalSum > 0.0) (proteinCal / macroCalSum).toFloat() else 0f
    val cShare = if (macroCalSum > 0.0) (carbsCal / macroCalSum).toFloat() else 0f
    val fShare = if (macroCalSum > 0.0) (fatCal / macroCalSum).toFloat() else 0f

    val trendPoints = byDay.entries.toList().takeLast(7).map { (dateKey, dayScans) ->
        DailyHistoryPoint(
            dateKey = dateKey,
            label = formatShortDayLabel(dateKey),
            calories = dayScans.sumOf { it.totalCalories },
            averageScore = dayScans.map { it.healthScore.toInt() }.average().roundToInt()
        )
    }

    return HistorySummary(
        totalMeals = size,
        activeDays = activeDays,
        totalCalories = totalCalories,
        avgDailyCalories = (totalCalories.toDouble() / activeDays).roundToInt(),
        totalProteinG = totalProtein,
        totalCarbsG = totalCarbs,
        totalFatG = totalFat,
        totalFiberG = totalFiber,
        totalSugarG = totalSugar,
        totalSodiumMg = totalSodium,
        avgProteinG = totalProtein / activeDays,
        avgCarbsG = totalCarbs / activeDays,
        avgFatG = totalFat / activeDays,
        proteinShare = pShare,
        carbsShare = cShare,
        fatShare = fShare,
        averageScore = map { it.healthScore.toInt() }.average().roundToInt(),
        recentDailyPoints = trendPoints
    )
}

fun todayDateKey(): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

fun dateKeyDaysAgo(daysAgo: Int): String {
    val cal = java.util.Calendar.getInstance().apply {
        add(java.util.Calendar.DAY_OF_YEAR, -daysAgo)
    }
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
}

fun formatDateHeading(dateKey: String): String {
    val today = todayDateKey()
    if (dateKey == today) return "Today"
    return try {
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val parsed = parser.parse(dateKey) ?: return dateKey
        val yesterdayCal = java.util.Calendar.getInstance().apply { add(java.util.Calendar.DAY_OF_YEAR, -1) }
        val yesterdayKey = parser.format(yesterdayCal.time)
        if (dateKey == yesterdayKey) {
            "Yesterday"
        } else {
            SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(parsed)
        }
    } catch (_: Exception) {
        dateKey
    }
}

fun formatShortDayLabel(dateKey: String): String {
    if (dateKey == todayDateKey()) return "Today"
    return try {
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val parsed = parser.parse(dateKey) ?: return dateKey.takeLast(5)
        SimpleDateFormat("M/d", Locale.getDefault()).format(parsed)
    } catch (_: Exception) {
        dateKey.takeLast(5)
    }
}

fun formatTimestampTime(timestamp: Timestamp?): String? {
    val date = timestamp?.toDate() ?: return null
    return SimpleDateFormat("h:mm a", Locale.getDefault()).format(date)
}

fun Double.formatGrams(): String {
    val rounded = (this * 10.0).roundToInt() / 10.0
    return if (rounded % 1.0 == 0.0) {
        "${rounded.toInt()}g"
    } else {
        String.format(Locale.US, "%.1fg", rounded)
    }
}

fun Double.formatServings(): String {
    val rounded = (this * 4.0).roundToInt() / 4.0
    return when {
        rounded % 1.0 == 0.0 -> rounded.toInt().toString()
        else -> String.format(Locale.US, "%.2f", rounded).trimEnd('0').trimEnd('.')
    }
}
