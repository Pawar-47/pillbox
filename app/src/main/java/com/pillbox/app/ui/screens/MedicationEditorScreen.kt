package com.pillbox.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.pillbox.app.domain.ScheduleEngine
import com.pillbox.app.domain.model.MedForm
import com.pillbox.app.domain.model.ScheduleType
import com.pillbox.app.domain.model.formatNumber
import com.pillbox.app.domain.model.formatQuantityWithUnit
import com.pillbox.app.domain.model.pluralizeUnit
import com.pillbox.app.ui.components.AppSwitch
import com.pillbox.app.ui.components.FormGlyph
import com.pillbox.app.ui.components.LabeledField
import com.pillbox.app.ui.components.OptionRow
import com.pillbox.app.ui.components.PillboxCard
import com.pillbox.app.ui.components.PillboxTopBar
import com.pillbox.app.ui.components.PrimaryButton
import com.pillbox.app.ui.components.ScheduleFormFields
import com.pillbox.app.ui.theme.PillboxDesign
import com.pillbox.app.ui.theme.PillboxShapes
import com.pillbox.app.ui.theme.SystemBarsIcons
import com.pillbox.app.ui.viewmodel.EDITOR_STEP_LABELS
import com.pillbox.app.ui.viewmodel.EditorFormState
import com.pillbox.app.ui.viewmodel.InstructionPreset
import com.pillbox.app.ui.viewmodel.MedicationEditorViewModel
import com.pillbox.app.ui.viewmodel.buildScheduleSpec
import com.pillbox.app.util.WEEKDAY_MASK_MON_FRI
import com.pillbox.app.util.formatDateLong
import java.time.LocalDate

/**
 * Progressive six-step medication setup:
 * 1 Medicine · 2 Prescribed dose · 3 Food instructions · 4 Schedule · 5 Inventory · 6 Review.
 *
 * The first step keeps the look of the mock-up (medicine name, form chips, strength and unit),
 * while each following step separates a single concern so nothing feels like a twenty-field form.
 */
@Composable
fun MedicationEditorScreen(
    onExit: () -> Unit,
    onFinished: (medId: Long, wasEdit: Boolean) -> Unit,
    viewModel: MedicationEditorViewModel = hiltViewModel()
) {
    val colors = PillboxDesign.colors
    val state by viewModel.state.collectAsState()
    val scrollState = rememberScrollState()
    SystemBarsIcons(darkIcons = !colors.isDark)

    LaunchedEffect(state.finished) {
        if (state.finished) onFinished(state.savedMedId, state.isEdit)
    }
    LaunchedEffect(state.step) {
        scrollState.scrollTo(0)
    }
    BackHandler {
        if (!viewModel.back()) onExit()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        PillboxTopBar(
            title = if (state.isEdit) "Edit Medication" else "Add Medication",
            onBack = { if (!viewModel.back()) onExit() }
        )
        EditorStepper(
            currentStep = state.step,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
        )

        if (state.loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.primary)
            }
            return@Column
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(10.dp))
            when (state.step) {
                0 -> BasicInfoStep(state = state, viewModel = viewModel)
                1 -> PrescribedDoseStep(state = state, viewModel = viewModel)
                2 -> InstructionsStep(state = state, viewModel = viewModel)
                3 -> ScheduleStep(state = state, viewModel = viewModel)
                4 -> InventoryStep(state = state, viewModel = viewModel)
                else -> ReviewStep(state = state)
            }
            if (state.stepError != null && state.step != 3) {
                Spacer(Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(PillboxShapes.inner)
                        .background(colors.errorContainer)
                        .padding(12.dp)
                ) {
                    Text(
                        text = state.stepError.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                        color = colors.error
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
        }

        Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            PrimaryButton(
                text = when {
                    state.step < EDITOR_STEP_LABELS.lastIndex -> "Next"
                    state.isEdit -> "Save changes"
                    else -> "Add medication"
                },
                onClick = {
                    if (state.step < EDITOR_STEP_LABELS.lastIndex) viewModel.next() else viewModel.save()
                },
                loading = state.saving
            )
        }
    }
}

