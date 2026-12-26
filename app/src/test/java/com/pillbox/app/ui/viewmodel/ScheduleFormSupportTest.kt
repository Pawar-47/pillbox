package com.pillbox.app.ui.viewmodel

import com.pillbox.app.domain.model.ScheduleSpec
import com.pillbox.app.domain.model.ScheduleType
import com.pillbox.app.util.WEEKDAY_MASK_MON_FRI
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ScheduleFormSupportTest {
    private val start: LocalDate = LocalDate.of(2026, 12, 28)

    @Test
    fun dailyFormBuildsDailySpecWithTimes() {
        val form = ScheduleFormState(type = ScheduleType.DAILY, times = listOf(780, 480), startDate = start)
        val result = buildScheduleSpec(form)
        assertNull(result.error)
        val spec = result.spec!!
        assertEquals(ScheduleType.DAILY, spec.type)
        assertEquals(listOf(480, 780), spec.timesMinutes)
        assertEquals(start.toEpochDay(), spec.startEpochDay)
        assertNull(spec.endEpochDay)
    }

    @Test
    fun selectedWeekdaysRequiresAtLeastOneDay() {
        val form = ScheduleFormState(type = ScheduleType.SELECTED_WEEKDAYS, weekdaysMask = 0, startDate = start)
        assertNotNull(buildScheduleSpec(form).error)
        val valid = buildScheduleSpec(form.copy(weekdaysMask = WEEKDAY_MASK_MON_FRI))
        assertNull(valid.error)
        assertEquals(WEEKDAY_MASK_MON_FRI, valid.spec!!.weekdaysMask)
    }

    @Test
    fun everyXHoursValidatesRange() {
        val invalid = ScheduleFormState(type = ScheduleType.EVERY_X_HOURS, intervalHours = "0", startDate = start)
        assertNotNull(buildScheduleSpec(invalid).error)
        val tooLong = invalid.copy(intervalHours = "200")
        assertNotNull(buildScheduleSpec(tooLong).error)
        val valid = invalid.copy(intervalHours = "6", times = listOf(480, 780))
        val spec = buildScheduleSpec(valid).spec!!
        assertEquals(ScheduleType.EVERY_X_HOURS, spec.type)
        assertEquals(6, spec.intervalHours)
        assertEquals(listOf(480), spec.timesMinutes)
    }

    @Test
    fun cyclesValidateOnAndOffDays() {
        val invalidOn = ScheduleFormState(type = ScheduleType.CYCLES, cycleOnDays = "0", startDate = start)
        assertNotNull(buildScheduleSpec(invalidOn).error)
        val invalidOff = ScheduleFormState(type = ScheduleType.CYCLES, cycleOffDays = "400", startDate = start)
        assertNotNull(buildScheduleSpec(invalidOff).error)
        val valid = buildScheduleSpec(ScheduleFormState(type = ScheduleType.CYCLES, cycleOnDays = "5", cycleOffDays = "2", startDate = start))
        assertNull(valid.error)
        assertEquals(5, valid.spec!!.cycleOnDays)
        assertEquals(2, valid.spec!!.cycleOffDays)
    }

    @Test
    fun taperRequiresEndDateAndPositiveStartDose() {
        val ongoing = ScheduleFormState(type = ScheduleType.TAPER, ongoing = true, taperStartDose = "1", startDate = start)
        assertNotNull(buildScheduleSpec(ongoing).error)
        val noStart = ScheduleFormState(
            type = ScheduleType.TAPER, ongoing = false, endDate = start.plusDays(27),
            taperStartDose = "", startDate = start
        )
        assertNotNull(buildScheduleSpec(noStart).error)
        val valid = ScheduleFormState(
            type = ScheduleType.TAPER, ongoing = false, endDate = start.plusDays(27),
            taperStartDose = "1", taperStepDose = "0.25", taperEveryDays = "7", taperMinDose = "0", startDate = start
        )
        val spec = buildScheduleSpec(valid).spec!!
        assertEquals(ScheduleType.TAPER, spec.type)
        assertEquals(1.0, spec.taperStartDose, 0.0001)
        assertEquals(0.25, spec.taperStepDose, 0.0001)
        assertEquals(start.plusDays(27).toEpochDay(), spec.endEpochDay)
    }

    @Test
    fun endDateBeforeStartIsRejected() {
        val form = ScheduleFormState(type = ScheduleType.DAILY, ongoing = false, startDate = start, endDate = start.minusDays(2))
        assertNotNull(buildScheduleSpec(form).error)
    }

    @Test
    fun asNeededIgnoresDatesAndTimes() {
        val form = ScheduleFormState(type = ScheduleType.AS_NEEDED, startDate = start)
        val result = buildScheduleSpec(form)
        assertNull(result.error)
        assertEquals(ScheduleType.AS_NEEDED, result.spec!!.type)
        assertNull(result.spec!!.endEpochDay)
    }

    @Test
    fun specRoundTripThroughFormPreservesValues() {
        val original = ScheduleSpec(
            type = ScheduleType.CYCLES,
            timesMinutes = listOf(480, 780, 1200),
            cycleOnDays = 4,
            cycleOffDays = 3,
            startEpochDay = start.toEpochDay(),
            endEpochDay = start.plusDays(60).toEpochDay()
        )
        val form = original.toFormState()
        val rebuilt = buildScheduleSpec(form).spec!!
        assertEquals(original.type, rebuilt.type)
        assertEquals(original.timesMinutes, rebuilt.timesMinutes)
        assertEquals(original.cycleOnDays, rebuilt.cycleOnDays)
        assertEquals(original.cycleOffDays, rebuilt.cycleOffDays)
        assertEquals(original.startEpochDay, rebuilt.startEpochDay)
        assertEquals(original.endEpochDay, rebuilt.endEpochDay)
    }

    @Test
    fun emptyTimesFallBackToASingleMorningTime() {
        val form = ScheduleFormState(type = ScheduleType.DAILY, times = emptyList(), startDate = start)
        val spec = buildScheduleSpec(form).spec!!
        assertTrue(spec.timesMinutes.isNotEmpty())
        assertEquals(480, spec.timesMinutes.first())
    }
}
