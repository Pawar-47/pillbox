package com.pillbox.app.data

import androidx.room.withTransaction
import com.pillbox.app.data.local.DoseEventDao
import com.pillbox.app.data.local.DoseEventEntity
import com.pillbox.app.data.local.FamilyProfileEntity
import com.pillbox.app.data.local.InventoryBalanceEntity
import com.pillbox.app.data.local.InventoryDao
import com.pillbox.app.data.local.InventoryTransactionEntity
import com.pillbox.app.data.local.MedicationDao
import com.pillbox.app.data.local.MedicationEntity
import com.pillbox.app.data.local.MedicationScheduleEntity
import com.pillbox.app.data.local.PillboxDatabase
import com.pillbox.app.data.local.ProfileDao
import com.pillbox.app.data.local.ReminderConfigDao
import com.pillbox.app.data.local.ReminderConfigurationEntity
import com.pillbox.app.data.local.ScheduleDao
import com.pillbox.app.data.local.ScheduledDoseDao
import com.pillbox.app.data.local.ScheduledDoseEntity
import com.pillbox.app.data.local.encodeTimes
import com.pillbox.app.data.local.parsedTimes
import com.pillbox.app.data.local.toSpec
import com.pillbox.app.domain.AdherenceCalculator
import com.pillbox.app.domain.DoseRules
import com.pillbox.app.domain.InventoryEstimator
import com.pillbox.app.domain.PinHasher
import com.pillbox.app.domain.ScheduleEngine
import com.pillbox.app.domain.model.AdherenceSummary
import com.pillbox.app.domain.model.DoseEventType
import com.pillbox.app.domain.model.DoseResolution
import com.pillbox.app.domain.model.DoseStatus
import com.pillbox.app.domain.model.InventoryTxType
import com.pillbox.app.domain.model.MedicationDraft
import com.pillbox.app.domain.model.MedicationWithSchedule
import com.pillbox.app.domain.model.ProfileSummary
import com.pillbox.app.domain.model.ReportData
import com.pillbox.app.domain.model.ReportEventRow
import com.pillbox.app.domain.model.ReportInventoryRow
import com.pillbox.app.domain.model.ReportMedicationRow
import com.pillbox.app.domain.model.ScheduleSpec
import com.pillbox.app.domain.model.ScheduleType
import com.pillbox.app.domain.model.formatNumber
import com.pillbox.app.domain.model.formatQuantityWithUnit
import com.pillbox.app.domain.model.pluralizeUnit
import com.pillbox.app.util.AppClock
import com.pillbox.app.util.formatDateTime
import com.pillbox.app.util.formatDateLong
import com.pillbox.app.util.formatDateShort
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/**
 * Local-only source of truth for profiles, medications, schedules, dose occurrences and inventory.
 * Every dose confirmation / correction / stock action is executed in a Room transaction so that
 * occurrence state, dose events and inventory movements never drift apart.
 */
