package com.pillbox.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        FamilyProfileEntity::class,
        MedicationEntity::class,
        MedicationScheduleEntity::class,
        ScheduledDoseEntity::class,
        DoseEventEntity::class,
        InventoryBalanceEntity::class,
        InventoryTransactionEntity::class,
        ReminderConfigurationEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class PillboxDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun medicationDao(): MedicationDao
    abstract fun scheduleDao(): ScheduleDao
    abstract fun scheduledDoseDao(): ScheduledDoseDao
    abstract fun doseEventDao(): DoseEventDao
    abstract fun inventoryDao(): InventoryDao
    abstract fun reminderConfigDao(): ReminderConfigDao
}
