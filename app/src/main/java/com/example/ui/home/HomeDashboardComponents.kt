package com.example.ui.home

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BreakfastDining
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DinnerDining
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LunchDining
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.decodeScaledMealBitmap
import com.example.data.DateKeyUtils
import com.example.data.MealCategory
import com.example.data.MealEntry
import com.example.ui.theme.LocalStatusColors
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun WeekStripCalendarHeader(
    days: List<DayStatusSummary>,
    selectedDateKey: String,
    onSelectDate: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val statusColors = LocalStatusColors.current

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        days.forEach { day ->
            val isSelected = day.dateKey == selectedDateKey
            val containerColor = when {
                day.isGreen -> statusColors.greenContainer
                day.isRed -> statusColors.redContainer
                isSelected -> MaterialTheme.colorScheme.primaryContainer
                else -> MaterialTheme.colorScheme.surfaceContainerLow
            }
            val textColor = when {
                day.isGreen -> statusColors.onGreenContainer
                day.isRed -> statusColors.onRedContainer
                isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
                day.isFuture -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                else -> MaterialTheme.colorScheme.onSurface
            }
            val dotColor = when {
                day.isGreen -> statusColors.green
                day.isRed -> statusColors.red
                else -> Color.Transparent
            }
            val borderColor = when {
                isSelected && day.isRed -> statusColors.red
                isSelected && day.isGreen -> statusColors.green
                isSelected -> MaterialTheme.colorScheme.primary
                day.isGreen -> statusColors.green.copy(alpha = 0.6f)
                day.isRed -> statusColors.red.copy(alpha = 0.6f)
                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = containerColor,
                shadowElevation = if (isSelected) 4.dp else 0.dp,
                border = BorderStroke(if (isSelected) 2.5.dp else 1.dp, borderColor),
                modifier = Modifier
                    .weight(1f)
                    .height(64.dp)
                    .clickable(enabled = !day.isFuture) { onSelectDate(day.dateKey) }
                    .testTag("week_strip_${day.dateKey}"),
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = day.dayOfWeekShort.take(3),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = textColor.copy(alpha = 0.85f),
                    )
                    Text(
                        text = day.dayOfMonth,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = textColor,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(dotColor),
                    )
                }
            }
        }
    }
}

