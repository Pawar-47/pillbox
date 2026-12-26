package com.pillbox.app.ui.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pillbox.app.data.BackupService
import com.pillbox.app.data.preferences.AppPreferencesRepository
import com.pillbox.app.domain.BackupCrypto
import com.pillbox.app.reminder.ReminderReconciler
import com.pillbox.app.util.AppMessenger
import com.pillbox.app.util.SessionManager
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject

data class BackupUiState(
    val busy: Boolean = false,
    val lastBackupAt: Long? = null
)

@HiltViewModel
class BackupViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val prefs: AppPreferencesRepository,
    private val backupService: BackupService,
    private val reconciler: ReminderReconciler,
    private val session: SessionManager,
    private val messenger: AppMessenger
) : ViewModel() {

    private val busy = MutableStateFlow(false)

    val uiState: StateFlow<BackupUiState> = combine(busy, prefs.preferences) { isBusy, prefsValue ->
        BackupUiState(busy = isBusy, lastBackupAt = prefsValue.lastBackupAt)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BackupUiState())

    fun export(uri: Uri, passphrase: String) {
        if (busy.value) return
        if (passphrase.length < 4) {
            messenger.show("Use a passphrase of at least 4 characters")
            return
        }
        busy.value = true
        viewModelScope.launch {
            try {
                val encrypted = withContext(Dispatchers.Default) {
                    BackupCrypto.encrypt(backupService.exportJson(), passphrase)
                }
                withContext(Dispatchers.IO) {
                    val stream = context.contentResolver.openOutputStream(uri)
                        ?: throw IOException("Could not open the selected file")
                    stream.use { it.write(encrypted.toByteArray(Charsets.UTF_8)) }
                }
                prefs.setLastBackupAt(System.currentTimeMillis())
                messenger.show("Encrypted backup saved")
            } catch (e: Exception) {
                messenger.show(e.message ?: "Could not create the backup")
            } finally {
                busy.value = false
            }
        }
    }

    fun restore(uri: Uri, passphrase: String) {
        if (busy.value) return
        busy.value = true
        viewModelScope.launch {
            try {
                val encrypted = withContext(Dispatchers.IO) {
                    val stream = context.contentResolver.openInputStream(uri)
                        ?: throw IOException("Could not open the selected file")
                    stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                }
                val json = withContext(Dispatchers.Default) {
                    BackupCrypto.decrypt(encrypted, passphrase)
                }
                backupService.restoreJson(json)
                reconciler.reconcile()
                session.lockAll()
                messenger.show("Backup restored")
            } catch (e: Exception) {
                messenger.show(e.message ?: "Could not restore the backup")
            } finally {
                busy.value = false
            }
        }
    }
}
