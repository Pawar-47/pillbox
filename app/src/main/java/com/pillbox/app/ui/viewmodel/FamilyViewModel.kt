package com.pillbox.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pillbox.app.data.PillboxRepository
import com.pillbox.app.data.preferences.AppPreferencesRepository
import com.pillbox.app.domain.model.ProfileSummary
import com.pillbox.app.reminder.ReminderReconciler
import com.pillbox.app.util.AppClock
import com.pillbox.app.util.AppMessenger
import com.pillbox.app.util.SessionManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class FamilyUiState(
    val loading: Boolean = true,
    val summaries: List<ProfileSummary> = emptyList(),
    val activeProfileId: Long? = null,
    val demoMode: Boolean = false
)

@HiltViewModel
class FamilyViewModel @Inject constructor(
    private val prefs: AppPreferencesRepository,
    private val repository: PillboxRepository,
    private val reconciler: ReminderReconciler,
    private val session: SessionManager,
    private val clock: AppClock,
    private val messenger: AppMessenger
) : ViewModel() {

    val uiState: StateFlow<FamilyUiState> = combine(
        repository.observeProfileSummaries(),
        prefs.preferences
    ) { summaries, prefsValue ->
        FamilyUiState(
            loading = false,
            summaries = summaries.map { it.copy(isSelected = it.profile.id == prefsValue.activeProfileId) },
            activeProfileId = prefsValue.activeProfileId,
            demoMode = prefsValue.demoMode
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FamilyUiState())

    fun addMember(name: String, pin: String?) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            messenger.show("Enter a name for the family member")
            return
        }
        if (!pin.isNullOrBlank() && !isValidPin(pin)) {
            messenger.show("A profile PIN must be 4 digits")
            return
        }
        viewModelScope.launch {
            try {
                repository.createProfile(cleanName, isSelf = false, pin = pin?.takeIf { it.isNotBlank() })
                messenger.show("$cleanName added")
            } catch (_: Exception) {
                messenger.show("Could not add this family member")
            }
        }
    }

    fun updateMember(profileId: Long, name: String, pinEnabled: Boolean, existingHasPin: Boolean, newPin: String, onResult: (Boolean, String?) -> Unit) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            onResult(false, "Enter a name")
            return
        }
        if (pinEnabled && (!existingHasPin || newPin.isNotBlank()) && !isValidPin(newPin)) {
            onResult(false, "A profile PIN must be 4 digits")
            return
        }
        viewModelScope.launch {
            val removePin = !pinEnabled && existingHasPin
            val setPin = pinEnabled && (!existingHasPin || newPin.isNotBlank())
            repository.updateProfile(
                profileId = profileId,
                name = cleanName,
                newPin = if (setPin) newPin else null,
                removePin = removePin
            )
            if (setPin) session.lock(profileId)
            messenger.show("Profile updated")
            onResult(true, null)
        }
    }

    fun archiveMember(profileId: Long) {
        viewModelScope.launch {
            val summaries = uiState.value.summaries
            if (summaries.size <= 1) {
                messenger.show("Keep at least one family profile")
                return@launch
            }
            val target = summaries.firstOrNull { it.profile.id == profileId }?.profile ?: return@launch
            val activeId = prefs.snapshot().activeProfileId
            val fallback = summaries.firstOrNull { it.profile.id != profileId }?.profile
            repository.archiveProfile(profileId, clock.nowMillis())
            reconciler.reconcile()
            if (activeId == profileId && fallback != null) {
                prefs.setActiveProfileId(fallback.id)
                if (fallback.hasPin) session.lock(fallback.id) else session.unlock(fallback.id)
            }
            messenger.show("${target.name} archived")
        }
    }

    fun selectProfile(profileId: Long) {
        viewModelScope.launch {
            val name = uiState.value.summaries.firstOrNull { it.profile.id == profileId }?.profile?.name ?: "profile"
            session.unlock(profileId)
            prefs.setActiveProfileId(profileId)
            messenger.show("Switched to $name")
        }
    }

    fun verifyPinAndSelect(profileId: Long, pin: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = repository.verifyProfilePin(profileId, pin)
            if (ok) {
                val name = uiState.value.summaries.firstOrNull { it.profile.id == profileId }?.profile?.name ?: "profile"
                session.unlock(profileId)
                prefs.setActiveProfileId(profileId)
                messenger.show("Switched to $name")
            }
            onResult(ok)
        }
    }

    private fun isValidPin(pin: String): Boolean = pin.length == 4 && pin.all { it.isDigit() }
}
