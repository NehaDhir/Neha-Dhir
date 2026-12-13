package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.example.data.MAX_MEAL_CALORIES
import com.example.data.MAX_MEAL_NAME_LENGTH
import com.example.data.MAX_MEAL_NOTE_LENGTH
import com.example.data.MAX_MEAL_PORTION_LENGTH
import com.example.data.MIN_MEAL_CALORIES
import com.example.data.MealCategory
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.roundToInt

private const val TAG = "GeminiCalorieEstimator"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_IMAGE_DIMENSION_PX = 1024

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

data class EstimatedMealResult(
    val mealName: String,
    val portion: String?,
    val calories: Long,
    val proteinG: Long,
    val fatG: Long,
    val fiberG: Long,
    val carbsG: Long,
    val category: MealCategory,
    val breakdownSummary: String?,
)

class GeminiCalorieEstimator {

    private val mealNutritionSchema = Schema.obj(
        properties = mapOf(
            "mealName" to Schema.string(
                description = "Concise, clean title for the meal or food eaten (max 80 characters)."
            ),
            "portion" to Schema.string(
                description = "Short serving size label like '1 cup', '2 slices', or '1 bowl' (max 50 characters)."
            ),
            "totalCalories" to Schema.integer(
                description = "Realistic estimated total calories in kcal as a whole positive integer (1 to 10000)."
            ),
            "proteinG" to Schema.integer(
                description = "Estimated protein in whole grams (0 to 500)."
            ),
            "fatG" to Schema.integer(
                description = "Estimated total fat in whole grams (0 to 500)."
            ),
            "fiberG" to Schema.integer(
                description = "Estimated dietary fiber in whole grams (0 to 200)."
            ),
            "carbsG" to Schema.integer(
                description = "Estimated total carbohydrates in whole grams (0 to 1000)."
            ),
            "category" to Schema.enumeration(
                values = listOf("BREAKFAST", "LUNCH", "DINNER", "SNACK"),
                description = "Best matching meal category."
            ),
            "breakdownSummary" to Schema.string(
                description = "Short 1-line nutrition breakdown by item (max 180 characters)."
            ),
        ),
    )

    private val mealSystemInstruction: Content = content {
        text(
            "You are a precise nutrition and calorie estimation engine for a daily healthy lifestyle app. " +
                "Given a user's plain-language meal description (Indian, global, homemade, packaged, or restaurant foods) " +
                "and/or meal photo, estimate realistic total calories (kcal) AND core nutrients: proteinG, fatG, fiberG, " +
                "and carbsG in whole grams using standard USDA and regional nutritional databases. " +
                "Always return valid JSON matching the schema with a clean mealName (under 80 chars), a brief portion label, " +
                "totalCalories (1 to 10000), realistic non-negative integer macros, best category (honoring any user preference), " +
                "and a concise breakdownSummary (under 180 chars)."
        )
    }

    private val coachSystemInstruction: Content = content {
        text(
            "You are a warm, practical nutrition coach. Based on a user's weekly calories, protein, fat, fiber, " +
                "and water summary, write 3 short, encouraging, actionable bullet tips (under 75 words total) to help " +
                "them hit their healthy lifestyle goals next week. Plain text only, no markdown headers."
        )
    }

