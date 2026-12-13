package com.example.ui.goals

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MAX_CARBS_GOAL_G
import com.example.data.MAX_DAILY_GOAL
import com.example.data.MAX_FAT_GOAL_G
import com.example.data.MAX_FIBER_GOAL_G
import com.example.data.MAX_PROTEIN_GOAL_G
import com.example.data.MAX_WATER_GOAL_CUPS
import com.example.data.MIN_CARBS_GOAL_G
import com.example.data.MIN_DAILY_GOAL
import com.example.data.MIN_FAT_GOAL_G
import com.example.data.MIN_FIBER_GOAL_G
import com.example.data.MIN_PROTEIN_GOAL_G
import com.example.data.MIN_WATER_GOAL_CUPS
import com.example.ui.home.CalorieHomeUiState
import com.example.ui.theme.LocalStatusColors
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DailyGoalsScreen(
    uiState: CalorieHomeUiState,
    onBack: () -> Unit,
    onOpenGoalCalculator: () -> Unit,
    onSaveGoals: (
        calories: Long,
        proteinG: Long,
        fatG: Long,
        fiberG: Long,
        carbsG: Long,
        waterCups: Long,
    ) -> Unit,
) {
    BackHandler { onBack() }

    var caloriesText by rememberSaveable { mutableStateOf(uiState.dailyGoal.toString()) }
    var proteinText by rememberSaveable { mutableStateOf(uiState.proteinGoalG.toString()) }
    var fatText by rememberSaveable { mutableStateOf(uiState.fatGoalG.toString()) }
    var fiberText by rememberSaveable { mutableStateOf(uiState.fiberGoalG.toString()) }
    var carbsText by rememberSaveable { mutableStateOf(uiState.carbsGoalG.toString()) }
    var waterCups by rememberSaveable { mutableLongStateOf(uiState.waterGoalCups) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val parsedCalories = caloriesText.toLongOrNull() ?: uiState.dailyGoal
    val parsedProtein = proteinText.toLongOrNull() ?: 0L
    val parsedFat = fatText.toLongOrNull() ?: 0L
    val parsedCarbs = carbsText.toLongOrNull() ?: 0L
    val totalMacroKcal = ((parsedProtein * 4L) + (parsedFat * 9L) + (parsedCarbs * 4L)).coerceAtLeast(1L)
    val proteinPct = ((parsedProtein * 400.0) / totalMacroKcal).roundToInt()
    val fatPct = ((parsedFat * 900.0) / totalMacroKcal).roundToInt()
    val carbsPct = (100 - proteinPct - fatPct).coerceAtLeast(0)

    val statusColors = LocalStatusColors.current

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.daily_goals_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("daily_goals_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.nav_back_desc),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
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
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Button(
                        onClick = {
                            val cal = caloriesText.toLongOrNull()
                            val pro = proteinText.toLongOrNull()
                            val fat = fatText.toLongOrNull()
                            val fib = fiberText.toLongOrNull()
                            val carb = carbsText.toLongOrNull()
                            validationError = when {
                                cal == null || cal !in MIN_DAILY_GOAL..MAX_DAILY_GOAL ->
                                    "Calories must be between $MIN_DAILY_GOAL and $MAX_DAILY_GOAL kcal."
                                pro == null || pro !in MIN_PROTEIN_GOAL_G..MAX_PROTEIN_GOAL_G ->
                                    "Protein must be between $MIN_PROTEIN_GOAL_G and $MAX_PROTEIN_GOAL_G g."
                                fat == null || fat !in MIN_FAT_GOAL_G..MAX_FAT_GOAL_G ->
                                    "Fat must be between $MIN_FAT_GOAL_G and $MAX_FAT_GOAL_G g."
                                fib == null || fib !in MIN_FIBER_GOAL_G..MAX_FIBER_GOAL_G ->
                                    "Fiber must be between $MIN_FIBER_GOAL_G and $MAX_FIBER_GOAL_G g."
                                carb == null || carb !in MIN_CARBS_GOAL_G..MAX_CARBS_GOAL_G ->
                                    "Carbs must be between $MIN_CARBS_GOAL_G and $MAX_CARBS_GOAL_G g."
                                else -> null
                            }
                            if (validationError == null && cal != null && pro != null && fat != null && fib != null && carb != null) {
                                onSaveGoals(cal, pro, fat, fib, carb, waterCups)
                            }
                        },
                        enabled = !uiState.isMutating,
                        shape = RoundedCornerShape(99.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 560.dp)
                            .height(52.dp)
                            .testTag("daily_goals_save_button"),
                    ) {
                        if (uiState.isMutating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.daily_goals_save),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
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
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Calories Card + Calculator Button (matching screenshot)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.summary_calories_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        OutlinedTextField(
                            value = caloriesText,
                            onValueChange = {
                                caloriesText = it.filter(Char::isDigit).take(5)
                                validationError = null
                            },
                            label = { Text("Daily calorie target (kcal)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("daily_goals_calories_input"),
                        )
                        FilledTonalButton(
                            onClick = onOpenGoalCalculator,
                            shape = RoundedCornerShape(99.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("daily_goals_calculator_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoFixHigh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.daily_goals_use_calculator))
                        }
                    }
                }

                // Main Nutrient Targets Card
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.daily_goals_macros_section),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "$parsedCalories kcal/day",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedTextField(
                                value = proteinText,
                                onValueChange = {
                                    proteinText = it.filter(Char::isDigit).take(3)
                                    validationError = null
                                },
                                label = { Text("Protein (g) • $proteinPct%") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("daily_goals_protein_input"),
                            )
                            OutlinedTextField(
                                value = fatText,
                                onValueChange = {
                                    fatText = it.filter(Char::isDigit).take(3)
                                    validationError = null
                                },
                                label = { Text("Fat (g) • $fatPct%") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("daily_goals_fat_input"),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedTextField(
                                value = fiberText,
                                onValueChange = {
                                    fiberText = it.filter(Char::isDigit).take(3)
                                    validationError = null
                                },
                                label = { Text("Fiber (g)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("daily_goals_fiber_input"),
                            )
                            OutlinedTextField(
                                value = carbsText,
                                onValueChange = {
                                    carbsText = it.filter(Char::isDigit).take(3)
                                    validationError = null
                                },
                                label = { Text("Carbs (g) • $carbsPct%") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("daily_goals_carbs_input"),
                            )
                        }
                    }
                }

                // Daily Water Target Card (2.0 L - 3.5 L presets + stepper)
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = stringResource(R.string.daily_goals_hydration_section),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = stringResource(R.string.water_goal_banner_range),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = statusColors.water,
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                FilledTonalIconButton(
                                    onClick = { waterCups = (waterCups - 1L).coerceAtLeast(MIN_WATER_GOAL_CUPS) },
                                    modifier = Modifier.testTag("daily_goals_water_minus"),
                                ) {
                                    Icon(Icons.Rounded.Remove, contentDescription = stringResource(R.string.water_decrease_desc))
                                }
                                Text(
                                    text = String.format(Locale.getDefault(), "%.2f L", waterCups * 0.25),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                FilledTonalIconButton(
                                    onClick = { waterCups = (waterCups + 1L).coerceAtMost(MAX_WATER_GOAL_CUPS) },
                                    modifier = Modifier.testTag("daily_goals_water_plus"),
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.water_increase_desc))
                                }
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf(8L to "2.0 L", 10L to "2.5 L", 12L to "3.0 L", 14L to "3.5 L").forEach { (cups, label) ->
                                FilterChip(
                                    selected = waterCups == cups,
                                    onClick = { waterCups = cups },
                                    label = { Text("$label ($cups cups)") },
                                    modifier = Modifier.testTag("daily_goals_water_preset_$cups"),
                                )
                            }
                        }
                    }
                }

                if (validationError != null) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}
