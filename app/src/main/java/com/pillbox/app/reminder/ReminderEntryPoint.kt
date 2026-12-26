package com.pillbox.app.reminder

import android.content.Context
import com.pillbox.app.data.PillboxRepository
import com.pillbox.app.data.local.ProfileDao
import com.pillbox.app.data.local.ReminderConfigDao
import com.pillbox.app.data.local.ScheduledDoseDao
import com.pillbox.app.data.preferences.AppPreferencesRepository
import com.pillbox.app.util.AppClock
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/** Lets broadcast receivers and WorkManager workers reach Hilt-managed singletons. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface ReminderEntryPoint {
    fun repository(): PillboxRepository
    fun reconciler(): ReminderReconciler
    fun reminderNotifier(): ReminderNotifier
    fun clock(): AppClock
    fun scheduledDoseDao(): ScheduledDoseDao
    fun reminderConfigDao(): ReminderConfigDao
    fun profileDao(): ProfileDao
    fun appPreferences(): AppPreferencesRepository
}

fun Context.reminderEntryPoint(): ReminderEntryPoint =
    EntryPointAccessors.fromApplication(applicationContext, ReminderEntryPoint::class.java)