    private fun buildMealConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = mealNutritionSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun buildCoachConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 1024
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryMealModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildMealConfig(ThinkingLevel.LOW),
            systemInstruction = mealSystemInstruction,
        )
    }

    private val fallbackMealModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildMealConfig(ThinkingLevel.MINIMAL),
            systemInstruction = mealSystemInstruction,
        )
    }

    private val primaryCoachModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildCoachConfig(ThinkingLevel.LOW),
            systemInstruction = coachSystemInstruction,
        )
    }

    private val fallbackCoachModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildCoachConfig(ThinkingLevel.MINIMAL),
            systemInstruction = coachSystemInstruction,
        )
    }

    suspend fun estimateMeal(
        description: String,
        preferredCategory: MealCategory? = null,
        mealPhoto: Bitmap? = null,
    ): EstimatedMealResult {
        val trimmedDescription = description.trim()
        require(trimmedDescription.isNotEmpty() || mealPhoto != null) {
            "Describe what you ate or attach a meal photo so Gemini can count calories and nutrients."
        }

        val prompt = content {
            if (mealPhoto != null) {
                image(mealPhoto)
            }
            val promptBuilder = StringBuilder()
            if (trimmedDescription.isNotEmpty()) {
                promptBuilder.append("Food eaten: ").append(trimmedDescription).append('\n')
            } else {
                promptBuilder.append("Identify the food and portion sizes in this photo and estimate calories, protein, fat, fiber, and carbs.\n")
            }
            if (preferredCategory != null) {
                promptBuilder.append("Preferred meal category: ").append(preferredCategory.name).append('\n')
            }
            promptBuilder.append("Return the structured nutrition estimate.")
            text(promptBuilder.toString())
        }

        val jsonString = runWithFallback(primaryMealModel, fallbackMealModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Gemini returned an empty response. Please try again.")
        }

        val json = JSONObject(jsonString)
        val rawName = json.optString("mealName", "").trim()
            .ifBlank { trimmedDescription.ifBlank { "Logged Meal" } }
            .take(MAX_MEAL_NAME_LENGTH)
        val rawPortion = json.optString("portion", "").trim()
            .take(MAX_MEAL_PORTION_LENGTH)
            .ifBlank { null }
        val rawCalories = json.optLong("totalCalories", 0L)
        if (rawCalories < MIN_MEAL_CALORIES) {
            throw IllegalStateException("Could not estimate calories for that item. Try adding more detail.")
        }
        val clampedCalories = rawCalories.coerceIn(MIN_MEAL_CALORIES, MAX_MEAL_CALORIES)
        val proteinG = json.optLong("proteinG", 0L).coerceIn(0L, 500L)
        val fatG = json.optLong("fatG", 0L).coerceIn(0L, 500L)
        val fiberG = json.optLong("fiberG", 0L).coerceIn(0L, 200L)
        val carbsG = json.optLong("carbsG", 0L).coerceIn(0L, 1000L)
        val resolvedCategory = preferredCategory ?: MealCategory.fromRaw(json.optString("category", "SNACK"))
        val rawBreakdown = json.optString("breakdownSummary", "").trim()
            .take(MAX_MEAL_NOTE_LENGTH)
            .ifBlank { null }

        return EstimatedMealResult(
            mealName = rawName,
            portion = rawPortion,
            calories = clampedCalories,
            proteinG = proteinG,
            fatG = fatG,
            fiberG = fiberG,
            carbsG = carbsG,
            category = resolvedCategory,
            breakdownSummary = rawBreakdown,
        )
    }

    suspend fun generateWeeklyCoachInsight(weeklyStatsSummary: String): String {
        val text = runWithFallback(primaryCoachModel, fallbackCoachModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(weeklyStatsSummary).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString().trim()
        }
        if (text.isBlank()) {
            throw IllegalStateException("Could not generate weekly coaching insight right now.")
        }
        return text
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
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }
}

suspend fun decodeScaledMealBitmap(
    context: Context,
    uri: Uri,
    maxDimensionPx: Int = MAX_IMAGE_DIMENSION_PX,
): Bitmap? = withContext(Dispatchers.IO) {
    try {
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOptions)
        }
        val rawWidth = boundsOptions.outWidth
        val rawHeight = boundsOptions.outHeight
        if (rawWidth <= 0 || rawHeight <= 0) return@withContext null

        var sampleSize = 1
        while (rawWidth / sampleSize > maxDimensionPx * 2 || rawHeight / sampleSize > maxDimensionPx * 2) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: return@withContext null

        val maxSide = max(decoded.width, decoded.height)
        if (maxSide <= maxDimensionPx) {
            decoded
        } else {
            val scale = maxDimensionPx.toFloat() / maxSide.toFloat()
            val targetW = (decoded.width * scale).roundToInt().coerceAtLeast(1)
            val targetH = (decoded.height * scale).roundToInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(decoded, targetW, targetH, true)
            if (scaled !== decoded) {
                decoded.recycle()
            }
            scaled
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to decode meal photo bitmap", e)
        null
    }
}
