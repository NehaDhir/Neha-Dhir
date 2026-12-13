package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.roundToLong

const val DEFAULT_DAILY_GOAL = 2000L
const val DEFAULT_PROTEIN_GOAL_G = 100L
const val DEFAULT_FAT_GOAL_G = 60L
const val DEFAULT_FIBER_GOAL_G = 30L
const val DEFAULT_CARBS_GOAL_G = 225L
const val DEFAULT_WATER_GOAL_CUPS = 10L

const val MIN_DAILY_GOAL = 500L
const val MAX_DAILY_GOAL = 10_000L
const val MIN_PROTEIN_GOAL_G = 20L
const val MAX_PROTEIN_GOAL_G = 500L
const val MIN_FAT_GOAL_G = 15L
const val MAX_FAT_GOAL_G = 300L
const val MIN_FIBER_GOAL_G = 10L
const val MAX_FIBER_GOAL_G = 120L
const val MIN_CARBS_GOAL_G = 20L
const val MAX_CARBS_GOAL_G = 800L
const val MIN_WATER_GOAL_CUPS = 4L
const val MAX_WATER_GOAL_CUPS = 24L

const val MIN_MEAL_CALORIES = 1L
const val MAX_MEAL_CALORIES = 10_000L
const val MAX_MEAL_NAME_LENGTH = 100
const val MAX_MEAL_PORTION_LENGTH = 80
const val MAX_MEAL_NOTE_LENGTH = 200

enum class MealCategory {
    BREAKFAST,
    LUNCH,
    DINNER,
    SNACK;

    companion object {
        fun fromRaw(raw: String?): MealCategory =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SNACK
    }
}

enum class GoalType {
    LOSE,
    MAINTAIN,
    GAIN,
    BALANCE;

    companion object {
        fun fromRaw(raw: String?): GoalType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MAINTAIN
    }
}

enum class ActivityLevel {
    SEDENTARY,
    LIGHT,
    MODERATE,
    ACTIVE;

    companion object {
        fun fromRaw(raw: String?): ActivityLevel =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MODERATE
    }
}

enum class DietStyle {
    BALANCED,
    HIGH_PROTEIN,
    HIGH_FIBER,
    LOW_FAT;

    companion object {
        fun fromRaw(raw: String?): DietStyle =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BALANCED
    }
}

enum class BiologicalSex {
    FEMALE,
    MALE,
    PREFER_NOT_TO_SAY,
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    val userId: String = "",
    val dailyCalorieGoal: Long = DEFAULT_DAILY_GOAL,
    val proteinGoalG: Long = DEFAULT_PROTEIN_GOAL_G,
    val fatGoalG: Long = DEFAULT_FAT_GOAL_G,
    val fiberGoalG: Long = DEFAULT_FIBER_GOAL_G,
    val carbsGoalG: Long = DEFAULT_CARBS_GOAL_G,
    val waterGoalCups: Long = DEFAULT_WATER_GOAL_CUPS,
    val goalType: String = GoalType.MAINTAIN.name,
    val activityLevel: String = ActivityLevel.MODERATE.name,
    val dietStyle: String = DietStyle.BALANCED.name,
    val currentWeightKg: Double = 70.0,
    val targetWeightKg: Double = 68.0,
    val heightCm: Long = 170L,
    val age: Long = 28L,
    val quizDone: Boolean = false,
    val displayName: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun resolvedGoalType(): GoalType = GoalType.fromRaw(goalType)
    fun resolvedActivityLevel(): ActivityLevel = ActivityLevel.fromRaw(activityLevel)
    fun resolvedDietStyle(): DietStyle = DietStyle.fromRaw(dietStyle)
}

@Keep
@IgnoreExtraProperties
data class MealEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val calories: Long = 0L,
    val proteinG: Long = 0L,
    val fatG: Long = 0L,
    val fiberG: Long = 0L,
    val carbsG: Long = 0L,
    val portion: String? = null,
    val category: String = MealCategory.SNACK.name,
    val dateKey: String = "",
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun resolvedCategory(): MealCategory = MealCategory.fromRaw(category)
}

