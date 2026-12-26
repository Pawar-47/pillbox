package com.pillbox.app.ui.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pillbox.app.data.PillboxRepository
import com.pillbox.app.data.local.ScheduledDoseEntity
import com.pillbox.app.data.preferences.AppPreferencesRepository
import com.pillbox.app.reminder.ReminderReconciler
import com.pillbox.app.util.AppClock
import com.pillbox.app.util.AppMessageDuration
import com.pillbox.app.util.AppMessenger
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ReminderUiState(
    val loading: Boolean = true,
    val dose: ScheduledDoseEntity? = null,
    val demoMode: Boolean = false,
    val profileName: String = "",
    val showProfileLabel: Boolean = false,
    val defaultSnoozeMinutes: Int = 15
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ReminderViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    prefs: AppPreferencesRepository,
    private val repository: PillboxRepository,
    private val reconciler: ReminderReconciler,
    private val clock: AppClock,
    private val messenger: AppMessenger
) : ViewModel() {

    private val occurrenceKey: String = savedStateHandle.get<String>("key").orEmpty()

    private val doseFlow: Flow<ScheduledDoseEntity?> = if (occurrenceKey.isNotBlank()) {
        repository.observeDose(occurrenceKey)
    } else {
        prefs.preferences.map { it.activeProfileId }.distinctUntilChanged().flatMapLatest { profileId ->
            if (profileId == null) flowOf(null) else repository.observeNextUnresolved(profileId)
        }
    }

    private val profileForDoseFlow: Flow<com.pillbox.app.data.local.FamilyProfileEntity?> =
        doseFlow.flatMapLatest { dose ->
            if (dose == null) flowOf(null) else repository.observeProfile(dose.profileId)
        }

    val uiState: StateFlow<ReminderUiState> = combine(
        doseFlow,
        profileForDoseFlow,
        prefs.preferences,
        repository.reminderConfig
    ) { dose, profile, prefsValue, config ->
        ReminderUiState(
            loading = false,
            dose = dose,
            demoMode = prefsValue.demoMode,
            profileName = profile?.name.orEmpty(),
            showProfileLabel = profile != null && profile.id != prefsValue.activeProfileId,
            defaultSnoozeMinutes = config.defaultSnoozeMinutes
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReminderUiState())

    /** Emits after an action has been recorded so the screen can close or show the next dose. */
    val finished = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /**
     * Undo can be tapped from the global snackbar after this screen has already closed, so it uses
     * a small scope that outlives this ViewModel's back-stack entry.
     */
    private val undoScope = kotlinx.coroutines.CoroutineScope(
        kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Main.immediate
    )

    fun take() {
        val dose = uiState.value.dose ?: return
        viewModelScope.launch {
            val result = repository.resolveTaken(dose.occurrenceKey, clock.nowMillis())
            reconciler.reconcile()
            val label = "${dose.medicationName} ${dose.strengthLabel}".trim() + " · ${dose.doseLabel}"
            when {
                result.changed -> {
                    messenger.show(
                        text = "$label recorded" + if (result.late) " (late)" else "",
                        actionLabel = "Undo",
                        duration = AppMessageDuration.LONG
                    ) { undo(dose.occurrenceKey) }
                    finished.tryEmit(Unit)
                }
                result.alreadyResolved -> {
                    messenger.show(result.message.ifBlank { "Already recorded" })
                    finished.tryEmit(Unit)
                }
                else -> messenger.show(result.message.ifBlank { "Could not record this dose" })
            }
        }
    }

    fun snooze(minutes: Int) {
        val dose = uiState.value.dose ?: return
        viewModelScope.launch {
            val until = repository.snooze(dose.occurrenceKey, minutes, clock.nowMillis())
            reconciler.reconcile()
            if (until != null) {
                messenger.show("Snoozed for $minutes minutes")
                finished.tryEmit(Unit)
            } else {
                messenger.show("This dose is already recorded")
            }
        }
    }

    fun skip(reason: String?) {
        val dose = uiState.value.dose ?: return
        viewModelScope.launch {
            val result = repository.resolveSkipped(dose.occurrenceKey, reason, clock.nowMillis())
            reconciler.reconcile()
            messenger.show(if (result.changed) "Dose skipped" else result.message)
            finished.tryEmit(Unit)
        }
    }

    fun undo(occurrenceKey: String) {
        undoScope.launch {
            val result = repository.undoLastTaken(occurrenceKey, clock.nowMillis())
            reconciler.reconcile()
            messenger.show(result.message)
        }
    }
}
