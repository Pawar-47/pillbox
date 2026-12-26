package com.pillbox.app.ui.viewmodel

import com.pillbox.app.domain.model.ScheduleSpec
import com.pillbox.app.domain.model.ScheduleType
import com.pillbox.app.domain.model.formatNumber
import com.pillbox.app.util.WEEKDAY_MASK_MON_FRI
import java.time.LocalDate

/** Editable form state for a medication schedule. Shared by the Add/Edit wizard and Schedule screen. */
data class ScheduleFormState(
    val type: ScheduleType = ScheduleType.DAILY,
    val times: List<Int> = listOf(8 * 60, 13 * 60),
    val weekdaysMask: Int = WEEKDAY_MASK_MON_FRI,
    val intervalHours: String = "8",
    val intervalDays: String = "2",
    val cycleOnDays: String = "5",
    val cycleOffDays: String = "2",
    val taperStartDose: String = "",
    val taperStepDose: String = "0.25",
    val taperEveryDays: String = "7",
    val taperMinDose: String = "0",
    val startDate: LocalDate = LocalDate.now(),
    val ongoing: Boolean = true,
    val endDate: LocalDate = LocalDate.now().plusDays(30)
) {
    val usesTimes: Boolean
        get() = type != ScheduleType.EVERY_X_HOURS && type != ScheduleType.AS_NEEDED
    val usesMultipleTimes: Boolean
        get() = usesTimes
}

data class ScheduleBuildResult(val spec: ScheduleSpec? = null, val error: String? = null)

fun ScheduleSpec.toFormState(): ScheduleFormState {
    val start = LocalDate.ofEpochDay(startEpochDay)
    return ScheduleFormState(
        type = type,
        times = timesMinutes.distinct().sorted().ifEmpty { listOf(480) },
        weekdaysMask = weekdaysMask and 0b1111111,
        intervalHours = intervalHours.coerceAtLeast(1).toString(),
        intervalDays = intervalDays.coerceAtLeast(1).toString(),
        cycleOnDays = cycleOnDays.coerceAtLeast(0).toString(),
        cycleOffDays = cycleOffDays.coerceAtLeast(0).toString(),
        taperStartDose = if (taperStartDose > 0.0) formatNumber(taperStartDose) else "",
        taperStepDose = formatNumber(taperStepDose.coerceAtLeast(0.0)),
        taperEveryDays = taperEveryDays.coerceAtLeast(1).toString(),
        taperMinDose = formatNumber(taperMinDose.coerceAtLeast(0.0)),
        startDate = start,
        ongoing = endEpochDay == null,
        endDate = endEpochDay?.let { LocalDate.ofEpochDay(it) } ?: start.plusDays(30)
    )
}

fun buildScheduleSpec(form: ScheduleFormState): ScheduleBuildResult {
    val start = form.startDate.toEpochDay()
    if (form.type == ScheduleType.AS_NEEDED) {
        return ScheduleBuildResult(
            ScheduleSpec(
                type = ScheduleType.AS_NEEDED,
                timesMinutes = form.times.ifEmpty { listOf(480) },
                startEpochDay = start,
                endEpochDay = null
            )
        )
    }
    val end: Long?
    if (form.ongoing) {
        end = null
    } else {
        val endDay = form.endDate.toEpochDay()
        if (endDay < start) return ScheduleBuildResult(error = "End date must be on or after the start date.")
        end = endDay
    }
    val times = form.times.distinct().sorted().ifEmpty { listOf(480) }
    return when (form.type) {
        ScheduleType.DAILY -> ScheduleBuildResult(
            ScheduleSpec(
                type = ScheduleType.DAILY,
                timesMinutes = times,
                startEpochDay = start,
                endEpochDay = end
            )
        )
        ScheduleType.SELECTED_WEEKDAYS -> {
            val mask = form.weekdaysMask and 0b1111111
            if (mask == 0) ScheduleBuildResult(error = "Select at least one weekday.")
            else ScheduleBuildResult(
                ScheduleSpec(
                    type = ScheduleType.SELECTED_WEEKDAYS,
                    timesMinutes = times,
                    weekdaysMask = mask,
                    startEpochDay = start,
                    endEpochDay = end
                )
            )
        }
        ScheduleType.EVERY_X_HOURS -> {
            val hours = form.intervalHours.trim().toIntOrNull()
            if (hours == null || hours !in 1..168) {
                ScheduleBuildResult(error = "Enter how many hours between doses (1–168).")
            } else {
                ScheduleBuildResult(
                    ScheduleSpec(
                        type = ScheduleType.EVERY_X_HOURS,
                        timesMinutes = listOf(times.first()),
                        intervalHours = hours,
                        startEpochDay = start,
                        endEpochDay = end
                    )
                )
            }
        }
        ScheduleType.EVERY_X_DAYS -> {
            val days = form.intervalDays.trim().toIntOrNull()
            if (days == null || days !in 1..365) {
                ScheduleBuildResult(error = "Enter how many days between doses (1–365).")
            } else {
                ScheduleBuildResult(
                    ScheduleSpec(
                        type = ScheduleType.EVERY_X_DAYS,
                        timesMinutes = times,
                        intervalDays = days,
                        startEpochDay = start,
                        endEpochDay = end
                    )
                )
            }
        }
        ScheduleType.CYCLES -> {
            val on = form.cycleOnDays.trim().toIntOrNull()
            val off = form.cycleOffDays.trim().toIntOrNull()
            if (on == null || on !in 1..365) {
                ScheduleBuildResult(error = "Enter between 1 and 365 days on treatment.")
            } else if (off == null || off !in 0..365) {
                ScheduleBuildResult(error = "Enter between 0 and 365 days off treatment.")
            } else if (on + off > 730) {
                ScheduleBuildResult(error = "Keep the full cycle to 730 days or fewer.")
            } else {
                ScheduleBuildResult(
                    ScheduleSpec(
                        type = ScheduleType.CYCLES,
                        timesMinutes = times,
                        cycleOnDays = on,
                        cycleOffDays = off,
                        startEpochDay = start,
                        endEpochDay = end
                    )
                )
            }
        }
        ScheduleType.TAPER -> {
            if (end == null) {
                ScheduleBuildResult(error = "Choose an end date for the tapering schedule.")
            } else {
                val startDose = form.taperStartDose.trim().toDoubleOrNull()
                val step = form.taperStepDose.trim().toDoubleOrNull()
                val every = form.taperEveryDays.trim().toIntOrNull()
                val minDose = form.taperMinDose.trim().toDoubleOrNull() ?: 0.0
                when {
                    startDose == null || startDose <= 0.0 -> ScheduleBuildResult(error = "Enter a starting dose greater than zero.")
                    step == null || step < 0.0 -> ScheduleBuildResult(error = "Enter a valid reduction amount (0 or more).")
                    every == null || every !in 1..365 -> ScheduleBuildResult(error = "Enter how often the dose reduces (1–365 days).")
                    minDose < 0.0 -> ScheduleBuildResult(error = "The lowest dose cannot be negative.")
                    minDose > startDose -> ScheduleBuildResult(error = "The lowest dose cannot be greater than the starting dose.")
                    else -> ScheduleBuildResult(
                        ScheduleSpec(
                            type = ScheduleType.TAPER,
                            timesMinutes = times,
                            taperStartDose = startDose,
                            taperStepDose = step,
                            taperEveryDays = every,
                            taperMinDose = minDose,
                            startEpochDay = start,
                            endEpochDay = end
                        )
                    )
                }
            }
        }
        ScheduleType.AS_NEEDED -> ScheduleBuildResult(error = "Unreachable")
    }
}
