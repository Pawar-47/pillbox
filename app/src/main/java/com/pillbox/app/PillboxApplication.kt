package com.pillbox.app

import android.app.Application
import com.pillbox.app.data.preferences.AppPreferencesRepository
import com.pillbox.app.reminder.ReminderNotifier
import com.pillbox.app.reminder.ReminderReconciler
import com.pillbox.app.reminder.ReminderWorkScheduler
import com.pillbox.app.util.AppClock
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class PillboxApplication : Application() {

    @Inject lateinit var notifier: ReminderNotifier
    @Inject lateinit var reconciler: ReminderReconciler
    @Inject lateinit var preferences: AppPreferencesRepository
    @Inject lateinit var clock: AppClock

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        notifier.createChannel()
        ReminderWorkScheduler.schedulePeriodic(this)
        applicationScope.launch {
            val prefs = preferences.snapshot()
            clock.demoMode = prefs.demoMode
            if (prefs.onboardingComplete) {
                reconciler.reconcile()
            }
        }
    }
}
