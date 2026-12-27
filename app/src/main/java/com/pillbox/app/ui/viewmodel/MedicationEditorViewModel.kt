package com.pillbox.app.ui.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pillbox.app.data.PillboxRepository
import com.pillbox.app.data.preferences.AppPreferencesRepository
import com.pillbox.app.domain.model.MedForm
import com.pillbox.app.domain.model.MedicationDraft
import com.pillbox.app.domain.model.ScheduleType
import com.pillbox.app.domain.model.formatNumber
import com.pillbox.app.reminder.ReminderReconciler
import com.pillbox.app.util.AppClock
import com.pillbox.app.util.AppMessenger
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

enum class InstructionPreset(val label: String) {
    NONE("No preference"),
    BEFORE("Before food"),
    WITH("With food"),
    AFTER("After food"),
    CUSTOM("Custom")
}

val EDITOR_STEP_LABELS = listOf("Medicine", "Dose", "Food", "Schedule", "Stock", "Review")

data class EditorFormState(
    val isEdit: Boolean = false,
    val medId: Long = 0,
    val loading: Boolean = false,
    val step: Int = 0,
    val name: String = "",
    val brand: String = "",
    val form: MedForm = MedForm.TABLET,
    val strength: String = "",
    val strengthUnit: String = "mg",
    val doseAmount: String = "1",
    val doseUnit: String = "tablet",
    val instructionPreset: InstructionPreset = InstructionPreset.NONE,
    val customInstruction: String = "",
    val schedule: ScheduleFormState = ScheduleFormState(),
    val trackStock: Boolean = true,
    val initialQuantity: String = "30",
    val lowStockThreshold: String = "5",
    val refillReminder: Boolean = true,
    val existingQuantity: Double? = null,
    val existingTracked: Boolean = false,
    val existingUnit: String = "",
    val saving: Boolean = false,
    val stepError: String? = null,
    val finished: Boolean = false,
    val savedMedId: Long = 0
)

