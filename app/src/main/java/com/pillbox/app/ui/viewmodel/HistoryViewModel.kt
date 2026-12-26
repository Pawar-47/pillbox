package com.pillbox.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pillbox.app.data.PillboxRepository
import com.pillbox.app.data.local.DoseEventEntity
import com.pillbox.app.data.local.FamilyProfileEntity
import com.pillbox.app.data.local.ScheduledDoseEntity
import com.pillbox.app.data.preferences.AppPreferencesRepository
import com.pillbox.app.domain.AdherenceCalculator
import com.pillbox.app.domain.model.AdherenceSummary
import com.pillbox.app.domain.model.DoseStatus
import com.pillbox.app.reminder.ReminderReconciler
import com.pillbox.app.util.AppClock
import com.pillbox.app.util.AppMessenger
import com.pillbox.app.util.endOfDayMillis
import com.pillbox.app.util.startOfDayMillis
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

enum class HistoryTab(val label: String) {
    CALENDAR("Calendar"), TIMELINE("Timeline"), SUMMARY("Summary")
}

data class HistoryUiState(
    val loading: Boolean = true,
    val profile: FamilyProfileEntity? = null,
    val demoMode: Boolean = false,
    val tab: HistoryTab = HistoryTab.CALENDAR,
    val displayedMonth: YearMonth = YearMonth.now(),
    val today: LocalDate = LocalDate.now(),
    val monthDoses: List<ScheduledDoseEntity> = emptyList(),
    val monthSummary: AdherenceSummary = AdherenceSummary(),
    val selectedDay: LocalDate? = null,
    val selectedDaySummary: AdherenceSummary? = null,
    val periodDays: Int = 30,
    val periodSummary: AdherenceSummary = AdherenceSummary(),
    val periodEvents: List<DoseEventEntity> = emptyList()
)

private data class HistoryFilters(
    val demoMode: Boolean,
    val month: YearMonth,
    val tab: HistoryTab,
    val selectedDay: LocalDate?,
    val periodDays: Int
)

private data class HistoryPeriodData(
    val doses: List<ScheduledDoseEntity> = emptyList(),
    val events: List<DoseEventEntity> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HistoryViewModel @Inject constructor(
    prefs: AppPreferencesRepository,
    private val repository: PillboxRepository,
    private val reconciler: ReminderReconciler,
    private val clock: AppClock,
    private val messenger: AppMessenger
) : ViewModel() {

    private val displayedMonth = MutableStateFlow(YearMonth.from(clock.today()))
    private val selectedTab = MutableStateFlow(HistoryTab.CALENDAR)
    private val selectedDay = MutableStateFlow<LocalDate?>(clock.today())
    private val periodDays = MutableStateFlow(30)

    private val activeProfileId: Flow<Long?> =
        prefs.preferences.map { it.activeProfileId }.distinctUntilChanged()

    private val monthDosesFlow: Flow<List<ScheduledDoseEntity>> =
        combine(activeProfileId, displayedMonth) { profileId, month -> profileId to month }
            .flatMapLatest { (profileId, month) ->
                if (profileId == null) flowOf(emptyList()) else repository.observeDosesBetween(
                    profileId,
                    month.atDay(1).toEpochDay(),
                    month.atEndOfMonth().toEpochDay()
                )
            }

    private val periodDataFlow: Flow<HistoryPeriodData> =
        combine(activeProfileId, periodDays) { profileId, days -> profileId to days }
            .flatMapLatest { (profileId, days) ->
                if (profileId == null) {
                    flowOf(HistoryPeriodData())
                } else {
                    val today = clock.today()
                    val from = today.minusDays((days - 1).toLong())
                    val dosesFlow = repository.observeDosesBetween(profileId, from.toEpochDay(), today.toEpochDay())
                    val eventsFlow = repository.observeEventsBetween(
                        profileId,
                        startOfDayMillis(from, clock.zone()),
                        endOfDayMillis(today, clock.zone())
                    )
                    combine(dosesFlow, eventsFlow) { doses, events -> HistoryPeriodData(doses, events) }
                }
            }

    private val profileFlow: Flow<FamilyProfileEntity?> = activeProfileId.flatMapLatest { profileId ->
        if (profileId == null) flowOf(null) else repository.observeProfile(profileId)
    }

    private val filtersFlow: Flow<HistoryFilters> = combine(
        prefs.preferences,
        displayedMonth,
        selectedTab,
        selectedDay,
        periodDays
    ) { prefsValue, month, tab, day, days ->
        HistoryFilters(prefsValue.demoMode, month, tab, day, days)
    }

    val uiState: StateFlow<HistoryUiState> = combine(
        filtersFlow,
        combine(monthDosesFlow, periodDataFlow, profileFlow) { monthDoses, periodData, profile ->
            Triple(monthDoses, periodData, profile)
        }
    ) { filters, data ->
        val (monthDoses, periodData, profile) = data
        val today = clock.today()
        val monthSummary = AdherenceCalculator.summarize(monthDoses)
        val selected = filters.selectedDay?.takeIf { YearMonth.from(it) == filters.month }
        val selectedSummary = selected?.let { day ->
            AdherenceCalculator.summarize(monthDoses.filter { it.scheduledEpochDay == day.toEpochDay() })
        }
        HistoryUiState(
            loading = false,
            profile = profile,
            demoMode = filters.demoMode,
            tab = filters.tab,
            displayedMonth = filters.month,
            today = today,
            monthDoses = monthDoses,
            monthSummary = monthSummary,
            selectedDay = selected,
            selectedDaySummary = selectedSummary,
            periodDays = filters.periodDays,
            periodSummary = AdherenceCalculator.summarize(periodData.doses),
            periodEvents = periodData.events
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUiState())

    fun selectTab(tab: HistoryTab) {
        selectedTab.value = tab
    }

    fun previousMonth() {
        displayedMonth.value = displayedMonth.value.minusMonths(1)
        selectedDay.value = null
    }

    fun nextMonth() {
        displayedMonth.value = displayedMonth.value.plusMonths(1)
        selectedDay.value = null
    }

    fun showToday() {
        displayedMonth.value = YearMonth.from(clock.today())
        selectedDay.value = clock.today()
    }

    fun selectDay(date: LocalDate) {
        selectedDay.value = date
    }

    fun selectPeriod(days: Int) {
        if (days in setOf(7, 30, 90)) periodDays.value = days
    }

    fun correctOccurrence(occurrenceKey: String, newStatus: DoseStatus, reason: String?) {
        viewModelScope.launch {
            val result = repository.correctOccurrence(occurrenceKey, newStatus, reason, clock.nowMillis())
            reconciler.reconcile()
            messenger.show(result.message)
        }
    }
}
