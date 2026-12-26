package com.pillbox.app.domain

import com.pillbox.app.domain.model.PlannedDose
import com.pillbox.app.domain.model.ScheduleSpec
import com.pillbox.app.domain.model.ScheduleType
import com.pillbox.app.util.WEEKDAY_MASK_EVERY_DAY
import com.pillbox.app.util.WEEKDAY_MASK_MON_FRI
import com.pillbox.app.util.WEEKDAY_MASK_WEEKEND
import com.pillbox.app.util.dayOfWeekIndex
import com.pillbox.app.util.formatTime
import com.pillbox.app.util.weekdaysText
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.ceil

/**
 * Pure schedule engine. It turns a user-entered schedule into concrete dose occurrences.
 * It intentionally knows nothing about Android, the database or alarms, so every rule is unit-testable.
 */
object ScheduleEngine {

    fun generate(
        spec: ScheduleSpec,
        defaultDoseAmount: Double,
        fromEpochDay: Long,
        toEpochDay: Long,
        zone: ZoneId
    ): List<PlannedDose> {
        if (spec.type == ScheduleType.AS_NEEDED) return emptyList()
        if (toEpochDay < fromEpochDay) return emptyList()

        val windowStartDay = maxOf(fromEpochDay, spec.startEpochDay)
        val explicitEnd = spec.endEpochDay
        val windowEndDay = if (explicitEnd == null) toEpochDay else minOf(toEpochDay, explicitEnd)
        if (windowStartDay > windowEndDay) return emptyList()

        val times = spec.timesMinutes.distinct().sorted().ifEmpty { listOf(480) }
        val result = ArrayList<PlannedDose>()
        val seen = HashSet<Long>()

        fun addAt(epochDay: Long, minuteOfDay: Int, dose: Double) {
            if (epochDay < fromEpochDay || epochDay > toEpochDay) return
            val millis = millisAt(epochDay, minuteOfDay, zone)
            if (seen.add(millis)) {
                result.add(PlannedDose(millis, epochDay, minuteOfDay, dose))
            }
        }

        when (spec.type) {
            ScheduleType.DAILY -> {
                for (day in windowStartDay..windowEndDay) {
                    for (time in times) addAt(day, time, defaultDoseAmount)
                }
            }

            ScheduleType.SELECTED_WEEKDAYS -> {
                val mask = spec.weekdaysMask and 0b1111111
                if (mask == 0) return emptyList()
                for (day in windowStartDay..windowEndDay) {
                    val idx = dayOfWeekIndex(LocalDate.ofEpochDay(day))
                    if ((mask and (1 shl idx)) != 0) {
                        for (time in times) addAt(day, time, defaultDoseAmount)
                    }
                }
            }

            ScheduleType.EVERY_X_DAYS -> {
                val interval = spec.intervalDays.coerceAtLeast(1).toLong()
                val anchor = spec.startEpochDay
                for (day in windowStartDay..windowEndDay) {
                    if (Math.floorMod(day - anchor, interval) == 0L) {
                        for (time in times) addAt(day, time, defaultDoseAmount)
                    }
                }
            }

            ScheduleType.CYCLES -> {
                val onDays = spec.cycleOnDays.coerceAtLeast(0).toLong()
                val offDays = spec.cycleOffDays.coerceAtLeast(0).toLong()
                val period = onDays + offDays
                if (onDays <= 0L || period <= 0L) return emptyList()
                for (day in windowStartDay..windowEndDay) {
                    val offset = Math.floorMod(day - spec.startEpochDay, period)
                    if (offset < onDays) {
                        for (time in times) addAt(day, time, defaultDoseAmount)
                    }
                }
            }

            ScheduleType.TAPER -> {
                val everyDays = spec.taperEveryDays.coerceAtLeast(1).toLong()
                val step = spec.taperStepDose.coerceAtLeast(0.0)
                val startDose = if (spec.taperStartDose > 0.0) spec.taperStartDose else defaultDoseAmount
                val minDose = spec.taperMinDose.coerceAtLeast(0.0)
                val stepsToMinimum = if (step > 0.0) {
                    ceil(((startDose - minDose).coerceAtLeast(0.0)) / step).toInt()
                } else 0
                val effectiveEnd = spec.endEpochDay
                    ?: (spec.startEpochDay + (stepsToMinimum + 1).toLong() * everyDays - 1L)
                val end = minOf(windowEndDay, effectiveEnd)
                if (windowStartDay > end) return emptyList()
                for (day in windowStartDay..end) {
                    val offset = (day - spec.startEpochDay).coerceAtLeast(0L)
                    val steps = (offset / everyDays).toInt()
                    val dose = if (step > 0.0) {
                        (startDose - steps * step).coerceAtLeast(minDose)
                    } else startDose
                    if (dose <= 0.0) continue
                    for (time in times) addAt(day, time, dose)
                }
            }

            ScheduleType.EVERY_X_HOURS -> {
                val intervalMinutes = spec.intervalHours.coerceAtLeast(1) * 60
                val stepMillis = intervalMinutes * 60_000L
                val anchorMinute = times.first()
                val anchor = millisAt(spec.startEpochDay, anchorMinute, zone)
                val windowStart = LocalDate.ofEpochDay(windowStartDay).atStartOfDay(zone).toInstant().toEpochMilli()
                val windowEnd = LocalDate.ofEpochDay(windowEndDay).plusDays(1)
                    .atStartOfDay(zone).toInstant().toEpochMilli() - 1L
                var current = if (anchor >= windowStart) {
                    anchor
                } else {
                    anchor + ceilDiv(windowStart - anchor, stepMillis) * stepMillis
                }
                while (current <= windowEnd) {
                    val zdt = Instant.ofEpochMilli(current).atZone(zone)
                    val day = zdt.toLocalDate().toEpochDay()
                    val minute = zdt.hour * 60 + zdt.minute
                    addAt(day, minute, defaultDoseAmount)
                    current += stepMillis
                }
            }

            ScheduleType.AS_NEEDED -> Unit
        }

        result.sortBy { it.scheduledAt }
        return result
    }

