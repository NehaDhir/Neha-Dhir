package com.example.ui.home

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.EstimatedMealResult
import com.example.ai.GeminiCalorieEstimator
import com.example.data.ActivityLevel
import com.example.data.CalculatedNutritionPlan
import com.example.data.CalorieRepository
import com.example.data.DEFAULT_CARBS_GOAL_G
import com.example.data.DEFAULT_DAILY_GOAL
import com.example.data.DEFAULT_FAT_GOAL_G
import com.example.data.DEFAULT_FIBER_GOAL_G
import com.example.data.DEFAULT_PROTEIN_GOAL_G
import com.example.data.DEFAULT_WATER_GOAL_CUPS
import com.example.data.DailyLog
import com.example.data.DateKeyUtils
import com.example.data.DietStyle
import com.example.data.GoalType
import com.example.data.MealCategory
import com.example.data.MealEntry
import com.example.data.UserProfile
import com.example.data.WeightEntry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToLong

enum class NutrientKind { PROTEIN, FAT, FIBER, CARBS }

data class DayStatusSummary(
    val dateKey: String,
    val dayOfWeekShort: String,
    val dayOfMonth: String,
    val caloriesEaten: Long,
    val dailyGoal: Long,
    val hasLogs: Boolean,
    val isFuture: Boolean,
) {
    val remaining: Long get() = dailyGoal - caloriesEaten
    val isGreen: Boolean get() = hasLogs && caloriesEaten <= dailyGoal
    val isRed: Boolean get() = hasLogs && caloriesEaten > dailyGoal
}

data class WeeklyDayBreakdown(
    val dateKey: String,
    val dayLabel: String,
    val shortDate: String,
    val calories: Long,
    val goal: Long,
    val proteinG: Long,
    val fatG: Long,
    val fiberG: Long,
    val carbsG: Long,
    val waterCups: Long,
    val hasMealLogs: Boolean,
) {
    val remaining: Long get() = goal - calories
    val isGreen: Boolean get() = hasMealLogs && calories <= goal
    val isRed: Boolean get() = hasMealLogs && calories > goal
    val waterLiters: Double get() = waterCups * 0.25
}

data class NutrientWeeklyVerdict(
    val kind: NutrientKind,
    val weeklyTotalG: Long,
    val dailyAvgG: Long,
    val dailyGoalG: Long,
    val isGreen: Boolean,
    val hasData: Boolean,
)

data class WeeklyReportData(
    val weekOffset: Int,
    val dateRangeLabel: String,
    val days: List<WeeklyDayBreakdown>,
    val daysTracked: Int,
    val totalCalories: Long,
    val totalGoalForTrackedDays: Long,
    val netBudgetDelta: Long,
    val vsPreviousWeekDelta: Long?,
    val nutrientVerdicts: List<NutrientWeeklyVerdict>,
    val waterAvgLiters: Double,
    val waterGoalLiters: Double,
    val waterDaysMet: Int,
    val waterIsGreen: Boolean,
)

data class WaterDaySummary(
    val dateKey: String,
    val dayLabel: String,
    val shortDate: String,
    val cups: Long,
    val goalCups: Long,
) {
    val liters: Double get() = cups * 0.25
    val goalLiters: Double get() = goalCups * 0.25
    val isGoalMet: Boolean get() = cups >= goalCups
    val isLogged: Boolean get() = cups > 0L
}

data class WaterReportData(
    val days: List<WaterDaySummary>,
    val todayCups: Long,
    val goalCups: Long,
    val avgLiters: Double,
    val totalLiters: Double,
    val daysMetGoal: Int,
    val streakDays: Int,
) {
    val todayLiters: Double get() = todayCups * 0.25
    val goalLiters: Double get() = goalCups * 0.25
    val remainingLiters: Double get() = (goalLiters - todayLiters).coerceAtLeast(0.0)
    val isAvgOnTrack: Boolean get() = avgLiters >= goalLiters * 0.85
}

sealed interface AiCountingState {
    data object Idle : AiCountingState
    data object Counting : AiCountingState
    data class Error(val message: String, val isTimeout: Boolean = false) : AiCountingState
}

sealed interface CoachInsightState {
    data object Idle : CoachInsightState
    data object Loading : CoachInsightState
    data class Success(val weekOffset: Int, val text: String) : CoachInsightState
    data class Error(val message: String) : CoachInsightState
}

