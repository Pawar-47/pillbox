package com.pillbox.app.di

import android.content.Context
import androidx.room.Room
import com.pillbox.app.data.local.DoseEventDao
import com.pillbox.app.data.local.InventoryDao
import com.pillbox.app.data.local.MedicationDao
import com.pillbox.app.data.local.PillboxDatabase
import com.pillbox.app.data.local.ProfileDao
import com.pillbox.app.data.local.ReminderConfigDao
import com.pillbox.app.data.local.ScheduleDao
import com.pillbox.app.data.local.ScheduledDoseDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): PillboxDatabase =
        Room.databaseBuilder(context, PillboxDatabase::class.java, "pillbox.db")
            .build()

    @Provides
    fun provideProfileDao(db: PillboxDatabase): ProfileDao = db.profileDao()

    @Provides
    fun provideMedicationDao(db: PillboxDatabase): MedicationDao = db.medicationDao()

    @Provides
    fun provideScheduleDao(db: PillboxDatabase): ScheduleDao = db.scheduleDao()

    @Provides
    fun provideScheduledDoseDao(db: PillboxDatabase): ScheduledDoseDao = db.scheduledDoseDao()

    @Provides
    fun provideDoseEventDao(db: PillboxDatabase): DoseEventDao = db.doseEventDao()

    @Provides
    fun provideInventoryDao(db: PillboxDatabase): InventoryDao = db.inventoryDao()

    @Provides
    fun provideReminderConfigDao(db: PillboxDatabase): ReminderConfigDao = db.reminderConfigDao()
}
