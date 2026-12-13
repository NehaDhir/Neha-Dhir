package com.example.ui.calendar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.DateKeyUtils
import com.example.ui.home.CalorieHomeUiState
import com.example.ui.reports.formatWeightLabel
import com.example.ui.theme.LocalStatusColors
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthlyCalendarSheet(
    uiState: CalorieHomeUiState,
    onSelectDate: (String) -> Unit,
    onEnsureMonthRange: (String) -> Unit,
    onOpenWeightTracker: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val initialYm = remember(uiState.selectedDateKey) {
        DateKeyUtils.currentYearMonth(uiState.selectedDateKey)
    }
    var displayYear by remember { mutableIntStateOf(initialYm.first) }
    var displayMonth by remember { mutableIntStateOf(initialYm.second) }

    val weeks = remember(displayYear, displayMonth) {
        DateKeyUtils.monthCalendarWeeks(displayYear, displayMonth)
    }
    val todayYm = remember { DateKeyUtils.currentYearMonth(DateKeyUtils.todayKey()) }
    val canGoNextMonth = displayYear < todayYm.first || (displayYear == todayYm.first && displayMonth < todayYm.second)

    LaunchedEffect(displayYear, displayMonth) {
        weeks.firstOrNull()?.firstOrNull()?.dateKey?.let { onEnsureMonthRange(it) }
    }

    val statusColors = LocalStatusColors.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Month Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = DateKeyUtils.formatMonthYear(displayYear, displayMonth),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(
                        onClick = {
                            if (displayMonth == 0) {
                                displayYear -= 1
                                displayMonth = 11
                            } else {
                                displayMonth -= 1
                            }
                        },
                        modifier = Modifier.testTag("calendar_prev_month"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = stringResource(R.string.calendar_prev_month_desc),
                        )
                    }
                    IconButton(
                        onClick = {
                            if (canGoNextMonth) {
                                if (displayMonth == 11) {
                                    displayYear += 1
                                    displayMonth = 0
                                } else {
                                    displayMonth += 1
                                }
                            }
                        },
                        enabled = canGoNextMonth,
                        modifier = Modifier.testTag("calendar_next_month"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = stringResource(R.string.calendar_next_month_desc),
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("calendar_close_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.calendar_close_desc),
                    )
                }
            }

            // Weekday Header (S M T W T F S)
            Row(modifier = Modifier.fillMaxWidth()) {
                listOf("S", "M", "T", "W", "T", "F", "S").forEach { dayLetter ->
                    Text(
                        text = dayLetter,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Month Weeks Grid with Red/Green Daily Remaining & Weekly Averages
            weeks.forEach { weekRow ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        weekRow.forEach { cell ->
                            val meals = uiState.allMealsByDate[cell.dateKey].orEmpty()
                            val eaten = meals.sumOf { it.calories }
                            val hasLogs = meals.isNotEmpty()
                            val remaining = uiState.dailyGoal - eaten
                            val isSelected = cell.dateKey == uiState.selectedDateKey
                            val isFuture = DateKeyUtils.isFuture(cell.dateKey)

                            val cellBg = when {
                                !hasLogs -> MaterialTheme.colorScheme.surfaceContainerLow
                                remaining >= 0 -> statusColors.greenContainer
                                else -> statusColors.redContainer
                            }
                            val numColor = when {
                                !cell.inCurrentMonth -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                hasLogs && remaining >= 0 -> statusColors.onGreenContainer
                                hasLogs -> statusColors.onRedContainer
                                else -> MaterialTheme.colorScheme.onSurface
                            }
                            val deltaColor = when {
                                !hasLogs -> Color.Transparent
                                remaining >= 0 -> statusColors.green
                                else -> statusColors.red
                            }

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = cellBg,
                                border = if (isSelected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .clickable(enabled = !isFuture) {
                                        onSelectDate(cell.dateKey)
                                        onDismiss()
                                    }
                                    .testTag("calendar_day_${cell.dateKey}"),
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 4.dp, horizontal = 2.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Text(
                                        text = cell.dayOfMonth.toString(),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = numColor,
                                    )
                                    if (hasLogs) {
                                        Text(
                                            text = if (remaining >= 0) "+$remaining" else "$remaining",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = deltaColor,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Weekly average remaining line (matching screenshot)
                    val trackedRemaining = weekRow.mapNotNull { cell ->
                        val meals = uiState.allMealsByDate[cell.dateKey]
                        if (meals.isNullOrEmpty()) null else (uiState.dailyGoal - meals.sumOf { it.calories })
                    }
                    if (trackedRemaining.isNotEmpty()) {
                        val avgRem = (trackedRemaining.sum().toDouble() / trackedRemaining.size.toDouble()).roundToLong()
                        val avgText = if (avgRem >= 0) "+$avgRem kcal/day" else "$avgRem kcal/day"
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            Text(
                                text = "${stringResource(R.string.calendar_avg_remaining)}: ",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = avgText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (avgRem >= 0) statusColors.green else statusColors.red,
                            )
                        }
                    }
                }
            }

            // Legend Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LegendPill(
                    color = statusColors.greenContainer,
                    textColor = statusColors.onGreenContainer,
                    label = stringResource(R.string.calendar_under_goal_legend),
                )
                LegendPill(
                    color = statusColors.redContainer,
                    textColor = statusColors.onRedContainer,
                    label = stringResource(R.string.calendar_over_goal_legend),
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            // Weight Progress Summary Card (matching screenshot bottom section)
            val startWeight = uiState.weightEntries.lastOrNull()?.weightKg ?: uiState.currentWeightKg
            val currentWeight = uiState.currentWeightKg
            val targetWeight = uiState.targetWeightKg
            val totalDistance = abs(startWeight - targetWeight).coerceAtLeast(0.5)
            val covered = abs(startWeight - currentWeight).coerceAtMost(totalDistance)
            val weightProgress = (covered / totalDistance).toFloat().coerceIn(0f, 1f)

            Surface(
                shape = RoundedCornerShape(20.dp),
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
                        Column {
                            Text(
                                text = stringResource(R.string.weight_current_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = formatWeightLabel(currentWeight),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = stringResource(R.string.weight_target_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = formatWeightLabel(targetWeight),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = statusColors.green,
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { weightProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(99.dp)),
                        color = statusColors.green,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Start: ${formatWeightLabel(startWeight)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = String.format(
                                Locale.getDefault(),
                                "%.1f kg remaining",
                                abs(currentWeight - targetWeight),
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    FilledTonalButton(
                        onClick = {
                            onDismiss()
                            onOpenWeightTracker()
                        },
                        shape = RoundedCornerShape(99.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("calendar_open_weight_tracker"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MonitorWeight,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.calendar_open_weight_tracker))
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun LegendPill(
    color: Color,
    textColor: Color,
    label: String,
) {
    Surface(
        color = color,
        shape = RoundedCornerShape(99.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}
