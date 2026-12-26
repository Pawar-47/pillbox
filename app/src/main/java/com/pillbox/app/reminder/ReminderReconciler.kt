package com.pillbox.app.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.pillbox.app.data.PillboxRepository
import com.pillbox.app.data.local.ReminderConfigDao
import com.pillbox.app.data.local.ReminderConfigurationEntity
import com.pillbox.app.data.local.ScheduledDoseDao
import com.pillbox.app.data.local.ScheduledDoseEntity
import com.pillbox.app.domain.model.DoseStatus
import com.pillbox.app.util.AppClock
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Reconciles Android alarms with the local database.
 *
 * Reconciliation is idempotent: one PendingIntent exists per dose occurrence (derived from its stable
 * occurrence key), so running reconciliation repeatedly replaces the same alarms rather than
 * creating duplicates. It is called at app start, after schedule/dose changes, after reboot, on time
 * or time-zone changes, when exact-alarm access changes, from notification actions and periodically
 * through WorkManager.
 */
@Singleton
class ReminderReconciler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: PillboxRepository,
    private val scheduledDoseDao: ScheduledDoseDao,
    private val reminderConfigDao: ReminderConfigDao,
    private val clock: AppClock
) {
    private val mutex = Mutex()
    private val alarmManager: AlarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    suspend fun reconcile() {
        mutex.withLock {
            val now = clock.nowMillis()
            val config = reminderConfigDao.get() ?: ReminderConfigurationEntity()

            if (clock.demoMode) {
                cancelFor(scheduledDoseDao.getAllUnresolved(PillboxRepository.UNRESOLVED))
                reminderConfigDao.upsert(
                    config.copy(
                        lastReconciledAt = now,
                        lastReconcileMode = "Demo · in-app only",
                        lastReconciledCount = 0
                    )
                )
                return
            }

            if (!config.remindersEnabled) {
                cancelFor(scheduledDoseDao.getAllUnresolved(PillboxRepository.UNRESOLVED))
                reminderConfigDao.upsert(
                    config.copy(
                        lastReconciledAt = now,
                        lastReconcileMode = "Reminders turned off",
                        lastReconciledCount = 0
                    )
                )
                return
            }

            // 1. Resolve overdue occurrences that passed the missed window.
            repository.markMissedDue(now, config.missedAfterMinutes)
            // 2. Extend the occurrence horizon without replacing existing rows.
            repository.ensureFutureOccurrences(now)

            val exactAllowed = canScheduleExactAlarms()
            val unresolved = scheduledDoseDao.getAllUnresolved(PillboxRepository.UNRESOLVED)
            val cooldownMillis = 15 * 60_000L
            // Only the next 7 days are materialised as system alarms, keeping the app far below
            // Android's concurrent exact-alarm limit. The window rolls forward on every alarm,
            // periodic WorkManager pass, app start and data change.
            val scheduleHorizon = now + 7L * 24L * 60L * 60L * 1000L
            var count = 0
            for (dose in unresolved) {
                if (dose.medicationId <= 0L) continue
                val dueAt = when {
                    dose.status == DoseStatus.SNOOZED && dose.snoozeUntil != null -> dose.snoozeUntil
                    else -> dose.scheduledAt
                }
                if (dueAt > scheduleHorizon) continue
                val triggerAt = if (dueAt > now) {
                    dueAt
                } else {
                    // Overdue: notify soon, but avoid re-alerting on every reconciliation pass.
                    val last = dose.lastNotifiedAt
                    if (last != null && now - last < cooldownMillis) continue
                    now + 2_000L
                }
                scheduleAlarm(dose, triggerAt, exactAllowed, now)
                count++
            }

            reminderConfigDao.upsert(
                config.copy(
                    lastReconciledAt = now,
                    lastReconcileMode = if (exactAllowed) "Exact alarms" else "Inexact fallback (exact alarm access not granted)",
                    lastReconciledCount = count
                )
            )
        }
    }

    /** Cancels every known dose alarm, used before erasing data or switching to demo mode. */
    suspend fun cancelAll() {
        mutex.withLock {
            cancelFor(scheduledDoseDao.getAllUnresolved(PillboxRepository.UNRESOLVED))
        }
    }

    fun canScheduleExactAlarms(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) alarmManager.canScheduleExactAlarms() else true

    private fun cancelFor(doses: List<ScheduledDoseEntity>) {
        for (dose in doses) {
            alarmManager.cancel(alertPendingIntent(dose.occurrenceKey))
        }
    }

    private fun scheduleAlarm(dose: ScheduledDoseEntity, triggerAt: Long, exactAllowed: Boolean, now: Long) {
        val pendingIntent = alertPendingIntent(dose.occurrenceKey)
        try {
            if (exactAllowed) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            }
        } catch (_: SecurityException) {
            // Exact-alarm access can be revoked at any moment; fall back to an inexact alarm.
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
        }
    }

    private fun alertPendingIntent(occurrenceKey: String): PendingIntent {
        val intent = Intent(context, ReminderAlertReceiver::class.java).apply {
            action = ReminderContract.ACTION_ALERT
            putExtra(ReminderContract.EXTRA_OCCURRENCE_KEY, occurrenceKey)
        }
        return PendingIntent.getBroadcast(
            context,
            occurrenceKey.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