@Keep
@IgnoreExtraProperties
data class DailyLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateKey: String = "",
    val waterCups: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class WeightEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val weightKg: Double = 70.0,
    val dateKey: String = "",
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class CalculatedNutritionPlan(
    val dailyCalorieGoal: Long,
    val proteinGoalG: Long,
    val fatGoalG: Long,
    val fiberGoalG: Long,
    val carbsGoalG: Long,
    val waterGoalCups: Long,
)

object NutritionPlanCalculator {
    fun recommendedWeightRangeKg(heightCm: Int): Pair<Int, Int> {
        val hMeters = heightCm.coerceIn(120, 230) / 100.0
        val minKg = (18.5 * hMeters * hMeters).roundToInt().coerceAtLeast(35)
        val maxKg = (24.9 * hMeters * hMeters).roundToInt().coerceAtLeast(minKg + 5)
        return minKg to maxKg
    }

    fun projectedGoalDate(
        currentWeightKg: Double,
        targetWeightKg: Double,
        weeklyPaceKg: Double,
    ): String {
        val diffKg = abs(currentWeightKg - targetWeightKg)
        if (diffKg < 0.1 || weeklyPaceKg <= 0.05) {
            return DateKeyUtils.formatDayMonthYear(Calendar.getInstance())
        }
        val daysNeeded = ceil((diffKg / weeklyPaceKg) * 7.0).toInt().coerceIn(7, 3650)
        val targetCal = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, daysNeeded)
        }
        return DateKeyUtils.formatDayMonthYear(targetCal)
    }

    fun calculate(
        goalType: GoalType,
        sex: BiologicalSex,
        age: Int,
        heightCm: Int,
        currentWeightKg: Double,
        activityLevel: ActivityLevel,
        dietStyle: DietStyle,
        weeklyPaceKg: Double = 0.5,
    ): CalculatedNutritionPlan {
        val safeAge = age.coerceIn(13, 100)
        val safeHeight = heightCm.coerceIn(120, 230)
        val safeWeight = currentWeightKg.coerceIn(30.0, 250.0)
        val safePace = weeklyPaceKg.coerceIn(0.25, 1.0)

        // Mifflin-St Jeor BMR formula
        val sexOffset = when (sex) {
            BiologicalSex.MALE -> 5.0
            BiologicalSex.FEMALE -> -161.0
            BiologicalSex.PREFER_NOT_TO_SAY -> -78.0
        }
        val bmr = (10.0 * safeWeight) + (6.25 * safeHeight) - (5.0 * safeAge) + sexOffset
        val activityMultiplier = when (activityLevel) {
            ActivityLevel.SEDENTARY -> 1.2
            ActivityLevel.LIGHT -> 1.375
            ActivityLevel.MODERATE -> 1.55
            ActivityLevel.ACTIVE -> 1.725
        }
        val tdee = bmr * activityMultiplier
        val dailyPaceDelta = (safePace * 7700.0) / 7.0
        val goalDelta = when (goalType) {
            GoalType.LOSE -> -dailyPaceDelta
            GoalType.MAINTAIN -> 0.0
            GoalType.GAIN -> dailyPaceDelta * 0.75
            GoalType.BALANCE -> -100.0
        }
        val calories = (((tdee + goalDelta) / 10.0).roundToLong() * 10L)
            .coerceIn(1200L, 4500L)

        // Macro split ratios based on diet style
        val (proteinPct, fatPct, carbPct, fiberBonus) = when (dietStyle) {
            DietStyle.BALANCED -> Quadruple(0.25, 0.27, 0.48, 0L)
            DietStyle.HIGH_PROTEIN -> Quadruple(0.34, 0.25, 0.41, 2L)
            DietStyle.HIGH_FIBER -> Quadruple(0.24, 0.24, 0.52, 8L)
            DietStyle.LOW_FAT -> Quadruple(0.28, 0.20, 0.52, 4L)
        }

        val proteinG = ((calories * proteinPct) / 4.0).roundToLong()
            .coerceIn(MIN_PROTEIN_GOAL_G, MAX_PROTEIN_GOAL_G)
        val fatG = ((calories * fatPct) / 9.0).roundToLong()
            .coerceIn(MIN_FAT_GOAL_G, MAX_FAT_GOAL_G)
        val carbsG = ((calories * carbPct) / 4.0).roundToLong()
            .coerceIn(MIN_CARBS_GOAL_G, MAX_CARBS_GOAL_G)
        val fiberG = (((calories / 1000.0) * 14.0).roundToLong() + fiberBonus)
            .coerceIn(22L, 65L)
        // Target ~2.0 L to 3.5 L (8 to 14 cups of 250 ml) scaled to body weight
        val waterCups = ((safeWeight * 0.035) / 0.25).roundToLong()
            .coerceIn(8L, 14L)

        return CalculatedNutritionPlan(
            dailyCalorieGoal = calories,
            proteinGoalG = proteinG,
            fatGoalG = fatG,
            fiberGoalG = fiberG,
            carbsGoalG = carbsG,
            waterGoalCups = waterCups,
        )
    }

    private data class Quadruple(
        val proteinPct: Double,
        val fatPct: Double,
        val carbPct: Double,
        val fiberBonus: Long,
    )
}

