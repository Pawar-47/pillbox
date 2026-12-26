package com.pillbox.app.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.pillbox.app.data.local.ReminderConfigurationEntity
import com.pillbox.app.domain.model.DoseStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Fired by AlarmManager at the scheduled reminder time. */
class ReminderAlertReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val key = intent.getStringExtra(ReminderContract.EXTRA_OCCURRENCE_KEY) ?: return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val entryPoint = context.reminderEntryPoint()
                val clock = entryPoint.clock()
                if (clock.demoMode) return@launch
                val config = entryPoint.reminderConfigDao().get() ?: ReminderConfigurationEntity()
                if (!config.remindersEnabled) return@launch
                val dose = entryPoint.scheduledDoseDao().getByKey(key) ?: return@launch
                if (dose.status != DoseStatus.PENDING && dose.status != DoseStatus.SNOOZED) return@launch
                val now = clock.nowMillis()
                entryPoint.scheduledDoseDao().updateLastNotified(key, now)
                val profileName = entryPoint.profileDao().getById(dose.profileId)?.name
                entryPoint.reminderNotifier().showReminder(dose.copy(lastNotifiedAt = now), config, profileName)
                // Roll the 7-day alarm window forward as each reminder fires, even if periodic
                // WorkManager maintenance is being deferred by the system.
                entryPoint.reconciler().reconcile()
            } catch (_: Exception) {
                // Never crash a broadcast receiver because of a transient data problem.
            } finally {
                pendingResult.finish()
            }
        }
    }
}

/** Handles Taken, Snooze and Skip notification actions. */
class ReminderActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val key = intent.getStringExtra(ReminderContract.EXTRA_OCCURRENCE_KEY) ?: return
        val action = intent.action ?: return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val entryPoint = context.reminderEntryPoint()
                val repository = entryPoint.repository()
                val reconciler = entryPoint.reconciler()
                val config = repository.getReminderConfig()
                val now = entryPoint.clock().nowMillis()
                when (action) {
                    ReminderContract.ACTION_TAKEN -> repository.resolveTaken(key, now)
                    ReminderContract.ACTION_SKIP -> repository.resolveSkipped(key, null, now)
                    ReminderContract.ACTION_SNOOZE -> repository.snooze(key, config.defaultSnoozeMinutes, now)
                }
                entryPoint.reminderNotifier().cancel(key)
                reconciler.reconcile()
            } catch (_: Exception) {
                // Keep the notification action safe even if the data changed meanwhile.
            } finally {
                pendingResult.finish()
            }
        }
    }
}

/** Restores alarms after reboot, app update, clock/time-zone changes and exact-alarm access changes. */
class ReminderSystemReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                context.reminderEntryPoint().reconciler().reconcile()
            } catch (_: Exception) {
                // Will be retried by periodic WorkManager reconciliation.
            } finally {
                pendingResult.finish()
            }
        }
    }
}
