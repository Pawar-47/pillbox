package com.pillbox.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pillbox.app.data.PillboxRepository
import com.pillbox.app.data.local.FamilyProfileEntity
import com.pillbox.app.data.preferences.AppPreferencesRepository
import com.pillbox.app.domain.InventoryEstimator
import com.pillbox.app.domain.model.MedicationWithSchedule
import com.pillbox.app.util.AppClock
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
import javax.inject.Inject

data class InventoryItem(
    val bundle: MedicationWithSchedule,
    val daysRemaining: Int?
)

data class InventoryUiState(
    val loading: Boolean = true,
    val profile: FamilyProfileEntity? = null,
    val demoMode: Boolean = false,
    val items: List<InventoryItem> = emptyList(),
    val lowStockCount: Int = 0
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class InventoryViewModel @Inject constructor(
    prefs: AppPreferencesRepository,
    private val repository: PillboxRepository,
    private val clock: AppClock,
    private val messenger: AppMessenger
) : ViewModel() {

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

    val uiState: StateFlow<InventoryUiState> = combine(
        prefs.preferences,
        medsFlow,
        profileFlow
    ) { prefsValue, meds, profile ->
        val now = clock.nowMillis()
        val zone = clock.zone()
        val items = meds
            .filter { !it.medication.isArchived }
            .map { bundle ->
                val balance = bundle.balance
                val days = if (balance != null && balance.tracked) {
                    InventoryEstimator.estimateDaysRemaining(
                        bundle.spec,
                        bundle.medication.doseAmount,
                        balance.quantity,
                        now,
                        zone
                    )
                } else null
                InventoryItem(bundle, days)
            }
            .sortedWith(
                compareBy<InventoryItem> { item ->
                    val b = item.bundle.balance
                    when {
                        b == null || !b.tracked -> 2
                        b.isLow -> 0
                        else -> 1
                    }
                }.thenBy { it.bundle.medication.name.lowercase() }
            )
        InventoryUiState(
            loading = false,
            profile = profile,
            demoMode = prefsValue.demoMode,
            items = items,
            lowStockCount = items.count { it.bundle.balance?.isLow == true }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InventoryUiState())

    fun addStock(medicationId: Long, amount: Double, note: String?) {
        viewModelScope.launch {
            repository.addStock(medicationId, amount, note)
            messenger.show("Stock added")
        }
    }

    fun correctStock(medicationId: Long, newQuantity: Double, note: String?) {
        viewModelScope.launch {
            repository.correctStock(medicationId, newQuantity, note)
            messenger.show("Stock corrected")
        }
    }

    fun discardStock(medicationId: Long, amount: Double, note: String?) {
        viewModelScope.launch {
            repository.discardStock(medicationId, amount, note)
            messenger.show("Discarded stock recorded")
        }
    }
}