data class CalendarDayCell(
    val dateKey: String,
    val dayOfMonth: Int,
    val inCurrentMonth: Boolean,
)

object DateKeyUtils {
    private val keyRegex = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")

    fun isValidDateKey(dateKey: String): Boolean = keyRegex.matches(dateKey)

    fun todayKey(): String = formatCalendarKey(Calendar.getInstance())

    fun shiftDateKey(dateKey: String, deltaDays: Int): String {
        val calendar = parseDateKey(dateKey) ?: Calendar.getInstance()
        calendar.add(Calendar.DAY_OF_YEAR, deltaDays)
        return formatCalendarKey(calendar)
    }

    fun isToday(dateKey: String): Boolean = dateKey == todayKey()

    fun isYesterday(dateKey: String): Boolean = dateKey == shiftDateKey(todayKey(), -1)

    fun isFuture(dateKey: String): Boolean = dateKey > todayKey()

    fun currentYearMonth(dateKey: String): Pair<Int, Int> {
        val cal = parseDateKey(dateKey) ?: Calendar.getInstance()
        return cal.get(Calendar.YEAR) to cal.get(Calendar.MONTH)
    }

    /** Returns 7 date keys Mon..Sun containing [dateKey] for the header strip calendar. */
    fun weekStripMondayToSunday(dateKey: String): List<String> {
        val cal = parseDateKey(dateKey) ?: Calendar.getInstance()
        val dow = cal.get(Calendar.DAY_OF_WEEK) // Sun=1, Mon=2, ..., Sat=7
        val diffFromMonday = if (dow == Calendar.SUNDAY) -6 else (Calendar.MONDAY - dow)
        cal.add(Calendar.DAY_OF_YEAR, diffFromMonday)
        return List(7) { offset ->
            val dayCal = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, offset) }
            formatCalendarKey(dayCal)
        }
    }

    /** Returns 7 date keys Sun..Sat for [weekOffset] (0 = current week, -1 = last week, etc.). */
    fun weekKeysSundayToSaturday(weekOffset: Int): List<String> {
        val cal = Calendar.getInstance()
        val dow = cal.get(Calendar.DAY_OF_WEEK) // Sun=1..Sat=7
        cal.add(Calendar.DAY_OF_YEAR, -(dow - Calendar.SUNDAY))
        cal.add(Calendar.WEEK_OF_YEAR, weekOffset)
        return List(7) { offset ->
            val dayCal = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, offset) }
            formatCalendarKey(dayCal)
        }
    }

    /** Builds full Sun..Sat week rows for a given [year] and 0-based [month]. */
    fun monthCalendarWeeks(year: Int, month: Int): List<List<CalendarDayCell>> {
        val firstOfMonth = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val daysInMonth = firstOfMonth.getActualMaximum(Calendar.DAY_OF_MONTH)
        val firstDow = firstOfMonth.get(Calendar.DAY_OF_WEEK) // Sun=1..Sat=7
        val leadingDays = firstDow - Calendar.SUNDAY

        val startCal = (firstOfMonth.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, -leadingDays)
        }
        val totalCells = ((leadingDays + daysInMonth + 6) / 7) * 7
        val cells = List(totalCells) { index ->
            val cellCal = (startCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, index) }
            CalendarDayCell(
                dateKey = formatCalendarKey(cellCal),
                dayOfMonth = cellCal.get(Calendar.DAY_OF_MONTH),
                inCurrentMonth = cellCal.get(Calendar.MONTH) == month,
            )
        }
        return cells.chunked(7)
    }

    fun formatMonthYear(year: Int, month: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.time)
    }

    fun formatDayOfWeekShort(dateKey: String): String {
        val cal = parseDateKey(dateKey) ?: return ""
        return SimpleDateFormat("EEE", Locale.getDefault()).format(cal.time)
    }

    fun formatDayOfMonth(dateKey: String): String {
        val cal = parseDateKey(dateKey) ?: return ""
        return cal.get(Calendar.DAY_OF_MONTH).toString()
    }

    fun formatShortDate(dateKey: String): String {
        val cal = parseDateKey(dateKey) ?: return dateKey
        return SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(cal.time)
    }

    fun formatDayMonthShort(dateKey: String): String {
        val cal = parseDateKey(dateKey) ?: return dateKey
        return SimpleDateFormat("d MMM", Locale.getDefault()).format(cal.time)
    }

    fun formatMonthDay(dateKey: String): String {
        val cal = parseDateKey(dateKey) ?: return dateKey
        return SimpleDateFormat("MMM d", Locale.getDefault()).format(cal.time)
    }

    fun formatWeekRange(startKey: String, endKey: String): String {
        val startCal = parseDateKey(startKey) ?: return "$startKey - $endKey"
        val endCal = parseDateKey(endKey) ?: return "$startKey - $endKey"
        val fmt = SimpleDateFormat("EEE, d MMM", Locale.getDefault())
        return "${fmt.format(startCal.time)} – ${fmt.format(endCal.time)}"
    }

    fun formatTimestampTime(timestamp: Timestamp?): String {
        val displayTs = timestamp ?: return ""
        return SimpleDateFormat("h:mm a", Locale.getDefault()).format(displayTs.toDate())
    }

    fun formatFullDateTime(timestamp: Timestamp?, fallbackDateKey: String): String {
        if (timestamp != null) {
            return SimpleDateFormat("EEEE, d MMMM yyyy h:mm a", Locale.getDefault())
                .format(timestamp.toDate())
        }
        val cal = parseDateKey(fallbackDateKey) ?: return fallbackDateKey
        return SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault()).format(cal.time)
    }

    fun formatDayMonthYear(calendar: Calendar): String {
        return SimpleDateFormat("d MMMM yyyy", Locale.getDefault()).format(calendar.time)
    }

    fun daysAgoKey(daysAgo: Int): String = shiftDateKey(todayKey(), -daysAgo)

    private fun parseDateKey(dateKey: String): Calendar? {
        if (!isValidDateKey(dateKey)) return null
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
        val date = try {
            fmt.parse(dateKey)
        } catch (_: Exception) {
            null
        } ?: return null
        return Calendar.getInstance().apply { time = date }
    }

    private fun formatCalendarKey(calendar: Calendar): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(calendar.time)
    }
}
