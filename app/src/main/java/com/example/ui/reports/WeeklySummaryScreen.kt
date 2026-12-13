package com.example.ui.reports

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalDrink
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.home.CalorieHomeUiState
import com.example.ui.home.CoachInsightState
import com.example.ui.home.NutrientKind
import com.example.ui.home.NutrientWeeklyVerdict
import com.example.ui.theme.LocalStatusColors
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeeklySummaryScreen(
    uiState: CalorieHomeUiState,
    onBack: () -> Unit,
    onOpenWaterReport: () -> Unit,
    onRequestCoachInsight: (weekOffset: Int) -> Unit,
) {
    BackHandler { onBack() }

    var selectedWeekOffset by rememberSaveable { mutableIntStateOf(0) }
    val report = remember(
        uiState.allMealsByDate,
        uiState.dailyLogsByDate,
        uiState.userProfile,
        selectedWeekOffset,
    ) {
        uiState.buildWeeklyReport(selectedWeekOffset)
    }

    val statusColors = LocalStatusColors.current
    val intFormat = remember { NumberFormat.getIntegerInstance(Locale.getDefault()) }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.weekly_report_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("weekly_back_button"),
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
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 620.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Week Selector Tabs (matching screenshot: This week, Last week, 2..4 weeks ago)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(0, -1, -2, -3, -4).forEach { offset ->
                        val label = when (offset) {
                            0 -> stringResource(R.string.weekly_tab_this_week)
                            -1 -> stringResource(R.string.weekly_tab_last_week)
                            else -> stringResource(R.string.weekly_tab_weeks_ago, abs(offset))
                        }
                        FilterChip(
                            selected = selectedWeekOffset == offset,
                            onClick = { selectedWeekOffset = offset },
                            label = { Text(label) },
                            modifier = Modifier.testTag("weekly_tab_$offset"),
                        )
                    }
                }

                // Red/Green Budget Hero Banner
                val isUnderOrOnBudget = report.netBudgetDelta >= 0
                val bannerContainer = when {
                    report.daysTracked == 0 -> MaterialTheme.colorScheme.surfaceContainerLow
                    isUnderOrOnBudget -> statusColors.greenContainer
                    else -> statusColors.redContainer
                }
                val bannerOnColor = when {
                    report.daysTracked == 0 -> MaterialTheme.colorScheme.onSurface
                    isUnderOrOnBudget -> statusColors.onGreenContainer
                    else -> statusColors.onRedContainer
                }
                val bannerAccent = when {
                    report.daysTracked == 0 -> MaterialTheme.colorScheme.onSurfaceVariant
                    isUnderOrOnBudget -> statusColors.green
                    else -> statusColors.red
                }

                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = bannerContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = report.dateRangeLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = bannerOnColor.copy(alpha = 0.85f),
                        )
                        Text(
                            text = if (report.daysTracked == 0) {
                                "No meals logged this week"
                            } else if (isUnderOrOnBudget) {
                                stringResource(
                                    R.string.weekly_under_budget_headline,
                                    intFormat.format(report.netBudgetDelta),
                                )
                            } else {
                                stringResource(
                                    R.string.weekly_over_budget_headline,
                                    intFormat.format(abs(report.netBudgetDelta)),
                                )
                            },
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = bannerAccent,
                        )
                        Text(
                            text = stringResource(R.string.weekly_days_tracked, report.daysTracked),
                            style = MaterialTheme.typography.bodyMedium,
                            color = bannerOnColor.copy(alpha = 0.85f),
                        )
                    }
                }

                // Calories Day-by-Day Table (Red/Green Remaining column)
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.weekly_calories_section),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Row(modifier = Modifier.fillMaxWidth()) {
                            TableHeaderCell(stringResource(R.string.weekly_col_day), Modifier.weight(1.2f), TextAlign.Start)
                            TableHeaderCell(stringResource(R.string.weekly_col_food), Modifier.weight(1f), TextAlign.End)
                            TableHeaderCell(stringResource(R.string.weekly_col_goal), Modifier.weight(1f), TextAlign.End)
                            TableHeaderCell(stringResource(R.string.weekly_col_remaining), Modifier.weight(1.1f), TextAlign.End)
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        report.days.forEach { day ->
                            val remText = when {
                                !day.hasMealLogs -> "—"
                                day.remaining >= 0 -> "+${intFormat.format(day.remaining)}"
                                else -> intFormat.format(day.remaining)
                            }
                            val remColor = when {
                                !day.hasMealLogs -> MaterialTheme.colorScheme.onSurfaceVariant
                                day.isGreen -> statusColors.green
                                else -> statusColors.red
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${day.dayLabel} ${day.shortDate}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1.2f),
                                )
                                Text(
                                    text = if (day.hasMealLogs) intFormat.format(day.calories) else "—",
                                    style = MaterialTheme.typography.bodyMedium,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = intFormat.format(day.goal),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = remText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = remColor,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(1.1f),
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = stringResource(R.string.weekly_total_row),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1.2f),
                            )
                            Text(
                                text = intFormat.format(report.totalCalories),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = intFormat.format(report.totalGoalForTrackedDays),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = if (report.daysTracked == 0) "—"
                                else if (report.netBudgetDelta >= 0) "+${intFormat.format(report.netBudgetDelta)}"
                                else intFormat.format(report.netBudgetDelta),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = bannerAccent,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(1.1f),
                            )
                        }

                        if (report.vsPreviousWeekDelta != null) {
                            val diff = report.vsPreviousWeekDelta
                            val diffPrefix = if (diff > 0) "+" else ""
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = stringResource(R.string.weekly_vs_prev_week),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "$diffPrefix${intFormat.format(diff)} kcal",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (diff <= 0) statusColors.green else statusColors.red,
                                )
                            }
                        }
                    }
                }

                // Main Nutrients Weekly Red/Green Verdict Grid (Protein, Fat, Fiber, Carbs)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.weekly_nutrients_section),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    report.nutrientVerdicts.chunked(2).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            rowItems.forEach { verdict ->
                                NutrientVerdictCard(
                                    verdict = verdict,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                // Day-by-Day Nutrients Table
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            TableHeaderCell("Day", Modifier.weight(1f), TextAlign.Start)
                            TableHeaderCell("Protein", Modifier.weight(1f), TextAlign.End)
                            TableHeaderCell("Fat", Modifier.weight(1f), TextAlign.End)
                            TableHeaderCell("Fiber", Modifier.weight(1f), TextAlign.End)
                            TableHeaderCell("Carbs", Modifier.weight(1f), TextAlign.End)
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        report.days.forEach { day ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp),
                            ) {
                                Text(
                                    text = day.dayLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = if (day.hasMealLogs) "${day.proteinG}g" else "—",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (!day.hasMealLogs) MaterialTheme.colorScheme.onSurfaceVariant
                                    else if (day.proteinG >= uiState.proteinGoalG * 0.85) statusColors.green else statusColors.red,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = if (day.hasMealLogs) "${day.fatG}g" else "—",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (!day.hasMealLogs) MaterialTheme.colorScheme.onSurfaceVariant
                                    else if (day.fatG <= uiState.fatGoalG * 1.05) statusColors.green else statusColors.red,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = if (day.hasMealLogs) "${day.fiberG}g" else "—",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (!day.hasMealLogs) MaterialTheme.colorScheme.onSurfaceVariant
                                    else if (day.fiberG >= uiState.fiberGoalG * 0.80) statusColors.green else statusColors.red,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = if (day.hasMealLogs) "${day.carbsG}g" else "—",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (!day.hasMealLogs) MaterialTheme.colorScheme.onSurfaceVariant
                                    else if (day.carbsG <= uiState.carbsGoalG * 1.08) statusColors.green else statusColors.red,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                // Weekly Water Intake Summary Card
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = if (report.waterIsGreen) statusColors.greenContainer else statusColors.waterContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalDrink,
                                contentDescription = null,
                                tint = if (report.waterIsGreen) statusColors.green else statusColors.water,
                            )
                            Column {
                                Text(
                                    text = stringResource(R.string.weekly_water_section),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (report.waterIsGreen) statusColors.onGreenContainer else statusColors.onWaterContainer,
                                )
                                Text(
                                    text = String.format(
                                        Locale.getDefault(),
                                        "Avg %.2f L / %.1f L • %d/7 days hit goal",
                                        report.waterAvgLiters,
                                        report.waterGoalLiters,
                                        report.waterDaysMet,
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (report.waterIsGreen) statusColors.onGreenContainer else statusColors.onWaterContainer,
                                )
                            }
                        }
                        TextButton(
                            onClick = onOpenWaterReport,
                            modifier = Modifier.testTag("weekly_open_water_report"),
                        ) {
                            Text(stringResource(R.string.water_view_report))
                        }
                    }
                }

                // Gemini AI Weekly Coach Card
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = stringResource(R.string.weekly_coach_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }

                        when (val coach = uiState.coachInsightState) {
                            is CoachInsightState.Loading -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Text(
                                        text = stringResource(R.string.weekly_coach_loading),
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                            }
                            is CoachInsightState.Success -> {
                                if (coach.weekOffset == selectedWeekOffset) {
                                    Text(
                                        text = coach.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                } else {
                                    Text(
                                        text = stringResource(R.string.weekly_coach_empty),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            is CoachInsightState.Error -> {
                                Text(
                                    text = coach.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                            CoachInsightState.Idle -> {
                                Text(
                                    text = stringResource(R.string.weekly_coach_empty),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Button(
                            onClick = { onRequestCoachInsight(selectedWeekOffset) },
                            enabled = uiState.coachInsightState !is CoachInsightState.Loading,
                            shape = RoundedCornerShape(99.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("weekly_coach_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.weekly_coach_cta))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun TableHeaderCell(
    text: String,
    modifier: Modifier,
    textAlign: TextAlign,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.SemiBold,
        textAlign = textAlign,
        modifier = modifier,
    )
}

@Composable
private fun NutrientVerdictCard(
    verdict: NutrientWeeklyVerdict,
    modifier: Modifier = Modifier,
) {
    val statusColors = LocalStatusColors.current
    val title = when (verdict.kind) {
        NutrientKind.PROTEIN -> stringResource(R.string.nutrient_protein)
        NutrientKind.FAT -> stringResource(R.string.nutrient_fat)
        NutrientKind.FIBER -> stringResource(R.string.nutrient_fiber)
        NutrientKind.CARBS -> stringResource(R.string.nutrient_carbs)
    }

    val containerBg = when {
        !verdict.hasData -> MaterialTheme.colorScheme.surfaceContainerLow
        verdict.isGreen -> statusColors.greenContainer
        else -> statusColors.redContainer
    }
    val fgColor = when {
        !verdict.hasData -> MaterialTheme.colorScheme.onSurfaceVariant
        verdict.isGreen -> statusColors.onGreenContainer
        else -> statusColors.onRedContainer
    }
    val badgeColor = when {
        !verdict.hasData -> MaterialTheme.colorScheme.onSurfaceVariant
        verdict.isGreen -> statusColors.green
        else -> statusColors.red
    }
    val statusLabel = when {
        !verdict.hasData -> "No data"
        verdict.isGreen -> stringResource(R.string.weekly_status_on_track)
        verdict.kind == NutrientKind.FAT || verdict.kind == NutrientKind.CARBS ->
            stringResource(R.string.weekly_status_over_limit)
        else -> stringResource(R.string.weekly_status_needs_focus)
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = containerBg,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = fgColor,
                )
                if (verdict.hasData) {
                    Icon(
                        imageVector = if (verdict.isGreen) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = badgeColor,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Text(
                text = "${verdict.dailyAvgG}g / ${verdict.dailyGoalG}g avg",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = fgColor,
            )
            Text(
                text = statusLabel,
                style = MaterialTheme.typography.labelSmall,
                color = badgeColor,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
