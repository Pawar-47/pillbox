package com.pillbox.app.domain

import com.pillbox.app.domain.model.ScheduleSpec
import com.pillbox.app.domain.model.ScheduleType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Estimates remaining days from future scheduled doses, not from a once-daily assumption. */
object InventoryEstimator {
    private const val MAX_HORIZON_DAYS = 370L

    /**
     * Returns days from today until the current balance is used up, or null when the balance
     * is not tracked, the medicine is as-needed, or stock lasts beyond one year / the treatment end.
     */
    fun estimateDaysRemaining(
        spec: ScheduleSpec,
        doseAmount: Double,
        quantity: Double,
        nowMillis: Long,
        zone: ZoneId
    ): Int? {
        if (spec.type == ScheduleType.AS_NEEDED) return null
        if (doseAmount <= 0.0) return null
        if (quantity <= 0.0) return 0
        val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        val fromDay = today.toEpochDay()
        val toDay = fromDay + MAX_HORIZON_DAYS
        val planned = ScheduleEngine.generate(spec, doseAmount, fromDay, toDay, zone)
            .filter { it.scheduledAt >= nowMillis }
        if (planned.isEmpty()) return null
        var remaining = quantity
        for (dose in planned) {
            remaining -= dose.doseAmount
            if (remaining <= 1e-9) {
                val depletionDate = LocalDate.ofEpochDay(dose.epochDay)
                return ChronoUnit.DAYS.between(today, depletionDate).toInt().coerceAtLeast(0)
            }
        }
        return null
    }

    fun daysText(days: Int?, tracked: Boolean, asNeeded: Boolean): String = when {
        !tracked -> "Not tracked"
        asNeeded -> "As needed"
        days == null -> "365+ days"
        days <= 0 -> "Runs out today"
        days == 1 -> "~1 day"
        else -> "~$days days"
    }

    fun daysCompact(days: Int?, tracked: Boolean, asNeeded: Boolean): String = when {
        !tracked -> "not tracked"
        asNeeded -> "as needed"
        days == null -> "365+ days"
        days <= 0 -> "runs out today"
        else -> "~$days days"
    }
}