    fun millisAt(epochDay: Long, minuteOfDay: Int, zone: ZoneId): Long {
        val date = LocalDate.ofEpochDay(epochDay)
        return date.atTime(minuteOfDay / 60, minuteOfDay % 60)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
    }

    fun timesText(times: List<Int>): String =
        times.distinct().sorted().joinToString(", ") { formatTime(it) }

    /** High-level schedule name used on cards and summaries. */
    fun describe(spec: ScheduleSpec): String = when (spec.type) {
        ScheduleType.DAILY -> "Every day"
        ScheduleType.SELECTED_WEEKDAYS -> when (spec.weekdaysMask and 0b1111111) {
            WEEKDAY_MASK_EVERY_DAY -> "Every day"
            WEEKDAY_MASK_MON_FRI -> "Weekdays"
            WEEKDAY_MASK_WEEKEND -> "Weekends"
            else -> weekdaysText(spec.weekdaysMask)
        }
        ScheduleType.EVERY_X_HOURS -> "Every ${spec.intervalHours.coerceAtLeast(1)} hours"
        ScheduleType.EVERY_X_DAYS -> "Every ${spec.intervalDays.coerceAtLeast(1)} days"
        ScheduleType.CYCLES -> "${spec.cycleOnDays.coerceAtLeast(0)} days on, ${spec.cycleOffDays.coerceAtLeast(0)} days off"
        ScheduleType.TAPER -> "Tapering schedule"
        ScheduleType.AS_NEEDED -> "As needed"
    }

    /** Complete schedule summary, e.g. "Every day · 8:00 AM, 1:00 PM". */
    fun detail(spec: ScheduleSpec): String = when (spec.type) {
        ScheduleType.AS_NEEDED -> "As needed · no recurring reminders"
        ScheduleType.EVERY_X_HOURS -> "${describe(spec)} · starting ${formatTime(spec.timesMinutes.firstOrNull() ?: 480)}"
        else -> "${describe(spec)} · ${timesText(spec.timesMinutes)}"
    }

    private fun ceilDiv(a: Long, b: Long): Long = when {
        a <= 0L -> 0L
        else -> (a + b - 1L) / b
    }
}
