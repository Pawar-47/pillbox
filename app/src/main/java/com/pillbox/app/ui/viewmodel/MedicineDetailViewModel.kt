package com.pillbox.app.ui.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pillbox.app.data.PillboxRepository
import com.pillbox.app.data.local.InventoryTransactionEntity
import com.pillbox.app.data.local.ScheduledDoseEntity
import com.pillbox.app.data.preferences.AppPreferencesRepository
import com.pillbox.app.domain.InventoryEstimator
import com.pillbox.app.domain.model.MedicationWithSchedule
import com.pillbox.app.reminder.ReminderReconciler
import com.pillbox.app.util.AppClock
import com.pillbox.app.util.AppMessenger
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MedicineDetailUiState(
    val loading: Boolean = true,
    val bundle: MedicationWithSchedule? = null,
    val recent: List<ScheduledDoseEntity> = emptyList(),
    val nextDose: ScheduledDoseEntity? = null,
    val unresolvedCount: Int = 0,
    val daysRemaining: Int? = null,
    val stockHistory: List<InventoryTransactionEntity> = emptyList(),
    val demoMode: Boolean = false
)

@HiltViewModel
class MedicineDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    prefs: AppPreferencesRepository,
    private val repository: PillboxRepository,
    private val reconciler: ReminderReconciler,
    private val clock: AppClock,
    private val messenger: AppMessenger
) : ViewModel() {

    private val medId: Long = savedStateHandle.get<Long>("medId") ?: -1L

    val uiState: StateFlow<MedicineDetailUiState> = combine(
        repository.observeMedication(medId),
        repository.observeRecentDosesForMedication(medId, 12),
        repository.observeUnresolvedForMedication(medId),
        prefs.preferences,
        repository.observeInventoryTransactions(medId, 12)
    ) { bundle, recent, unresolved, prefsValue, stockHistory ->
        if (bundle == null) {
            MedicineDetailUiState(loading = false, demoMode = prefsValue.demoMode)
        } else {
            val balance = bundle.balance
            val days = if (balance != null && balance.tracked) {
                InventoryEstimator.estimateDaysRemaining(
                    bundle.spec,
                    bundle.medication.doseAmount,
                    balance.quantity,
                    clock.nowMillis(),
                    clock.zone()
                )
            } else null
            MedicineDetailUiState(
                loading = false,
                bundle = bundle,
                recent = recent.filter { it.status.isResolved }.take(6),
                nextDose = unresolved.minByOrNull { it.scheduledAt },
                unresolvedCount = unresolved.size,
                daysRemaining = days,
                stockHistory = stockHistory,
                demoMode = prefsValue.demoMode
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MedicineDetailUiState())

    fun toggleActive() {
        val bundle = uiState.value.bundle ?: return
        val makeActive = !bundle.medication.isActive
        viewModelScope.launch {
            repository.setMedicationActive(medId, makeActive)
            reconciler.reconcile()
            messenger.show(if (makeActive) "${bundle.medication.name} resumed" else "${bundle.medication.name} paused")
        }
    }

    fun setArchived(archived: Boolean) {
        val name = uiState.value.bundle?.medication?.name ?: "Medicine"
        viewModelScope.launch {
            repository.setMedicationArchived(medId, archived)
            reconciler.reconcile()
            messenger.show(if (archived) "$name archived" else "$name restored")
        }
    }

    fun logAsNeeded() {
        viewModelScope.launch {
            val result = repository.logAsNeededDose(medId)
            reconciler.reconcile()
            messenger.show(result.message.ifBlank { "Dose logged" })
        }
    }

    fun addStock(amount: Double, note: String?) {
        viewModelScope.launch {
            repository.addStock(medId, amount, note)
            messenger.show("Stock updated")
        }
    }

    fun correctStock(newQuantity: Double, note: String?) {
        viewModelScope.launch {
            repository.correctStock(medId, newQuantity, note)
            messenger.show("Stock corrected")
        }
    }

    fun discardStock(amount: Double, note: String?) {
        viewModelScope.launch {
            repository.discardStock(medId, amount, note)
            messenger.show("Discarded stock recorded")
        }
    }
}
