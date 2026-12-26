package com.pillbox.app.ui.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pillbox.app.data.PillboxRepository
import com.pillbox.app.domain.model.ScheduleType
import com.pillbox.app.reminder.ReminderReconciler
import com.pillbox.app.util.AppMessenger
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ScheduleEditorUiState(
    val loading: Boolean = true,
    val medName: String = "",
    val form: ScheduleFormState = ScheduleFormState(),
    val saving: Boolean = false,
    val finished: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class ScheduleEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: PillboxRepository,
    private val reconciler: ReminderReconciler,
    private val messenger: AppMessenger
) : ViewModel() {

    private val medId: Long = savedStateHandle.get<Long>("medId") ?: -1L
    private val _state = MutableStateFlow(ScheduleEditorUiState())
    val state: StateFlow<ScheduleEditorUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val bundle = repository.getMedication(medId)
            if (bundle == null) {
                _state.value = _state.value.copy(loading = false, error = "This medicine could not be found.")
            } else {
                _state.value = ScheduleEditorUiState(
                    loading = false,
                    medName = bundle.medication.name,
                    form = bundle.spec.toFormState()
                )
            }
        }
    }

    fun updateSchedule(transform: (ScheduleFormState) -> ScheduleFormState) {
        _state.value = _state.value.copy(form = transform(_state.value.form), error = null)
    }

    fun setScheduleType(type: ScheduleType) {
        val current = _state.value
        var form = current.form.copy(type = type)
        if (type == ScheduleType.TAPER) {
            form = form.copy(
                ongoing = false,
                taperStartDose = form.taperStartDose.ifBlank { "1" },
                endDate = if (form.endDate.isBefore(form.startDate.plusDays(1))) form.startDate.plusDays(27) else form.endDate
            )
        }
        _state.value = current.copy(form = form, error = null)
    }

    fun save() {
        val current = _state.value
        if (current.saving) return
        val result = buildScheduleSpec(current.form)
        val spec = result.spec
        if (spec == null) {
            _state.value = current.copy(error = result.error ?: "Check the schedule.")
            return
        }
        _state.value = current.copy(saving = true, error = null)
        viewModelScope.launch {
            try {
                repository.updateSchedule(medId, spec)
                reconciler.reconcile()
                messenger.show("Schedule updated")
                _state.value = _state.value.copy(saving = false, finished = true)
            } catch (_: Exception) {
                _state.value = _state.value.copy(saving = false, error = "Could not save the schedule. Please try again.")
            }
        }
    }
}