@Composable
fun CaloriesAndNutrientsCard(
    uiState: CalorieHomeUiState,
    onEditGoals: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val statusColors = LocalStatusColors.current
    val intFormat = remember { NumberFormat.getIntegerInstance(Locale.getDefault()) }
    val targetProgress = (uiState.caloriesEaten.toFloat() / uiState.dailyGoal.coerceAtLeast(1L).toFloat())
        .coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "calorie_progress",
    )
    val headerBrush = if (uiState.isOverGoal) {
        Brush.linearGradient(colors = listOf(statusColors.red, statusColors.heroGradEnd))
    } else {
        Brush.linearGradient(colors = listOf(statusColors.heroGradStart, statusColors.heroGradEnd))
    }

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shadowElevation = 4.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Vibrant Electric Gradient Top Hero Band
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(headerBrush)
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = null,
                                tint = statusColors.popYellow,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Text(
                            text = stringResource(R.string.summary_calories_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                    }

                    Surface(
                        onClick = onEditGoals,
                        color = if (uiState.isOverGoal) Color.White else statusColors.greenContainer,
                        shape = RoundedCornerShape(99.dp),
                        modifier = Modifier.testTag("hero_status_pill"),
                    ) {
                        Text(
                            text = if (uiState.isOverGoal) {
                                stringResource(R.string.summary_over_budget)
                            } else {
                                stringResource(R.string.summary_under_budget)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (uiState.isOverGoal) statusColors.red else statusColors.onGreenContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        )
                    }
                }

                // Big Remaining / Over Hero Stat Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Column {
                        Text(
                            text = intFormat.format(
                                if (uiState.isOverGoal) uiState.overGoalCalories else uiState.remainingCalories
                            ),
                            style = MaterialTheme.typography.displayMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                        Text(
                            text = if (uiState.isOverGoal) "kcal over daily goal" else "kcal left today",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.88f),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = stringResource(R.string.summary_food_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.8f),
                            )
                            Text(
                                text = intFormat.format(uiState.caloriesEaten),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = stringResource(R.string.summary_goal_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.8f),
                            )
                            Text(
                                text = intFormat.format(uiState.dailyGoal),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White.copy(alpha = 0.92f),
                            )
                        }
                    }
                }

                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(99.dp)),
                    color = if (uiState.isOverGoal) statusColors.popYellow else statusColors.green,
                    trackColor = Color.White.copy(alpha = 0.25f),
                )
            }

            // Poppy Color-Coded Main Nutrients Grid
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.summary_nutrients_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PopNutrientTile(
                        label = stringResource(R.string.nutrient_protein),
                        eatenG = uiState.proteinEatenG,
                        goalG = uiState.proteinGoalG,
                        accent = statusColors.protein,
                        modifier = Modifier.weight(1f),
                    )
                    PopNutrientTile(
                        label = stringResource(R.string.nutrient_fat),
                        eatenG = uiState.fatEatenG,
                        goalG = uiState.fatGoalG,
                        accent = if (uiState.fatEatenG > uiState.fatGoalG) statusColors.red else statusColors.fat,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PopNutrientTile(
                        label = stringResource(R.string.nutrient_fiber),
                        eatenG = uiState.fiberEatenG,
                        goalG = uiState.fiberGoalG,
                        accent = statusColors.fiber,
                        modifier = Modifier.weight(1f),
                    )
                    PopNutrientTile(
                        label = stringResource(R.string.nutrient_carbs),
                        eatenG = uiState.carbsEatenG,
                        goalG = uiState.carbsGoalG,
                        accent = if (uiState.carbsEatenG > uiState.carbsGoalG) statusColors.red else statusColors.carbs,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun PopNutrientTile(
    label: String,
    eatenG: Long,
    goalG: Long,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val progress by animateFloatAsState(
        targetValue = (eatenG.toFloat() / goalG.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "nutrient_$label",
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = 0.11f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(accent),
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text(
                    text = "${eatenG}/${goalG}g",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                )
            }
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(99.dp)),
                color = accent,
                trackColor = accent.copy(alpha = 0.2f),
            )
        }
    }
}

@Composable
fun WaterTrackerQuickCard(
    waterCups: Long,
    waterGoalCups: Long,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    onOpenWaterReport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val statusColors = LocalStatusColors.current
    val liters = waterCups * 0.25
    val goalLiters = waterGoalCups * 0.25
    val remainingCups = (waterGoalCups - waterCups).coerceAtLeast(0L)
    val goalReached = waterCups >= waterGoalCups
    val progress by animateFloatAsState(
        targetValue = (waterCups.toFloat() / waterGoalCups.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "water_progress",
    )

    val containerBg = if (goalReached) statusColors.greenContainer else statusColors.waterContainer
    val contentFg = if (goalReached) statusColors.onGreenContainer else statusColors.onWaterContainer
    val accent = if (goalReached) statusColors.green else statusColors.water

    Surface(
        onClick = onOpenWaterReport,
        shape = RoundedCornerShape(24.dp),
        color = containerBg,
        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_water_card"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(accent),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WaterDrop,
                        contentDescription = null,
                        tint = Color.White,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = String.format(Locale.getDefault(), "Water: %.2f / %.1f L", liters, goalLiters),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = contentFg,
                    )
                    Text(
                        text = if (goalReached) {
                            stringResource(R.string.water_goal_completed)
                        } else {
                            "$waterCups Cups • $remainingCups Cups Left"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = contentFg.copy(alpha = 0.85f),
                    )
                }
                FilledTonalIconButton(
                    onClick = onDecrement,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                        contentColor = contentFg,
                    ),
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("home_water_minus"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = stringResource(R.string.water_decrease_desc),
                    )
                }
                FilledTonalIconButton(
                    onClick = onIncrement,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = accent,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("home_water_plus"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.water_increase_desc),
                    )
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(99.dp)),
                color = accent,
                trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.45f),
            )
        }
    }
}

