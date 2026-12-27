package com.pillbox.app.domain.model

import com.pillbox.app.data.local.FamilyProfileEntity
import com.pillbox.app.data.local.InventoryBalanceEntity
import com.pillbox.app.data.local.MedicationEntity
import com.pillbox.app.data.local.MedicationScheduleEntity
import com.pillbox.app.data.local.parsedTimes
import com.pillbox.app.data.local.toSpec
import java.time.LocalDate
import kotlin.math.roundToInt

enum class MedForm(val label: String, val defaultDoseUnit: String) {
    // The first five mirror the reference Form row: Tablet, Capsule, Liquid, Injection, Drops.
    TABLET("Tablet", "tablet"),
    CAPSULE("Capsule", "capsule"),
    SYRUP("Syrup", "ml"),
    INJECTION("Injection", "injection"),
    EYE_DROPS("Eye drops", "drop"),
    HALF_TABLET("Half tablet", "tablet"),
    SUSPENSION("Suspension", "ml"),
    ORAL_DROPS("Oral drops", "drop"),
    EAR_DROPS("Ear drops", "drop"),
    INHALER("Inhaler", "puff"),
    TOPICAL("Topical", "application"),
    OTHER("Other", "unit");

    /** Short label used in compact UI chips (first five match the mock-up wording). */
    val chipLabel: String
        get() = when (this) {
            SYRUP -> "Liquid"
            EYE_DROPS -> "Drops"
            ORAL_DROPS -> "Oral drops"
            EAR_DROPS -> "Ear drops"
            HALF_TABLET -> "Half tab"
            else -> label
        }
}

enum class ScheduleType {
    DAILY,
    SELECTED_WEEKDAYS,
    EVERY_X_HOURS,
    EVERY_X_DAYS,
    CYCLES,
    TAPER,
    AS_NEEDED;

    val label: String
        get() = when (this) {
            DAILY -> "Every day"
            SELECTED_WEEKDAYS -> "Selected weekdays"
            EVERY_X_HOURS -> "Every X hours"
            EVERY_X_DAYS -> "Every X days"
            CYCLES -> "Treatment cycles"
            TAPER -> "Tapering schedule"
            AS_NEEDED -> "As needed"
        }
}

enum class DoseStatus(val label: String) {
    PENDING("Pending"),
    SNOOZED("Snoozed"),
    TAKEN("Taken"),
    TAKEN_LATE("Taken late"),
    SKIPPED("Skipped"),
    MISSED("Missed");

    val isTaken: Boolean get() = this == TAKEN || this == TAKEN_LATE
    val isResolved: Boolean get() = this != PENDING && this != SNOOZED
}

enum class DoseEventType(val label: String) {
    TAKEN("Taken"),
    SKIPPED("Skipped"),
    MISSED("Missed"),
    SNOOZED("Snoozed"),
    CORRECTED("Corrected"),
    PRN_LOGGED("As-needed dose logged")
}

enum class InventoryTxType(val label: String) {
    INITIAL("Starting stock"),
    DOSE_DEDUCT("Dose taken"),
    DOSE_RESTORE("Dose returned"),
    ADD_STOCK("Stock added"),
    CORRECTION("Stock corrected"),
    DISCARD("Stock discarded")
}

