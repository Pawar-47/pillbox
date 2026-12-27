package com.pillbox.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pillbox.app.data.PillboxRepository
import com.pillbox.app.data.local.FamilyProfileEntity
import com.pillbox.app.data.local.ScheduledDoseEntity
import com.pillbox.app.data.preferences.AppPreferencesRepository
import com.pillbox.app.domain.AdherenceCalculator
import com.pillbox.app.domain.DoseRules
import com.pillbox.app.domain.model.MedicationWithSchedule
import com.pillbox.app.domain.model.ScheduleType
import com.pillbox.app.reminder.ReminderReconciler
import com.pillbox.app.util.AppClock
import com.pillbox.app.util.AppMessageDuration
import com.pillbox.app.util.AppMessenger
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject

data class TodayDoseGroup(val label: String, val doses: List<ScheduledDoseEntity>)

data class TodayUiState(
    val loading: Boolean = true,
    val profile: FamilyProfileEntity? = null,
    val demoMode: Boolean = false,
    val today: LocalDate = LocalDate.now(),
    val selectedDate: LocalDate = LocalDate.now(),
    val weekDates: List<LocalDate> = emptyList(),
    val dayDoses: List<ScheduledDoseEntity> = emptyList(),
    val weekDoses: List<ScheduledDoseEntity> = emptyList(),
    val takenCount: Int = 0,
    val totalCount: Int = 0,
    val remainingCount: Int = 0,
    val notTakenCount: Int = 0,
    val overdue: List<ScheduledDoseEntity> = emptyList(),
    val groups: List<TodayDoseGroup> = emptyList(),
    val nextDose: ScheduledDoseEntity? = null,
    val prnMeds: List<MedicationWithSchedule> = emptyList(),
    val lowStockMeds: List<MedicationWithSchedule> = emptyList(),
    val selectedIsToday: Boolean = true,
    val todaysTotalForProgress: Int = 0
)

