package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.roundToInt

private const val TAG = "NutriScanAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_IMAGE_DIMENSION = 1280

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class NutriScanAiService {

    private val nutritionSchema = Schema.obj(
        properties = mapOf(
            "foodName" to Schema.string(description = "Concise, clear name of the food, meal, or packaged product (max 60 chars)"),
            "servingSize" to Schema.string(description = "Serving description such as '1 bowl (320g)' or '2 slices (68g)'"),
            "calories" to Schema.integer(description = "Estimated calories (kcal) per single serving"),
            "proteinG" to Schema.double(description = "Protein in grams per single serving"),
            "carbsG" to Schema.double(description = "Total carbohydrates in grams per single serving"),
            "fatG" to Schema.double(description = "Total fat in grams per single serving"),
            "fiberG" to Schema.double(description = "Dietary fiber in grams per single serving"),
            "sugarG" to Schema.double(description = "Total sugar in grams per single serving"),
            "sodiumMg" to Schema.integer(description = "Sodium in milligrams per single serving"),
            "healthScore" to Schema.integer(description = "Overall nutrition quality score from 0 (poor) to 100 (excellent)"),
            "healthGrade" to Schema.enumeration(
                values = listOf("A", "B", "C", "D", "F"),
                description = "Letter grade matching healthScore"
            ),
            "aiSummary" to Schema.string(description = "Clear 1-2 sentence nutritional verdict written in a calm, supportive tone"),
            "highlights" to Schema.array(
                items = Schema.string(),
                description = "Up to 5 short positive nutritional highlights"
            ),
            "warnings" to Schema.array(
                items = Schema.string(),
                description = "Up to 5 short caution notes, including conflicts with the user's dietary preferences"
            ),
            "allergens" to Schema.array(
                items = Schema.string(),
                description = "Common allergens present or likely present (e.g., Gluten, Dairy, Eggs, Peanuts, Soy, Tree Nuts, Shellfish)"
            ),
            "ingredients" to Schema.array(
                items = Schema.string(),
                description = "Key visible or listed ingredients (up to 15 concise items)"
            ),
            "confidenceNote" to Schema.string(description = "Brief note on estimate accuracy or label legibility")
        ),
        optionalProperties = listOf("confidenceNote")
    )

    private val systemPrompt = content {
        text(
            "You are NutriScan AI, an evidence-based nutrition analyst. " +
                "Analyze food photos, packaged nutrition facts labels, or meal descriptions accurately and concisely. " +
                "Always report nutrition values PER SINGLE SERVING. " +
                "When reading a nutrition label, prioritize the printed numbers verbatim over estimates. " +
                "Be honest, calm, and practical—never alarmist or preachy. " +
                "If the user shares dietary preferences or allergies, flag conflicts clearly in warnings."
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = nutritionSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    suspend fun analyzeImage(
        bitmap: Bitmap,
        mode: ScanMode,
        dietaryTags: List<String>,
        onStageChanged: (String) -> Unit = {}
    ): AiAnalysisDraft {
        onStageChanged(
            if (mode == ScanMode.LABEL_SCAN) "Preparing label photo…" else "Preparing meal photo…"
        )
        val scaled = scaleBitmapIfNeeded(bitmap, MAX_IMAGE_DIMENSION)
        val prefsLine = if (dietaryTags.isEmpty()) {
            "User dietary preferences: none specified."
        } else {
            "User dietary preferences / alerts: ${dietaryTags.joinToString(", ")}."
        }
        val modeInstruction = when (mode) {
            ScanMode.LABEL_SCAN ->
                "Read this nutrition facts label and ingredient list carefully. Extract the exact per-serving printed values for calories, proteinG, carbsG, fatG, fiberG, sugarG, and sodiumMg. List every legible ingredient and allergen. If the label is blurry or partially cropped, note what could not be read in confidenceNote and warnings."
            else ->
                "Identify this meal or food item, estimate a realistic standard single serving size, calculate calories and macros per serving, list key visible ingredients and potential allergens, and provide a practical nutrition verdict. If the image does not clearly show food, explain that clearly in aiSummary and confidenceNote."
        }

        val prompt = content {
            image(scaled)
            text("$modeInstruction\n$prefsLine")
        }
        return runStructuredAnalysis(prompt, mode, onStageChanged)
    }

    suspend fun analyzeDescription(
        description: String,
        dietaryTags: List<String>,
        onStageChanged: (String) -> Unit = {}
    ): AiAnalysisDraft {
        onStageChanged("Analyzing meal description…")
        val prefsLine = if (dietaryTags.isEmpty()) {
            "User dietary preferences: none specified."
        } else {
            "User dietary preferences / alerts: ${dietaryTags.joinToString(", ")}."
        }
        val prompt = content {
            text(
                "Analyze this food or meal description and estimate accurate nutrition values per serving, plus likely ingredients and allergens: \"$description\".\n$prefsLine"
            )
        }
        return runStructuredAnalysis(prompt, ScanMode.TEXT_LOG, onStageChanged)
    }

    private suspend fun runStructuredAnalysis(
        prompt: Content,
        mode: ScanMode,
        onStageChanged: (String) -> Unit
    ): AiAnalysisDraft {
        val jsonText = runWithFallback(onStageChanged = onStageChanged) { model ->
            val buffer = StringBuilder()
            var stageUpdatedForMacros = false
            var stageUpdatedForIngredients = false
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    val snapshot = buffer.toString()
                    if (!stageUpdatedForMacros && snapshot.contains("\"calories\"")) {
                        stageUpdatedForMacros = true
                        onStageChanged("Extracting calories & macros…")
                    }
                    if (!stageUpdatedForIngredients && snapshot.contains("\"ingredients\"")) {
                        stageUpdatedForIngredients = true
                        onStageChanged("Checking ingredients & allergens…")
                    }
                }
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("The AI analyzer returned an empty response. Please try again.")
        }

        return try {
            parseDraftJson(jsonText, mode)
        } catch (e: org.json.JSONException) {
            Log.e(TAG, "Malformed structured JSON from Gemini (${jsonText.length} chars)", e)
            throw IllegalStateException("Could not parse nutrition details from the response. Please try again.")
        }
    }

    private fun parseDraftJson(rawJson: String, mode: ScanMode): AiAnalysisDraft {
        val json = JSONObject(rawJson)
        val score = json.optInt("healthScore", 65).coerceIn(0, 100)
        val rawGrade = json.optString("healthGrade", "")
        return AiAnalysisDraft(
            foodName = json.optString("foodName", "Scanned Food").trim().take(120).ifEmpty { "Scanned Food" },
            scanMode = mode,
            servingSize = json.optString("servingSize", "1 serving").trim().take(80).ifEmpty { "1 serving" },
            calories = json.optInt("calories", 0).coerceIn(0, 10000),
            proteinG = json.safeFiniteDouble("proteinG", 0.0, 500.0),
            carbsG = json.safeFiniteDouble("carbsG", 0.0, 1000.0),
            fatG = json.safeFiniteDouble("fatG", 0.0, 500.0),
            fiberG = json.safeFiniteDouble("fiberG", 0.0, 200.0),
            sugarG = json.safeFiniteDouble("sugarG", 0.0, 500.0),
            sodiumMg = json.optInt("sodiumMg", 0).coerceIn(0, 20000),
            healthScore = score,
            healthGrade = HealthGrade.fromRaw(rawGrade, score),
            aiSummary = json.optString("aiSummary", "").trim().take(500),
            highlights = json.optJSONArray("highlights").toStringList(8),
            warnings = json.optJSONArray("warnings").toStringList(8),
            allergens = json.optJSONArray("allergens").toStringList(10),
            ingredients = json.optJSONArray("ingredients").toStringList(25),
            confidenceNote = json.optString("confidenceNote", "").trim()
        )
    }

    private fun JSONObject.safeFiniteDouble(key: String, min: Double, max: Double): Double {
        val value = optDouble(key, 0.0)
        return if (value.isFinite()) value.coerceIn(min, max) else 0.0
    }

    private fun JSONArray?.toStringList(maxCount: Int): List<String> {
        if (this == null) return emptyList()
        val result = mutableListOf<String>()
        for (i in 0 until length()) {
            val item = optString(i, "").trim().take(160)
            if (item.isNotEmpty()) result.add(item)
            if (result.size >= maxCount) break
        }
        return result
    }

    private fun scaleBitmapIfNeeded(source: Bitmap, maxDim: Int): Bitmap {
        val largest = max(source.width, source.height)
        if (largest <= maxDim) return source
        val scale = maxDim.toFloat() / largest.toFloat()
        val targetW = (source.width * scale).roundToInt().coerceAtLeast(1)
        val targetH = (source.height * scale).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        onStageChanged: (String) -> Unit,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
            onStageChanged("Retrying with faster model…")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
            onStageChanged("Retrying with faster model…")
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }
}