enum class ThemeMode(val label: String) {
    SYSTEM("System default"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class TextSizeSetting(val label: String, val scale: Float) {
    SMALL("Small", 0.9f),
    DEFAULT("Default", 1.0f),
    LARGE("Large", 1.15f),
    EXTRA_LARGE("Extra large", 1.3f)
}

data class ScheduleSpec(
    val type: ScheduleType,
    val timesMinutes: List<Int> = listOf(480),
    val weekdaysMask: Int = 0b0011111,
    val intervalHours: Int = 8,
    val intervalDays: Int = 2,
    val cycleOnDays: Int = 5,
    val cycleOffDays: Int = 2,
    val taperStartDose: Double = 0.0,
    val taperStepDose: Double = 0.25,
    val taperEveryDays: Int = 7,
    val taperMinDose: Double = 0.0,
    val startEpochDay: Long = LocalDate.now().toEpochDay(),
    val endEpochDay: Long? = null
) {
    val usesTimes: Boolean
        get() = type != ScheduleType.EVERY_X_HOURS &&
            type != ScheduleType.AS_NEEDED &&
            type != ScheduleType.TAPER
}

data class PlannedDose(
    val scheduledAt: Long,
    val epochDay: Long,
    val minuteOfDay: Int,
    val doseAmount: Double
)

data class MedicationDraft(
    val name: String,
    val brand: String = "",
    val form: MedForm,
    val strength: Double,
    val strengthUnit: String,
    val doseAmount: Double,
    val doseUnit: String,
    val instruction: String = "",
    val schedule: ScheduleSpec,
    val trackStock: Boolean = true,
    val initialQuantity: Double? = null,
    val lowStockThreshold: Double = 5.0,
    val refillReminder: Boolean = true
)

data class MedicationWithSchedule(
    val medication: MedicationEntity,
    val schedule: MedicationScheduleEntity,
    val balance: InventoryBalanceEntity?
) {
    val spec: ScheduleSpec get() = schedule.toSpec()
    val timesMinutes: List<Int> get() = schedule.parsedTimes()
    val strengthLabel: String get() = strengthText(medication.strength, medication.strengthUnit)
    val doseLabel: String get() = "${formatNumber(medication.doseAmount)} ${pluralizeUnit(medication.doseAmount, medication.doseUnit)}"
    val isScheduled: Boolean get() = spec.type != ScheduleType.AS_NEEDED
}

data class ProfileSummary(
    val profile: FamilyProfileEntity,
    val activeMedCount: Int,
    val totalStockLeft: Int,
    val isSelected: Boolean
)

data class DoseResolution(
    val key: String,
    val status: DoseStatus?,
    val changed: Boolean,
    val alreadyResolved: Boolean = false,
    val late: Boolean = false,
    val inventoryChanged: Double = 0.0,
    val remainingStock: Double? = null,
    val message: String = ""
)

data class AdherenceSummary(
    val takenOnTime: Int = 0,
    val takenLate: Int = 0,
    val skipped: Int = 0,
    val missed: Int = 0,
    val pending: Int = 0
) {
    val takenTotal: Int get() = takenOnTime + takenLate
    val resolved: Int get() = takenTotal + skipped + missed
    val notTaken: Int get() = skipped + missed
    val adherencePercent: Int?
        get() = if (resolved == 0) null else ((takenTotal.toDouble() / resolved) * 100.0).roundToInt()
    val adherenceFraction: Float
        get() = if (resolved == 0) 0f else (takenTotal.toDouble() / resolved).toFloat().coerceIn(0f, 1f)
}

data class DayAdherence(
    val epochDay: Long,
    val summary: AdherenceSummary,
    val hasDoses: Boolean,
    val hasPending: Boolean
) {
    val isAllTaken: Boolean
        get() = hasDoses && summary.takenTotal > 0 && summary.notTaken == 0 && !hasPending
    val hasMissedOrSkipped: Boolean
        get() = summary.notTaken > 0
}

data class ReportMedicationRow(
    val name: String,
    val strengthLabel: String,
    val formLabel: String,
    val doseLabel: String,
    val scheduleText: String,
    val instruction: String,
    val statusLabel: String,
    val startDate: String,
    val endDate: String,
    val stockText: String
)

data class ReportEventRow(
    val timestamp: Long,
    val dateText: String,
    val medicationName: String,
    val doseLabel: String,
    val statusLabel: String,
    val note: String
)

data class ReportInventoryRow(
    val name: String,
    val quantityText: String,
    val thresholdText: String,
    val daysText: String,
    val isLow: Boolean
)

data class ReportData(
    val profileName: String,
    val periodDays: Int,
    val fromDate: LocalDate,
    val toDate: LocalDate,
    val generatedAt: Long,
    val medications: List<ReportMedicationRow>,
    val events: List<ReportEventRow>,
    val summary: AdherenceSummary,
    val inventory: List<ReportInventoryRow>
)

fun formatNumber(value: Double): String =
    if (value == value.toLong().toDouble()) value.toLong().toString() else String.format(java.util.Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')

/** Strength text for display; blank when no strength is tracked (for example eye drops). */
fun strengthText(strength: Double, unit: String): String =
    if (strength <= 0.0) "" else "${formatNumber(strength)} ${unit.trim()}".trim()

fun pluralizeUnit(amount: Double, unit: String): String {
    val u = unit.trim()
    if (u.isEmpty()) return u
    val lower = u.lowercase()
    if (lower in setOf("ml", "mg", "mcg", "g", "iu", "l", "%")) return u
    if (amount == 1.0) return u
    return if (lower.endsWith("s")) u else u + "s"
}

fun formatQuantityWithUnit(amount: Double, unit: String): String = "${formatNumber(amount)} ${pluralizeUnit(amount, unit)}"