@Composable
fun WeeklyReviewBannerCard(
    onViewWeeklyReport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val statusColors = LocalStatusColors.current
    val gradient = Brush.horizontalGradient(
        colors = listOf(statusColors.heroGradStart, statusColors.heroGradEnd)
    )

    Surface(
        onClick = onViewWeeklyReport,
        shape = RoundedCornerShape(24.dp),
        shadowElevation = 3.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_weekly_review_card"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(gradient)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    tint = Color.White,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.weekly_review_card_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                Text(
                    text = stringResource(R.string.weekly_review_card_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.9f),
                )
            }
            Button(
                onClick = onViewWeeklyReport,
                shape = RoundedCornerShape(99.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    contentColor = statusColors.heroGradStart,
                ),
                modifier = Modifier.testTag("home_weekly_review_button"),
            ) {
                Text(
                    text = stringResource(R.string.weekly_review_view_cta),
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MealCategorySectionCard(
    category: MealCategory,
    meals: List<MealEntry>,
    dailyGoal: Long,
    onAddMealToCategory: () -> Unit,
    onEditMeal: (MealEntry) -> Unit,
    onDeleteMeal: (MealEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    val statusColors = LocalStatusColors.current
    val sectionTitle = categoryDisplayName(category)
    val icon = when (category) {
        MealCategory.BREAKFAST -> Icons.Rounded.BreakfastDining
        MealCategory.LUNCH -> Icons.Rounded.LunchDining
        MealCategory.DINNER -> Icons.Rounded.DinnerDining
        MealCategory.SNACK -> Icons.Rounded.Cookie
    }
    val accentColor = when (category) {
        MealCategory.BREAKFAST -> statusColors.fat
        MealCategory.LUNCH -> statusColors.fiber
        MealCategory.DINNER -> statusColors.protein
        MealCategory.SNACK -> statusColors.carbs
    }

    val totalCal = meals.sumOf { it.calories }
    val totalPro = meals.sumOf { it.proteinG }
    val totalFat = meals.sumOf { it.fatG }
    val totalFiber = meals.sumOf { it.fiberG }
    val totalCarbs = meals.sumOf { it.carbsG }
    val pctOfGoal = ((totalCal * 100.0) / dailyGoal.coerceAtLeast(1L)).roundToInt()

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.25f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(accentColor.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Column {
                        Text(
                            text = sectionTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        if (meals.isNotEmpty()) {
                            Text(
                                text = "$totalCal kcal ($pctOfGoal%) • P ${totalPro}g • F ${totalFat}g • Fiber ${totalFiber}g • C ${totalCarbs}g",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                FilledTonalIconButton(
                    onClick = onAddMealToCategory,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = accentColor.copy(alpha = 0.16f),
                        contentColor = accentColor,
                    ),
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("section_add_${category.name.lowercase()}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.meal_add_to_section_desc, sectionTitle),
                    )
                }
            }

            if (meals.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                meals.forEachIndexed { idx, meal ->
                    var menuExpanded by remember { mutableStateOf(false) }
                    val timeLabel = DateKeyUtils.formatTimestampTime(meal.createdAt)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { onEditMeal(meal) },
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    if (timeLabel.isNotBlank()) {
                                        Text(
                                            text = timeLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        text = meal.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (!meal.portion.isNullOrBlank()) {
                                        Text(
                                            text = meal.portion,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    MacroMiniChip("Cal: ${meal.calories}", MaterialTheme.colorScheme.primary)
                                    MacroMiniChip("P: ${meal.proteinG}g", statusColors.protein)
                                    MacroMiniChip("F: ${meal.fatG}g", statusColors.fat)
                                    MacroMiniChip("Fiber: ${meal.fiberG}g", statusColors.fiber)
                                    MacroMiniChip("C: ${meal.carbsG}g", statusColors.carbs)
                                }
                            }
                            Box {
                                IconButton(
                                    onClick = { menuExpanded = true },
                                    modifier = Modifier.testTag("meal_menu_${meal.id}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MoreVert,
                                        contentDescription = stringResource(R.string.meal_edit_desc),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                DropdownMenu(
                                    expanded = menuExpanded,
                                    onDismissRequest = { menuExpanded = false },
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.meal_edit_desc)) },
                                        leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                        onClick = {
                                            menuExpanded = false
                                            onEditMeal(meal)
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.meal_delete_desc)) },
                                        leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null) },
                                        onClick = {
                                            menuExpanded = false
                                            onDeleteMeal(meal)
                                        },
                                    )
                                }
                            }
                        }
                        if (idx < meals.lastIndex) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MacroMiniChip(text: String, accent: Color) {
    Surface(
        color = accent.copy(alpha = 0.13f),
        shape = RoundedCornerShape(99.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = accent,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
fun BottomAiMealBar(
    aiCountingState: AiCountingState,
    onDismissError: () -> Unit,
    onSubmitMeal: (description: String, photo: Bitmap?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val statusColors = LocalStatusColors.current
    var textInput by remember { mutableStateOf("") }
    var photoUri by remember { mutableStateOf<Uri?>(null) }
    var photoBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            photoUri = uri
        }
    }

    LaunchedEffect(photoUri) {
        photoBitmap = photoUri?.let { decodeScaledMealBitmap(context, it) }
    }

    val isCounting = aiCountingState is AiCountingState.Counting
    val sendActive = !isCounting && (textInput.isNotBlank() || photoBitmap != null)
    val sendBrush = Brush.linearGradient(
        colors = listOf(statusColors.heroGradStart, statusColors.heroGradEnd)
    )

    fun submitNow() {
        val trimmed = textInput.trim()
        if (trimmed.isEmpty() && photoBitmap == null) return
        val capturedBitmap = photoBitmap
        onSubmitMeal(trimmed, capturedBitmap)
        textInput = ""
        photoUri = null
        photoBitmap = null
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        tonalElevation = 4.dp,
        shadowElevation = 10.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (aiCountingState is AiCountingState.Error) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.errorContainer)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (aiCountingState.isTimeout) stringResource(R.string.ai_error_timeout)
                        else aiCountingState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onDismissError) {
                        Text(stringResource(R.string.ai_dismiss_error))
                    }
                }
            }

            if (photoBitmap != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
                        .padding(8.dp),
                ) {
                    Image(
                        bitmap = photoBitmap!!.asImageBitmap(),
                        contentDescription = stringResource(R.string.ai_photo_attached_label),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp)),
                    )
                    Text(
                        text = stringResource(R.string.ai_photo_attached_label),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = {
                            photoUri = null
                            photoBitmap = null
                        },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.ai_remove_photo_desc),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = textInput,
                    onValueChange = {
                        textInput = it.take(160)
                        if (aiCountingState is AiCountingState.Error) onDismissError()
                    },
                    placeholder = {
                        Text(
                            text = if (isCounting) stringResource(R.string.ai_counting_progress)
                            else stringResource(R.string.ai_bar_placeholder),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    singleLine = true,
                    enabled = !isCounting,
                    shape = RoundedCornerShape(99.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { submitNow() }),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("bottom_ai_meal_input"),
                )

                FilledTonalIconButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !isCounting,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("bottom_ai_camera_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoCamera,
                        contentDescription = stringResource(R.string.ai_add_photo_desc),
                    )
                }

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            if (sendActive) sendBrush
                            else Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.surfaceContainerHigh,
                                    MaterialTheme.colorScheme.surfaceContainerHigh,
                                )
                            )
                        )
                        .clickable(enabled = sendActive) { submitNow() }
                        .testTag("bottom_ai_send_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isCounting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = stringResource(R.string.ai_count_log_cta),
                            tint = if (sendActive) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
