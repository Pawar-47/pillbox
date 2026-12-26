package com.pillbox.app.reminder

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

/** Deferrable maintenance: extends the occurrence horizon and re-checks overdue doses. */
class ReconcileWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = try {
        applicationContext.reminderEntryPoint().reconciler().reconcile()
        Result.success()
    } catch (_: Exception) {
        Result.retry()
    }
}

object ReminderWorkScheduler {
    private const val WORK_NAME = "pillbox-reminder-reconcile"

    fun schedulePeriodic(context: Context) {
        val request = PeriodicWorkRequestBuilder<ReconcileWorker>(6, TimeUnit.HOURS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }
}
