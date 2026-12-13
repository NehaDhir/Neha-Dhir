package com.example.ui.home

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.decodeScaledMealBitmap
import com.example.data.MealCategory
import com.example.data.MealEntry
import java.text.NumberFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditMealSheet(
    editingMeal: MealEntry?,
    defaultCategory: MealCategory?,
    aiCountingState: AiCountingState,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onDismissAiError: () -> Unit,
    onAutoCountAndSave: (description: String, preferredCategory: MealCategory?, mealPhoto: Bitmap?) -> Unit,
    onSaveWithoutRecount: (name: String, category: MealCategory) -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var description by remember(editingMeal) { mutableStateOf(editingMeal?.name ?: "") }
    var selectedCategory by remember(editingMeal, defaultCategory) {
        mutableStateOf(editingMeal?.resolvedCategory() ?: defaultCategory)
    }
    var selectedPhotoUri by remember(editingMeal) { mutableStateOf<Uri?>(null) }
    var decodedBitmap by remember(editingMeal) { mutableStateOf<Bitmap?>(null) }
    var photoDecodeError by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            selectedPhotoUri = uri
            photoDecodeError = false
            validationError = null
        }
    }

    LaunchedEffect(selectedPhotoUri) {
        val uri = selectedPhotoUri
        if (uri == null) {
            decodedBitmap = null
            photoDecodeError = false
        } else {
            val bitmap = decodeScaledMealBitmap(context, uri)
            decodedBitmap = bitmap
            photoDecodeError = bitmap == null
        }
    }

    val isBusy = isSaving || aiCountingState is AiCountingState.Counting
    val missingInputMsg = stringResource(R.string.ai_validation_input_required)
    val photoErrorMsg = stringResource(R.string.ai_error_photo_decode)
    val intFormat = remember { NumberFormat.getIntegerInstance(Locale.getDefault()) }

    ModalBottomSheet(
        onDismissRequest = { if (!isBusy) onDismiss() },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = stringResource(
                    if (editingMeal == null) R.string.sheet_add_meal_title else R.string.sheet_edit_meal_title
                ),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )

            Text(
                text = stringResource(R.string.ai_sheet_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (editingMeal != null) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(
                            R.string.ai_edit_current_kcal,
                            intFormat.format(editingMeal.calories),
                            editingMeal.proteinG,
                            editingMeal.fatG,
                            editingMeal.fiberG,
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                }
            }

            OutlinedTextField(
                value = description,
                onValueChange = {
                    description = it.take(180)
                    validationError = null
                    if (aiCountingState is AiCountingState.Error) onDismissAiError()
                },
                label = { Text(stringResource(R.string.ai_input_label)) },
                placeholder = { Text(stringResource(R.string.ai_input_placeholder)) },
                enabled = !isBusy,
                minLines = 2,
                maxLines = 4,
                isError = validationError != null,
                supportingText = validationError?.let { err -> { Text(err) } },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("meal_description_input"),
            )

            // Zero-permission Photo Picker attachment
            if (decodedBitmap != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Image(
                            bitmap = decodedBitmap!!.asImageBitmap(),
                            contentDescription = stringResource(R.string.ai_photo_attached_label),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(12.dp)),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.ai_photo_attached_label),
                                style = MaterialTheme.typography.titleSmall,
                            )
                            TextButton(
                                onClick = {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                enabled = !isBusy,
                            ) {
                                Text(stringResource(R.string.ai_change_photo_button))
                            }
                        }
                        IconButton(
                            onClick = { selectedPhotoUri = null },
                            enabled = !isBusy,
                            modifier = Modifier.testTag("sheet_remove_photo_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.ai_remove_photo_desc),
                            )
                        }
                    }
                }
            } else {
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("sheet_add_photo_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddPhotoAlternate,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.ai_add_photo_button))
                }
            }

            if (photoDecodeError) {
                Text(
                    text = photoErrorMsg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            // Meal Section Selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.field_category_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (editingMeal == null) {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null },
                            enabled = !isBusy,
                            label = { Text(stringResource(R.string.ai_category_auto)) },
                            modifier = Modifier.testTag("sheet_cat_auto"),
                        )
                    }
                    MealCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            enabled = !isBusy,
                            label = { Text(categoryDisplayName(cat)) },
                            modifier = Modifier.testTag("sheet_cat_${cat.name.lowercase()}"),
                        )
                    }
                }
            }

            if (aiCountingState is AiCountingState.Error) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (aiCountingState.isTimeout) stringResource(R.string.ai_error_timeout)
                        else aiCountingState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }

            // Primary Gemini Auto-Count CTA
            Button(
                onClick = {
                    val trimmed = description.trim()
                    if (trimmed.isEmpty() && decodedBitmap == null) {
                        validationError = missingInputMsg
                    } else {
                        onAutoCountAndSave(trimmed, selectedCategory, decodedBitmap)
                    }
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(99.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("sheet_count_log_button"),
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(stringResource(R.string.ai_counting_progress))
                } else {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(
                            if (editingMeal == null) R.string.ai_count_log_cta else R.string.ai_recount_update_cta
                        ),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            if (editingMeal != null) {
                OutlinedButton(
                    onClick = {
                        val trimmed = description.trim()
                        if (trimmed.isEmpty()) {
                            validationError = missingInputMsg
                        } else {
                            onSaveWithoutRecount(trimmed, selectedCategory ?: editingMeal.resolvedCategory())
                        }
                    },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(99.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("sheet_save_without_recount_button"),
                ) {
                    Text(stringResource(R.string.ai_keep_calories_cta))
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
fun categoryDisplayName(category: MealCategory): String = when (category) {
    MealCategory.BREAKFAST -> stringResource(R.string.category_breakfast)
    MealCategory.LUNCH -> stringResource(R.string.category_lunch)
    MealCategory.DINNER -> stringResource(R.string.category_dinner)
    MealCategory.SNACK -> stringResource(R.string.category_snack)
}
