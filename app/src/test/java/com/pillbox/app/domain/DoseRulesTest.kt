package com.pillbox.app.domain

import com.pillbox.app.data.local.ScheduledDoseEntity
import com.pillbox.app.domain.model.DoseStatus
import com.pillbox.app.domain.model.ScheduleSpec
import com.pillbox.app.domain.model.ScheduleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset

class DoseRulesTest {

    @Test
    fun takenWithinGracePeriodIsOnTime() {
        val scheduled = 1_000_000L
        assertEquals(DoseStatus.TAKEN, DoseRules.takenStatusFor(scheduled + 10 * 60_000L, scheduled, null))
        assertEquals(DoseStatus.TAKEN, DoseRules.takenStatusFor(scheduled + 60 * 60_000L, scheduled, null))
        assertEquals(DoseStatus.TAKEN_LATE, DoseRules.takenStatusFor(scheduled + 61 * 60_000L, scheduled, null))
    }

    @Test
    fun snoozeExtendsTheOnTimeWindow() {
        val scheduled = 1_000_000L
        val snoozeUntil = scheduled + 15 * 60_000L
        assertEquals(DoseStatus.TAKEN, DoseRules.takenStatusFor(snoozeUntil + 30 * 60_000L, scheduled, snoozeUntil))
        assertEquals(DoseStatus.TAKEN_LATE, DoseRules.takenStatusFor(snoozeUntil + 90 * 60_000L, scheduled, snoozeUntil))
    }

    @Test
    fun missedDeadlineUsesSnoozeTimeWhenPresent() {
        val scheduled = 1_000_000L
        val snoozeUntil = scheduled + 15 * 60_000L
        assertEquals(scheduled + 240 * 60_000L, DoseRules.missedDeadlineMillis(scheduled, null, 240))
        assertEquals(snoozeUntil + 240 * 60_000L, DoseRules.missedDeadlineMillis(scheduled, snoozeUntil, 240))
    }

    @Test
    fun overdueIsDistinctFromFuturePending() {
        val now = 2_000_000_000L
        val pending = dose(scheduledAt = now - 60_000L, minute = 480)
        val future = dose(scheduledAt = now + 60_000L, minute = 480)
        assertTrue(DoseRules.isOverdue(pending, now))
        assertTrue(DoseRules.isPendingForFuture(future, now))
        assertEquals(false, DoseRules.isOverdue(future, now))
        assertEquals(false, DoseRules.isPendingForFuture(pending, now))
    }

    @Test
    fun summaryCalculatesAdherenceAndIgnoresPending() {
        val doses = listOf(
            dose(1, DoseStatus.TAKEN),
            dose(2, DoseStatus.TAKEN),
            dose(3, DoseStatus.TAKEN_LATE),
            dose(4, DoseStatus.SKIPPED),
            dose(5, DoseStatus.MISSED),
            dose(6, DoseStatus.PENDING),
            dose(7, DoseStatus.SNOOZED)
        )
        val summary = AdherenceCalculator.summarize(doses)
        assertEquals(2, summary.takenOnTime)
        assertEquals(1, summary.takenLate)
        assertEquals(3, summary.takenTotal)
        assertEquals(1, summary.skipped)
        assertEquals(1, summary.missed)
        assertEquals(2, summary.pending)
        assertEquals(5, summary.resolved)
        assertEquals(60, summary.adherencePercent)
    }

    @Test
    fun emptySummaryHasNoAdherencePercentage() {
        val summary = AdherenceCalculator.summarize(emptyList())
        assertNull(summary.adherencePercent)
        val onlyPending = AdherenceCalculator.summarize(listOf(dose(1, DoseStatus.PENDING)))
        assertNull(onlyPending.adherencePercent)
        assertEquals(1, onlyPending.pending)
    }

    @Test
    fun asNeededLogsAreExcludedFromScheduledAdherence() {
        val scheduled = dose(1, DoseStatus.TAKEN)
        val prn = dose(2, DoseStatus.TAKEN).copy(occurrenceKey = "prn:1:123456")
        val summary = AdherenceCalculator.summarize(listOf(scheduled, prn))
        assertEquals(1, summary.takenTotal)
        assertEquals(1, summary.resolved)
        assertEquals(100, summary.adherencePercent)
        val perDay = AdherenceCalculator.perDay(listOf(scheduled, prn))
        assertEquals(1, perDay.values.sumOf { it.summary.takenTotal })
        val prnOnly = AdherenceCalculator.summarize(listOf(prn))
        assertNull(prnOnly.adherencePercent)
        assertEquals(0, prnOnly.resolved)
    }

