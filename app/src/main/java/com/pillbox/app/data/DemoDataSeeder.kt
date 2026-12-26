package com.pillbox.app.data

import android.database.sqlite.SQLiteConstraintException
import com.pillbox.app.data.local.DoseEventDao
import com.pillbox.app.data.local.DoseEventEntity
import com.pillbox.app.data.local.ScheduledDoseDao
import com.pillbox.app.data.local.ScheduledDoseEntity
import com.pillbox.app.domain.ScheduleEngine
import com.pillbox.app.domain.model.DoseEventType
import com.pillbox.app.domain.model.DoseStatus
import com.pillbox.app.domain.model.MedForm
import com.pillbox.app.domain.model.MedicationDraft
import com.pillbox.app.domain.model.ScheduleSpec
import com.pillbox.app.domain.model.ScheduleType
import com.pillbox.app.util.AppClock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

data class DemoSeedResult(
    val hadiProfileId: Long,
    val ammiProfileId: Long,
    val ahmedProfileId: Long
)

/**
 * Optional demonstration environment. Everything it creates is sample data and is identified as
 * "Demo" throughout the UI. Real users start with an empty database from the setup screen.
 *
 * The demo clock is pinned to Tuesday 29 December 2026, 12:30 PM, which makes the demo state
 * deterministic: 3 of 4 doses taken today (75%), one upcoming dose at 1:00 PM, December adherence
 * of 27 taken / 2 missed (93%).
 */
