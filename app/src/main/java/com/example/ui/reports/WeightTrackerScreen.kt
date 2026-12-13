package com.example.ui.reports

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DateKeyUtils
import com.example.data.GoalType
import com.example.data.WeightEntry
import com.example.ui.home.CalorieHomeUiState
import com.example.ui.theme.LocalStatusColors
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

private enum class WeightTimeRange(val daysBack: Int?, val labelRes: Int) {
    WEEK(7, R.string.weight_range_week),
    MONTH(30, R.string.weight_range_month),
    YEAR(365, R.string.weight_range_year),
    ALL(null, R.string.weight_range_all),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeightTrackerScreen(
    uiState: CalorieHomeUiState,
    onBack: () -> Unit,
    onLogWeight: (Double, String?) -> Unit,
    onUpdateTargetWeight: (Double) -> Unit,
    onDeleteEntry: (WeightEntry) -> Unit,
) {
    BackHandler { onBack() }

    var selectedRange by rememberSaveable { mutableStateOf(WeightTimeRange.MONTH) }
    var showLogWeightDialog by remember { mutableStateOf(false) }
    var showTargetWeightDialog by remember { mutableStateOf(false) }

    val filteredEntries = remember(uiState.weightEntries, selectedRange) {
        val days = selectedRange.daysBack
        if (days == null) {
            uiState.weightEntries
        } else {
            val cutoff = DateKeyUtils.daysAgoKey(days)
            uiState.weightEntries.filter { it.dateKey >= cutoff }
        }
    }

    val chartPoints = remember(filteredEntries, uiState.currentWeightKg) {
        if (filteredEntries.isNotEmpty()) {
            filteredEntries.reversed()
        } else {
            listOf(
                WeightEntry(
                    id = "current_fallback",
                    weightKg = uiState.currentWeightKg,
                    dateKey = DateKeyUtils.todayKey(),
                )
            )
        }
    }

    val goalType = uiState.userProfile?.resolvedGoalType() ?: GoalType.LOSE
    val statusColors = LocalStatusColors.current

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.weight_tracker_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("weight_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.nav_back_desc),
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showLogWeightDialog = true },
                        modifier = Modifier.testTag("weight_add_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.weight_add_entry_desc),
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
                // Current Weight & Target Weight Side-by-Side Cards (matching screenshot)
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        WeightMetricCard(
                            label = stringResource(R.string.weight_current_label),
                            weightKg = uiState.currentWeightKg,
                            subtitle = if (uiState.weightEntries.size >= 2) {
                                val delta = uiState.weightEntries.first().weightKg - uiState.weightEntries.last().weightKg
                                val sign = if (delta >= 0) "+" else ""
                                String.format(Locale.getDefault(), "%s%.1f kg overall", sign, delta)
                            } else {
                                "Tap to log"
                            },
                            onClick = { showLogWeightDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("weight_current_card"),
                        )
                        WeightMetricCard(
                            label = stringResource(R.string.weight_target_label),
                            weightKg = uiState.targetWeightKg,
                            subtitle = String.format(
                                Locale.getDefault(),
                                "%.1f kg to goal",
                                abs(uiState.currentWeightKg - uiState.targetWeightKg),
                            ),
                            onClick = { showTargetWeightDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("weight_target_card"),
                        )
                    }
                }

                // 4-Segment Filter Bar: Week | Month | Year | All time
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            WeightTimeRange.entries.forEach { range ->
                                val isSelected = range == selectedRange
                                Surface(
                                    onClick = { selectedRange = range },
                                    color = if (isSelected) MaterialTheme.colorScheme.primary
                                    else Color.Transparent,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .testTag("weight_range_${range.name.lowercase()}"),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = stringResource(range.labelRes),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Weight Trend Line Chart Card
                item {
                    WeightTrendChartCard(
                        points = chartPoints,
                        targetWeightKg = uiState.targetWeightKg,
                    )
                }

                // Entries Header
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.weight_entries_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "${filteredEntries.size} entries",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (filteredEntries.isEmpty()) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = stringResource(R.string.weight_empty_entries),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(20.dp),
                            )
                        }
                    }
                } else {
                    itemsIndexed(
                        items = filteredEntries,
                        key = { _, item -> item.id.ifBlank { item.dateKey + item.weightKg } },
                    ) { index, entry ->
                        val prevEntry = filteredEntries.getOrNull(index + 1)
                        val delta = if (prevEntry != null) entry.weightKg - prevEntry.weightKg else null
                        val isPositiveProgress = when {
                            delta == null || abs(delta) < 0.05 -> null
                            goalType == GoalType.GAIN -> delta > 0
                            else -> delta < 0
                        }
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = formatWeightLabel(entry.weightKg),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        if (delta != null && abs(delta) >= 0.05) {
                                            val sign = if (delta > 0) "+" else ""
                                            val badgeBg = when (isPositiveProgress) {
                                                true -> statusColors.greenContainer
                                                false -> statusColors.redContainer
                                                null -> MaterialTheme.colorScheme.surfaceContainerHigh
                                            }
                                            val badgeFg = when (isPositiveProgress) {
                                                true -> statusColors.onGreenContainer
                                                false -> statusColors.onRedContainer
                                                null -> MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                            Surface(
                                                color = badgeBg,
                                                shape = RoundedCornerShape(99.dp),
                                            ) {
                                                Text(
                                                    text = String.format(Locale.getDefault(), "%s%.1f kg", sign, delta),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = badgeFg,
                                                    fontWeight = FontWeight.SemiBold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = DateKeyUtils.formatFullDateTime(entry.createdAt, entry.dateKey),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (!entry.note.isNullOrBlank()) {
                                        Text(
                                            text = entry.note,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onDeleteEntry(entry) },
                                    modifier = Modifier.testTag("weight_delete_${entry.id}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.weight_delete_desc),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                            )
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }
    }

    if (showLogWeightDialog) {
        WeightInputDialog(
            title = stringResource(R.string.weight_dialog_log_title),
            initialWeightKg = uiState.currentWeightKg,
            showNoteField = true,
            onDismiss = { showLogWeightDialog = false },
            onConfirm = { weight, note ->
                showLogWeightDialog = false
                onLogWeight(weight, note)
            },
        )
    }

    if (showTargetWeightDialog) {
        WeightInputDialog(
            title = stringResource(R.string.weight_dialog_target_title),
            initialWeightKg = uiState.targetWeightKg,
            showNoteField = false,
            onDismiss = { showTargetWeightDialog = false },
            onConfirm = { target, _ ->
                showTargetWeightDialog = false
                onUpdateTargetWeight(target)
            },
        )
    }
}

@Composable
private fun WeightMetricCard(
    label: String,
    weightKg: Double,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shadowElevation = 2.dp,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
        modifier = modifier.clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                )
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(15.dp),
                )
            }
            Text(
                text = formatWeightLabel(weightKg),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.secondary,
            )
        }
    }
}

@Composable
private fun WeightTrendChartCard(
    points: List<WeightEntry>,
    targetWeightKg: Double,
) {
    val statusColors = LocalStatusColors.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
    val surfaceBg = MaterialTheme.colorScheme.surfaceContainerLow

    val allValues = points.map { it.weightKg } + targetWeightKg
    val minRaw = allValues.minOrNull() ?: 60.0
    val maxRaw = allValues.maxOrNull() ?: 90.0
    val yMin = floor(minRaw - 2.0)
    val yMax = ceil(maxRaw + 2.0).coerceAtLeast(yMin + 4.0)
    val yTicks = List(5) { idx -> yMax - ((yMax - yMin) * idx / 4.0) }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = surfaceBg,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Weight Trend",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Goal: ${formatWeightLabel(targetWeightKg)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = statusColors.green,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier
                        .height(190.dp)
                        .padding(end = 8.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    yTicks.forEach { tick ->
                        Text(
                            text = "${tick.toInt()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .height(190.dp),
                ) {
                    val w = size.width
                    val h = size.height
                    val padY = 12f
                    val chartH = (h - padY * 2).coerceAtLeast(1f)
                    val span = (yMax - yMin).coerceAtLeast(1.0)

                    fun yFor(weight: Double): Float {
                        val norm = ((weight - yMin) / span).toFloat().coerceIn(0f, 1f)
                        return padY + chartH * (1f - norm)
                    }

                    // Horizontal grid lines
                    for (i in 0..4) {
                        val y = padY + (chartH * i / 4f)
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1.5f,
                        )
                    }

                    // Target weight dashed green line
                    val targetY = yFor(targetWeightKg)
                    drawLine(
                        color = statusColors.green.copy(alpha = 0.75f),
                        start = Offset(0f, targetY),
                        end = Offset(w, targetY),
                        strokeWidth = 2.5f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f)),
                    )

                    // Data points & line
                    val offsets = points.mapIndexed { idx, entry ->
                        val x = if (points.size == 1) w * 0.15f
                        else (w * 0.06f) + (w * 0.88f) * (idx.toFloat() / (points.size - 1).toFloat())
                        Offset(x, yFor(entry.weightKg))
                    }

                    if (offsets.size >= 2) {
                        val path = Path().apply {
                            moveTo(offsets.first().x, offsets.first().y)
                            for (i in 1 until offsets.size) {
                                lineTo(offsets[i].x, offsets[i].y)
                            }
                        }
                        drawPath(
                            path = path,
                            color = primaryColor,
                            style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                        )
                    }

                    offsets.forEach { pt ->
                        drawCircle(color = primaryColor, radius = 9f, center = pt)
                        drawCircle(color = surfaceBg, radius = 4f, center = pt)
                    }
                }
            }

            // X-axis date labels
            if (points.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 32.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    val labels = when {
                        points.size == 1 -> listOf(DateKeyUtils.formatMonthDay(points.first().dateKey))
                        points.size == 2 -> listOf(
                            DateKeyUtils.formatMonthDay(points.first().dateKey),
                            DateKeyUtils.formatMonthDay(points.last().dateKey),
                        )
                        else -> listOf(
                            DateKeyUtils.formatMonthDay(points.first().dateKey),
                            DateKeyUtils.formatMonthDay(points[points.size / 2].dateKey),
                            DateKeyUtils.formatMonthDay(points.last().dateKey),
                        )
                    }
                    labels.forEach { lbl ->
                        Text(
                            text = lbl,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeightInputDialog(
    title: String,
    initialWeightKg: Double,
    showNoteField: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Double, String?) -> Unit,
) {
    var weightText by remember {
        mutableStateOf(
            if (initialWeightKg % 1.0 == 0.0) initialWeightKg.toInt().toString()
            else String.format(Locale.US, "%.1f", initialWeightKg)
        )
    }
    var noteText by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    val rangeError = stringResource(R.string.weight_validation_range)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = weightText,
                    onValueChange = {
                        weightText = it.filter { ch -> ch.isDigit() || ch == '.' }.take(6)
                        errorText = null
                    },
                    label = { Text(stringResource(R.string.weight_field_kg)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = errorText != null,
                    supportingText = errorText?.let { err -> { Text(err) } },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("weight_dialog_input"),
                )
                if (showNoteField) {
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it.take(140) },
                        label = { Text(stringResource(R.string.weight_field_note)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = weightText.toDoubleOrNull()
                    if (parsed == null || parsed !in 25.0..350.0) {
                        errorText = rangeError
                    } else {
                        onConfirm(parsed, noteText.ifBlank { null })
                    }
                },
                modifier = Modifier.testTag("weight_dialog_save"),
            ) {
                Text(stringResource(R.string.weight_save_cta))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

fun formatWeightLabel(weightKg: Double): String {
    return if (abs(weightKg - weightKg.toInt().toDouble()) < 0.05) {
        "${weightKg.toInt()} kg"
    } else {
        String.format(Locale.getDefault(), "%.1f kg", weightKg)
    }
}