    @Test
    fun demoMonthNumbersProduce93Percent() {
        // 24 historical taken + 3 taken today, 2 missed, 1 pending today.
        val doses = ArrayList<ScheduledDoseEntity>()
        repeat(27) { doses.add(dose(it.toLong(), DoseStatus.TAKEN)) }
        repeat(2) { doses.add(dose(100L + it, DoseStatus.MISSED)) }
        doses.add(dose(200L, DoseStatus.PENDING))
        val summary = AdherenceCalculator.summarize(doses)
        assertEquals(27, summary.takenTotal)
        assertEquals(2, summary.missed)
        assertEquals(1, summary.pending)
        assertEquals(93, summary.adherencePercent)
        assertNotNull(summary.adherencePercent)
    }

    private fun dose(id: Long, status: DoseStatus): ScheduledDoseEntity = ScheduledDoseEntity(
        id = id,
        occurrenceKey = "k$id",
        medicationId = 1,
        profileId = 1,
        scheduledAt = id * 1000,
        scheduledEpochDay = 0,
        scheduledMinute = 480,
        doseAmount = 1.0,
        doseUnit = "tablet",
        medicationName = "Test",
        strengthLabel = "5 mg",
        instruction = "",
        status = status
    )

    private fun dose(scheduledAt: Long, minute: Int): ScheduledDoseEntity = ScheduledDoseEntity(
        occurrenceKey = "k$scheduledAt",
        medicationId = 1,
        profileId = 1,
        scheduledAt = scheduledAt,
        scheduledEpochDay = 0,
        scheduledMinute = minute,
        doseAmount = 1.0,
        doseUnit = "tablet",
        medicationName = "Test",
        strengthLabel = "5 mg",
        instruction = ""
    )
}

class InventoryEstimatorTest {
    private val utc = ZoneOffset.UTC

    @Test
    fun twiceDailyMedicineEstimatesDaysFromFutureDoses() {
        val today = LocalDate.of(2026, 12, 29)
        val now = LocalDateTime.of(2026, 12, 29, 12, 30).toInstant(utc).toEpochMilli()
        val spec = ScheduleSpec(
            type = ScheduleType.DAILY,
            timesMinutes = listOf(480, 780),
            startEpochDay = today.minusDays(30).toEpochDay(),
            endEpochDay = null
        )
        val days = InventoryEstimator.estimateDaysRemaining(spec, 1.0, 18.0, now, utc)
        assertEquals(9, days)
    }

    @Test
    fun fractionalDoseIsCountedExactly() {
        val today = LocalDate.of(2026, 12, 29)
        val now = LocalDateTime.of(2026, 12, 29, 7, 0).toInstant(utc).toEpochMilli()
        val spec = ScheduleSpec(
            type = ScheduleType.DAILY,
            timesMinutes = listOf(480),
            startEpochDay = today.minusDays(5).toEpochDay(),
            endEpochDay = null
        )
        // 2.5 tablets ÷ 0.5 per day = 5 doses: today (day 0), +1, +2, +3, +4.
        val days = InventoryEstimator.estimateDaysRemaining(spec, 0.5, 2.5, now, utc)
        assertEquals(4, days)
    }

    @Test
    fun asNeededHasNoDepletionEstimate() {
        val spec = ScheduleSpec(type = ScheduleType.AS_NEEDED, startEpochDay = 0)
        val now = LocalDateTime.of(2026, 12, 29, 12, 0).toInstant(utc).toEpochMilli()
        assertNull(InventoryEstimator.estimateDaysRemaining(spec, 1.0, 10.0, now, utc))
    }

    @Test
    fun emptyStockRunsOutToday() {
        val spec = ScheduleSpec(type = ScheduleType.DAILY, timesMinutes = listOf(480), startEpochDay = 0)
        val now = LocalDateTime.of(2026, 12, 29, 12, 0).toInstant(utc).toEpochMilli()
        assertEquals(0, InventoryEstimator.estimateDaysRemaining(spec, 1.0, 0.0, now, utc))
        assertEquals("Runs out today", InventoryEstimator.daysText(0, tracked = true, asNeeded = false))
    }
}