@HiltViewModel
class MedicationEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val prefs: AppPreferencesRepository,
    private val repository: PillboxRepository,
    private val reconciler: ReminderReconciler,
    private val clock: AppClock,
    private val messenger: AppMessenger
) : ViewModel() {

    private val routeMedId: Long = savedStateHandle.get<Long>("medId") ?: -1L
    private val today: LocalDate = clock.today()

    private val _state = MutableStateFlow(
        EditorFormState(
            isEdit = routeMedId > 0,
            medId = if (routeMedId > 0) routeMedId else 0,
            loading = routeMedId > 0,
            schedule = ScheduleFormState(
                startDate = today,
                ongoing = true,
                endDate = today.plusDays(30)
            )
        )
    )
    val state: StateFlow<EditorFormState> = _state.asStateFlow()

    init {
        if (routeMedId > 0) {
            viewModelScope.launch {
                val bundle = repository.getMedication(routeMedId)
                if (bundle == null) {
                    _state.value = _state.value.copy(loading = false, stepError = "This medicine could not be found.")
                } else {
                    val med = bundle.medication
                    val balance = bundle.balance
                    val instruction = med.instruction.trim()
                    val preset = when {
                        instruction.isBlank() -> InstructionPreset.NONE
                        instruction.equals("Before food", ignoreCase = true) -> InstructionPreset.BEFORE
                        instruction.equals("With food", ignoreCase = true) -> InstructionPreset.WITH
                        instruction.equals("After food", ignoreCase = true) -> InstructionPreset.AFTER
                        else -> InstructionPreset.CUSTOM
                    }
                    _state.value = EditorFormState(
                        isEdit = true,
                        medId = med.id,
                        loading = false,
                        name = med.name,
                        brand = med.brand,
                        form = med.form,
                        strength = if (med.strength != 0.0) formatNumber(med.strength) else "",
                        strengthUnit = med.strengthUnit,
                        doseAmount = formatNumber(med.doseAmount),
                        doseUnit = med.doseUnit,
                        instructionPreset = preset,
                        customInstruction = if (preset == InstructionPreset.CUSTOM) instruction else "",
                        schedule = bundle.spec.toFormState(),
                        trackStock = balance?.tracked ?: true,
                        initialQuantity = balance?.quantity?.let { formatNumber(it) } ?: "30",
                        lowStockThreshold = formatNumber(balance?.lowStockThreshold ?: 5.0),
                        refillReminder = balance?.refillReminder ?: true,
                        existingQuantity = balance?.quantity,
                        existingTracked = balance?.tracked ?: false,
                        existingUnit = balance?.unit.orEmpty()
                    )
                }
            }
        } else {
            // The optional demo environment opens the Add Medication form pre-filled with the
            // reference example (Metformin 500 mg, Tablet, mg) so the sample flow mirrors the
            // mock-up immediately. Any field can be edited or cleared before saving.
            viewModelScope.launch {
                val p = prefs.snapshot()
                if (p.demoMode) {
                    val current = _state.value
                    if (current.name.isEmpty() && current.strength.isEmpty() && current.step == 0) {
                        _state.value = current.copy(name = "Metformin", strength = "500")
                    }
                }
            }
        }
    }

    private fun update(transform: (EditorFormState) -> EditorFormState) {
        _state.value = transform(_state.value)
    }

    fun setName(value: String) = update { it.copy(name = value, stepError = null) }
    fun setBrand(value: String) = update { it.copy(brand = value) }
    fun setStrength(value: String) = update { it.copy(strength = value, stepError = null) }
    fun setStrengthUnit(value: String) = update { it.copy(strengthUnit = value, stepError = null) }
    fun setDoseAmount(value: String) = update { it.copy(doseAmount = value, stepError = null) }
    fun setDoseUnit(value: String) = update { it.copy(doseUnit = value, stepError = null) }
    fun setInstructionPreset(value: InstructionPreset) = update { it.copy(instructionPreset = value, stepError = null) }
    fun setCustomInstruction(value: String) = update { it.copy(customInstruction = value, stepError = null) }
    fun setTrackStock(value: Boolean) = update { it.copy(trackStock = value, stepError = null) }
    fun setInitialQuantity(value: String) = update { it.copy(initialQuantity = value, stepError = null) }
    fun setLowStockThreshold(value: String) = update { it.copy(lowStockThreshold = value, stepError = null) }
    fun setRefillReminder(value: Boolean) = update { it.copy(refillReminder = value) }
    fun clearError() = update { it.copy(stepError = null) }

    fun setForm(form: MedForm) {
        update { state ->
            val oldDefault = state.form.defaultDoseUnit
            val shouldReplaceUnit = state.doseUnit.isBlank() || state.doseUnit.equals(oldDefault, ignoreCase = true)
            val newUnit = if (shouldReplaceUnit) form.defaultDoseUnit else state.doseUnit
            state.copy(
                form = form,
                doseUnit = newUnit,
                stepError = null
            )
        }
    }

    fun setScheduleType(type: ScheduleType) {
        update { state ->
            var schedule = state.schedule.copy(type = type)
            when (type) {
                ScheduleType.TAPER -> {
                    schedule = schedule.copy(
                        ongoing = false,
                        taperStartDose = schedule.taperStartDose.ifBlank { state.doseAmount }
                    )
                    if (schedule.endDate.isBefore(schedule.startDate.plusDays(1))) {
                        schedule = schedule.copy(endDate = schedule.startDate.plusDays(27))
                    }
                }
                ScheduleType.EVERY_X_HOURS -> {
                    if (schedule.times.isEmpty()) schedule = schedule.copy(times = listOf(8 * 60))
                }
                ScheduleType.AS_NEEDED -> Unit
                else -> Unit
            }
            state.copy(schedule = schedule, stepError = null)
        }
    }

    fun updateSchedule(transform: (ScheduleFormState) -> ScheduleFormState) {
        update { state -> state.copy(schedule = transform(state.schedule), stepError = null) }
    }

    fun next() {
        val current = _state.value
        if (current.saving) return
        val error = validateStep(current, current.step)
        if (error != null) {
            _state.value = current.copy(stepError = error)
            return
        }
        if (current.step >= EDITOR_STEP_LABELS.lastIndex) {
            save()
        } else {
            _state.value = current.copy(step = current.step + 1, stepError = null)
        }
    }

    /** Returns true when the wizard moved back a step, false when already on the first step. */
    fun back(): Boolean {
        val current = _state.value
        if (current.step <= 0) return false
        _state.value = current.copy(step = current.step - 1, stepError = null)
        return true
    }

    fun save() {
        val current = _state.value
        if (current.saving) return
        for (step in 0..4) {
            val error = validateStep(current, step)
            if (error != null) {
                _state.value = current.copy(step = step, stepError = error)
                return
            }
        }
        val built = buildScheduleSpec(current.schedule)
        val spec = built.spec
        if (spec == null) {
            _state.value = current.copy(step = 3, stepError = built.error ?: "Check the schedule.")
            return
        }
        val strengthValue = current.strength.trim().toDoubleOrNull() ?: 0.0
        val doseValue = current.doseAmount.trim().toDoubleOrNull() ?: 1.0
        val instruction = when (current.instructionPreset) {
            InstructionPreset.NONE -> ""
            InstructionPreset.BEFORE -> "Before food"
            InstructionPreset.WITH -> "With food"
            InstructionPreset.AFTER -> "After food"
            InstructionPreset.CUSTOM -> current.customInstruction.trim()
        }
        val threshold = current.lowStockThreshold.trim().toDoubleOrNull() ?: 0.0
        val initial = if (current.existingTracked) {
            current.existingQuantity ?: 0.0
        } else {
            current.initialQuantity.trim().toDoubleOrNull() ?: 0.0
        }
        val draft = MedicationDraft(
            name = current.name.trim(),
            brand = current.brand.trim(),
            form = current.form,
            strength = strengthValue,
            strengthUnit = if (strengthValue > 0.0) current.strengthUnit.trim() else "",
            doseAmount = doseValue,
            doseUnit = current.doseUnit.trim(),
            instruction = instruction,
            schedule = spec,
            trackStock = current.trackStock,
            initialQuantity = initial,
            lowStockThreshold = threshold,
            refillReminder = current.refillReminder
        )
        _state.value = current.copy(saving = true, stepError = null)
        viewModelScope.launch {
            try {
                val savedId: Long
                if (current.isEdit) {
                    repository.updateMedication(current.medId, draft)
                    savedId = current.medId
                    reconciler.reconcile()
                    messenger.show("Medication updated")
                } else {
                    val profileId = prefs.snapshot().activeProfileId
                        ?: throw IllegalStateException("No active profile")
                    savedId = repository.addMedication(profileId, draft)
                    reconciler.reconcile()
                    messenger.show("Medication added")
                }
                _state.value = _state.value.copy(saving = false, finished = true, savedMedId = savedId)
            } catch (_: Exception) {
                _state.value = _state.value.copy(
                    saving = false,
                    stepError = "Could not save the medication. Please try again."
                )
            }
        }
    }

    private fun validateStep(state: EditorFormState, step: Int): String? = when (step) {
        0 -> {
            val strengthText = state.strength.trim()
            val value = if (strengthText.isEmpty()) 0.0 else strengthText.toDoubleOrNull()
            when {
                state.name.trim().isEmpty() -> "Enter the medicine name."
                value == null || value < 0.0 -> "Enter a valid strength, or leave it blank if none is printed."
                value > 0.0 && state.strengthUnit.trim().isEmpty() -> "Enter the strength unit (for example mg or IU)."
                else -> null
            }
        }
        1 -> {
            val amount = state.doseAmount.trim().toDoubleOrNull()
            when {
                amount == null || amount <= 0.0 -> "Enter how much is taken each time (for example 1 or 0.5)."
                state.doseUnit.trim().isEmpty() -> "Enter the dose unit (for example tablet or ml)."
                else -> null
            }
        }
        2 -> {
            if (state.instructionPreset == InstructionPreset.CUSTOM && state.customInstruction.trim().isEmpty()) {
                "Write the custom instruction, or choose another option."
            } else null
        }
        3 -> buildScheduleSpec(state.schedule).error
        4 -> {
            val threshold = state.lowStockThreshold.trim().toDoubleOrNull()
            val needsInitial = state.trackStock && !state.existingTracked
            val initial = state.initialQuantity.trim().toDoubleOrNull()
            when {
                state.trackStock && (threshold == null || threshold < 0.0) -> "Enter a low-stock threshold of 0 or more."
                needsInitial && (initial == null || initial < 0.0) -> "Enter the starting quantity (0 or more)."
                else -> null
            }
        }
        else -> null
    }
}