@Singleton
class PillboxRepository @Inject constructor(
    private val db: PillboxDatabase,
    private val profileDao: ProfileDao,
    private val medicationDao: MedicationDao,
    private val scheduleDao: ScheduleDao,
    private val scheduledDoseDao: ScheduledDoseDao,
    private val doseEventDao: DoseEventDao,
    private val inventoryDao: InventoryDao,
    private val reminderConfigDao: ReminderConfigDao,
    private val clock: AppClock
) {
    companion object {
        val UNRESOLVED = listOf(DoseStatus.PENDING, DoseStatus.SNOOZED)
        val RESOLVED = listOf(DoseStatus.TAKEN, DoseStatus.TAKEN_LATE, DoseStatus.SKIPPED, DoseStatus.MISSED)
        const val HORIZON_DAYS = 60L
    }

    // ---------------------------------------------------------------------------------------------
    // Flows used by the UI
    // ---------------------------------------------------------------------------------------------

    val reminderConfig: Flow<ReminderConfigurationEntity> =
        reminderConfigDao.observe().map { it ?: ReminderConfigurationEntity() }

    suspend fun getReminderConfig(): ReminderConfigurationEntity =
        reminderConfigDao.get() ?: ReminderConfigurationEntity()

    fun observeActiveProfiles(): Flow<List<FamilyProfileEntity>> = profileDao.observeActiveProfiles()

    fun observeProfile(profileId: Long): Flow<FamilyProfileEntity?> = profileDao.observeById(profileId)

    fun observeProfileSummaries(): Flow<List<ProfileSummary>> =
        combine(
            profileDao.observeActiveProfiles(),
            medicationDao.observeAll(),
            inventoryDao.observeAllBalances()
        ) { profiles, medications, balances ->
            val activeMedsByProfile = medications.filter { !it.isArchived }.groupBy { it.profileId }
            val balancesByMed = balances.associateBy { it.medicationId }
            profiles.map { profile ->
                val meds = activeMedsByProfile[profile.id].orEmpty()
                val medIds = meds.map { it.id }.toSet()
                val stockLeft = balances
                    .filter { it.tracked && it.medicationId in medIds }
                    .sumOf { it.quantity }
                    .roundToInt()
                ProfileSummary(
                    profile = profile,
                    activeMedCount = meds.size,
                    totalStockLeft = stockLeft,
                    isSelected = false
                )
            }
        }

    fun observeMedications(profileId: Long): Flow<List<MedicationWithSchedule>> =
        combine(
            medicationDao.observeAllForProfile(profileId),
            scheduleDao.observeAll(),
            inventoryDao.observeBalances(profileId)
        ) { medications, schedules, balances ->
            val scheduleByMed = schedules.associateBy { it.medicationId }
            val balanceByMed = balances.associateBy { it.medicationId }
            medications.mapNotNull { med ->
                scheduleByMed[med.id]?.let { schedule ->
                    MedicationWithSchedule(med, schedule, balanceByMed[med.id])
                }
            }
        }

    fun observeMedication(medicationId: Long): Flow<MedicationWithSchedule?> =
        combine(
            medicationDao.observeById(medicationId),
            scheduleDao.observeByMedication(medicationId),
            inventoryDao.observeByMedication(medicationId)
        ) { med, schedule, balance ->
            if (med != null && schedule != null) MedicationWithSchedule(med, schedule, balance) else null
        }

    fun observeDosesBetween(profileId: Long, fromEpochDay: Long, toEpochDay: Long): Flow<List<ScheduledDoseEntity>> =
        scheduledDoseDao.observeBetween(profileId, fromEpochDay, toEpochDay)

    fun observeDose(occurrenceKey: String): Flow<ScheduledDoseEntity?> =
        scheduledDoseDao.observeByKey(occurrenceKey)

    fun observeNextUnresolved(profileId: Long): Flow<ScheduledDoseEntity?> =
        scheduledDoseDao.observeNextUnresolved(profileId, UNRESOLVED)

    fun observeEventsBetween(profileId: Long, fromMillis: Long, toMillis: Long): Flow<List<DoseEventEntity>> =
        doseEventDao.observeBetween(profileId, fromMillis, toMillis)

    fun observeRecentDosesForMedication(medicationId: Long, limit: Int = 8): Flow<List<ScheduledDoseEntity>> =
        scheduledDoseDao.observeRecentForMedication(medicationId, limit)

    fun observeUnresolvedForMedication(medicationId: Long): Flow<List<ScheduledDoseEntity>> =
        scheduledDoseDao.observeUnresolvedForMedication(medicationId, UNRESOLVED)

    fun observeInventoryTransactions(medicationId: Long, limit: Int = 25): Flow<List<InventoryTransactionEntity>> =
        inventoryDao.observeTransactionsForMedication(medicationId, limit)

    suspend fun getMedication(medicationId: Long): MedicationWithSchedule? {
        val med = medicationDao.getById(medicationId) ?: return null
        val schedule = scheduleDao.getByMedication(medicationId) ?: return null
        return MedicationWithSchedule(med, schedule, inventoryDao.getByMedication(medicationId))
    }

    // ---------------------------------------------------------------------------------------------
    // Profiles
    // ---------------------------------------------------------------------------------------------

    suspend fun createProfile(
        name: String,
        isSelf: Boolean = false,
        avatarKey: String? = null,
        pin: String? = null
    ): Long {
        val now = clock.nowMillis()
        val salt = if (!pin.isNullOrBlank()) PinHasher.newSalt() else null
        val hash = if (!pin.isNullOrBlank() && salt != null) PinHasher.hash(pin, salt) else null
        return profileDao.insert(
            FamilyProfileEntity(
                name = name.trim(),
                isSelf = isSelf,
                avatarKey = avatarKey,
                pinHash = hash,
                pinSalt = salt,
                isArchived = false,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun updateProfile(
        profileId: Long,
        name: String,
        newPin: String? = null,
        removePin: Boolean = false
    ) {
        val existing = profileDao.getById(profileId) ?: return
        val now = clock.nowMillis()
        val updated = when {
            removePin -> existing.copy(name = name.trim(), pinHash = null, pinSalt = null, updatedAt = now)
            !newPin.isNullOrBlank() -> {
                val salt = PinHasher.newSalt()
                existing.copy(
                    name = name.trim(),
                    pinHash = PinHasher.hash(newPin, salt),
                    pinSalt = salt,
                    updatedAt = now
                )
            }
            else -> existing.copy(name = name.trim(), updatedAt = now)
        }
        profileDao.update(updated)
    }

    suspend fun verifyProfilePin(profileId: Long, pin: String): Boolean {
        val profile = profileDao.getById(profileId) ?: return false
        if (!profile.hasPin) return true
        return PinHasher.verify(pin, profile.pinSalt, profile.pinHash)
    }

    suspend fun countActiveProfiles(): Int = profileDao.activeCount()

    suspend fun archiveProfile(profileId: Long, now: Long = clock.nowMillis()) {
        val profile = profileDao.getById(profileId) ?: return
        db.withTransaction {
            profileDao.update(profile.copy(isArchived = true, updatedAt = now))
            scheduledDoseDao.deleteFutureUnresolvedForProfile(profileId, UNRESOLVED, now)
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Medication CRUD and schedule generation
    // ---------------------------------------------------------------------------------------------

    private fun scheduleEntity(medicationId: Long, spec: ScheduleSpec, existingId: Long = 0): MedicationScheduleEntity =
        MedicationScheduleEntity(
            id = existingId,
            medicationId = medicationId,
            type = spec.type,
            timesMinutes = encodeTimes(spec.timesMinutes.ifEmpty { listOf(480) }),
            weekdaysMask = spec.weekdaysMask and 0b1111111,
            intervalHours = spec.intervalHours.coerceAtLeast(1),
            intervalDays = spec.intervalDays.coerceAtLeast(1),
            cycleOnDays = spec.cycleOnDays.coerceAtLeast(0),
            cycleOffDays = spec.cycleOffDays.coerceAtLeast(0),
            taperStartDose = spec.taperStartDose.coerceAtLeast(0.0),
            taperStepDose = spec.taperStepDose.coerceAtLeast(0.0),
            taperEveryDays = spec.taperEveryDays.coerceAtLeast(1),
            taperMinDose = spec.taperMinDose.coerceAtLeast(0.0),
            startEpochDay = spec.startEpochDay,
            endEpochDay = spec.endEpochDay
        )

    private fun buildOccurrences(
        med: MedicationEntity,
        schedule: MedicationScheduleEntity,
        fromDay: Long,
        toDay: Long,
        now: Long
    ): List<ScheduledDoseEntity> {
        val spec = schedule.toSpec()
        val planned = ScheduleEngine.generate(spec, med.doseAmount, fromDay, toDay, clock.zone())
        val strengthLabel = com.pillbox.app.domain.model.strengthText(med.strength, med.strengthUnit)
        return planned.map { plannedDose ->
            ScheduledDoseEntity(
                occurrenceKey = "${med.id}:${plannedDose.scheduledAt}",
                medicationId = med.id,
                profileId = med.profileId,
                scheduledAt = plannedDose.scheduledAt,
                scheduledEpochDay = plannedDose.epochDay,
                scheduledMinute = plannedDose.minuteOfDay,
                doseAmount = plannedDose.doseAmount,
                doseUnit = med.doseUnit,
                medicationName = med.name,
                strengthLabel = strengthLabel,
                instruction = med.instruction,
                status = DoseStatus.PENDING,
                createdAt = now
            )
        }
    }

    /**
     * Rebuilds only unresolved future occurrences for one medicine. Past occurrences and resolved
     * occurrences are never touched, so editing a schedule never rewrites history.
     */
    private suspend fun regenerateFutureOccurrences(medicationId: Long, now: Long) {
        val med = medicationDao.getById(medicationId) ?: return
        val schedule = scheduleDao.getByMedication(medicationId) ?: return
        val today = Instant.ofEpochMilli(now).atZone(clock.zone()).toLocalDate().toEpochDay()
        db.withTransaction {
            scheduledDoseDao.deleteFutureUnresolved(medicationId, UNRESOLVED, now)
            if (med.isActive && !med.isArchived) {
                val occurrences = buildOccurrences(med, schedule, today, today + HORIZON_DAYS, now)
                scheduledDoseDao.insertAllIgnore(occurrences)
            }
        }
    }

    /** Adds any missing future occurrences without replacing existing ones. Idempotent. */
    suspend fun ensureFutureOccurrences(now: Long = clock.nowMillis()) {
        val today = Instant.ofEpochMilli(now).atZone(clock.zone()).toLocalDate().toEpochDay()
        val schedules = scheduleDao.getAll().associateBy { it.medicationId }
        val activeProfileIds = profileDao.getAll().filter { !it.isArchived }.map { it.id }.toSet()
        for (med in medicationDao.getAllActive()) {
            if (med.profileId !in activeProfileIds) continue
            val schedule = schedules[med.id] ?: continue
            val occurrences = buildOccurrences(med, schedule, today, today + HORIZON_DAYS, now)
            if (occurrences.isNotEmpty()) scheduledDoseDao.insertAllIgnore(occurrences)
        }
    }

    suspend fun addMedication(profileId: Long, draft: MedicationDraft): Long {
        val now = clock.nowMillis()
        val medId = db.withTransaction {
            val medId = medicationDao.insert(
                MedicationEntity(
                    profileId = profileId,
                    name = draft.name.trim(),
                    brand = draft.brand.trim(),
                    form = draft.form,
                    strength = draft.strength,
                    strengthUnit = draft.strengthUnit.trim(),
                    doseAmount = draft.doseAmount,
                    doseUnit = draft.doseUnit.trim(),
                    instruction = draft.instruction.trim(),
                    isActive = true,
                    isArchived = false,
                    createdAt = now,
                    updatedAt = now
                )
            )
            scheduleDao.upsert(scheduleEntity(medId, draft.schedule))
            val tracked = draft.trackStock
            val quantity = if (tracked) (draft.initialQuantity ?: 0.0) else 0.0
            val unit = draft.doseUnit.trim()
            inventoryDao.upsert(
                InventoryBalanceEntity(
                    medicationId = medId,
                    profileId = profileId,
                    tracked = tracked,
                    quantity = quantity,
                    unit = unit,
                    lowStockThreshold = draft.lowStockThreshold.coerceAtLeast(0.0),
                    refillReminder = draft.refillReminder,
                    updatedAt = now
                )
            )
            if (tracked) {
                inventoryDao.insertTransaction(
                    InventoryTransactionEntity(
                        medicationId = medId,
                        profileId = profileId,
                        type = InventoryTxType.INITIAL,
                        delta = quantity,
                        balanceAfter = quantity,
                        unit = unit,
                        timestamp = now,
                        note = "Starting stock"
                    )
                )
            }
            medId
        }
        regenerateFutureOccurrences(medId, now)
        return medId
    }

    suspend fun updateMedication(medicationId: Long, draft: MedicationDraft) {
        val now = clock.nowMillis()
        db.withTransaction {
            val existing = medicationDao.getById(medicationId) ?: return@withTransaction
            val updated = existing.copy(
                name = draft.name.trim(),
                brand = draft.brand.trim(),
                form = draft.form,
                strength = draft.strength,
                strengthUnit = draft.strengthUnit.trim(),
                doseAmount = draft.doseAmount,
                doseUnit = draft.doseUnit.trim(),
                instruction = draft.instruction.trim(),
                updatedAt = now
            )
            medicationDao.update(updated)
            val oldSchedule = scheduleDao.getByMedication(medicationId)
            scheduleDao.upsert(scheduleEntity(medicationId, draft.schedule, oldSchedule?.id ?: 0))

            val unit = draft.doseUnit.trim()
            val balance = inventoryDao.getByMedication(medicationId)
            if (balance != null) {
                val wasTracked = balance.tracked
                val nowTracked = draft.trackStock
                var quantity = balance.quantity
                if (!wasTracked && nowTracked) {
                    quantity = (draft.initialQuantity ?: 0.0).coerceAtLeast(0.0)
                    inventoryDao.upsert(
                        balance.copy(
                            tracked = true,
                            quantity = quantity,
                            unit = unit,
                            lowStockThreshold = draft.lowStockThreshold.coerceAtLeast(0.0),
                            refillReminder = draft.refillReminder,
                            updatedAt = now
                        )
                    )
                    inventoryDao.insertTransaction(
                        InventoryTransactionEntity(
                            medicationId = medicationId,
                            profileId = existing.profileId,
                            type = InventoryTxType.INITIAL,
                            delta = quantity,
                            balanceAfter = quantity,
                            unit = unit,
                            timestamp = now,
                            note = "Stock tracking started"
                        )
                    )
                } else {
                    inventoryDao.upsert(
                        balance.copy(
                            tracked = nowTracked,
                            unit = unit,
                            lowStockThreshold = draft.lowStockThreshold.coerceAtLeast(0.0),
                            refillReminder = draft.refillReminder,
                            updatedAt = now
                        )
                    )
                }
            } else {
                val tracked = draft.trackStock
                val quantity = if (tracked) (draft.initialQuantity ?: 0.0).coerceAtLeast(0.0) else 0.0
                inventoryDao.upsert(
                    InventoryBalanceEntity(
                        medicationId = medicationId,
                        profileId = existing.profileId,
                        tracked = tracked,
                        quantity = quantity,
                        unit = unit,
                        lowStockThreshold = draft.lowStockThreshold.coerceAtLeast(0.0),
                        refillReminder = draft.refillReminder,
                        updatedAt = now
                    )
                )
                if (tracked) {
                    inventoryDao.insertTransaction(
                        InventoryTransactionEntity(
                            medicationId = medicationId,
                            profileId = existing.profileId,
                            type = InventoryTxType.INITIAL,
                            delta = quantity,
                            balanceAfter = quantity,
                            unit = unit,
                            timestamp = now,
                            note = "Starting stock"
                        )
                    )
                }
            }
        }
        regenerateFutureOccurrences(medicationId, now)
    }

    suspend fun updateSchedule(medicationId: Long, spec: ScheduleSpec) {
        val now = clock.nowMillis()
        db.withTransaction {
            val old = scheduleDao.getByMedication(medicationId)
            scheduleDao.upsert(scheduleEntity(medicationId, spec, old?.id ?: 0))
        }
        regenerateFutureOccurrences(medicationId, now)
    }

    suspend fun setMedicationActive(medicationId: Long, active: Boolean) {
        val now = clock.nowMillis()
        db.withTransaction {
            val med = medicationDao.getById(medicationId) ?: return@withTransaction
            medicationDao.update(med.copy(isActive = active, updatedAt = now))
            if (!active) {
                scheduledDoseDao.deleteFutureUnresolved(medicationId, UNRESOLVED, now)
            }
        }
        if (active) regenerateFutureOccurrences(medicationId, now)
    }

    suspend fun setMedicationArchived(medicationId: Long, archived: Boolean) {
        val now = clock.nowMillis()
        var shouldRegenerate = false
        db.withTransaction {
            val med = medicationDao.getById(medicationId) ?: return@withTransaction
            medicationDao.update(med.copy(isArchived = archived, updatedAt = now))
            if (archived) {
                scheduledDoseDao.deleteFutureUnresolved(medicationId, UNRESOLVED, now)
            } else if (med.isActive) {
                shouldRegenerate = true
            }
        }
        if (shouldRegenerate) regenerateFutureOccurrences(medicationId, now)
    }

    // ---------------------------------------------------------------------------------------------
    // Dose state transitions
    // ---------------------------------------------------------------------------------------------

    suspend fun markMissedDue(now: Long = clock.nowMillis(), missedAfterMinutes: Int): Int {
        val unresolved = scheduledDoseDao.getAllUnresolved(UNRESOLVED)
        var marked = 0
        db.withTransaction {
            for (dose in unresolved) {
                val snooze = if (dose.status == DoseStatus.SNOOZED) dose.snoozeUntil else null
                val deadline = DoseRules.missedDeadlineMillis(dose.scheduledAt, snooze, missedAfterMinutes)
                if (now > deadline) {
                    scheduledDoseDao.update(
                        dose.copy(status = DoseStatus.MISSED, recordedAt = now, snoozeUntil = null)
                    )
                    doseEventDao.insert(
                        DoseEventEntity(
                            occurrenceKey = dose.occurrenceKey,
                            medicationId = dose.medicationId,
                            profileId = dose.profileId,
                            type = DoseEventType.MISSED,
                            timestamp = now,
                            scheduledAt = dose.scheduledAt,
                            doseAmount = dose.doseAmount,
                            doseUnit = dose.doseUnit,
                            medicationName = dose.medicationName,
                            note = "Marked missed automatically after the overdue window"
                        )
                    )
                    marked++
                }
            }
        }
        return marked
    }

    suspend fun resolveTaken(occurrenceKey: String, now: Long = clock.nowMillis()): DoseResolution =
        db.withTransaction {
            val dose = scheduledDoseDao.getByKey(occurrenceKey)
                ?: return@withTransaction DoseResolution(occurrenceKey, null, changed = false, message = "Dose not found")
            if (dose.status.isTaken) {
                return@withTransaction DoseResolution(
                    occurrenceKey, dose.status, changed = false, alreadyResolved = true,
                    message = "Already recorded as taken"
                )
            }
            if (dose.status == DoseStatus.SKIPPED || dose.status == DoseStatus.MISSED) {
                return@withTransaction DoseResolution(
                    occurrenceKey, dose.status, changed = false, alreadyResolved = true,
                    message = "Already recorded as ${dose.status.label.lowercase()}"
                )
            }
            val newStatus = DoseRules.takenStatusFor(now, dose.scheduledAt, dose.snoozeUntil)
            scheduledDoseDao.update(
                dose.copy(status = newStatus, recordedAt = now, snoozeUntil = null)
            )
            val deducted = deductStockForDose(dose, now, "Dose taken", occurrenceKey)
            doseEventDao.insert(
                DoseEventEntity(
                    occurrenceKey = occurrenceKey,
                    medicationId = dose.medicationId,
                    profileId = dose.profileId,
                    type = DoseEventType.TAKEN,
                    timestamp = now,
                    scheduledAt = dose.scheduledAt,
                    doseAmount = dose.doseAmount,
                    doseUnit = dose.doseUnit,
                    medicationName = dose.medicationName,
                    note = if (newStatus == DoseStatus.TAKEN_LATE) "Taken late" else "Taken on time",
                    inventoryDelta = -deducted
                )
            )
            val remaining = inventoryDao.getByMedication(dose.medicationId)?.quantity
            DoseResolution(
                key = occurrenceKey,
                status = newStatus,
                changed = true,
                late = newStatus == DoseStatus.TAKEN_LATE,
                inventoryChanged = -deducted,
                remainingStock = remaining,
                message = if (newStatus == DoseStatus.TAKEN_LATE) "Recorded as taken late" else "Recorded as taken"
            )
        }

    suspend fun resolveSkipped(
        occurrenceKey: String,
        reason: String? = null,
        now: Long = clock.nowMillis()
    ): DoseResolution = db.withTransaction {
        val dose = scheduledDoseDao.getByKey(occurrenceKey)
            ?: return@withTransaction DoseResolution(occurrenceKey, null, changed = false, message = "Dose not found")
        if (dose.status == DoseStatus.SKIPPED) {
            return@withTransaction DoseResolution(occurrenceKey, dose.status, changed = false, alreadyResolved = true, message = "Already skipped")
        }
        if (dose.status != DoseStatus.PENDING && dose.status != DoseStatus.SNOOZED) {
            return@withTransaction DoseResolution(
                occurrenceKey, dose.status, changed = false, alreadyResolved = true,
                message = "Dose is already recorded as ${dose.status.label.lowercase()}"
            )
        }
        scheduledDoseDao.update(
            dose.copy(status = DoseStatus.SKIPPED, recordedAt = now, snoozeUntil = null)
        )
        doseEventDao.insert(
            DoseEventEntity(
                occurrenceKey = occurrenceKey,
                medicationId = dose.medicationId,
                profileId = dose.profileId,
                type = DoseEventType.SKIPPED,
                timestamp = now,
                scheduledAt = dose.scheduledAt,
                doseAmount = dose.doseAmount,
                doseUnit = dose.doseUnit,
                medicationName = dose.medicationName,
                note = reason?.trim()?.takeIf { it.isNotEmpty() }
            )
        )
        DoseResolution(occurrenceKey, DoseStatus.SKIPPED, changed = true, message = "Dose skipped")
    }

    /** Returns the new snooze timestamp, or null when the dose is no longer unresolved. */
    suspend fun snooze(occurrenceKey: String, minutes: Int, now: Long = clock.nowMillis()): Long? =
        db.withTransaction {
            val dose = scheduledDoseDao.getByKey(occurrenceKey) ?: return@withTransaction null
            if (dose.status != DoseStatus.PENDING && dose.status != DoseStatus.SNOOZED) return@withTransaction null
            val safeMinutes = minutes.coerceIn(1, 24 * 60)
            val until = now + safeMinutes * 60_000L
            scheduledDoseDao.update(dose.copy(status = DoseStatus.SNOOZED, snoozeUntil = until))
            doseEventDao.insert(
                DoseEventEntity(
                    occurrenceKey = occurrenceKey,
                    medicationId = dose.medicationId,
                    profileId = dose.profileId,
                    type = DoseEventType.SNOOZED,
                    timestamp = now,
                    scheduledAt = dose.scheduledAt,
                    doseAmount = dose.doseAmount,
                    doseUnit = dose.doseUnit,
                    medicationName = dose.medicationName,
                    note = "Snoozed for $safeMinutes minutes"
                )
            )
            until
        }

    suspend fun undoLastTaken(
        occurrenceKey: String,
        now: Long = clock.nowMillis(),
        windowSecondsOverride: Int? = null
    ): DoseResolution = db.withTransaction {
        val dose = scheduledDoseDao.getByKey(occurrenceKey)
            ?: return@withTransaction DoseResolution(occurrenceKey, null, changed = false, message = "Dose not found")
        if (!dose.status.isTaken) {
            return@withTransaction DoseResolution(occurrenceKey, dose.status, changed = false, message = "Nothing to undo")
        }
        val windowSeconds = windowSecondsOverride
            ?: reminderConfigDao.get()?.undoWindowSeconds
            ?: 300
        val recordedAt = dose.recordedAt
        val elapsed = if (recordedAt != null) now - recordedAt else Long.MAX_VALUE
        if (elapsed < 0 || elapsed > windowSeconds * 1000L) {
            return@withTransaction DoseResolution(
                occurrenceKey, dose.status, changed = false,
                message = "The ${formatUndoWindow(windowSeconds)} undo window has passed"
            )
        }
        val restored = restoreStockForDose(dose, now, "Dose undone")
        if (dose.occurrenceKey.startsWith("prn:")) {
            // As-needed logs have no scheduled occurrence to return to; undo removes the log entry.
            scheduledDoseDao.deleteByKey(occurrenceKey)
        } else {
            scheduledDoseDao.update(
                dose.copy(status = DoseStatus.PENDING, recordedAt = null, snoozeUntil = null, corrected = false, lastNotifiedAt = null)
            )
        }
        doseEventDao.insert(
            DoseEventEntity(
                occurrenceKey = occurrenceKey,
                medicationId = dose.medicationId,
                profileId = dose.profileId,
                type = DoseEventType.CORRECTED,
                timestamp = now,
                scheduledAt = dose.scheduledAt,
                doseAmount = dose.doseAmount,
                doseUnit = dose.doseUnit,
                medicationName = dose.medicationName,
                note = "Dose undone within the undo window",
                inventoryDelta = restored
            )
        )
        val remaining = inventoryDao.getByMedication(dose.medicationId)?.quantity
        DoseResolution(
            key = occurrenceKey,
            status = DoseStatus.PENDING,
            changed = true,
            inventoryChanged = restored,
            remainingStock = remaining,
            message = if (restored > 0.0) "Dose undone · stock restored" else "Dose undone"
        )
    }

    /** Explicit historical correction. newStatus may be TAKEN, SKIPPED or MISSED. */
    suspend fun correctOccurrence(
        occurrenceKey: String,
        newStatus: DoseStatus,
        reason: String? = null,
        now: Long = clock.nowMillis()
    ): DoseResolution = db.withTransaction {
        val dose = scheduledDoseDao.getByKey(occurrenceKey)
            ?: return@withTransaction DoseResolution(occurrenceKey, null, changed = false, message = "Dose not found")
        if (newStatus != DoseStatus.TAKEN && newStatus != DoseStatus.SKIPPED && newStatus != DoseStatus.MISSED) {
            return@withTransaction DoseResolution(occurrenceKey, dose.status, changed = false, message = "Unsupported correction")
        }
        if (dose.status == newStatus) {
            return@withTransaction DoseResolution(occurrenceKey, dose.status, changed = false, message = "No change")
        }
        val wasTaken = dose.status.isTaken
        val willBeTaken = newStatus.isTaken
        var inventoryDelta = 0.0
        if (wasTaken && !willBeTaken) {
            inventoryDelta = restoreStockForDose(dose, now, "Correction: dose no longer taken")
        } else if (!wasTaken && willBeTaken) {
            inventoryDelta = -deductStockForDose(dose, now, "Correction: dose marked taken", occurrenceKey)
        }
        scheduledDoseDao.update(
            dose.copy(
                status = newStatus,
                recordedAt = now,
                snoozeUntil = null,
                corrected = true
            )
        )
        val note = buildString {
            append("Changed from ")
            append(dose.status.label)
            append(" to ")
            append(newStatus.label)
            if (!reason.isNullOrBlank()) {
                append(" · ")
                append(reason.trim())
            }
        }
        doseEventDao.insert(
            DoseEventEntity(
                occurrenceKey = occurrenceKey,
                medicationId = dose.medicationId,
                profileId = dose.profileId,
                type = DoseEventType.CORRECTED,
                timestamp = now,
                scheduledAt = dose.scheduledAt,
                doseAmount = dose.doseAmount,
                doseUnit = dose.doseUnit,
                medicationName = dose.medicationName,
                note = note,
                inventoryDelta = inventoryDelta
            )
        )
        val remaining = inventoryDao.getByMedication(dose.medicationId)?.quantity
        DoseResolution(
            key = occurrenceKey,
            status = newStatus,
            changed = true,
            inventoryChanged = inventoryDelta,
            remainingStock = remaining,
            message = "Dose corrected to ${newStatus.label.lowercase()}"
        )
    }

    suspend fun logAsNeededDose(medicationId: Long, now: Long = clock.nowMillis()): DoseResolution =
        db.withTransaction {
            val med = medicationDao.getById(medicationId)
                ?: return@withTransaction DoseResolution("", null, changed = false, message = "Medicine not found")
            val zdt = Instant.ofEpochMilli(now).atZone(clock.zone())
            val day = zdt.toLocalDate().toEpochDay()
            val minute = zdt.hour * 60 + zdt.minute
            val key = "prn:${med.id}:${now}:${UUID.randomUUID().toString().take(8)}"
            val dose = ScheduledDoseEntity(
                occurrenceKey = key,
                medicationId = med.id,
                profileId = med.profileId,
                scheduledAt = now,
                scheduledEpochDay = day,
                scheduledMinute = minute,
                doseAmount = med.doseAmount,
                doseUnit = med.doseUnit,
                medicationName = med.name,
                strengthLabel = com.pillbox.app.domain.model.strengthText(med.strength, med.strengthUnit),
                instruction = med.instruction,
                status = DoseStatus.TAKEN,
                recordedAt = now,
                createdAt = now
            )
            scheduledDoseDao.insert(dose)
            val deducted = deductStockForDose(dose, now, "As-needed dose logged", key)
            doseEventDao.insert(
                DoseEventEntity(
                    occurrenceKey = key,
                    medicationId = med.id,
                    profileId = med.profileId,
                    type = DoseEventType.TAKEN,
                    timestamp = now,
                    scheduledAt = now,
                    doseAmount = med.doseAmount,
                    doseUnit = med.doseUnit,
                    medicationName = med.name,
                    note = "As-needed dose logged",
                    inventoryDelta = -deducted
                )
            )
            val remaining = inventoryDao.getByMedication(med.id)?.quantity
            DoseResolution(
                key = key,
                status = DoseStatus.TAKEN,
                changed = true,
                inventoryChanged = -deducted,
                remainingStock = remaining,
                message = "${med.name} dose logged"
            )
        }

    private suspend fun deductStockForDose(
        dose: ScheduledDoseEntity,
        now: Long,
        note: String,
        occurrenceKey: String
    ): Double {
        val balance = inventoryDao.getByMedication(dose.medicationId) ?: return 0.0
        if (!balance.tracked) return 0.0
        val deducted = minOf(balance.quantity.coerceAtLeast(0.0), dose.doseAmount.coerceAtLeast(0.0))
        if (deducted <= 0.0) return 0.0
        val newQuantity = (balance.quantity - deducted).coerceAtLeast(0.0)
        inventoryDao.upsert(balance.copy(quantity = newQuantity, updatedAt = now))
        inventoryDao.insertTransaction(
            InventoryTransactionEntity(
                medicationId = dose.medicationId,
                profileId = dose.profileId,
                type = InventoryTxType.DOSE_DEDUCT,
                delta = -deducted,
                balanceAfter = newQuantity,
                unit = balance.unit.ifBlank { dose.doseUnit },
                timestamp = now,
                note = note,
                occurrenceKey = occurrenceKey
            )
        )
        return deducted
    }

    private suspend fun restoreStockForDose(dose: ScheduledDoseEntity, now: Long, note: String): Double {
        val original = inventoryDao.getTransactionForOccurrence(dose.occurrenceKey, InventoryTxType.DOSE_DEDUCT)
            ?: return 0.0
        val refund = (-original.delta).coerceAtLeast(0.0)
        if (refund <= 0.0) return 0.0
        val balance = inventoryDao.getByMedication(dose.medicationId) ?: return 0.0
        val newQuantity = balance.quantity + refund
        inventoryDao.upsert(balance.copy(quantity = newQuantity, updatedAt = now))
        inventoryDao.insertTransaction(
            InventoryTransactionEntity(
                medicationId = dose.medicationId,
                profileId = dose.profileId,
                type = InventoryTxType.DOSE_RESTORE,
                delta = refund,
                balanceAfter = newQuantity,
                unit = balance.unit.ifBlank { dose.doseUnit },
                timestamp = now,
                note = note,
                occurrenceKey = dose.occurrenceKey
            )
        )
        return refund
    }

    // ---------------------------------------------------------------------------------------------
    // Inventory actions
    // ---------------------------------------------------------------------------------------------

    suspend fun addStock(
        medicationId: Long,
        amount: Double,
        note: String? = null,
        now: Long = clock.nowMillis()
    ): Double = db.withTransaction {
        val med = medicationDao.getById(medicationId) ?: return@withTransaction 0.0
        val existing = inventoryDao.getByMedication(medicationId)
        val unit = existing?.unit?.takeIf { it.isNotBlank() } ?: med.doseUnit
        val wasTracked = existing?.tracked ?: false
        val oldQuantity = if (wasTracked) (existing?.quantity ?: 0.0) else 0.0
        val added = amount.coerceAtLeast(0.0)
        val newQuantity = oldQuantity + added
        inventoryDao.upsert(
            (existing ?: InventoryBalanceEntity(
                medicationId = medicationId,
                profileId = med.profileId,
                unit = unit
            )).copy(
                tracked = true,
                quantity = newQuantity,
                unit = unit,
                updatedAt = now
            )
        )
        inventoryDao.insertTransaction(
            InventoryTransactionEntity(
                medicationId = medicationId,
                profileId = med.profileId,
                type = InventoryTxType.ADD_STOCK,
                delta = added,
                balanceAfter = newQuantity,
                unit = unit,
                timestamp = now,
                note = note?.trim()?.takeIf { it.isNotEmpty() } ?: "Stock added"
            )
        )
        newQuantity
    }

    suspend fun correctStock(
        medicationId: Long,
        newQuantity: Double,
        note: String? = null,
        now: Long = clock.nowMillis()
    ): Double = db.withTransaction {
        val med = medicationDao.getById(medicationId) ?: return@withTransaction 0.0
        val existing = inventoryDao.getByMedication(medicationId)
        val unit = existing?.unit?.takeIf { it.isNotBlank() } ?: med.doseUnit
        val oldQuantity = if (existing?.tracked == true) (existing.quantity) else 0.0
        val target = newQuantity.coerceAtLeast(0.0)
        val delta = target - oldQuantity
        inventoryDao.upsert(
            (existing ?: InventoryBalanceEntity(
                medicationId = medicationId,
                profileId = med.profileId,
                unit = unit
            )).copy(
                tracked = true,
                quantity = target,
                unit = unit,
                updatedAt = now
            )
        )
        inventoryDao.insertTransaction(
            InventoryTransactionEntity(
                medicationId = medicationId,
                profileId = med.profileId,
                type = InventoryTxType.CORRECTION,
                delta = delta,
                balanceAfter = target,
                unit = unit,
                timestamp = now,
                note = note?.trim()?.takeIf { it.isNotEmpty() } ?: "Stock corrected"
            )
        )
        target
    }

    suspend fun discardStock(
        medicationId: Long,
        amount: Double,
        note: String? = null,
        now: Long = clock.nowMillis()
    ): Double = db.withTransaction {
        val med = medicationDao.getById(medicationId) ?: return@withTransaction 0.0
        val existing = inventoryDao.getByMedication(medicationId) ?: return@withTransaction 0.0
        val unit = existing.unit.takeIf { it.isNotBlank() } ?: med.doseUnit
        val discarded = minOf(amount.coerceAtLeast(0.0), existing.quantity.coerceAtLeast(0.0))
        val newQuantity = (existing.quantity - discarded).coerceAtLeast(0.0)
        inventoryDao.upsert(existing.copy(quantity = newQuantity, updatedAt = now))
        inventoryDao.insertTransaction(
            InventoryTransactionEntity(
                medicationId = medicationId,
                profileId = med.profileId,
                type = InventoryTxType.DISCARD,
                delta = -discarded,
                balanceAfter = newQuantity,
                unit = unit,
                timestamp = now,
                note = note?.trim()?.takeIf { it.isNotEmpty() } ?: "Stock discarded"
            )
        )
        newQuantity
    }

    // ---------------------------------------------------------------------------------------------
    // Settings / reports / reset
    // ---------------------------------------------------------------------------------------------

    suspend fun updateReminderConfig(config: ReminderConfigurationEntity) {
        reminderConfigDao.upsert(config.copy(id = 1))
    }

    suspend fun buildReport(profileId: Long, periodDays: Int, now: Long = clock.nowMillis()): ReportData? {
        val profile = profileDao.getById(profileId) ?: return null
        val zone = clock.zone()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val days = periodDays.coerceAtLeast(1)
        val fromDate = today.minusDays((days - 1).toLong())
        val toDate = today

        val doses = scheduledDoseDao.getBetween(profileId, fromDate.toEpochDay(), toDate.toEpochDay())
        val summary = AdherenceCalculator.summarize(doses)
        val medications = medicationDao.getAll().filter { it.profileId == profileId && !it.isArchived }
        val schedules = scheduleDao.getAll().associateBy { it.medicationId }
        val balances = inventoryDao.getAllBalances().associateBy { it.medicationId }

        val medicationRows = ArrayList<ReportMedicationRow>()
        val inventoryRows = ArrayList<ReportInventoryRow>()
        for (med in medications) {
            val schedule = schedules[med.id] ?: continue
            val spec = schedule.toSpec()
            val balance = balances[med.id]
            val daysRemaining = if (balance?.tracked == true) {
                InventoryEstimator.estimateDaysRemaining(spec, med.doseAmount, balance.quantity, now, zone)
            } else null
            val stockText = when {
                balance == null || !balance.tracked -> "Not tracked"
                balance.quantity <= 0.0 -> "Out of stock"
                else -> "${formatQuantityWithUnit(balance.quantity, balance.unit.ifBlank { med.doseUnit })} (${InventoryEstimator.daysCompact(daysRemaining, true, spec.type == ScheduleType.AS_NEEDED)})"
            }
            medicationRows.add(
                ReportMedicationRow(
                    name = med.name,
                    strengthLabel = com.pillbox.app.domain.model.strengthText(med.strength, med.strengthUnit),
                    formLabel = med.form.label,
                    doseLabel = "${formatNumber(med.doseAmount)} ${pluralizeUnit(med.doseAmount, med.doseUnit)}",
                    scheduleText = ScheduleEngine.detail(spec),
                    instruction = med.instruction.ifBlank { "No specific instruction" },
                    statusLabel = if (med.isActive) "Active" else "Paused",
                    startDate = formatDateLong(LocalDate.ofEpochDay(spec.startEpochDay)),
                    endDate = spec.endEpochDay?.let { formatDateLong(LocalDate.ofEpochDay(it)) } ?: "Ongoing",
                    stockText = stockText
                )
            )
            if (balance != null && balance.tracked) {
                val unit = balance.unit.ifBlank { med.doseUnit }
                inventoryRows.add(
                    ReportInventoryRow(
                        name = med.name,
                        quantityText = formatQuantityWithUnit(balance.quantity, unit),
                        thresholdText = "Low-stock alert at ${formatQuantityWithUnit(balance.lowStockThreshold, unit)}",
                        daysText = InventoryEstimator.daysText(daysRemaining, true, spec.type == ScheduleType.AS_NEEDED),
                        isLow = balance.isLow
                    )
                )
            }
        }

        val eventRows = doses
            .filter { it.status.isResolved }
            .sortedBy { it.recordedAt ?: it.scheduledAt }
            .map { dose ->
                ReportEventRow(
                    timestamp = dose.recordedAt ?: dose.scheduledAt,
                    dateText = formatDateTime(dose.recordedAt ?: dose.scheduledAt, zone),
                    medicationName = dose.medicationName,
                    doseLabel = dose.doseLabel,
                    statusLabel = if (dose.corrected) "Corrected · ${dose.status.label}" else dose.status.label,
                    note = if (dose.occurrenceKey.startsWith("prn:")) "As-needed dose" else ""
                )
            }

        return ReportData(
            profileName = profile.displayName,
            periodDays = days,
            fromDate = fromDate,
            toDate = toDate,
            generatedAt = now,
            medications = medicationRows,
            events = eventRows,
            summary = summary,
            inventory = inventoryRows
        )
    }

    /** Deletes every profile, medicine and history record, then restores default reminder settings. */
    suspend fun eraseAllData() {
        db.withTransaction {
            doseEventDao.clear()
            inventoryDao.clearTransactions()
            scheduledDoseDao.clear()
            inventoryDao.clearBalances()
            scheduleDao.clear()
            medicationDao.clear()
            profileDao.clear()
            reminderConfigDao.upsert(ReminderConfigurationEntity())
        }
    }

    private fun formatUndoWindow(seconds: Int): String = when {
        seconds % 60 == 0 -> "${seconds / 60} minute"
        else -> "$seconds second"
    }
}
