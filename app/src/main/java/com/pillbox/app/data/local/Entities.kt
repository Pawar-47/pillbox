package com.pillbox.app.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.pillbox.app.domain.model.DoseEventType
import com.pillbox.app.domain.model.DoseStatus
import com.pillbox.app.domain.model.InventoryTxType
import com.pillbox.app.domain.model.MedForm
import com.pillbox.app.domain.model.ScheduleSpec
import com.pillbox.app.domain.model.ScheduleType

@Entity(tableName = "profiles")
data class FamilyProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val isSelf: Boolean = false,
    val avatarKey: String? = null,
    val pinHash: String? = null,
    val pinSalt: String? = null,
    val isArchived: Boolean = false,
    val createdAt: Long = 0,
    val updatedAt: Long = 0
) {
    val displayName: String get() = if (isSelf) "$name (Me)" else name
    val hasPin: Boolean get() = !pinHash.isNullOrBlank() && !pinSalt.isNullOrBlank()
}

@Entity(
    tableName = "medications",
    foreignKeys = [
        ForeignKey(
            entity = FamilyProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("profileId")]
)
data class MedicationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val name: String,
    val brand: String = "",
    val form: MedForm,
    val strength: Double,
    val strengthUnit: String,
    val doseAmount: Double,
    val doseUnit: String,
    /** User-entered meal instruction. Empty means no preference was entered. */
    val instruction: String = "",
    /** False means paused. Paused medicines keep their history. */
    val isActive: Boolean = true,
    val isArchived: Boolean = false,
    val createdAt: Long = 0,
    val updatedAt: Long = 0
)

@Entity(
    tableName = "schedules",
    foreignKeys = [
        ForeignKey(
            entity = MedicationEntity::class,
            parentColumns = ["id"],
            childColumns = ["medicationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["medicationId"], unique = true)]
)
data class MedicationScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val medicationId: Long,
    val type: ScheduleType,
    /** Comma-separated minutes from midnight, e.g. "480,780". */
    val timesMinutes: String = "480",
    /** Bit 0 = Monday ... bit 6 = Sunday. */
    val weekdaysMask: Int = 0b0011111,
    val intervalHours: Int = 8,
    val intervalDays: Int = 2,
    val cycleOnDays: Int = 5,
    val cycleOffDays: Int = 2,
    val taperStartDose: Double = 0.0,
    val taperStepDose: Double = 0.25,
    val taperEveryDays: Int = 7,
    val taperMinDose: Double = 0.0,
    val startEpochDay: Long = 0,
    val endEpochDay: Long? = null
)

@Entity(
    tableName = "scheduled_doses",
    foreignKeys = [
        ForeignKey(
            entity = MedicationEntity::class,
            parentColumns = ["id"],
            childColumns = ["medicationId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = FamilyProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["occurrenceKey"], unique = true),
        Index("profileId", "scheduledEpochDay"),
        Index("medicationId"),
        Index("scheduledAt"),
        Index("status")
    ]
)
data class ScheduledDoseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Stable idempotency key: "<medicationId>:<scheduledAt>" (or "prn:..."). */
    val occurrenceKey: String,
    val medicationId: Long,
    val profileId: Long,
    val scheduledAt: Long,
    val scheduledEpochDay: Long,
    val scheduledMinute: Int,
    val doseAmount: Double,
    val doseUnit: String,
    val medicationName: String,
    val strengthLabel: String,
    val instruction: String,
    val status: DoseStatus = DoseStatus.PENDING,
    val snoozeUntil: Long? = null,
    val recordedAt: Long? = null,
    val lastNotifiedAt: Long? = null,
    val corrected: Boolean = false,
    val createdAt: Long = 0
) {
    val doseLabel: String get() = "${com.pillbox.app.domain.model.formatNumber(doseAmount)} ${com.pillbox.app.domain.model.pluralizeUnit(doseAmount, doseUnit)}"
    val isUnresolved: Boolean get() = status == DoseStatus.PENDING || status == DoseStatus.SNOOZED
}

@Entity(
    tableName = "dose_events",
    foreignKeys = [
        ForeignKey(
            entity = MedicationEntity::class,
            parentColumns = ["id"],
            childColumns = ["medicationId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = FamilyProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("profileId", "timestamp"),
        Index("occurrenceKey"),
        Index("medicationId")
    ]
)
data class DoseEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val occurrenceKey: String,
    val medicationId: Long,
    val profileId: Long,
    val type: DoseEventType,
    val timestamp: Long,
    val scheduledAt: Long? = null,
    val doseAmount: Double? = null,
    val doseUnit: String? = null,
    val medicationName: String,
    val note: String? = null,
    val inventoryDelta: Double = 0.0
)

@Entity(
    tableName = "inventory_balances",
    foreignKeys = [
        ForeignKey(
            entity = MedicationEntity::class,
            parentColumns = ["id"],
            childColumns = ["medicationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("profileId")]
)
data class InventoryBalanceEntity(
    @PrimaryKey val medicationId: Long,
    val profileId: Long,
    val tracked: Boolean = true,
    val quantity: Double = 0.0,
    val unit: String = "",
    val lowStockThreshold: Double = 5.0,
    val refillReminder: Boolean = true,
    val updatedAt: Long = 0
) {
    val isLow: Boolean get() = tracked && quantity <= lowStockThreshold
    val isOut: Boolean get() = tracked && quantity <= 0.0
}

@Entity(
    tableName = "inventory_transactions",
    foreignKeys = [
        ForeignKey(
            entity = MedicationEntity::class,
            parentColumns = ["id"],
            childColumns = ["medicationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("medicationId", "timestamp"), Index("profileId", "timestamp"), Index("occurrenceKey")]
)
data class InventoryTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val medicationId: Long,
    val profileId: Long,
    val type: InventoryTxType,
    val delta: Double,
    val balanceAfter: Double,
    val unit: String,
    val timestamp: Long,
    val note: String? = null,
    val occurrenceKey: String? = null
)

@Entity(tableName = "reminder_config")
data class ReminderConfigurationEntity(
    @PrimaryKey val id: Int = 1,
    val remindersEnabled: Boolean = true,
    val defaultSnoozeMinutes: Int = 15,
    val undoWindowSeconds: Int = 300,
    val missedAfterMinutes: Int = 240,
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val lastReconciledAt: Long? = null,
    val lastReconcileMode: String? = null,
    val lastReconciledCount: Int = 0
)

fun MedicationScheduleEntity.parsedTimes(): List<Int> =
    timesMinutes.split(',')
        .mapNotNull { it.trim().toIntOrNull() }
        .filter { it in 0..1439 }
        .distinct()
        .sorted()
        .ifEmpty { listOf(480) }

fun encodeTimes(times: List<Int>): String =
    times.distinct().sorted().joinToString(",")

fun MedicationScheduleEntity.toSpec(): ScheduleSpec = ScheduleSpec(
    type = type,
    timesMinutes = parsedTimes(),
    weekdaysMask = weekdaysMask,
    intervalHours = intervalHours,
    intervalDays = intervalDays,
    cycleOnDays = cycleOnDays,
    cycleOffDays = cycleOffDays,
    taperStartDose = taperStartDose,
    taperStepDose = taperStepDose,
    taperEveryDays = taperEveryDays,
    taperMinDose = taperMinDose,
    startEpochDay = startEpochDay,
    endEpochDay = endEpochDay
)