private data class TodayBundle(
    val profile: FamilyProfileEntity?,
    val demoMode: Boolean,
    val today: LocalDate,
    val selectedDate: LocalDate,
    val weekDates: List<LocalDate>,
    val dayDoses: List<ScheduledDoseEntity>,
    val weekDoses: List<ScheduledDoseEntity>,
    val prnMeds: List<MedicationWithSchedule>,
    val lowStockMeds: List<MedicationWithSchedule>,
    val now: Long,
    val zone: java.time.ZoneId
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TodayViewModel @Inject constructor(
    private val prefs: AppPreferencesRepository,
    private val repository: PillboxRepository,
    private val reconciler: ReminderReconciler,
    private val clock: AppClock,
    private val messenger: AppMessenger
) : ViewModel() {

    private val selectedEpochDay = kotlinx.coroutines.flow.MutableStateFlow(clock.todayEpochDay())

    init {
        // If the demo environment is loaded or exited while this screen is kept in the back stack,
        // snap the selected date to the corresponding "today".
        viewModelScope.launch {
            prefs.preferences.map { it.demoMode }.distinctUntilChanged().collect { demo ->
                selectedEpochDay.value = clock.todayEpochDayFor(demo)
            }
        }
    }

    private val activeProfileId: Flow<Long?> =
        prefs.preferences.map { it.activeProfileId }.distinctUntilChanged()

    private val bundleFlow: Flow<TodayBundle?> =
        combine(selectedEpochDay, activeProfileId) { day, profileId -> day to profileId }
            .flatMapLatest { (day, profileId) ->
                if (profileId == null) {
                    flowOf(null)
                } else {
                    val selected = LocalDate.ofEpochDay(day)
                    val weekStart = selected.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                    val weekEnd = weekStart.plusDays(6)
                    combine(
                        repository.observeProfile(profileId),
                        repository.observeDosesBetween(profileId, day, day),
                        repository.observeDosesBetween(profileId, weekStart.toEpochDay(), weekEnd.toEpochDay()),
                        repository.observeMedications(profileId),
                        prefs.preferences
                    ) { profile, dayDoses, weekDoses, meds, prefsValue ->
                        val today = clock.today()
                        TodayBundle(
                            profile = profile,
                            demoMode = prefsValue.demoMode,
                            today = today,
                            selectedDate = selected,
                            weekDates = (0..6).map { weekStart.plusDays(it.toLong()) },
                            dayDoses = dayDoses,
                            weekDoses = weekDoses,
                            prnMeds = meds.filter {
                                !it.medication.isArchived && it.medication.isActive && it.spec.type == ScheduleType.AS_NEEDED
                            },
                            lowStockMeds = meds.filter {
                                !it.medication.isArchived && it.medication.isActive && it.balance?.isLow == true
                            },
                            now = clock.nowMillis(),
                            zone = clock.zone()
                        )
                    }
                }
            }

    val uiState: StateFlow<TodayUiState> = bundleFlow
        .map { bundle -> if (bundle == null) TodayUiState(loading = true, today = clock.today(), selectedDate = clock.today()) else buildState(bundle) }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            TodayUiState(
                loading = true,
                today = clock.today(),
                selectedDate = clock.today(),
                weekDates = emptyList()
            )
        )

    private fun buildState(bundle: TodayBundle): TodayUiState {
        val now = bundle.now
        val selected = bundle.selectedDate
        val isToday = selected == bundle.today
        // As-needed logs appear in History and the medicine page, not in the scheduled timeline.
        val scheduledDoses = bundle.dayDoses.filterNot { it.occurrenceKey.startsWith("prn:") }
        val summary = AdherenceCalculator.summarize(scheduledDoses)
        val unresolved = scheduledDoses.filter { it.isUnresolved }
        val overdue = when {
            isToday -> unresolved.filter { DoseRules.isOverdue(it, now) }
            selected.isBefore(bundle.today) -> unresolved
            else -> emptyList()
        }
        val overdueKeys = overdue.map { it.occurrenceKey }.toSet()

        // The built-in demo environment mirrors the reference Today screen: the two already-taken
        // morning sample doses (Metformin 8:00 and Vitamin D3 8:00) still count in progress, while
        // the schedule rows show Amlodipine 8:00 (taken) and Metformin 1:00 PM (Take). Real data
        // and other demo profiles keep the complete grouped timeline.
        val demoFocus = bundle.demoMode && bundle.profile?.avatarKey == "hadi"
        val displayDoses = if (demoFocus) {
            scheduledDoses.filterNot { dose ->
                (dose.medicationName.equals("Metformin", ignoreCase = true) && dose.scheduledMinute == 8 * 60) ||
                    (dose.medicationName.equals("Vitamin D3", ignoreCase = true) && dose.scheduledMinute == 8 * 60)
            }
        } else scheduledDoses
        val regularDoses = displayDoses.filter { it.occurrenceKey !in overdueKeys }

        val nextDose = if (isToday) {
            val futureOrSnoozed = unresolved
                .filter { it.occurrenceKey !in overdueKeys }
                .minByOrNull { dose ->
                    if (dose.status == com.pillbox.app.domain.model.DoseStatus.SNOOZED && dose.snoozeUntil != null) {
                        maxOf(dose.scheduledAt, dose.snoozeUntil)
                    } else dose.scheduledAt
                }
            futureOrSnoozed ?: overdue.minByOrNull { it.scheduledAt }
        } else null

        val groups = if (demoFocus) {
            if (regularDoses.isEmpty()) emptyList()
            else listOf(TodayDoseGroup("", regularDoses.sortedBy { it.scheduledAt }))
        } else {
            listOf(
                "Morning" to regularDoses.filter { it.scheduledMinute < 12 * 60 },
                "Afternoon" to regularDoses.filter { it.scheduledMinute >= 12 * 60 && it.scheduledMinute < 17 * 60 },
                "Evening" to regularDoses.filter { it.scheduledMinute >= 17 * 60 && it.scheduledMinute < 21 * 60 },
                "Night" to regularDoses.filter { it.scheduledMinute >= 21 * 60 }
            ).filter { it.second.isNotEmpty() }.map { TodayDoseGroup(it.first, it.second) }
        }

        return TodayUiState(
            loading = false,
            profile = bundle.profile,
            demoMode = bundle.demoMode,
            today = bundle.today,
            selectedDate = selected,
            weekDates = bundle.weekDates,
            dayDoses = scheduledDoses,
            weekDoses = bundle.weekDoses,
            takenCount = summary.takenTotal,
            totalCount = scheduledDoses.size,
            remainingCount = summary.pending,
            notTakenCount = summary.notTaken,
            overdue = overdue,
            groups = groups,
            nextDose = nextDose,
            prnMeds = bundle.prnMeds,
            lowStockMeds = bundle.lowStockMeds,
            selectedIsToday = isToday,
            todaysTotalForProgress = scheduledDoses.size
        )
    }

    fun selectDate(date: LocalDate) {
        selectedEpochDay.value = date.toEpochDay()
    }

    fun previousWeek() {
        selectedEpochDay.value = selectedEpochDay.value - 7
    }

    fun nextWeek() {
        selectedEpochDay.value = selectedEpochDay.value + 7
    }

    fun goToToday() {
        selectedEpochDay.value = clock.todayEpochDay()
    }

    fun takeDose(dose: ScheduledDoseEntity) {
        viewModelScope.launch {
            val result = repository.resolveTaken(dose.occurrenceKey)
            reconciler.reconcile()
            val label = listOf(dose.medicationName, dose.strengthLabel).filter { it.isNotBlank() }.joinToString(" ") +
                " · ${dose.doseLabel}"
            when {
                result.changed -> messenger.show(
                    text = "$label recorded" + if (result.late) " (late)" else "",
                    actionLabel = "Undo",
                    duration = AppMessageDuration.LONG
                ) { undoDose(dose.occurrenceKey) }
                else -> messenger.show(result.message.ifBlank { "Could not record this dose" })
            }
        }
    }

    fun undoDose(occurrenceKey: String) {
        viewModelScope.launch {
            val result = repository.undoLastTaken(occurrenceKey)
            reconciler.reconcile()
            messenger.show(result.message)
        }
    }

    fun snoozeDose(occurrenceKey: String, minutes: Int) {
        viewModelScope.launch {
            val until = repository.snooze(occurrenceKey, minutes)
            reconciler.reconcile()
            if (until != null) {
                messenger.show("Snoozed for $minutes minutes")
            } else {
                messenger.show("This dose is already recorded")
            }
        }
    }

    fun skipDose(occurrenceKey: String, reason: String?) {
        viewModelScope.launch {
            val result = repository.resolveSkipped(occurrenceKey, reason)
            reconciler.reconcile()
            messenger.show(if (result.changed) "Dose skipped" else result.message)
        }
    }

    fun logAsNeeded(medicationId: Long) {
        viewModelScope.launch {
            val result = repository.logAsNeededDose(medicationId)
            reconciler.reconcile()
            if (result.changed) {
                messenger.show(
                    text = result.message,
                    actionLabel = "Undo",
                    duration = AppMessageDuration.LONG
                ) { undoDose(result.key) }
            } else {
                messenger.show(result.message)
            }
        }
    }
}
