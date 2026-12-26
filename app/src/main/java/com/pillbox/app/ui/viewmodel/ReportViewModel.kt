package com.pillbox.app.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pillbox.app.data.PillboxRepository
import com.pillbox.app.data.preferences.AppPreferencesRepository
import com.pillbox.app.data.report.PdfReportGenerator
import com.pillbox.app.domain.model.ReportData
import com.pillbox.app.util.AppClock
import com.pillbox.app.util.AppMessenger
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class ReportUiState(
    val loading: Boolean = true,
    val report: ReportData? = null,
    val saving: Boolean = false
)

@HiltViewModel
class ReportViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    @ApplicationContext private val context: Context,
    private val prefs: AppPreferencesRepository,
    private val repository: PillboxRepository,
    private val clock: AppClock,
    private val messenger: AppMessenger
) : ViewModel() {

    private val periodDays: Int = savedStateHandle.get<Int>("days") ?: 30
    private val _state = MutableStateFlow(ReportUiState())
    val state: StateFlow<ReportUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val profileId = prefs.snapshot().activeProfileId
            val report = if (profileId == null) null else repository.buildReport(profileId, periodDays, clock.nowMillis())
            _state.value = ReportUiState(loading = false, report = report)
        }
    }

    fun savePdf(uri: Uri) {
        val current = _state.value
        val report = current.report ?: return
        if (current.saving) return
        _state.value = current.copy(saving = true)
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    PdfReportGenerator.writeReport(context, report, uri)
                }
                _state.value = _state.value.copy(saving = false)
                messenger.show("PDF report saved")
            } catch (_: Exception) {
                _state.value = _state.value.copy(saving = false)
                messenger.show("Could not save the PDF. Choose another location and try again.")
            }
        }
    }
}
