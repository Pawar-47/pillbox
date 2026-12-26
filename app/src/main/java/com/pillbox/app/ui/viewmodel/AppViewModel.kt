package com.pillbox.app.ui.viewmodel

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pillbox.app.data.DemoDataSeeder
import com.pillbox.app.data.PillboxRepository
import com.pillbox.app.data.local.FamilyProfileEntity
import com.pillbox.app.data.local.ReminderConfigurationEntity
import com.pillbox.app.data.preferences.AppPreferences
import com.pillbox.app.data.preferences.AppPreferencesRepository
import com.pillbox.app.domain.model.TextSizeSetting
import com.pillbox.app.domain.model.ThemeMode
import com.pillbox.app.reminder.ReminderContract
import com.pillbox.app.reminder.ReminderReconciler
import com.pillbox.app.util.AppClock
import com.pillbox.app.util.AppMessenger
import com.pillbox.app.util.SessionManager
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SystemReminderStatus(
    val notificationsEnabled: Boolean = true,
    val notificationsPermissionGranted: Boolean = true,
    val exactAlarmAllowed: Boolean = true,
    val channelExists: Boolean = true,
    val channelEnabled: Boolean = true,
    val batteryOptimizationIgnored: Boolean = false,
    val sdkInt: Int = Build.VERSION.SDK_INT
)

@HiltViewModel
class AppViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val prefs: AppPreferencesRepository,
    private val repository: PillboxRepository,
    private val seeder: DemoDataSeeder,
    private val reconciler: ReminderReconciler,
    private val clock: AppClock,
    private val session: SessionManager,
    private val messenger: AppMessenger
) : ViewModel() {

    private val _preferences = MutableStateFlow<AppPreferences?>(null)
    val preferences: StateFlow<AppPreferences?> = _preferences.asStateFlow()

    val profiles: StateFlow<List<FamilyProfileEntity>> = repository.observeActiveProfiles()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val activeProfile: StateFlow<FamilyProfileEntity?> = combine(preferences, profiles) { p, list ->
        val id = p?.activeProfileId
        list.firstOrNull { it.id == id } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val reminderConfig: StateFlow<ReminderConfigurationEntity> = repository.reminderConfig
        .stateIn(viewModelScope, SharingStarted.Eagerly, ReminderConfigurationEntity())

    val unlockedProfileIds: StateFlow<Set<Long>> = session.unlockedProfileIds

    val isLocked: StateFlow<Boolean> = combine(
        preferences, activeProfile, unlockedProfileIds
    ) { p, profile, unlocked ->
        p?.onboardingComplete == true && profile?.hasPin == true && profile.id !in unlocked
    }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val _systemStatus = MutableStateFlow(SystemReminderStatus())
    val systemStatus: StateFlow<SystemReminderStatus> = _systemStatus.asStateFlow()

    /** App-wide transient confirmations, rendered by the single snackbar host in PillboxApp. */
    val messages = messenger.messages

    init {
        viewModelScope.launch {
            prefs.preferences.collect { p ->
                // Set the clock before publishing preferences so the first screen composed for a
                // restored demo session already sees the demo date and fixed time.
                clock.demoMode = p.demoMode
                _preferences.value = p
            }
        }
        refreshSystemStatus()
    }

    fun refreshSystemStatus() {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val channel: NotificationChannel? = notificationManager?.getNotificationChannel(ReminderContract.CHANNEL_ID)
        val permissionGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else true
        val notificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        val exactAllowed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager?.canScheduleExactAlarms() ?: false
        } else true
        _systemStatus.value = SystemReminderStatus(
            notificationsEnabled = notificationsEnabled,
            notificationsPermissionGranted = permissionGranted,
            exactAlarmAllowed = exactAllowed,
            channelExists = channel != null,
            channelEnabled = channel != null && channel.importance != NotificationManager.IMPORTANCE_NONE,
            batteryOptimizationIgnored = powerManager?.isIgnoringBatteryOptimizations(context.packageName) ?: false,
            sdkInt = Build.VERSION.SDK_INT
        )
    }

    fun onAppResumed() {
        refreshSystemStatus()
    }

    fun reconcileNow(showMessage: Boolean = false) {
        viewModelScope.launch {
            reconciler.reconcile()
            refreshSystemStatus()
            if (showMessage) messenger.show("Reminders checked and rescheduled")
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefs.setThemeMode(mode) }
    }

    fun setTextSize(setting: TextSizeSetting) {
        viewModelScope.launch { prefs.setTextSize(setting) }
    }

    fun setSimplifiedLayout(enabled: Boolean) {
        viewModelScope.launch { prefs.setSimplifiedLayout(enabled) }
    }

    fun setLanguage(code: String) {
        viewModelScope.launch { prefs.setLanguage(code) }
    }

    fun updateReminderConfig(config: ReminderConfigurationEntity, onSaved: (() -> Unit)? = null) {
        viewModelScope.launch {
            repository.updateReminderConfig(config)
            reconciler.reconcile()
            refreshSystemStatus()
            messenger.show("Reminder settings saved")
            onSaved?.invoke()
        }
    }

    fun unlockActiveProfile(pin: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val profile = activeProfile.value
            val ok = profile != null && repository.verifyProfilePin(profile.id, pin)
            if (ok && profile != null) session.unlock(profile.id)
            onResult(ok)
        }
    }

    fun eraseAllData() {
        viewModelScope.launch {
            reconciler.cancelAll()
            clock.demoMode = false
            repository.eraseAllData()
            prefs.reset()
            session.lockAll()
            reconciler.reconcile()
            messenger.show("All app data erased")
        }
    }

    fun enterDemoEnvironment() {
        viewModelScope.launch {
            reconciler.cancelAll()
            clock.demoMode = true
            val result = seeder.seed()
            prefs.completeOnboarding(result.hadiProfileId, demoMode = true)
            clock.demoMode = true
            session.lockAll()
            reconciler.reconcile()
            messenger.show("Demo environment loaded")
        }
    }
}
