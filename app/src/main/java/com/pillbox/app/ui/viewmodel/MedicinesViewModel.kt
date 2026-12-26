package com.pillbox.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pillbox.app.data.PillboxRepository
import com.pillbox.app.data.local.FamilyProfileEntity
import com.pillbox.app.data.preferences.AppPreferencesRepository
import com.pillbox.app.domain.model.MedicationWithSchedule
import com.pillbox.app.reminder.ReminderReconciler
import com.pillbox.app.util.AppMessenger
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
import javax.inject.Inject

enum class MedFilter(val label: String) {
    ALL("All"), ACTIVE("Active"), PAUSED("Paused"), ARCHIVED("Archived")
}

enum class MedSort(val label: String) {
    NAME("Name (A–Z)"), LOW_STOCK("Lowest stock first"), NEWEST("Newest first")
}

data class MedicinesUiState(
    val loading: Boolean = true,
    val profile: FamilyProfileEntity? = null,
    val demoMode: Boolean = false,
    val filter: MedFilter = MedFilter.ALL,
    val sort: MedSort = MedSort.NAME,
    val query: String = "",
    val searchOpen: Boolean = false,
    val all: List<MedicationWithSchedule> = emptyList(),
    val visible: List<MedicationWithSchedule> = emptyList(),
    val counts: Map<MedFilter, Int> = emptyMap()
)

private data class MedListFilters(
    val filter: MedFilter = MedFilter.ALL,
    val sort: MedSort = MedSort.NAME,
    val query: String = "",
    val searchOpen: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MedicinesViewModel @Inject constructor(
    prefs: AppPreferencesRepository,
    private val repository: PillboxRepository,
    private val reconciler: ReminderReconciler,
    private val messenger: AppMessenger
) : ViewModel() {

    private val filters = MutableStateFlow(MedListFilters())

    private val medsFlow: Flow<List<MedicationWithSchedule>> = prefs.preferences
        .map { it.activeProfileId }
        .distinctUntilChanged()
        .flatMapLatest { profileId ->
            if (profileId == null) flowOf(emptyList()) else repository.observeMedications(profileId)
        }

    private val profileFlow: Flow<FamilyProfileEntity?> = prefs.preferences
        .map { it.activeProfileId }
        .distinctUntilChanged()
        .flatMapLatest { profileId ->
            if (profileId == null) flowOf(null) else repository.observeProfile(profileId)
        }

    val uiState: StateFlow<MedicinesUiState> = combine(
        prefs.preferences,
        medsFlow,
        profileFlow,
        filters
    ) { prefsValue, allMeds, profile, currentFilters ->
        buildState(prefsValue.demoMode, allMeds, profile, currentFilters)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MedicinesUiState())

    private fun buildState(
        demoMode: Boolean,
        allMeds: List<MedicationWithSchedule>,
        profile: FamilyProfileEntity?,
        filters: MedListFilters
    ): MedicinesUiState {
        val nonArchived = allMeds.filter { !it.medication.isArchived }
        val counts = mapOf(
            MedFilter.ALL to nonArchived.size,
            MedFilter.ACTIVE to nonArchived.count { it.medication.isActive },
            MedFilter.PAUSED to nonArchived.count { !it.medication.isActive },
            MedFilter.ARCHIVED to allMeds.count { it.medication.isArchived }
        )
        val filtered = when (filters.filter) {
            MedFilter.ALL -> nonArchived
            MedFilter.ACTIVE -> nonArchived.filter { it.medication.isActive }
            MedFilter.PAUSED -> nonArchived.filter { !it.medication.isActive }
            MedFilter.ARCHIVED -> allMeds.filter { it.medication.isArchived }
        }.filter { item ->
            val q = filters.query.trim()
            q.isEmpty() ||
                item.medication.name.contains(q, ignoreCase = true) ||
                item.medication.brand.contains(q, ignoreCase = true)
        }
        val sorted = when (filters.sort) {
            MedSort.NAME -> filtered.sortedBy { it.medication.name.lowercase() }
            MedSort.LOW_STOCK -> filtered.sortedWith(
                compareBy<MedicationWithSchedule> { item ->
                    val b = item.balance
                    if (b != null && b.tracked) b.quantity - b.lowStockThreshold else Double.MAX_VALUE
                }.thenBy { it.medication.name.lowercase() }
            )
            MedSort.NEWEST -> filtered.sortedByDescending { it.medication.createdAt }
        }
        return MedicinesUiState(
            loading = false,
            profile = profile,
            demoMode = demoMode,
            filter = filters.filter,
            sort = filters.sort,
            query = filters.query,
            searchOpen = filters.searchOpen,
            all = allMeds,
            visible = sorted,
            counts = counts
        )
    }

    fun setFilter(filter: MedFilter) {
        filters.value = filters.value.copy(filter = filter)
    }

    fun setSort(sort: MedSort) {
        filters.value = filters.value.copy(sort = sort)
    }

    fun setQuery(query: String) {
        filters.value = filters.value.copy(query = query)
    }

    fun toggleSearch() {
        val open = !filters.value.searchOpen
        filters.value = filters.value.copy(searchOpen = open, query = if (open) filters.value.query else "")
    }

    fun pauseResume(item: MedicationWithSchedule) {
        val makeActive = !item.medication.isActive
        viewModelScope.launch {
            repository.setMedicationActive(item.medication.id, makeActive)
            reconciler.reconcile()
            messenger.show(if (makeActive) "${item.medication.name} resumed" else "${item.medication.name} paused")
        }
    }

    fun setArchived(item: MedicationWithSchedule, archived: Boolean) {
        viewModelScope.launch {
            repository.setMedicationArchived(item.medication.id, archived)
            reconciler.reconcile()
            messenger.show(if (archived) "${item.medication.name} archived" else "${item.medication.name} restored")
        }
    }
}
