package com.pillbox.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.pillbox.app.domain.model.DoseEventType
import com.pillbox.app.domain.model.DoseStatus
import com.pillbox.app.domain.model.InventoryTxType
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profiles WHERE isArchived = 0 ORDER BY isSelf DESC, id ASC")
    fun observeActiveProfiles(): Flow<List<FamilyProfileEntity>>

    @Query("SELECT * FROM profiles ORDER BY isSelf DESC, id ASC")
    fun observeAllProfiles(): Flow<List<FamilyProfileEntity>>

    @Query("SELECT * FROM profiles WHERE id = :id")
    fun observeById(id: Long): Flow<FamilyProfileEntity?>

    @Query("SELECT * FROM profiles WHERE id = :id")
    suspend fun getById(id: Long): FamilyProfileEntity?

    @Query("SELECT * FROM profiles ORDER BY isSelf DESC, id ASC")
    suspend fun getAll(): List<FamilyProfileEntity>

    @Query("SELECT COUNT(*) FROM profiles WHERE isArchived = 0")
    suspend fun activeCount(): Int

    @Insert
    suspend fun insert(profile: FamilyProfileEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(profiles: List<FamilyProfileEntity>)

    @Update
    suspend fun update(profile: FamilyProfileEntity)

    @Query("DELETE FROM profiles WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM profiles")
    suspend fun clear()
}

@Dao
interface MedicationDao {
    @Query("SELECT * FROM medications WHERE profileId = :profileId ORDER BY name COLLATE NOCASE ASC")
    fun observeAllForProfile(profileId: Long): Flow<List<MedicationEntity>>

    @Query("SELECT * FROM medications ORDER BY id ASC")
    fun observeAll(): Flow<List<MedicationEntity>>

    @Query("SELECT * FROM medications WHERE id = :id")
    fun observeById(id: Long): Flow<MedicationEntity?>

    @Query("SELECT * FROM medications WHERE id = :id")
    suspend fun getById(id: Long): MedicationEntity?

    @Query("SELECT * FROM medications ORDER BY id ASC")
    suspend fun getAll(): List<MedicationEntity>

    @Query("SELECT * FROM medications WHERE profileId = :profileId AND isArchived = 0 AND isActive = 1 ORDER BY id ASC")
    suspend fun getActiveForProfile(profileId: Long): List<MedicationEntity>

    @Query("SELECT * FROM medications WHERE isArchived = 0 AND isActive = 1 ORDER BY id ASC")
    suspend fun getAllActive(): List<MedicationEntity>

    @Insert
    suspend fun insert(medication: MedicationEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(medications: List<MedicationEntity>)

    @Update
    suspend fun update(medication: MedicationEntity)

    @Query("DELETE FROM medications")
    suspend fun clear()
}

@Dao
interface ScheduleDao {
    @Query("SELECT * FROM schedules ORDER BY id ASC")
    fun observeAll(): Flow<List<MedicationScheduleEntity>>

    @Query("SELECT * FROM schedules WHERE medicationId = :medicationId")
    fun observeByMedication(medicationId: Long): Flow<MedicationScheduleEntity?>

    @Query("SELECT * FROM schedules WHERE medicationId = :medicationId")
    suspend fun getByMedication(medicationId: Long): MedicationScheduleEntity?

    @Query("SELECT * FROM schedules ORDER BY id ASC")
    suspend fun getAll(): List<MedicationScheduleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(schedule: MedicationScheduleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(schedules: List<MedicationScheduleEntity>)

    @Query("DELETE FROM schedules WHERE medicationId = :medicationId")
    suspend fun deleteByMedication(medicationId: Long)

    @Query("DELETE FROM schedules")
    suspend fun clear()
}

@Dao
interface ScheduledDoseDao {
    @Query("SELECT * FROM scheduled_doses WHERE profileId = :profileId AND scheduledEpochDay BETWEEN :fromDay AND :toDay ORDER BY scheduledAt ASC")
    fun observeBetween(profileId: Long, fromDay: Long, toDay: Long): Flow<List<ScheduledDoseEntity>>

    @Query("SELECT * FROM scheduled_doses WHERE profileId = :profileId AND scheduledEpochDay BETWEEN :fromDay AND :toDay ORDER BY scheduledAt ASC")
    suspend fun getBetween(profileId: Long, fromDay: Long, toDay: Long): List<ScheduledDoseEntity>

    @Query("SELECT * FROM scheduled_doses WHERE occurrenceKey = :key LIMIT 1")
    fun observeByKey(key: String): Flow<ScheduledDoseEntity?>

    @Query("SELECT * FROM scheduled_doses WHERE occurrenceKey = :key LIMIT 1")
    suspend fun getByKey(key: String): ScheduledDoseEntity?

    @Query("SELECT * FROM scheduled_doses WHERE medicationId = :medicationId ORDER BY scheduledAt DESC LIMIT :limit")
    fun observeRecentForMedication(medicationId: Long, limit: Int): Flow<List<ScheduledDoseEntity>>

    @Query("SELECT * FROM scheduled_doses WHERE medicationId = :medicationId AND status IN (:statuses) ORDER BY scheduledAt ASC")
    fun observeUnresolvedForMedication(medicationId: Long, statuses: List<DoseStatus>): Flow<List<ScheduledDoseEntity>>

    @Query("SELECT * FROM scheduled_doses WHERE profileId = :profileId AND status IN (:statuses) ORDER BY COALESCE(snoozeUntil, scheduledAt) ASC")
    suspend fun getUnresolvedForProfile(profileId: Long, statuses: List<DoseStatus>): List<ScheduledDoseEntity>