sealed interface CalorieEvent {
    data class MealAdded(val mealName: String, val calories: Long) : CalorieEvent
    data class MealUpdated(val mealName: String) : CalorieEvent
    data class MealDeleted(val mealName: String) : CalorieEvent
    data object DailyGoalsSaved : CalorieEvent
    data class WeightLogged(val weightKg: Double) : CalorieEvent
    data class TargetWeightUpdated(val targetWeightKg: Double) : CalorieEvent
    data object WeightDeleted : CalorieEvent
    data class ErrorMessage(val message: String) : CalorieEvent
}

data class CalorieHomeUiState(
    val isLoading: Boolean = true,
    val profileLoaded: Boolean = false,
    val errorMessage: String? = null,
    val selectedDateKey: String = DateKeyUtils.todayKey(),
    val userProfile: UserProfile? = null,
    val allMealsByDate: Map<String, List<MealEntry>> = emptyMap(),
    val dailyLogsByDate: Map<String, DailyLog> = emptyMap(),
    val weightEntries: List<WeightEntry> = emptyList(),
    val isMutating: Boolean = false,
    val aiCountingState: AiCountingState = AiCountingState.Idle,
    val coachInsightState: CoachInsightState = CoachInsightState.Idle,
) {
    val dailyGoal: Long get() = userProfile?.dailyCalorieGoal ?: DEFAULT_DAILY_GOAL
    val proteinGoalG: Long get() = userProfile?.proteinGoalG ?: DEFAULT_PROTEIN_GOAL_G
    val fatGoalG: Long get() = userProfile?.fatGoalG ?: DEFAULT_FAT_GOAL_G
    val fiberGoalG: Long get() = userProfile?.fiberGoalG ?: DEFAULT_FIBER_GOAL_G
    val carbsGoalG: Long get() = userProfile?.carbsGoalG ?: DEFAULT_CARBS_GOAL_G
    val waterGoalCups: Long get() = userProfile?.waterGoalCups ?: DEFAULT_WATER_GOAL_CUPS
    val currentWeightKg: Double
        get() = weightEntries.firstOrNull()?.weightKg ?: userProfile?.currentWeightKg ?: 70.0
    val targetWeightKg: Double get() = userProfile?.targetWeightKg ?: 68.0
    val needsOnboardingQuiz: Boolean get() = profileLoaded && (userProfile == null || !userProfile.quizDone)

    val selectedDayMeals: List<MealEntry> get() = allMealsByDate[selectedDateKey].orEmpty()
    val caloriesEaten: Long get() = selectedDayMeals.sumOf { it.calories }
    val proteinEatenG: Long get() = selectedDayMeals.sumOf { it.proteinG }
    val fatEatenG: Long get() = selectedDayMeals.sumOf { it.fatG }
    val fiberEatenG: Long get() = selectedDayMeals.sumOf { it.fiberG }
    val carbsEatenG: Long get() = selectedDayMeals.sumOf { it.carbsG }
    val selectedDayWaterCups: Long get() = dailyLogsByDate[selectedDateKey]?.waterCups ?: 0L
    val selectedDayWaterLiters: Double get() = selectedDayWaterCups * 0.25
    val waterGoalLiters: Double get() = waterGoalCups * 0.25

    val remainingCalories: Long get() = (dailyGoal - caloriesEaten).coerceAtLeast(0L)
    val overGoalCalories: Long get() = (caloriesEaten - dailyGoal).coerceAtLeast(0L)
    val isOverGoal: Boolean get() = caloriesEaten > dailyGoal

    val weekStripDays: List<DayStatusSummary>
        get() = DateKeyUtils.weekStripMondayToSunday(selectedDateKey).map { key ->
            val dayMeals = allMealsByDate[key].orEmpty()
            DayStatusSummary(
                dateKey = key,
                dayOfWeekShort = DateKeyUtils.formatDayOfWeekShort(key),
                dayOfMonth = DateKeyUtils.formatDayOfMonth(key),
                caloriesEaten = dayMeals.sumOf { it.calories },
                dailyGoal = dailyGoal,
                hasLogs = dayMeals.isNotEmpty(),
                isFuture = DateKeyUtils.isFuture(key),
            )
        }

    val streakDays: Int
        get() {
            var count = 0
            var cursor = DateKeyUtils.todayKey()
            if (allMealsByDate[cursor].isNullOrEmpty()) {
                cursor = DateKeyUtils.shiftDateKey(cursor, -1)
            }
            while (!allMealsByDate[cursor].isNullOrEmpty() && count < 365) {
                count++
                cursor = DateKeyUtils.shiftDateKey(cursor, -1)
            }
            return count
        }

    fun mealsByCategory(category: MealCategory): List<MealEntry> =
        selectedDayMeals.filter { it.resolvedCategory() == category }

    fun buildWeeklyReport(weekOffset: Int): WeeklyReportData {
        val keys = DateKeyUtils.weekKeysSundayToSaturday(weekOffset)
        val days = keys.map { key ->
            val dayMeals = allMealsByDate[key].orEmpty()
            val water = dailyLogsByDate[key]?.waterCups ?: 0L
            WeeklyDayBreakdown(
                dateKey = key,
                dayLabel = DateKeyUtils.formatDayOfWeekShort(key),
                shortDate = DateKeyUtils.formatDayMonthShort(key),
                calories = dayMeals.sumOf { it.calories },
                goal = dailyGoal,
                proteinG = dayMeals.sumOf { it.proteinG },
                fatG = dayMeals.sumOf { it.fatG },
                fiberG = dayMeals.sumOf { it.fiberG },
                carbsG = dayMeals.sumOf { it.carbsG },
                waterCups = water,
                hasMealLogs = dayMeals.isNotEmpty(),
            )
        }
        val trackedDays = days.filter { it.hasMealLogs }
        val trackedCount = trackedDays.size
        val totalCalories = trackedDays.sumOf { it.calories }
        val totalGoalTracked = trackedCount * dailyGoal
        val netDelta = totalGoalTracked - totalCalories

        val prevKeys = DateKeyUtils.weekKeysSundayToSaturday(weekOffset - 1)
        val prevTracked = prevKeys.mapNotNull { key ->
            val list = allMealsByDate[key]
            if (list.isNullOrEmpty()) null else list.sumOf { it.calories }
        }
        val vsPrev = if (prevTracked.isNotEmpty() && trackedCount > 0) {
            totalCalories - prevTracked.sum()
        } else {
            null
        }

        val denom = trackedCount.coerceAtLeast(1).toDouble()
        val totalProtein = trackedDays.sumOf { it.proteinG }
        val totalFat = trackedDays.sumOf { it.fatG }
        val totalFiber = trackedDays.sumOf { it.fiberG }
        val totalCarbs = trackedDays.sumOf { it.carbsG }

        val avgProtein = if (trackedCount > 0) (totalProtein / denom).roundToLong() else 0L
        val avgFat = if (trackedCount > 0) (totalFat / denom).roundToLong() else 0L
        val avgFiber = if (trackedCount > 0) (totalFiber / denom).roundToLong() else 0L
        val avgCarbs = if (trackedCount > 0) (totalCarbs / denom).roundToLong() else 0L

        val verdicts = listOf(
            NutrientWeeklyVerdict(
                kind = NutrientKind.PROTEIN,
                weeklyTotalG = totalProtein,
                dailyAvgG = avgProtein,
                dailyGoalG = proteinGoalG,
                isGreen = trackedCount > 0 && avgProtein >= (proteinGoalG * 0.85),
                hasData = trackedCount > 0,
            ),
            NutrientWeeklyVerdict(
                kind = NutrientKind.FAT,
                weeklyTotalG = totalFat,
                dailyAvgG = avgFat,
                dailyGoalG = fatGoalG,
                isGreen = trackedCount > 0 && avgFat <= (fatGoalG * 1.05),
                hasData = trackedCount > 0,
            ),
            NutrientWeeklyVerdict(
                kind = NutrientKind.FIBER,
                weeklyTotalG = totalFiber,
                dailyAvgG = avgFiber,
                dailyGoalG = fiberGoalG,
                isGreen = trackedCount > 0 && avgFiber >= (fiberGoalG * 0.80),
                hasData = trackedCount > 0,
            ),
            NutrientWeeklyVerdict(
                kind = NutrientKind.CARBS,
                weeklyTotalG = totalCarbs,
                dailyAvgG = avgCarbs,
                dailyGoalG = carbsGoalG,
                isGreen = trackedCount > 0 && avgCarbs <= (carbsGoalG * 1.08),
                hasData = trackedCount > 0,
            ),
        )

        val waterTrackedDays = days.filter { it.waterCups > 0L }
        val waterAvgLiters = if (waterTrackedDays.isNotEmpty()) {
            waterTrackedDays.sumOf { it.waterLiters } / waterTrackedDays.size.toDouble()
        } else {
            0.0
        }
        val waterDaysMet = days.count { it.waterCups >= waterGoalCups }
        val waterGoalLiters = waterGoalCups * 0.25

        return WeeklyReportData(
            weekOffset = weekOffset,
            dateRangeLabel = DateKeyUtils.formatWeekRange(keys.first(), keys.last()),
            days = days,
            daysTracked = trackedCount,
            totalCalories = totalCalories,
            totalGoalForTrackedDays = totalGoalTracked,
            netBudgetDelta = netDelta,
            vsPreviousWeekDelta = vsPrev,
            nutrientVerdicts = verdicts,
            waterAvgLiters = waterAvgLiters,
            waterGoalLiters = waterGoalLiters,
            waterDaysMet = waterDaysMet,
            waterIsGreen = waterTrackedDays.isNotEmpty() && waterAvgLiters >= waterGoalLiters * 0.85,
        )
    }

    fun buildWaterReport(numDays: Int = 7): WaterReportData {
        val today = DateKeyUtils.todayKey()
        val days = (numDays - 1 downTo 0).map { offset ->
            val key = DateKeyUtils.shiftDateKey(today, -offset)
            val cups = dailyLogsByDate[key]?.waterCups ?: 0L
            WaterDaySummary(
                dateKey = key,
                dayLabel = DateKeyUtils.formatDayOfWeekShort(key),
                shortDate = DateKeyUtils.formatDayMonthShort(key),
                cups = cups,
                goalCups = waterGoalCups,
            )
        }
        val totalLiters = days.sumOf { it.liters }
        val loggedDays = days.filter { it.isLogged }
        val avgLiters = if (loggedDays.isNotEmpty()) totalLiters / loggedDays.size.toDouble() else 0.0
        val daysMetGoal = days.count { it.isGoalMet }

        var waterStreak = 0
        var cursor = today
        if ((dailyLogsByDate[cursor]?.waterCups ?: 0L) < waterGoalCups) {
            cursor = DateKeyUtils.shiftDateKey(cursor, -1)
        }
        while ((dailyLogsByDate[cursor]?.waterCups ?: 0L) >= waterGoalCups && waterStreak < 365) {
            waterStreak++
            cursor = DateKeyUtils.shiftDateKey(cursor, -1)
        }

        return WaterReportData(
            days = days,
            todayCups = dailyLogsByDate[today]?.waterCups ?: 0L,
            goalCups = waterGoalCups,
            avgLiters = avgLiters,
            totalLiters = totalLiters,
            daysMetGoal = daysMetGoal,
            streakDays = waterStreak,
        )
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class CalorieViewModel(
    private val userId: String,
    private val userDisplayName: String?,
    private val repository: CalorieRepository,
    private val estimator: GeminiCalorieEstimator = GeminiCalorieEstimator(),
) : ViewModel() {

    private val lookbackDays = MutableStateFlow(120)
    private val retryTrigger = MutableStateFlow(0)

    private val _uiState = MutableStateFlow(CalorieHomeUiState())
    val uiState: StateFlow<CalorieHomeUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<CalorieEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<CalorieEvent> = _events.asSharedFlow()

    init {
        observeAllUserData()
    }

    private fun observeAllUserData() {
        viewModelScope.launch {
            combine(lookbackDays, retryTrigger) { days, _ -> days }
                .onEach {
                    _uiState.update { it.copy(errorMessage = null) }
                }
                .flatMapLatest { days ->
                    val endKey = DateKeyUtils.shiftDateKey(DateKeyUtils.todayKey(), 7)
                    val startKey = DateKeyUtils.daysAgoKey(days)
                    combine(
                        repository.observeUserProfile(userId),
                        repository.observeMealsInRange(userId, startKey, endKey),
                        repository.observeDailyLogsInRange(userId, startKey, endKey),
                        repository.observeWeightEntries(userId),
                    ) { profile, meals, dailyLogs, weights ->
                        QuadData(profile, meals, dailyLogs, weights)
                    }.catch { error ->
                        if (error is CancellationException) throw error
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = error.message ?: "Unable to sync your data.",
                            )
                        }
                    }
                }
                .collect { data ->
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            profileLoaded = true,
                            errorMessage = null,
                            userProfile = data.profile,
                            allMealsByDate = data.meals.groupBy { it.dateKey },
                            dailyLogsByDate = data.dailyLogs.associateBy { it.dateKey },
                            weightEntries = data.weights,
                        )
                    }
                }
        }
    }

    fun ensureDateRangeCovers(dateKey: String) {
        val currentStart = DateKeyUtils.daysAgoKey(lookbackDays.value)
        if (dateKey < currentStart) {
            lookbackDays.update { (it + 120).coerceAtMost(730) }
        }
    }

    fun retryLoad() {
        retryTrigger.update { it + 1 }
    }

    fun selectDateKey(dateKey: String) {
        if (!DateKeyUtils.isValidDateKey(dateKey) || DateKeyUtils.isFuture(dateKey)) return
        ensureDateRangeCovers(dateKey)
        _uiState.update { it.copy(selectedDateKey = dateKey) }
    }

    fun jumpToToday() {
        _uiState.update { it.copy(selectedDateKey = DateKeyUtils.todayKey()) }
    }

    fun clearAiError() {
        _uiState.update { it.copy(aiCountingState = AiCountingState.Idle) }
    }

    fun completeOnboardingQuiz(
        plan: CalculatedNutritionPlan,
        goalType: GoalType,
        activityLevel: ActivityLevel,
        dietStyle: DietStyle,
        currentWeightKg: Double,
        targetWeightKg: Double,
        heightCm: Int,
        age: Int,
        onComplete: () -> Unit,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true) }
            val result = repository.saveOnboardingProfile(
                userId = userId,
                plan = plan,
                goalType = goalType,
                activityLevel = activityLevel,
                dietStyle = dietStyle,
                currentWeightKg = currentWeightKg,
                targetWeightKg = targetWeightKg,
                heightCm = heightCm.toLong(),
                age = age.toLong(),
                displayName = userDisplayName,
            )
            if (result.isSuccess && _uiState.value.weightEntries.isEmpty()) {
                repository.addWeightEntry(
                    userId = userId,
                    weightKg = currentWeightKg,
                    dateKey = DateKeyUtils.todayKey(),
                    note = "Starting weight",
                )
            }
            _uiState.update { it.copy(isMutating = false) }
            result.fold(
                onSuccess = {
                    _events.tryEmit(CalorieEvent.DailyGoalsSaved)
                    onComplete()
                },
                onFailure = { error ->
                    _events.tryEmit(CalorieEvent.ErrorMessage(error.message ?: "Could not save your plan."))
                },
            )
        }
    }

    fun updateNutritionGoals(
        dailyCalorieGoal: Long,
        proteinGoalG: Long,
        fatGoalG: Long,
        fiberGoalG: Long,
        carbsGoalG: Long,
        waterGoalCups: Long,
        onSuccess: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true) }
            val result = repository.updateNutritionGoals(
                userId = userId,
                dailyCalorieGoal = dailyCalorieGoal,
                proteinGoalG = proteinGoalG,
                fatGoalG = fatGoalG,
                fiberGoalG = fiberGoalG,
                carbsGoalG = carbsGoalG,
                waterGoalCups = waterGoalCups,
                displayName = userDisplayName,
            )
            _uiState.update { it.copy(isMutating = false) }
            result.fold(
                onSuccess = {
                    _events.tryEmit(CalorieEvent.DailyGoalsSaved)
                    onSuccess()
                },
                onFailure = { error ->
                    _events.tryEmit(CalorieEvent.ErrorMessage(error.message ?: "Could not update daily goals."))
                },
            )
        }
    }

    fun adjustWaterCups(deltaCups: Long, dateKey: String = _uiState.value.selectedDateKey) {
        val current = _uiState.value.dailyLogsByDate[dateKey]?.waterCups ?: 0L
        val next = (current + deltaCups).coerceIn(0L, 30L)
        if (next == current) return
        viewModelScope.launch {
            val result = repository.setWaterCups(userId, dateKey, next)
            result.onFailure { error ->
                _events.tryEmit(CalorieEvent.ErrorMessage(error.message ?: "Could not update water intake."))
            }
        }
    }

    fun logWeightEntry(weightKg: Double, note: String? = null, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true) }
            val result = repository.addWeightEntry(
                userId = userId,
                weightKg = weightKg,
                dateKey = DateKeyUtils.todayKey(),
                note = note,
            )
            _uiState.update { it.copy(isMutating = false) }
            result.fold(
                onSuccess = {
                    _events.tryEmit(CalorieEvent.WeightLogged(weightKg))
                    onSuccess()
                },
                onFailure = { error ->
                    _events.tryEmit(CalorieEvent.ErrorMessage(error.message ?: "Could not save weight entry."))
                },
            )
        }
    }

    fun deleteWeightEntry(entry: WeightEntry) {
        if (entry.id.isBlank()) return
        viewModelScope.launch {
            val result = repository.deleteWeightEntry(userId, entry.id)
            result.fold(
                onSuccess = { _events.tryEmit(CalorieEvent.WeightDeleted) },
                onFailure = { error ->
                    _events.tryEmit(CalorieEvent.ErrorMessage(error.message ?: "Could not delete entry."))
                },
            )
        }
    }

    fun updateTargetWeight(targetWeightKg: Double, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true) }
            val result = repository.updateTargetWeight(userId, targetWeightKg)
            _uiState.update { it.copy(isMutating = false) }
            result.fold(
                onSuccess = {
                    _events.tryEmit(CalorieEvent.TargetWeightUpdated(targetWeightKg))
                    onSuccess()
                },
                onFailure = { error ->
                    _events.tryEmit(CalorieEvent.ErrorMessage(error.message ?: "Could not update target weight."))
                },
            )
        }
    }

    fun estimateAndLogMeal(
        description: String,
        preferredCategory: MealCategory? = null,
        mealPhoto: Bitmap? = null,
        onComplete: () -> Unit = {},
    ) {
        if (_uiState.value.aiCountingState is AiCountingState.Counting) return
        val dateKey = _uiState.value.selectedDateKey
        viewModelScope.launch {
            _uiState.update {
                it.copy(isMutating = true, aiCountingState = AiCountingState.Counting)
            }
            val estimate: EstimatedMealResult = try {
                estimator.estimateMeal(
                    description = description,
                    preferredCategory = preferredCategory,
                    mealPhoto = mealPhoto,
                )
            } catch (e: TimeoutCancellationException) {
                _uiState.update {
                    it.copy(
                        isMutating = false,
                        aiCountingState = AiCountingState.Error(
                            message = "Estimation timed out. Please try again.",
                            isTimeout = true,
                        ),
                    )
                }
                return@launch
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isMutating = false,
                        aiCountingState = AiCountingState.Error(
                            message = e.message ?: "Could not count calories right now.",
                        ),
                    )
                }
                return@launch
            }

            val saveResult = repository.addMeal(
                userId = userId,
                name = estimate.mealName,
                calories = estimate.calories,
                proteinG = estimate.proteinG,
                fatG = estimate.fatG,
                fiberG = estimate.fiberG,
                carbsG = estimate.carbsG,
                portion = estimate.portion,
                category = estimate.category,
                dateKey = dateKey,
                note = estimate.breakdownSummary,
            )
            _uiState.update {
                it.copy(isMutating = false, aiCountingState = AiCountingState.Idle)
            }
            saveResult.fold(
                onSuccess = {
                    _events.tryEmit(CalorieEvent.MealAdded(estimate.mealName, estimate.calories))
                    onComplete()
                },
                onFailure = { error ->
                    _events.tryEmit(CalorieEvent.ErrorMessage(error.message ?: "Could not save meal."))
                },
            )
        }
    }

    fun estimateAndUpdateMeal(
        mealId: String,
        description: String,
        preferredCategory: MealCategory? = null,
        mealPhoto: Bitmap? = null,
        onComplete: () -> Unit = {},
    ) {
        if (_uiState.value.aiCountingState is AiCountingState.Counting) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(isMutating = true, aiCountingState = AiCountingState.Counting)
            }
            val estimate: EstimatedMealResult = try {
                estimator.estimateMeal(
                    description = description,
                    preferredCategory = preferredCategory,
                    mealPhoto = mealPhoto,
                )
            } catch (e: TimeoutCancellationException) {
                _uiState.update {
                    it.copy(
                        isMutating = false,
                        aiCountingState = AiCountingState.Error(
                            message = "Estimation timed out. Please try again.",
                            isTimeout = true,
                        ),
                    )
                }
                return@launch
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isMutating = false,
                        aiCountingState = AiCountingState.Error(
                            message = e.message ?: "Could not count calories right now.",
                        ),
                    )
                }
                return@launch
            }

            val saveResult = repository.updateMeal(
                userId = userId,
                mealId = mealId,
                name = estimate.mealName,
                calories = estimate.calories,
                proteinG = estimate.proteinG,
                fatG = estimate.fatG,
                fiberG = estimate.fiberG,
                carbsG = estimate.carbsG,
                portion = estimate.portion,
                category = estimate.category,
                note = estimate.breakdownSummary,
            )
            _uiState.update {
                it.copy(isMutating = false, aiCountingState = AiCountingState.Idle)
            }
            saveResult.fold(
                onSuccess = {
                    _events.tryEmit(CalorieEvent.MealUpdated(estimate.mealName))
                    onComplete()
                },
                onFailure = { error ->
                    _events.tryEmit(CalorieEvent.ErrorMessage(error.message ?: "Could not update meal."))
                },
            )
        }
    }

    fun updateMealWithoutRecount(
        meal: MealEntry,
        name: String,
        category: MealCategory,
        onComplete: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true) }
            val result = repository.updateMeal(
                userId = userId,
                mealId = meal.id,
                name = name,
                calories = meal.calories,
                proteinG = meal.proteinG,
                fatG = meal.fatG,
                fiberG = meal.fiberG,
                carbsG = meal.carbsG,
                portion = meal.portion,
                category = category,
                note = meal.note,
            )
            _uiState.update { it.copy(isMutating = false) }
            result.fold(
                onSuccess = {
                    _events.tryEmit(CalorieEvent.MealUpdated(name.trim()))
                    onComplete()
                },
                onFailure = { error ->
                    _events.tryEmit(CalorieEvent.ErrorMessage(error.message ?: "Could not update meal."))
                },
            )
        }
    }

    fun deleteMeal(meal: MealEntry) {
        if (meal.id.isBlank()) return
        viewModelScope.launch {
            val result = repository.deleteMeal(userId, meal.id)
            result.fold(
                onSuccess = { _events.tryEmit(CalorieEvent.MealDeleted(meal.name)) },
                onFailure = { error ->
                    _events.tryEmit(CalorieEvent.ErrorMessage(error.message ?: "Could not delete meal."))
                },
            )
        }
    }

    fun generateWeeklyCoachInsight(weekOffset: Int) {
        val state = _uiState.value
        if (state.coachInsightState is CoachInsightState.Loading) return
        val report = state.buildWeeklyReport(weekOffset)
        val summaryPrompt = buildString {
            appendLine("Weekly range: ${report.dateRangeLabel}")
            appendLine("Goal type: ${state.userProfile?.goalType ?: "MAINTAIN"}")
            appendLine("Days tracked: ${report.daysTracked}/7")
            appendLine("Total calories: ${report.totalCalories} kcal vs ${report.totalGoalForTrackedDays} kcal target (${if (report.netBudgetDelta >= 0) "${report.netBudgetDelta} under" else "${abs(report.netBudgetDelta)} over"})")
            report.nutrientVerdicts.forEach { v ->
                appendLine("${v.kind.name}: avg ${v.dailyAvgG}g/day vs ${v.dailyGoalG}g goal (${if (v.isGreen) "GREEN" else "RED"})")
            }
            appendLine("Water avg: ${String.format("%.2f", report.waterAvgLiters)} L/day vs ${String.format("%.1f", report.waterGoalLiters)} L goal (${report.waterDaysMet}/7 days hit target)")
            appendLine("Weight: current ${String.format("%.1f", state.currentWeightKg)} kg, target ${String.format("%.1f", state.targetWeightKg)} kg")
        }

        viewModelScope.launch {
            _uiState.update { it.copy(coachInsightState = CoachInsightState.Loading) }
            try {
                val insight = estimator.generateWeeklyCoachInsight(summaryPrompt)
                _uiState.update {
                    it.copy(coachInsightState = CoachInsightState.Success(weekOffset, insight))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        coachInsightState = CoachInsightState.Error(
                            e.message ?: "Could not generate weekly coaching tips right now."
                        )
                    )
                }
            }
        }
    }

    private data class QuadData(
        val profile: UserProfile?,
        val meals: List<MealEntry>,
        val dailyLogs: List<DailyLog>,
        val weights: List<WeightEntry>,
    )

    companion object {
        fun factory(
            userId: String,
            userDisplayName: String?,
            repository: CalorieRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return CalorieViewModel(userId, userDisplayName, repository) as T
            }
        }
    }
}