@Singleton
class DemoDataSeeder @Inject constructor(
    private val repository: PillboxRepository,
    private val scheduledDoseDao: ScheduledDoseDao,
    private val doseEventDao: DoseEventDao,
    private val clock: AppClock
) {
    suspend fun seed(): DemoSeedResult {
        val zone = clock.zone()
        val now = clock.nowMillis()
        val today = clock.today()
        val todayEpochDay = today.toEpochDay()

        repository.eraseAllData()

        val hadiId = repository.createProfile("Hadi", isSelf = true, avatarKey = "hadi")
        val ammiId = repository.createProfile("Ammi", isSelf = false, avatarKey = "ammi")
        val ahmedId = repository.createProfile("Ahmed", isSelf = false, avatarKey = "ahmed")

        // --- Hadi: matches the ten-screen mock-up flow -----------------------------------------
        val metforminId = repository.addMedication(
            hadiId,
            MedicationDraft(
                name = "Metformin",
                form = MedForm.TABLET,
                strength = 500.0,
                strengthUnit = "mg",
                doseAmount = 1.0,
                doseUnit = "tablet",
                instruction = "With food",
                schedule = ScheduleSpec(
                    type = ScheduleType.DAILY,
                    timesMinutes = listOf(8 * 60, 13 * 60),
                    startEpochDay = todayEpochDay - 60,
                    endEpochDay = null
                ),
                trackStock = true,
                initialQuantity = 19.0,
                lowStockThreshold = 5.0
            )
        )
        repository.addMedication(
            hadiId,
            MedicationDraft(
                name = "Amlodipine",
                form = MedForm.TABLET,
                strength = 5.0,
                strengthUnit = "mg",
                doseAmount = 1.0,
                doseUnit = "tablet",
                instruction = "After food",
                schedule = ScheduleSpec(
                    type = ScheduleType.DAILY,
                    timesMinutes = listOf(8 * 60),
                    startEpochDay = todayEpochDay - 30,
                    endEpochDay = null
                ),
                trackStock = true,
                initialQuantity = 31.0,
                lowStockThreshold = 5.0
            )
        )
        repository.addMedication(
            hadiId,
            MedicationDraft(
                name = "Vitamin D3",
                form = MedForm.CAPSULE,
                strength = 1000.0,
                strengthUnit = "IU",
                doseAmount = 1.0,
                doseUnit = "capsule",
                instruction = "After food",
                schedule = ScheduleSpec(
                    type = ScheduleType.DAILY,
                    timesMinutes = listOf(8 * 60),
                    startEpochDay = todayEpochDay - 30,
                    endEpochDay = null
                ),
                trackStock = true,
                initialQuantity = 61.0,
                lowStockThreshold = 10.0
            )
        )
        repository.addMedication(
            hadiId,
            MedicationDraft(
                name = "Eye Drops",
                form = MedForm.EYE_DROPS,
                strength = 0.0,
                strengthUnit = "",
                doseAmount = 1.0,
                doseUnit = "drop",
                instruction = "",
                schedule = ScheduleSpec(
                    type = ScheduleType.DAILY,
                    timesMinutes = listOf(22 * 60),
                    startEpochDay = todayEpochDay + 1,
                    endEpochDay = null
                ),
                trackStock = true,
                initialQuantity = 60.0,
                lowStockThreshold = 10.0
            )
        )

        // --- Ammi and Ahmed: separate demo family members ---------------------------------------
        repository.addMedication(
            ammiId,
            MedicationDraft(
                name = "Atorvastatin",
                form = MedForm.TABLET,
                strength = 10.0,
                strengthUnit = "mg",
                doseAmount = 1.0,
                doseUnit = "tablet",
                instruction = "After food",
                schedule = ScheduleSpec(
                    type = ScheduleType.DAILY,
                    timesMinutes = listOf(21 * 60),
                    startEpochDay = todayEpochDay,
                    endEpochDay = null
                ),
                trackStock = true,
                initialQuantity = 30.0,
                lowStockThreshold = 5.0
            )
        )
        repository.addMedication(
            ammiId,
            MedicationDraft(
                name = "Calcium",
                form = MedForm.TABLET,
                strength = 500.0,
                strengthUnit = "mg",
                doseAmount = 1.0,
                doseUnit = "tablet",
                instruction = "With food",
                schedule = ScheduleSpec(
                    type = ScheduleType.DAILY,
                    timesMinutes = listOf(9 * 60),
                    startEpochDay = todayEpochDay + 1,
                    endEpochDay = null
                ),
                trackStock = true,
                initialQuantity = 21.0,
                lowStockThreshold = 5.0
            )
        )
        repository.addMedication(
            ahmedId,
            MedicationDraft(
                name = "Cetirizine",
                form = MedForm.TABLET,
                strength = 10.0,
                strengthUnit = "mg",
                doseAmount = 1.0,
                doseUnit = "tablet",
                instruction = "",
                schedule = ScheduleSpec(
                    type = ScheduleType.AS_NEEDED,
                    timesMinutes = listOf(8 * 60),
                    startEpochDay = todayEpochDay,
                    endEpochDay = null
                ),
                trackStock = true,
                initialQuantity = 10.0,
                lowStockThreshold = 3.0
            )
        )

        // --- Mark the three morning doses of the demo day as taken at 8:02 AM ------------------
        val todaysDoses = scheduledDoseDao.getBetween(hadiId, todayEpochDay, todayEpochDay)
        for (dose in todaysDoses) {
            if (dose.scheduledMinute == 8 * 60 && dose.status == DoseStatus.PENDING) {
                repository.resolveTaken(dose.occurrenceKey, now = dose.scheduledAt + 2 * 60_000L)
            }
        }

        // --- Sample history for the current demo month: 24 taken + 2 missed, 2 empty days ------
        // Together with today's 3 taken doses this produces 27 taken / 2 missed = 93%, while one
        // dose at 1:00 PM remains pending today.
        val monthStart = today.withDayOfMonth(1)
        val missedDays = setOf(monthStart.plusDays(4), monthStart.plusDays(17))
        val emptyDays = setOf(monthStart.plusDays(13), monthStart.plusDays(14))
        var day = monthStart
        while (day < today) {
            if (day !in emptyDays) {
                seedHistoryDose(
                    profileId = hadiId,
                    medicationId = metforminId,
                    day = day,
                    minuteOfDay = 13 * 60,
                    missed = day in missedDays,
                    zone = zone
                )
            }
            day = day.plusDays(1)
        }

        return DemoSeedResult(hadiId, ammiId, ahmedId)
    }

    private suspend fun seedHistoryDose(
        profileId: Long,
        medicationId: Long,
        day: LocalDate,
        minuteOfDay: Int,
        missed: Boolean,
        zone: java.time.ZoneId
    ) {
        val scheduledAt = ScheduleEngine.millisAt(day.toEpochDay(), minuteOfDay, zone)
        val key = "demo-history:$medicationId:$scheduledAt"
        val recordedAt = if (missed) scheduledAt + 4 * 60 * 60_000L else scheduledAt + 3 * 60_000L
        val dose = ScheduledDoseEntity(
            occurrenceKey = key,
            medicationId = medicationId,
            profileId = profileId,
            scheduledAt = scheduledAt,
            scheduledEpochDay = day.toEpochDay(),
            scheduledMinute = minuteOfDay,
            doseAmount = 1.0,
            doseUnit = "tablet",
            medicationName = "Metformin",
            strengthLabel = "500 mg",
            instruction = "With food",
            status = if (missed) DoseStatus.MISSED else DoseStatus.TAKEN,
            recordedAt = recordedAt,
            createdAt = scheduledAt
        )
        try {
            scheduledDoseDao.insert(dose)
        } catch (_: SQLiteConstraintException) {
            return
        }
        doseEventDao.insert(
            DoseEventEntity(
                occurrenceKey = key,
                medicationId = medicationId,
                profileId = profileId,
                type = if (missed) DoseEventType.MISSED else DoseEventType.TAKEN,
                timestamp = recordedAt,
                scheduledAt = scheduledAt,
                doseAmount = 1.0,
                doseUnit = "tablet",
                medicationName = "Metformin",
                note = if (missed) "Missed dose (sample history)" else "Taken on time (sample history)"
            )
        )
    }
}
