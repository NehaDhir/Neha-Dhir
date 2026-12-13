package com.example.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalDrink
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ActivityLevel
import com.example.data.BiologicalSex
import com.example.data.CalculatedNutritionPlan
import com.example.data.DietStyle
import com.example.data.GoalType
import com.example.data.NutritionPlanCalculator
import com.example.data.UserProfile
import com.example.ui.theme.LocalStatusColors
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

private enum class QuizStep {
    GOAL,
    GENDER,
    AGE,
    HEIGHT,
    WEIGHT,
    TARGET_WEIGHT,
    PACE,
    ACTIVITY,
    DIET_FOCUS,
    RESULT,
}

@Composable
fun OnboardingQuizScreen(
    existingProfile: UserProfile?,
    canCancel: Boolean,
    isSaving: Boolean,
    onCancel: () -> Unit,
    onFinish: (
        plan: CalculatedNutritionPlan,
        goalType: GoalType,
        activityLevel: ActivityLevel,
        dietStyle: DietStyle,
        currentWeightKg: Double,
        targetWeightKg: Double,
        heightCm: Int,
        age: Int,
    ) -> Unit,
) {
    var goalType by rememberSaveable {
        mutableStateOf(existingProfile?.resolvedGoalType() ?: GoalType.LOSE)
    }
    var biologicalSex by rememberSaveable { mutableStateOf(BiologicalSex.MALE) }
    var age by rememberSaveable { mutableIntStateOf((existingProfile?.age ?: 28L).toInt()) }
    var heightCm by rememberSaveable { mutableIntStateOf((existingProfile?.heightCm ?: 172L).toInt()) }
    var currentWeightKg by rememberSaveable {
        mutableDoubleStateOf(existingProfile?.currentWeightKg ?: 78.0)
    }
    var targetWeightKg by rememberSaveable {
        mutableDoubleStateOf(existingProfile?.targetWeightKg ?: 70.0)
    }
    var weeklyPaceKg by rememberSaveable { mutableDoubleStateOf(0.5) }
    var activityLevel by rememberSaveable {
        mutableStateOf(existingProfile?.resolvedActivityLevel() ?: ActivityLevel.MODERATE)
    }
    var dietStyle by rememberSaveable {
        mutableStateOf(existingProfile?.resolvedDietStyle() ?: DietStyle.BALANCED)
    }

    val steps = remember(goalType) {
        buildList {
            add(QuizStep.GOAL)
            add(QuizStep.GENDER)
            add(QuizStep.AGE)
            add(QuizStep.HEIGHT)
            add(QuizStep.WEIGHT)
            if (goalType == GoalType.LOSE || goalType == GoalType.GAIN) {
                add(QuizStep.TARGET_WEIGHT)
                add(QuizStep.PACE)
            }
            add(QuizStep.ACTIVITY)
            add(QuizStep.DIET_FOCUS)
            add(QuizStep.RESULT)
        }
    }

    var currentIndex by rememberSaveable { mutableIntStateOf(0) }
    val safeIndex = currentIndex.coerceIn(0, steps.lastIndex)
    val currentStep = steps[safeIndex]
    val progress by animateFloatAsState(
        targetValue = (safeIndex + 1).toFloat() / steps.size.toFloat(),
        label = "quiz_progress",
    )

    val calculatedPlan = remember(
        goalType, biologicalSex, age, heightCm, currentWeightKg, activityLevel, dietStyle, weeklyPaceKg
    ) {
        NutritionPlanCalculator.calculate(
            goalType = goalType,
            sex = biologicalSex,
            age = age,
            heightCm = heightCm,
            currentWeightKg = currentWeightKg,
            activityLevel = activityLevel,
            dietStyle = dietStyle,
            weeklyPaceKg = weeklyPaceKg,
        )
    }

    BackHandler(enabled = safeIndex > 0 || canCancel) {
        if (safeIndex > 0) {
            currentIndex = safeIndex - 1
        } else if (canCancel) {
            onCancel()
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (safeIndex > 0 || canCancel) {
                    IconButton(
                        onClick = {
                            if (safeIndex > 0) currentIndex = safeIndex - 1 else onCancel()
                        },
                        modifier = Modifier.testTag("quiz_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.nav_back_desc),
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(12.dp))
                }
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(99.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                )
                Spacer(modifier = Modifier.width(16.dp))
            }
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val statusColors = LocalStatusColors.current
                    val ctaBrush = Brush.horizontalGradient(
                        colors = listOf(statusColors.heroGradStart, statusColors.heroGradEnd)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 520.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(ctaBrush),
                    ) {
                        Button(
                            onClick = {
                                if (currentStep == QuizStep.RESULT) {
                                    val resolvedTarget = if (goalType == GoalType.LOSE || goalType == GoalType.GAIN) {
                                        targetWeightKg
                                    } else {
                                        currentWeightKg
                                    }
                                    onFinish(
                                        calculatedPlan,
                                        goalType,
                                        activityLevel,
                                        dietStyle,
                                        currentWeightKg,
                                        resolvedTarget,
                                        heightCm,
                                        age,
                                    )
                                } else {
                                    currentIndex = (safeIndex + 1).coerceAtMost(steps.lastIndex)
                                }
                            },
                            enabled = !isSaving,
                            shape = RoundedCornerShape(99.dp),
                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                containerColor = Color.Transparent,
                                contentColor = Color.White,
                                disabledContainerColor = Color.Transparent,
                                disabledContentColor = Color.White.copy(alpha = 0.7f),
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .testTag("quiz_primary_button"),
                        ) {
                            if (isSaving) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.5.dp,
                                    color = Color.White,
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(stringResource(R.string.quiz_saving))
                            } else {
                                Text(
                                    text = stringResource(
                                        if (currentStep == QuizStep.RESULT) R.string.quiz_finish else R.string.quiz_next
                                    ),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AnimatedContent(
                targetState = currentStep,
                label = "quiz_step_content",
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp),
            ) { step ->
                when (step) {
                    QuizStep.GOAL -> QuizRadioStep(
                        title = stringResource(R.string.quiz_step_goal_title),
                        options = listOf(
                            QuizOption(GoalType.LOSE, stringResource(R.string.quiz_goal_lose)),
                            QuizOption(GoalType.MAINTAIN, stringResource(R.string.quiz_goal_maintain)),
                            QuizOption(GoalType.GAIN, stringResource(R.string.quiz_goal_gain)),
                            QuizOption(GoalType.BALANCE, stringResource(R.string.quiz_goal_balance)),
                        ),
                        selected = goalType,
                        onSelect = {
                            goalType = it
                            if (it == GoalType.LOSE && targetWeightKg >= currentWeightKg) {
                                targetWeightKg = (currentWeightKg - 6.0).coerceAtLeast(45.0)
                            } else if (it == GoalType.GAIN && targetWeightKg <= currentWeightKg) {
                                targetWeightKg = (currentWeightKg + 5.0).coerceAtMost(140.0)
                            }
                        },
                    )

                    QuizStep.GENDER -> QuizRadioStep(
                        title = stringResource(R.string.quiz_step_gender_title),
                        options = listOf(
                            QuizOption(BiologicalSex.MALE, stringResource(R.string.quiz_gender_male)),
                            QuizOption(BiologicalSex.FEMALE, stringResource(R.string.quiz_gender_female)),
                            QuizOption(BiologicalSex.PREFER_NOT_TO_SAY, stringResource(R.string.quiz_gender_other)),
                        ),
                        selected = biologicalSex,
                        onSelect = { biologicalSex = it },
                    )

                    QuizStep.AGE -> QuizNumericStep(
                        title = stringResource(R.string.quiz_step_age_title),
                        value = age.toDouble(),
                        unit = "years",
                        range = 14f..90f,
                        allowDecimal = false,
                        helperText = null,
                        onValueChange = { age = it.roundToInt().coerceIn(14, 90) },
                    )

                    QuizStep.HEIGHT -> QuizNumericStep(
                        title = stringResource(R.string.quiz_step_height_title),
                        value = heightCm.toDouble(),
                        unit = "cm",
                        range = 125f..220f,
                        allowDecimal = false,
                        helperText = null,
                        onValueChange = { heightCm = it.roundToInt().coerceIn(125, 220) },
                    )

                    QuizStep.WEIGHT -> QuizNumericStep(
                        title = stringResource(R.string.quiz_step_weight_title),
                        value = currentWeightKg,
                        unit = "kg",
                        range = 35f..180f,
                        allowDecimal = true,
                        helperText = null,
                        onValueChange = { currentWeightKg = (it * 2.0).roundToInt() / 2.0 },
                    )

                    QuizStep.TARGET_WEIGHT -> {
                        val (recMin, recMax) = NutritionPlanCalculator.recommendedWeightRangeKg(heightCm)
                        QuizNumericStep(
                            title = stringResource(R.string.quiz_step_target_weight_title),
                            value = targetWeightKg,
                            unit = "kg",
                            range = 35f..180f,
                            allowDecimal = true,
                            helperText = stringResource(R.string.quiz_recommended_weight, recMin, recMax),
                            onValueChange = { targetWeightKg = (it * 2.0).roundToInt() / 2.0 },
                        )
                    }

                    QuizStep.PACE -> {
                        val projected = NutritionPlanCalculator.projectedGoalDate(
                            currentWeightKg = currentWeightKg,
                            targetWeightKg = targetWeightKg,
                            weeklyPaceKg = weeklyPaceKg,
                        )
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            Text(
                                text = stringResource(
                                    if (goalType == GoalType.GAIN) R.string.quiz_step_pace_gain_title
                                    else R.string.quiz_step_pace_lose_title
                                ),
                                style = MaterialTheme.typography.headlineMedium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Surface(
                                color = LocalStatusColors.current.greenContainer,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = stringResource(R.string.quiz_reach_goal_by, projected),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = LocalStatusColors.current.onGreenContainer,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(14.dp),
                                )
                            }
                            QuizOptionList(
                                options = listOf(
                                    QuizOption(0.25, stringResource(R.string.quiz_pace_mild)),
                                    QuizOption(0.5, stringResource(R.string.quiz_pace_steady)),
                                    QuizOption(0.75, stringResource(R.string.quiz_pace_fast)),
                                    QuizOption(1.0, stringResource(R.string.quiz_pace_intense)),
                                ),
                                selected = weeklyPaceKg,
                                onSelect = { weeklyPaceKg = it },
                            )
                        }
                    }

                    QuizStep.ACTIVITY -> QuizRadioStep(
                        title = stringResource(R.string.quiz_step_activity_title),
                        options = listOf(
                            QuizOption(
                                ActivityLevel.SEDENTARY,
                                stringResource(R.string.quiz_activity_sedentary),
                                stringResource(R.string.quiz_activity_sedentary_desc),
                            ),
                            QuizOption(
                                ActivityLevel.LIGHT,
                                stringResource(R.string.quiz_activity_light),
                                stringResource(R.string.quiz_activity_light_desc),
                            ),
                            QuizOption(
                                ActivityLevel.MODERATE,
                                stringResource(R.string.quiz_activity_moderate),
                                stringResource(R.string.quiz_activity_moderate_desc),
                            ),
                            QuizOption(
                                ActivityLevel.ACTIVE,
                                stringResource(R.string.quiz_activity_active),
                                stringResource(R.string.quiz_activity_active_desc),
                            ),
                        ),
                        selected = activityLevel,
                        onSelect = { activityLevel = it },
                    )

                    QuizStep.DIET_FOCUS -> QuizRadioStep(
                        title = stringResource(R.string.quiz_step_diet_title),
                        options = listOf(
                            QuizOption(
                                DietStyle.BALANCED,
                                stringResource(R.string.quiz_diet_balanced),
                                stringResource(R.string.quiz_diet_balanced_desc),
                            ),
                            QuizOption(
                                DietStyle.HIGH_PROTEIN,
                                stringResource(R.string.quiz_diet_protein),
                                stringResource(R.string.quiz_diet_protein_desc),
                            ),
                            QuizOption(
                                DietStyle.HIGH_FIBER,
                                stringResource(R.string.quiz_diet_fiber),
                                stringResource(R.string.quiz_diet_fiber_desc),
                            ),
                            QuizOption(
                                DietStyle.LOW_FAT,
                                stringResource(R.string.quiz_diet_low_fat),
                                stringResource(R.string.quiz_diet_low_fat_desc),
                            ),
                        ),
                        selected = dietStyle,
                        onSelect = { dietStyle = it },
                    )

                    QuizStep.RESULT -> QuizPlanResultStep(plan = calculatedPlan)
                }
            }
        }
    }
}

private data class QuizOption<T>(
    val value: T,
    val label: String,
    val subtitle: String? = null,
)

@Composable
private fun <T> QuizRadioStep(
    title: String,
    options: List<QuizOption<T>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        QuizOptionList(options = options, selected = selected, onSelect = onSelect)
    }
}

