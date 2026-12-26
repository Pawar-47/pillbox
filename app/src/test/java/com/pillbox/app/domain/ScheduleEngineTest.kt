package com.pillbox.app.domain

import com.pillbox.app.domain.model.ScheduleSpec
import com.pillbox.app.domain.model.ScheduleType
import com.pillbox.app.util.WEEKDAY_MASK_MON_FRI
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class ScheduleEngineTest {
    private val utc: ZoneId = ZoneOffset.UTC
    private val monday = LocalDate.of(2026, 12, 28) // Monday

    @Test
    fun dailyScheduleGeneratesEveryTimeInWindow() {
        val spec = ScheduleSpec(
            type = ScheduleType.DAILY,
            timesMinutes = listOf(480, 780),
            startEpochDay = monday.toEpochDay(),
            endEpochDay = null
        )
        val doses = ScheduleEngine.generate(spec, 1.0, monday.toEpochDay(), monday.plusDays(2).toEpochDay(), utc)
        assertEquals(6, doses.size)
        assertEquals(listOf(480, 780, 480, 780, 480, 780), doses.map { it.minuteOfDay })
        assertEquals(doses.size, doses.map { it.scheduledAt }.distinct().size)
    }

    @Test
    fun selectedWeekdaysOnlyGenerateSelectedDays() {
        val spec = ScheduleSpec(
            type = ScheduleType.SELECTED_WEEKDAYS,
            timesMinutes = listOf(480),
            weekdaysMask = WEEKDAY_MASK_MON_FRI,
            startEpochDay = monday.toEpochDay(),
            endEpochDay = null
        )
        val doses = ScheduleEngine.generate(spec, 1.0, monday.toEpochDay(), monday.plusDays(6).toEpochDay(), utc)
        assertEquals(5, doses.size)
        val days = doses.map { LocalDate.ofEpochDay(it.epochDay).dayOfWeek.value }
        assertTrue(days.all { it in 1..5 })
        assertFalse(days.any { it == 6 || it == 7 })
    }

    @Test
    fun everyXDaysRespectsAnchorAndInterval() {
        val start = LocalDate.of(2026, 12, 26)
        val spec = ScheduleSpec(
            type = ScheduleType.EVERY_X_DAYS,
            timesMinutes = listOf(540),
            intervalDays = 3,
            startEpochDay = start.toEpochDay(),
            endEpochDay = null
        )
        val doses = ScheduleEngine.generate(spec, 1.0, start.toEpochDay(), start.plusDays(10).toEpochDay(), utc)
        assertEquals(4, doses.size)
        assertEquals(listOf(0L, 3L, 6L, 9L), doses.map { it.epochDay - start.toEpochDay() })
    }

    @Test
    fun cyclesGenerateOnDaysOnly() {
        val spec = ScheduleSpec(
            type = ScheduleType.CYCLES,
            timesMinutes = listOf(480),
            cycleOnDays = 5,
            cycleOffDays = 2,
            startEpochDay = monday.toEpochDay(),
            endEpochDay = null
        )
        val doses = ScheduleEngine.generate(spec, 1.0, monday.toEpochDay(), monday.plusDays(13).toEpochDay(), utc)
        assertEquals(10, doses.size)
        val offsets = doses.map { it.epochDay - monday.toEpochDay() }
        assertTrue(offsets.all { (it % 7) in 0..4 })
    }

    @Test
    fun everyXHoursContinuesAcrossMidnight() {
        val spec = ScheduleSpec(
            type = ScheduleType.EVERY_X_HOURS,
            timesMinutes = listOf(480),
            intervalHours = 8,
            startEpochDay = monday.toEpochDay(),
            endEpochDay = null
        )
        val doses = ScheduleEngine.generate(spec, 1.0, monday.toEpochDay(), monday.plusDays(1).toEpochDay(), utc)
        // 08:00, 16:00, 00:00 (next day), 08:00, 16:00
        assertEquals(5, doses.size)
        assertEquals(listOf(480, 960, 0, 480, 960), doses.map { it.minuteOfDay })
        assertEquals(doses.size, doses.map { it.scheduledAt }.distinct().size)
    }

    @Test
    fun taperReducesDoseAtEachInterval() {
        val spec = ScheduleSpec(
            type = ScheduleType.TAPER,
            timesMinutes = listOf(480),
            taperStartDose = 1.0,
            taperStepDose = 0.25,
            taperEveryDays = 7,
            taperMinDose = 0.0,
            startEpochDay = monday.toEpochDay(),
            endEpochDay = monday.plusDays(27).toEpochDay()
        )
        val doses = ScheduleEngine.generate(spec, 1.0, monday.toEpochDay(), monday.plusDays(40).toEpochDay(), utc)
        assertEquals(28, doses.size)
        assertEquals(1.0, doses[0].doseAmount, 0.0001)
        assertEquals(1.0, doses[6].doseAmount, 0.0001)
        assertEquals(0.75, doses[7].doseAmount, 0.0001)
        assertEquals(0.5, doses[14].doseAmount, 0.0001)
        assertEquals(0.25, doses[27].doseAmount, 0.0001)
    }

    @Test
    fun asNeededNeverFabricatesRecurringDoses() {
        val spec = ScheduleSpec(
            type = ScheduleType.AS_NEEDED,
            startEpochDay = monday.toEpochDay(),
            endEpochDay = null
        )
        assertTrue(ScheduleEngine.generate(spec, 1.0, monday.toEpochDay(), monday.plusDays(30).toEpochDay(), utc).isEmpty())
    }

    @Test
    fun windowAndTreatmentDatesAreRespected() {
        val spec = ScheduleSpec(
            type = ScheduleType.DAILY,
            timesMinutes = listOf(480),
            startEpochDay = monday.plusDays(2).toEpochDay(),
            endEpochDay = monday.plusDays(4).toEpochDay()
        )
        val beforeStart = ScheduleEngine.generate(spec, 1.0, monday.toEpochDay(), monday.plusDays(1).toEpochDay(), utc)
        assertTrue(beforeStart.isEmpty())
        val during = ScheduleEngine.generate(spec, 1.0, monday.toEpochDay(), monday.plusDays(10).toEpochDay(), utc)
        assertEquals(3, during.size)
        assertEquals(monday.plusDays(2).toEpochDay(), during.first().epochDay)
        assertEquals(monday.plusDays(4).toEpochDay(), during.last().epochDay)
    }

    @Test
    fun duplicateTimesDoNotCreateDuplicateDoses() {
        val spec = ScheduleSpec(
            type = ScheduleType.DAILY,
            timesMinutes = listOf(480, 480, 780, 780),
            startEpochDay = monday.toEpochDay(),
            endEpochDay = null
        )
        val doses = ScheduleEngine.generate(spec, 1.0, monday.toEpochDay(), monday.toEpochDay(), utc)
        assertEquals(2, doses.size)
    }

    @Test
    fun describeAndDetailProduceHumanReadableText() {
        val daily = ScheduleSpec(type = ScheduleType.DAILY, timesMinutes = listOf(480, 780), startEpochDay = 0)
        assertEquals("Every day", ScheduleEngine.describe(daily))
        assertEquals("Every day · 8:00 AM, 1:00 PM", ScheduleEngine.detail(daily))
        val weekdays = ScheduleSpec(type = ScheduleType.SELECTED_WEEKDAYS, weekdaysMask = WEEKDAY_MASK_MON_FRI, startEpochDay = 0)
        assertEquals("Weekdays", ScheduleEngine.describe(weekdays))
        val every = ScheduleSpec(type = ScheduleType.EVERY_X_HOURS, intervalHours = 6, startEpochDay = 0)
        assertEquals("Every 6 hours", ScheduleEngine.describe(every))
    }
}