    @Query("SELECT * FROM scheduled_doses WHERE profileId = :profileId AND status IN (:statuses) ORDER BY scheduledAt ASC LIMIT 1")
    fun observeNextUnresolved(profileId: Long, statuses: List<DoseStatus>): Flow<ScheduledDoseEntity?>

    @Query("SELECT * FROM scheduled_doses WHERE status IN (:statuses) ORDER BY scheduledAt ASC")
    suspend fun getAllUnresolved(statuses: List<DoseStatus>): List<ScheduledDoseEntity>

    @Query("SELECT * FROM scheduled_doses WHERE status IN (:statuses) AND scheduledAt BETWEEN :fromMillis AND :toMillis ORDER BY scheduledAt ASC")
    suspend fun getUnresolvedBetween(statuses: List<DoseStatus>, fromMillis: Long, toMillis: Long): List<ScheduledDoseEntity>

    @Query("SELECT * FROM scheduled_doses ORDER BY id ASC")
    suspend fun getAll(): List<ScheduledDoseEntity>

    @Query("SELECT COUNT(*) FROM scheduled_doses WHERE status IN (:statuses)")
    suspend fun countByStatuses(statuses: List<DoseStatus>): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(dose: ScheduledDoseEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(doses: List<ScheduledDoseEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllReplace(doses: List<ScheduledDoseEntity>)

    @Update
    suspend fun update(dose: ScheduledDoseEntity)

    @Query("UPDATE scheduled_doses SET lastNotifiedAt = :timestamp WHERE occurrenceKey = :key")
    suspend fun updateLastNotified(key: String, timestamp: Long)

    @Query("DELETE FROM scheduled_doses WHERE occurrenceKey = :key")
    suspend fun deleteByKey(key: String)

    @Query("DELETE FROM scheduled_doses WHERE medicationId = :medicationId AND status IN (:statuses) AND scheduledAt >= :fromMillis")
    suspend fun deleteFutureUnresolved(medicationId: Long, statuses: List<DoseStatus>, fromMillis: Long): Int

    @Query("DELETE FROM scheduled_doses WHERE profileId = :profileId AND status IN (:statuses) AND scheduledAt >= :fromMillis")
    suspend fun deleteFutureUnresolvedForProfile(profileId: Long, statuses: List<DoseStatus>, fromMillis: Long): Int

    @Query("DELETE FROM scheduled_doses")
    suspend fun clear()
}

@Dao
interface DoseEventDao {
    @Query("SELECT * FROM dose_events WHERE profileId = :profileId AND timestamp BETWEEN :fromMillis AND :toMillis ORDER BY timestamp DESC")
    fun observeBetween(profileId: Long, fromMillis: Long, toMillis: Long): Flow<List<DoseEventEntity>>

    @Query("SELECT * FROM dose_events ORDER BY id ASC")
    suspend fun getAll(): List<DoseEventEntity>

    @Insert
    suspend fun insert(event: DoseEventEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(events: List<DoseEventEntity>)

    @Query("DELETE FROM dose_events")
    suspend fun clear()
}

@Dao
interface InventoryDao {
    @Query("SELECT * FROM inventory_balances WHERE profileId = :profileId ORDER BY medicationId ASC")
    fun observeBalances(profileId: Long): Flow<List<InventoryBalanceEntity>>

    @Query("SELECT * FROM inventory_balances ORDER BY medicationId ASC")
    fun observeAllBalances(): Flow<List<InventoryBalanceEntity>>

    @Query("SELECT * FROM inventory_balances WHERE medicationId = :medicationId")
    fun observeByMedication(medicationId: Long): Flow<InventoryBalanceEntity?>

    @Query("SELECT * FROM inventory_balances WHERE medicationId = :medicationId")
    suspend fun getByMedication(medicationId: Long): InventoryBalanceEntity?

    @Query("SELECT * FROM inventory_balances ORDER BY medicationId ASC")
    suspend fun getAllBalances(): List<InventoryBalanceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(balance: InventoryBalanceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(balances: List<InventoryBalanceEntity>)

    @Query("SELECT * FROM inventory_transactions WHERE occurrenceKey = :key AND type = :type ORDER BY id DESC LIMIT 1")
    suspend fun getTransactionForOccurrence(key: String, type: InventoryTxType): InventoryTransactionEntity?

    @Query("SELECT * FROM inventory_transactions WHERE medicationId = :medicationId ORDER BY id DESC LIMIT :limit")
    fun observeTransactionsForMedication(medicationId: Long, limit: Int): Flow<List<InventoryTransactionEntity>>

    @Query("SELECT * FROM inventory_transactions ORDER BY id ASC")
    suspend fun getAllTransactions(): List<InventoryTransactionEntity>

    @Insert
    suspend fun insertTransaction(transaction: InventoryTransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllTransactions(transactions: List<InventoryTransactionEntity>)

    @Query("DELETE FROM inventory_transactions")
    suspend fun clearTransactions()

    @Query("DELETE FROM inventory_balances")
    suspend fun clearBalances()
}

@Dao
interface ReminderConfigDao {
    @Query("SELECT * FROM reminder_config WHERE id = 1")
    fun observe(): Flow<ReminderConfigurationEntity?>

    @Query("SELECT * FROM reminder_config WHERE id = 1")
    suspend fun get(): ReminderConfigurationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(config: ReminderConfigurationEntity)
}
