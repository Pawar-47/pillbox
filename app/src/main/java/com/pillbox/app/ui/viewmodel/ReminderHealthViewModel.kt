package com.pillbox.app.ui.viewmodel

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pillbox.app.BuildConfig
import com.pillbox.app.data.PillboxRepository
import com.pillbox.app.data.local.FamilyProfileEntity
import com.pillbox.app.data.local.ReminderConfigurationEntity
import com.pillbox.app.data.local.ScheduledDoseEntity
import com.pillbox.app.data.preferences.AppPreferencesRepository
import com.pillbox.app.reminder.ReminderContract
import com.pillbox.app.reminder.ReminderReconciler
import com.pillbox.app.util.AppClock
import com.pillbox.app.util.AppMessenger
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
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

data class ReminderHealthUiState(
    val loading: Boolean = true,
    val system: SystemReminderStatus = SystemReminderStatus(),
    val config: ReminderConfigurationEntity = ReminderConfigurationEntity(),
    val demoMode: Boolean = false,
    val profileName: String = "",
    val nextDose: ScheduledDoseEntity? = null,
    val nowMillis: Long = 0L,
    val appVersion: String = BuildConfig.VERSION_NAME
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ReminderHealthViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    prefs: AppPreferencesRepository,
    private val repository: PillboxRepository,
    private val reconciler: ReminderReconciler,
    private val clock: AppClock,
    private val messenger: AppMessenger
) : ViewModel() {

    private val systemStatus = MutableStateFlow(SystemReminderStatus())

    private val activeProfileId: Flow<Long?> =
        prefs.preferences.map { it.activeProfileId }.distinctUntilChanged()

    private val nextDoseFlow: Flow<ScheduledDoseEntity?> = activeProfileId.flatMapLatest { profileId ->
        if (profileId == null) flowOf(null) else repository.observeNextUnresolved(profileId)
    }

    private val profileFlow: Flow<FamilyProfileEntity?> = activeProfileId.flatMapLatest { profileId ->
        if (profileId == null) flowOf(null) else repository.observeProfile(profileId)
    }

    val uiState: StateFlow<ReminderHealthUiState> = combine(
        prefs.preferences,
        systemStatus,
        repository.reminderConfig,
        nextDoseFlow,
        profileFlow
    ) { prefsValue, system, config, nextDose, profile ->
        ReminderHealthUiState(
            loading = false,
            system = system,
            config = config,
            demoMode = prefsValue.demoMode,
            profileName = profile?.displayName.orEmpty(),
            nextDose = nextDose,
            nowMillis = clock.nowMillis(),
            appVersion = BuildConfig.VERSION_NAME
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReminderHealthUiState())

    init {
        refresh()
    }

    fun refresh() {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val channel = notificationManager?.getNotificationChannel(ReminderContract.CHANNEL_ID)
        val permissionGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else true
        val exactAllowed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager?.canScheduleExactAlarms() ?: false
        } else true
        systemStatus.value = SystemReminderStatus(
            notificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled(),
            notificationsPermissionGranted = permissionGranted,
            exactAlarmAllowed = exactAllowed,
            channelExists = channel != null,
            channelEnabled = channel != null && channel.importance != NotificationManager.IMPORTANCE_NONE,
            batteryOptimizationIgnored = powerManager?.isIgnoringBatteryOptimizations(context.packageName) ?: false,
            sdkInt = Build.VERSION.SDK_INT
        )
    }

    fun refreshAndReconcile(showMessage: Boolean = true) {
        viewModelScope.launch {
            reconciler.reconcile()
            refresh()
            if (showMessage) messenger.show("Reminders re-checked and rescheduled")
        }
    }

    fun setRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val config = repository.getReminderConfig().copy(remindersEnabled = enabled)
            repository.updateReminderConfig(config)
            reconciler.reconcile()
            refresh()
            messenger.show(if (enabled) "Medication reminders turned on" else "Medication reminders turned off")
        }
    }
}