@Composable
private fun <T> QuizOptionList(
    options: List<QuizOption<T>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        options.forEach { option ->
            val isSelected = option.value == selected
            Surface(
                onClick = { onSelect(option.value) },
                shape = RoundedCornerShape(18.dp),
                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                else MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(
                    width = if (isSelected) 1.5.dp else 1.dp,
                    color = if (isSelected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quiz_option_${option.value}"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Icon(
                        imageVector = if (isSelected) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = null,
                        tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        )
                        if (!option.subtitle.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = option.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuizNumericStep(
    title: String,
    value: Double,
    unit: String,
    range: ClosedFloatingPointRange<Float>,
    allowDecimal: Boolean,
    helperText: String?,
    onValueChange: (Double) -> Unit,
) {
    var textValue by remember(value) {
        mutableStateOf(
            if (allowDecimal && value % 1.0 != 0.0) String.format(Locale.US, "%.1f", value)
            else value.roundToInt().toString()
        )
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = textValue,
                onValueChange = { raw ->
                    textValue = raw
                    val parsed = raw.toDoubleOrNull()
                    if (parsed != null && parsed in range.start.toDouble()..range.endInclusive.toDouble()) {
                        onValueChange(parsed)
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (allowDecimal) KeyboardType.Decimal else KeyboardType.Number
                ),
                textStyle = MaterialTheme.typography.headlineMedium.copy(
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Bold,
                ),
                modifier = Modifier
                    .width(136.dp)
                    .testTag("quiz_numeric_input"),
            )
            Text(
                text = unit,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Slider(
            value = value.toFloat().coerceIn(range.start, range.endInclusive),
            onValueChange = { onValueChange(it.toDouble()) },
            valueRange = range,
            modifier = Modifier.fillMaxWidth(),
        )
        if (!helperText.isNullOrBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(14.dp),
            ) {
                Text(
                    text = helperText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun QuizPlanResultStep(plan: CalculatedNutritionPlan) {
    val statusColors = LocalStatusColors.current
    val formattedCal = remember(plan.dailyCalorieGoal) {
        NumberFormat.getIntegerInstance(Locale.getDefault()).format(plan.dailyCalorieGoal)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = statusColors.green,
            modifier = Modifier.size(52.dp),
        )
        Text(
            text = stringResource(R.string.quiz_result_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Text(
            text = "$formattedCal kcal",
            style = MaterialTheme.typography.displayLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = stringResource(R.string.quiz_result_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PlanMetricTile(
                label = stringResource(R.string.nutrient_protein),
                value = "${plan.proteinGoalG} g",
                accent = statusColors.protein,
                modifier = Modifier.weight(1f),
            )
            PlanMetricTile(
                label = stringResource(R.string.nutrient_fat),
                value = "${plan.fatGoalG} g",
                accent = statusColors.fat,
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PlanMetricTile(
                label = stringResource(R.string.nutrient_fiber),
                value = "${plan.fiberGoalG} g",
                accent = statusColors.fiber,
                modifier = Modifier.weight(1f),
            )
            PlanMetricTile(
                label = stringResource(R.string.nutrient_carbs),
                value = "${plan.carbsGoalG} g",
                accent = statusColors.carbs,
                modifier = Modifier.weight(1f),
            )
        }

        Surface(
            color = statusColors.waterContainer,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocalDrink,
                    contentDescription = null,
                    tint = statusColors.water,
                )
                Column {
                    Text(
                        text = stringResource(R.string.daily_goals_hydration_section),
                        style = MaterialTheme.typography.labelLarge,
                        color = statusColors.onWaterContainer,
                    )
                    Text(
                        text = String.format(
                            Locale.getDefault(),
                            "%.1f L daily (%d cups)",
                            plan.waterGoalCups * 0.25,
                            plan.waterGoalCups,
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = statusColors.onWaterContainer,
                    )
                }
            }
        }
    }
}

@Composable
private fun PlanMetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.3f)),
        shape = RoundedCornerShape(20.dp),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = accent,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