@Composable
private fun EditorStepper(currentStep: Int, modifier: Modifier = Modifier) {
    val colors = PillboxDesign.colors
    // The wizard keeps six focused steps, grouped into the three reference stages:
    // 1 Medicine (basic info, dose, food) · 2 Schedule (schedule, stock) · 3 Review.
    val stages = listOf("Medicine", "Schedule", "Review")
    val currentStage = when {
        currentStep <= 2 -> 0
        currentStep <= 4 -> 1
        else -> 2
    }
    val circleSize = 28.dp
    Box(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(circleSize)
        ) {
            val count = stages.size
            val columnWidth = size.width / count
            val y = size.height / 2f
            for (i in 0 until count - 1) {
                val startX = columnWidth * (i + 0.5f) + circleSize.toPx() * 0.72f
                val endX = columnWidth * (i + 1.5f) - circleSize.toPx() * 0.72f
                drawLine(
                    color = if (i < currentStage) colors.primary.copy(alpha = 0.55f) else colors.outline,
                    start = Offset(startX, y),
                    end = Offset(endX, y),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            stages.forEachIndexed { index, label ->
                val completed = index < currentStage
                val current = index == currentStage
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(circleSize)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .background(
                                when {
                                    current -> colors.primary
                                    completed -> colors.surfaceMintStrong
                                    else -> colors.surfaceAlt
                                }
                            )
                            .then(
                                if (!current && !completed) {
                                    Modifier.border(1.dp, colors.outline, androidx.compose.foundation.shape.CircleShape)
                                } else Modifier
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (completed) {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = "Completed",
                                tint = colors.primary,
                                modifier = Modifier.size(15.dp)
                            )
                        } else {
                            Text(
                                text = "${index + 1}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp
                                ),
                                color = if (current) colors.onPrimary else colors.textSecondary
                            )
                        }
                    }
                    Spacer(Modifier.height(7.dp))
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.5.sp
                        ),
                        color = when {
                            current -> colors.primary
                            completed -> colors.textSecondary
                            else -> colors.textPrimary
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun StepHeading(title: String, subtitle: String) {
    val colors = PillboxDesign.colors
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = 18.sp),
            color = colors.textPrimary
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 18.sp),
            color = colors.textSecondary
        )
    }
}

