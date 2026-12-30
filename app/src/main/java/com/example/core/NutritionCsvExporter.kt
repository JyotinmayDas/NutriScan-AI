package com.example.core

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.data.FoodScan
import com.example.data.HealthGrade
import com.example.data.UserProfile
import com.example.data.formatServings
import com.example.data.formatTimestampTime
import com.example.data.toDailyTotals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val EXPORTS_DIR = "exports"
private const val ONE_DAY_MS = 24L * 60L * 60L * 1000L

object NutritionCsvExporter {

    private val CSV_HEADER = listOf(
        "Record Type",
        "Date",
        "Time",
        "Meal Type",
        "Food Name",
        "Source",
        "Serving Size",
        "Servings",
        "Calories (kcal)",
        "Protein (g)",
        "Carbs (g)",
        "Fat (g)",
        "Fiber (g)",
        "Sugar (g)",
        "Sodium (mg)",
        "Health Score",
        "Health Grade",
        "Ingredients",
        "Allergens",
        "Summary"
    )

    fun buildCsvContent(
        scans: List<FoodScan>,
        profile: UserProfile?,
        includeDailySummaries: Boolean = true,
        includeGoalsRow: Boolean = true
    ): String {
        val sb = StringBuilder()
        sb.append(CSV_HEADER.joinToString(",") { escapeCsv(it) }).append('\n')

        if (includeGoalsRow && profile != null) {
            val tagsNote = if (profile.dietaryTags.isNotEmpty()) {
                "Dietary focus: ${profile.dietaryTags.joinToString("; ")}"
            } else {
                "Daily nutrition targets"
            }
            val goalRow = listOf(
                "DAILY_GOAL",
                "",
                "",
                "",
                "Daily Target",
                "Profile",
                "1 day",
                "1",
                profile.calorieGoal.toString(),
                profile.proteinGoalG.toString(),
                profile.carbsGoalG.toString(),
                profile.fatGoalG.toString(),
                profile.fiberGoalG.toString(),
                "",
                "",
                "",
                "",
                "",
                "",
                tagsNote
            )
            sb.append(goalRow.joinToString(",") { escapeCsv(it) }).append('\n')
        }

        val groupedByDate = scans
            .groupBy { it.dateKey }
            .toSortedMap(compareByDescending { it })

        groupedByDate.forEach { (dateKey, dayScans) ->
            val sortedScans = dayScans.sortedBy { it.createdAt?.toDate()?.time ?: 0L }
            sortedScans.forEach { scan ->
                val row = listOf(
                    "MEAL",
                    scan.dateKey,
                    formatTimestampTime(scan.createdAt).orEmpty(),
                    scan.parsedMealType.label,
                    scan.foodName,
                    scan.parsedScanMode.label,
                    scan.servingSize,
                    scan.servings.formatServings(),
                    scan.totalCalories.toString(),
                    formatOneDecimal(scan.totalProteinG),
                    formatOneDecimal(scan.totalCarbsG),
                    formatOneDecimal(scan.totalFatG),
                    formatOneDecimal(scan.totalFiberG),
                    formatOneDecimal(scan.totalSugarG),
                    scan.totalSodiumMg.toString(),
                    scan.healthScore.toString(),
                    scan.parsedGrade.label,
                    scan.ingredients.joinToString("; "),
                    scan.allergens.joinToString("; "),
                    scan.aiSummary
                )
                sb.append(row.joinToString(",") { escapeCsv(it) }).append('\n')
            }

            if (includeDailySummaries && dayScans.isNotEmpty()) {
                val totals = dayScans.toDailyTotals()
                val summaryRow = listOf(
                    "DAILY_TOTAL",
                    dateKey,
                    "",
                    "All Meals",
                    "Daily Total (${totals.mealCount} ${if (totals.mealCount == 1) "meal" else "meals"})",
                    "Summary",
                    "1 day",
                    totals.mealCount.toString(),
                    totals.calories.toString(),
                    formatOneDecimal(totals.proteinG),
                    formatOneDecimal(totals.carbsG),
                    formatOneDecimal(totals.fatG),
                    formatOneDecimal(totals.fiberG),
                    formatOneDecimal(totals.sugarG),
                    totals.sodiumMg.toString(),
                    totals.averageScore.toString(),
                    HealthGrade.fromScore(totals.averageScore).label,
                    "",
                    "",
                    ""
                )
                sb.append(summaryRow.joinToString(",") { escapeCsv(it) }).append('\n')
            }
        }
        return sb.toString()
    }

    suspend fun exportAndShare(
        context: Context,
        scans: List<FoodScan>,
        profile: UserProfile?,
        includeDailySummaries: Boolean,
        includeGoalsRow: Boolean
    ): Result<Unit> = runCatching {
        val file = withContext(Dispatchers.IO) {
            val exportDir = File(context.cacheDir, EXPORTS_DIR).apply { mkdirs() }
            cleanupOldExports(exportDir)
            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
            val outFile = File(exportDir, "nutriscan_report_$stamp.csv")
            val csv = buildCsvContent(
                scans = scans,
                profile = profile,
                includeDailySummaries = includeDailySummaries,
                includeGoalsRow = includeGoalsRow
            )
            outFile.writeText(csv, Charsets.UTF_8)
            outFile
        }

        val authority = "${context.packageName}.fileprovider"
        val contentUri = FileProvider.getUriForFile(context, authority, file)
        val mealWord = if (scans.size == 1) "meal" else "meals"
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, contentUri)
            putExtra(Intent.EXTRA_SUBJECT, "NutriScan AI Meal & Macro Report (${scans.size} $mealWord)")
            putExtra(
                Intent.EXTRA_TEXT,
                "Attached is my NutriScan AI CSV nutrition report covering ${scans.size} logged $mealWord."
            )
            clipData = ClipData.newRawUri("Nutrition Report CSV", contentUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(sendIntent, "Share CSV Report")
        context.startActivity(chooser)
    }

    private fun cleanupOldExports(dir: File) {
        val cutoff = System.currentTimeMillis() - ONE_DAY_MS
        dir.listFiles()?.forEach { candidate ->
            if (candidate.isFile && candidate.lastModified() < cutoff) {
                candidate.delete()
            }
        }
    }

    private fun formatOneDecimal(value: Double): String =
        String.format(Locale.US, "%.1f", value)

    /**
     * Escapes values according to RFC 4180 and neutralizes spreadsheet formula injection.
     */
    internal fun escapeCsv(raw: String): String {
        val normalized = raw.replace("\r\n", " ").replace("\n", " ").replace("\r", " ")
        val firstChar = normalized.firstOrNull()
        val formulaSafe = if (firstChar != null && firstChar in charArrayOf('=', '+', '-', '@', '\t')) {
            "'$normalized"
        } else {
            normalized
        }
        val needsQuoting = formulaSafe.contains(',') || formulaSafe.contains('"')
        return if (needsQuoting) {
            "\"${formulaSafe.replace("\"", "\"\"")}\""
        } else {
            formulaSafe
        }
    }
}
