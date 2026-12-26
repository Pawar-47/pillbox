package com.pillbox.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pillbox.app.data.DemoDataSeeder
import com.pillbox.app.data.PillboxRepository
import com.pillbox.app.data.preferences.AppPreferencesRepository
import com.pillbox.app.domain.model.TextSizeSetting
import com.pillbox.app.domain.model.ThemeMode
import com.pillbox.app.reminder.ReminderReconciler
import com.pillbox.app.util.AppClock
import com.pillbox.app.util.SessionManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class SetupStartMode { DEMO, FRESH }

data class SetupUiState(
    val mode: SetupStartMode = SetupStartMode.DEMO,
    val name: String = "",
    val familyName: String = "",
    val familyRelation: String = "",
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val textSize: TextSizeSetting = TextSizeSetting.DEFAULT,
    val simplifiedLayout: Boolean = false,
    val language: String = "en",
    val error: String? = null,
    val saving: Boolean = false,
    val finished: Boolean = false
)

@HiltViewModel
class SetupViewModel @Inject constructor(
    private val prefs: AppPreferencesRepository,
    private val repository: PillboxRepository,
    private val seeder: DemoDataSeeder,
    private val clock: AppClock,
    private val reconciler: ReminderReconciler,
    private val session: SessionManager
) : ViewModel() {

    private val _state = MutableStateFlow(SetupUiState())
    val state: StateFlow<SetupUiState> = _state.asStateFlow()

    fun setMode(mode: SetupStartMode) = _state.update { it.copy(mode = mode, error = null) }
    fun setName(value: String) = _state.update { it.copy(name = value, error = null) }
    fun setFamilyName(value: String) = _state.update { it.copy(familyName = value) }
    fun setFamilyRelation(value: String) = _state.update { it.copy(familyRelation = value) }
    fun setThemeMode(value: ThemeMode) = _state.update { it.copy(themeMode = value) }
    fun setTextSize(value: TextSizeSetting) = _state.update { it.copy(textSize = value) }
    fun setSimplified(value: Boolean) = _state.update { it.copy(simplifiedLayout = value) }
    fun setLanguage(value: String) = _state.update { it.copy(language = value) }

    private fun MutableStateFlow<SetupUiState>.update(transform: (SetupUiState) -> SetupUiState) {
        value = transform(value)
    }

    fun finish() {
        val current = _state.value
        if (current.saving) return
        if (current.mode == SetupStartMode.FRESH && current.name.trim().isEmpty()) {
            _state.value = current.copy(error = "Enter your name so Pillbox knows whose medicines these are.")
            return
        }
        _state.value = current.copy(saving = true, error = null)
        viewModelScope.launch {
            try {
                reconciler.cancelAll()
                if (current.mode == SetupStartMode.DEMO) {
                    clock.demoMode = true
                    val result = seeder.seed()
                    prefs.setThemeMode(current.themeMode)
                    prefs.setTextSize(current.textSize)
                    prefs.setSimplifiedLayout(current.simplifiedLayout)
                    prefs.setLanguage(current.language)
                    prefs.completeOnboarding(result.hadiProfileId, demoMode = true)
                    clock.demoMode = true
                    session.lockAll()
                    reconciler.reconcile()
                } else {
                    clock.demoMode = false
                    repository.eraseAllData()
                    val ownId = repository.createProfile(current.name.trim(), isSelf = true)
                    if (current.familyName.trim().isNotEmpty()) {
                        repository.createProfile(current.familyName.trim(), isSelf = false)
                    }
                    prefs.setThemeMode(current.themeMode)
                    prefs.setTextSize(current.textSize)
                    prefs.setSimplifiedLayout(current.simplifiedLayout)
                    prefs.setLanguage(current.language)
                    prefs.completeOnboarding(ownId, demoMode = false)
                    clock.demoMode = false
                    session.unlock(ownId)
                    reconciler.reconcile()
                }
                _state.value = _state.value.copy(saving = false, finished = true)
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    saving = false,
                    error = "Could not finish setup. Please try again."
                )
            }
        }
    }
}
