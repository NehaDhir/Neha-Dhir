package com.example.ui.reports

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalDrink
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DateKeyUtils
import com.example.ui.home.CalorieHomeUiState
import com.example.ui.home.WaterDaySummary
import com.example.ui.theme.LocalStatusColors
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WaterReportScreen(
    uiState: CalorieHomeUiState,
    onBack: () -> Unit,
    onAdjustWater: (deltaCups: Long, dateKey: String) -> Unit,
    onEditDailyGoals: () -> Unit,
) {
    BackHandler { onBack() }

    var selectedDaysWindow by rememberSaveable { mutableIntStateOf(7) }
    val report = remember(uiState.dailyLogsByDate, uiState.waterGoalCups, selectedDaysWindow) {
        uiState.buildWaterReport(selectedDaysWindow)
    }
    val statusColors = LocalStatusColors.current
    val todayKey = DateKeyUtils.todayKey()
    val todayProgress = (report.todayLiters / report.goalLiters.coerceAtLeast(0.5)).toFloat().coerceIn(0f, 1f)
    val todayGoalMet = report.todayCups >= report.goalCups

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.water_report_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("water_report_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.nav_back_desc),
                        )
                    }
                },
                actions = {
                    Surface(
                        onClick = onEditDailyGoals,
                        color = statusColors.waterContainer,
                        shape = RoundedCornerShape(99.dp),
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .testTag("water_report_goal_chip"),
                    ) {
                        Text(
                            text = String.format(Locale.getDefault(), "Goal %.1f L", report.goalLiters),
                            style = MaterialTheme.typography.labelLarge,
                            color = statusColors.onWaterContainer,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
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
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Today's Hydration Hero Card (complete 2–3 L easily)
                item {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = if (todayGoalMet) statusColors.greenContainer else statusColors.waterContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = if (todayGoalMet) Icons.Rounded.CheckCircle else Icons.Rounded.WaterDrop,
                                        contentDescription = null,
                                        tint = if (todayGoalMet) statusColors.green else statusColors.water,
                                        modifier = Modifier.size(28.dp),
                                    )
                                    Column {
                                        Text(
                                            text = "Today's Water Intake",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (todayGoalMet) statusColors.onGreenContainer else statusColors.onWaterContainer,
                                        )
                                        Text(
                                            text = String.format(
                                                Locale.getDefault(),
                                                "%.2f / %.1f L (%d cups)",
                                                report.todayLiters,
                                                report.goalLiters,
                                                report.todayCups,
                                            ),
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (todayGoalMet) statusColors.onGreenContainer else statusColors.onWaterContainer,
                                        )
                                    }
                                }
                            }

                            LinearProgressIndicator(
                                progress = { todayProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(99.dp)),
                                color = if (todayGoalMet) statusColors.green else statusColors.water,
                                trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.45f),
                            )

                            Text(
                                text = if (todayGoalMet) {
                                    stringResource(R.string.water_goal_completed)
                                } else {
                                    stringResource(R.string.water_remaining_format, report.remainingLiters, report.goalLiters)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = if (todayGoalMet) statusColors.onGreenContainer else statusColors.onWaterContainer,
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                FilledTonalIconButton(
                                    onClick = { onAdjustWater(-1L, todayKey) },
                                    modifier = Modifier.testTag("water_report_minus_cup"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Remove,
                                        contentDescription = stringResource(R.string.water_decrease_desc),
                                    )
                                }
                                FilledTonalButton(
                                    onClick = { onAdjustWater(1L, todayKey) },
                                    shape = RoundedCornerShape(99.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("water_report_add_cup"),
                                ) {
                                    Text(stringResource(R.string.water_add_cup))
                                }
                                Button(
                                    onClick = { onAdjustWater(2L, todayKey) },
                                    shape = RoundedCornerShape(99.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (todayGoalMet) statusColors.green else statusColors.water,
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("water_report_add_bottle"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LocalDrink,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.water_add_bottle))
                                }
                            }
                        }
                    }
                }

                // 7 Days / 14 Days / 30 Days Toggle
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            listOf(7 to "7 Days", 14 to "14 Days", 30 to "30 Days").forEach { (days, label) ->
                                val selected = selectedDaysWindow == days
                                Surface(
                                    onClick = { selectedDaysWindow = days },
                                    color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                        .testTag("water_window_$days"),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) MaterialTheme.colorScheme.onPrimary
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // KPI Summary Tiles (Red/Green status on Daily Avg)
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        WaterKpiTile(
                            label = stringResource(R.string.water_weekly_avg),
                            value = String.format(Locale.getDefault(), "%.2f L", report.avgLiters),
                            statusColor = if (report.isAvgOnTrack) statusColors.green else statusColors.red,
                            modifier = Modifier.weight(1f),
                        )
                        WaterKpiTile(
                            label = stringResource(R.string.water_days_met),
                            value = "${report.daysMetGoal}/${report.days.size}",
                            statusColor = if (report.daysMetGoal >= (report.days.size / 2).coerceAtLeast(1)) {
                                statusColors.green
                            } else {
                                statusColors.water
                            },
                            modifier = Modifier.weight(1f),
                        )
                        WaterKpiTile(
                            label = stringResource(R.string.water_total_logged),
                            value = String.format(Locale.getDefault(), "%.1f L", report.totalLiters),
                            statusColor = statusColors.water,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // Daily Hydration Bar Chart (Green when 2-3L goal reached, Red/Water when under)
                item {
                    WaterBarChartCard(
                        days = report.days,
                        goalLiters = report.goalLiters,
                    )
                }

                // Daily Water Log Breakdown List
                item {
                    Text(
                        text = stringResource(R.string.water_history_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }

                items(
                    items = report.days.reversed(),
                    key = { it.dateKey },
                ) { day ->
                    val badgeBg = when {
                        day.isGoalMet -> statusColors.greenContainer
                        day.isLogged -> statusColors.redContainer
                        else -> MaterialTheme.colorScheme.surfaceContainerHigh
                    }
                    val badgeFg = when {
                        day.isGoalMet -> statusColors.onGreenContainer
                        day.isLogged -> statusColors.onRedContainer
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    val statusLabel = when {
                        day.isGoalMet -> "Goal Met"
                        day.isLogged -> "Under Goal"
                        else -> "No log"
                    }

                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${day.dayLabel}, ${day.shortDate}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = String.format(
                                        Locale.getDefault(),
                                        "%.2f L / %.1f L (%d/%d cups)",
                                        day.liters,
                                        day.goalLiters,
                                        day.cups,
                                        day.goalCups,
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Surface(
                                    color = badgeBg,
                                    shape = RoundedCornerShape(99.dp),
                                ) {
                                    Text(
                                        text = statusLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = badgeFg,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                                IconButton(
                                    onClick = { onAdjustWater(1L, day.dateKey) },
                                    modifier = Modifier.testTag("water_day_add_${day.dateKey}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = stringResource(R.string.water_increase_desc),
                                        tint = statusColors.water,
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                    }
                }

                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun WaterKpiTile(
    label: String,
    value: String,
    statusColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = statusColor,
            )
        }
    }
}

@Composable
private fun WaterBarChartCard(
    days: List<WaterDaySummary>,
    goalLiters: Double,
) {
    val statusColors = LocalStatusColors.current
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    val emptyBarColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val maxLiters = (days.maxOfOrNull { it.liters } ?: goalLiters)
        .coerceAtLeast(goalLiters + 0.5)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Hydration Trend (Liters)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = String.format(Locale.getDefault(), "Target: %.1f L", goalLiters),
                    style = MaterialTheme.typography.labelSmall,
                    color = statusColors.green,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp),
            ) {
                val w = size.width
                val h = size.height
                val barSlot = w / days.size.coerceAtLeast(1)
                val barWidth = (barSlot * 0.58f).coerceAtMost(36f)

                // Goal dashed reference line
                val goalY = h * (1f - (goalLiters / maxLiters).toFloat().coerceIn(0f, 1f))
                drawLine(
                    color = statusColors.green.copy(alpha = 0.85f),
                    start = Offset(0f, goalY),
                    end = Offset(w, goalY),
                    strokeWidth = 2.5f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
                )

                // Baseline
                drawLine(
                    color = gridColor,
                    start = Offset(0f, h),
                    end = Offset(w, h),
                    strokeWidth = 2f,
                )

                days.forEachIndexed { idx, day ->
                    val ratio = (day.liters / maxLiters).toFloat().coerceIn(0f, 1f)
                    val barH = (h * ratio).coerceAtLeast(if (day.isLogged) 8f else 4f)
                    val left = idx * barSlot + (barSlot - barWidth) / 2f
                    val color = when {
                        day.isGoalMet -> statusColors.green
                        day.isLogged -> statusColors.red.copy(alpha = 0.85f)
                        else -> emptyBarColor
                    }
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(left, h - barH),
                        size = Size(barWidth, barH),
                        cornerRadius = CornerRadius(10f, 10f),
                    )
                }
            }

            if (days.size <= 7) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceAround,
                ) {
                    days.forEach { day ->
                        Text(
                            text = day.dayLabel.take(3),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = days.first().shortDate,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = days[days.size / 2].shortDate,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = days.last().shortDate,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