@Composable
private fun BasicInfoStep(state: EditorFormState, viewModel: MedicationEditorViewModel) {
    val colors = PillboxDesign.colors
    var unitMenuOpen by remember { mutableStateOf(false) }
    var showBrand by remember { mutableStateOf(state.brand.isNotBlank()) }
    val strengthUnits = listOf("mg", "mcg", "g", "ml", "IU", "%", "units")
    Column {
        LabeledField(
            label = "Medicine Name",
            value = state.name,
            onValueChange = viewModel::setName,
            placeholder = "Metformin",
            supportingText = if (state.stepError != null && state.name.trim().isEmpty()) state.stepError else null
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Form",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = colors.textPrimary
        )
        Spacer(Modifier.height(8.dp))
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 2.dp)
        ) {
            items(MedForm.entries, key = { it.name }) { form ->
                FormOption(form = form, selected = state.form == form) { viewModel.setForm(form) }
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            LabeledField(
                label = "Strength",
                value = state.strength,
                onValueChange = viewModel::setStrength,
                placeholder = "500",
                keyboardType = KeyboardType.Decimal,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.width(96.dp)) {
                Text(
                    text = "Unit",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textPrimary
                )
                Spacer(Modifier.height(6.dp))
                Box {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .clip(PillboxShapes.field)
                            .background(colors.surface)
                            .border(1.dp, colors.outline, PillboxShapes.field)
                            .clickable(role = Role.Button) { unitMenuOpen = true }
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = state.strengthUnit.ifBlank { "Unit" },
                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, color = colors.textPrimary),
                            modifier = Modifier.weight(1f)
                        )
                        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Choose strength unit", tint = colors.textSecondary, modifier = Modifier.size(20.dp))
                    }
                    DropdownMenu(expanded = unitMenuOpen, onDismissRequest = { unitMenuOpen = false }) {
                        strengthUnits.forEach { unit ->
                            DropdownMenuItem(
                                text = { Text(unit) },
                                onClick = { viewModel.setStrengthUnit(unit); unitMenuOpen = false }
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Strength is the amount printed on each tablet, capsule or measure. Leave it blank if none is printed (for example, eye drops).",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 17.sp),
            color = colors.textSecondary
        )
        Spacer(Modifier.height(10.dp))
        if (showBrand) {
            LabeledField(
                label = "Brand (optional)",
                value = state.brand,
                onValueChange = viewModel::setBrand,
                placeholder = "Glucophage"
            )
        } else {
            Text(
                text = "+ Add brand (optional)",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium, fontSize = 12.5.sp),
                color = colors.primary,
                modifier = Modifier
                    .clip(PillboxShapes.inner)
                    .clickable(role = Role.Button) { showBrand = true }
                    .padding(horizontal = 4.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun FormOption(form: MedForm, selected: Boolean, onClick: () -> Unit) {
    val colors = PillboxDesign.colors
    if (selected) {
        Column(
            modifier = Modifier
                .width(54.dp)
                .height(78.dp)
                .clip(PillboxShapes.optionCard)
                .background(colors.primary)
                .clickable(role = Role.RadioButton, onClick = onClick)
                .padding(vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            FormGlyph(form = form, tint = colors.onPrimary, size = 23.dp)
            Spacer(Modifier.height(6.dp))
            Text(
                text = form.chipLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 9.5.sp),
                color = colors.onPrimary,
                maxLines = 1,
                textAlign = TextAlign.Center
            )
        }
    } else {
        Column(
            modifier = Modifier
                .width(54.dp)
                .height(78.dp)
                .clip(PillboxShapes.optionCard)
                .clickable(role = Role.RadioButton, onClick = onClick)
                .padding(vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(PillboxShapes.iconBox)
                    .background(colors.surfaceAlt),
                contentAlignment = Alignment.Center
            ) {
                FormGlyph(form = form, tint = colors.textSecondary, size = 21.dp)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = form.chipLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium, fontSize = 9.5.sp),
                color = colors.textSecondary,
                maxLines = 1,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun PrescribedDoseStep(state: EditorFormState, viewModel: MedicationEditorViewModel) {
    val colors = PillboxDesign.colors
    Column {
        StepHeading(
            title = "Prescribed dose",
            subtitle = "Tell Pillbox how much is taken each time. This is different from the strength printed on the pack."
        )
        Spacer(Modifier.height(16.dp))
        LabeledField(
            label = "Amount each time",
            value = state.doseAmount,
            onValueChange = viewModel::setDoseAmount,
            placeholder = "e.g. 1 or 0.5",
            keyboardType = KeyboardType.Decimal,
            supportingText = "For half a tablet, enter 0.5."
        )
        Spacer(Modifier.height(14.dp))
        LabeledField(
            label = "Dose unit",
            value = state.doseUnit,
            onValueChange = viewModel::setDoseUnit,
            placeholder = "tablet, capsule, ml, drop, puff…",
            supportingText = "Use the unit you count stock in. Inventory is reduced by this amount whenever a dose is marked taken."
        )
        Spacer(Modifier.height(16.dp))
        val amount = state.doseAmount.trim().toDoubleOrNull()
        val unit = state.doseUnit.trim().ifBlank { "unit" }
        PillboxCard(containerColor = colors.surfaceMint, borderColor = colors.surfaceMintStrong) {
            Text(
                "Example on this medicine",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = colors.primary
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (amount != null && amount > 0.0) {
                    val strength = state.strength.trim().toDoubleOrNull()?.takeIf { it > 0.0 }
                    val strengthPart = if (strength != null) "Strength ${formatNumber(strength)} ${state.strengthUnit} per ${pluralizeUnit(1.0, unit)}. " else ""
                    "${strengthPart}Each confirmed dose records ${formatNumber(amount)} ${pluralizeUnit(amount, unit)} and reduces tracked stock by the same amount. Skipped or missed doses never reduce stock."
                } else {
                    "Enter a dose amount to see how stock will be reduced."
                },
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 18.sp),
                color = colors.textPrimary
            )
        }
    }
}

@Composable
private fun InstructionsStep(state: EditorFormState, viewModel: MedicationEditorViewModel) {
    val colors = PillboxDesign.colors
    Column {
        StepHeading(
            title = "Food instructions",
            subtitle = "Optional and always entered by you from the prescription label. Pillbox never guesses meal instructions."
        )
        Spacer(Modifier.height(14.dp))
        PillboxCard(
            shape = PillboxShapes.cardSmall,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
        ) {
            InstructionPreset.entries.forEachIndexed { index, preset ->
                OptionRow(
                    title = preset.label,
                    selected = state.instructionPreset == preset,
                    onClick = { viewModel.setInstructionPreset(preset) }
                )
                if (index < InstructionPreset.entries.lastIndex) {
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 8.dp), color = colors.divider)
                }
            }
        }
        if (state.instructionPreset == InstructionPreset.CUSTOM) {
            Spacer(Modifier.height(14.dp))
            LabeledField(
                label = "Custom instruction",
                value = state.customInstruction,
                onValueChange = viewModel::setCustomInstruction,
                placeholder = "e.g. With breakfast",
                supportingText = "Keep it short and clear; it appears on reminders and the medicine page."
            )
        }
        Spacer(Modifier.height(14.dp))
        val preview = when (state.instructionPreset) {
            InstructionPreset.NONE -> "No instruction will be shown."
            InstructionPreset.BEFORE -> "Reminders will show: Before food"
            InstructionPreset.WITH -> "Reminders will show: With food"
            InstructionPreset.AFTER -> "Reminders will show: After food"
            InstructionPreset.CUSTOM -> "Reminders will show: ${state.customInstruction.trim().ifBlank { "your custom instruction" }}"
        }
        Text(
            text = preview,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
            color = colors.textSecondary
        )
    }
}

@Composable
private fun ScheduleStep(state: EditorFormState, viewModel: MedicationEditorViewModel) {
    Column {
        StepHeading(
            title = "Schedule",
            subtitle = "Choose how often this medicine is taken, then set the time or times. Changes only affect future doses."
        )
        Spacer(Modifier.height(14.dp))
        ScheduleFormFields(
            form = state.schedule,
            onScheduleChange = viewModel::updateSchedule,
            error = state.stepError
        )
    }
}

@Composable
private fun InventoryStep(state: EditorFormState, viewModel: MedicationEditorViewModel) {
    val colors = PillboxDesign.colors
    val unit = state.doseUnit.trim().ifBlank { "unit" }
    val unitPlural = pluralizeUnit(2.0, unit)
    Column {
        StepHeading(
            title = "Inventory",
            subtitle = "Track how much is left so Pillbox can show days remaining and warn you before a medicine runs out. This step is optional."
        )
        Spacer(Modifier.height(14.dp))
        PillboxCard(
            shape = PillboxShapes.optionCard,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Track stock for this medicine",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary
                    )
                    Text(
                        "You can still add, correct or discard stock later.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
                AppSwitch(checked = state.trackStock, onCheckedChange = viewModel::setTrackStock)
            }
        }
        if (state.trackStock) {
            Spacer(Modifier.height(14.dp))
            if (state.isEdit && state.existingTracked) {
                val existing = state.existingQuantity ?: 0.0
                val existingUnit = state.existingUnit.ifBlank { unit }
                PillboxCard(containerColor = colors.surfaceMint, borderColor = colors.surfaceMintStrong) {
                    Text(
                        "Current stock is kept",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${formatQuantityWithUnit(existing, existingUnit)} on hand. To keep the inventory history trustworthy, change the quantity with Add stock, Correct or Discard on the medicine page or Inventory screen.",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 18.sp),
                        color = colors.textSecondary
                    )
                }
            } else {
                LabeledField(
                    label = "Starting quantity ($unitPlural)",
                    value = state.initialQuantity,
                    onValueChange = viewModel::setInitialQuantity,
                    placeholder = "e.g. 30",
                    keyboardType = KeyboardType.Decimal,
                    supportingText = "Recorded as a starting-stock transaction."
                )
            }
            Spacer(Modifier.height(14.dp))
            LabeledField(
                label = "Low-stock alert at ($unitPlural)",
                value = state.lowStockThreshold,
                onValueChange = viewModel::setLowStockThreshold,
                placeholder = "e.g. 5",
                keyboardType = KeyboardType.Decimal,
                supportingText = "A calm amber reminder appears on Today and in Inventory when stock reaches this level."
            )
            Spacer(Modifier.height(14.dp))
            PillboxCard(
                shape = PillboxShapes.optionCard,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Refill tracking",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.textPrimary
                        )
                        Text(
                            "Include this medicine in low-stock cues.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                    AppSwitch(checked = state.refillReminder, onCheckedChange = viewModel::setRefillReminder)
                }
            }
        }
    }
}

@Composable
private fun ReviewStep(state: EditorFormState) {
    val colors = PillboxDesign.colors
    val built = buildScheduleSpec(state.schedule)
    val spec = built.spec
    val medianName = listOf(state.name.trim().ifBlank { "Unnamed medicine" }, state.strength.trim().let { if (it.isNotBlank() && (it.toDoubleOrNull() ?: 0.0) > 0.0) "$it ${state.strengthUnit.trim()}".trim() else "" }).filter { it.isNotBlank() }.joinToString(" ")
    val doseAmount = state.doseAmount.trim().toDoubleOrNull() ?: 0.0
    val doseUnit = state.doseUnit.trim().ifBlank { "unit" }
    val instruction = when (state.instructionPreset) {
        InstructionPreset.NONE -> "No specific instruction"
        InstructionPreset.BEFORE -> "Before food"
        InstructionPreset.WITH -> "With food"
        InstructionPreset.AFTER -> "After food"
        InstructionPreset.CUSTOM -> state.customInstruction.trim().ifBlank { "Custom instruction" }
    }
    val scheduleText = if (spec != null) ScheduleEngine.detail(spec) else built.error ?: "Schedule not available"
    val startDate = state.schedule.startDate
    val endDate = if (state.schedule.ongoing || state.schedule.type == ScheduleType.AS_NEEDED) null else state.schedule.endDate
    val trackStock = state.trackStock
    val threshold = state.lowStockThreshold.trim().toDoubleOrNull() ?: 0.0
    val initial = state.initialQuantity.trim().toDoubleOrNull() ?: 0.0
    Column {
        StepHeading(
            title = "Review",
            subtitle = "Check every detail before saving. You can go back to change anything."
        )
        Spacer(Modifier.height(14.dp))
        PillboxCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)) {
            Text(
                text = medianName,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = 19.sp),
                color = colors.textPrimary
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${state.form.label} · ${formatNumber(doseAmount)} ${pluralizeUnit(doseAmount, doseUnit)}",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = colors.divider)
            Spacer(Modifier.height(6.dp))
            ReviewRow("Prescribed dose", "${formatNumber(doseAmount)} ${pluralizeUnit(doseAmount, doseUnit)}")
            ReviewRow("Instruction", instruction)
            ReviewRow("Schedule", scheduleText)
            ReviewRow(
                "Treatment",
                "Starts ${formatDateLong(startDate)}" + (endDate?.let { " · ends ${formatDateLong(it)}" } ?: " · ongoing")
            )
            ReviewRow(
                "Inventory",
                when {
                    !trackStock -> "Not tracked"
                    state.isEdit && state.existingTracked -> "Existing stock kept · alert at ${formatQuantityWithUnit(threshold, state.existingUnit.ifBlank { doseUnit })}"
                    else -> "Starts at ${formatQuantityWithUnit(initial, doseUnit)} · alert at ${formatQuantityWithUnit(threshold, doseUnit)}"
                }
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = "These are the instructions you entered. Pillbox is a reminder tool and does not give medical advice or change prescribed doses.",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 17.sp),
            color = colors.textSecondary
        )
        if (built.error != null) {
            Spacer(Modifier.height(10.dp))
            Text(built.error, color = colors.error, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun ReviewRow(label: String, value: String) {
    val colors = PillboxDesign.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
            color = colors.textSecondary,
            modifier = Modifier.width(108.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium, fontSize = 13.5.sp),
            color = colors.textPrimary,
            modifier = Modifier.weight(1f)
        )
    }
}
