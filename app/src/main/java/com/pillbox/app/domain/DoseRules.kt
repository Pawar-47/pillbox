package com.pillbox.app.domain

import com.pillbox.app.data.local.ScheduledDoseEntity
import com.pillbox.app.domain.model.AdherenceSummary
import com.pillbox.app.domain.model.DayAdherence
import com.pillbox.app.domain.model.DoseStatus

/** Central dose-state rules. Kept pure so every transition can be unit-tested. */
object DoseRules {
    const val ON_TIME_GRACE_MINUTES = 60

    fun effectiveDueMillis(scheduledAt: Long, status: DoseStatus, snoozeUntil: Long?): Long =
        if (status == DoseStatus.SNOOZED && snoozeUntil != null) snoozeUntil else scheduledAt

    fun takenStatusFor(now: Long, scheduledAt: Long, snoozeUntil: Long?, graceMinutes: Int = ON_TIME_GRACE_MINUTES): DoseStatus {
        val due = if (snoozeUntil != null) maxOf(scheduledAt, snoozeUntil) else scheduledAt
        val graceMillis = graceMinutes.coerceAtLeast(0) * 60_000L
        return if (now <= due + graceMillis) DoseStatus.TAKEN else DoseStatus.TAKEN_LATE
    }

    /** After this moment an unresolved dose is marked missed during reconciliation. */
    fun missedDeadlineMillis(scheduledAt: Long, snoozeUntil: Long?, missedAfterMinutes: Int): Long {
        val base = snoozeUntil ?: scheduledAt
        return base + missedAfterMinutes.coerceAtLeast(1) * 60_000L
    }

    fun isOverdue(dose: ScheduledDoseEntity, now: Long): Boolean {
        if (!dose.isUnresolved) return false
        val due = effectiveDueMillis(dose.scheduledAt, dose.status, dose.snoozeUntil)
        return now > due
    }

    fun isPendingForFuture(dose: ScheduledDoseEntity, now: Long): Boolean {
        if (!dose.isUnresolved) return false
        val due = effectiveDueMillis(dose.scheduledAt, dose.status, dose.snoozeUntil)
        return due > now
    }

    fun statusLabelForHistory(dose: ScheduledDoseEntity): String = when {
        dose.corrected -> "Corrected · ${dose.status.label}"
        else -> dose.status.label
    }
}

object AdherenceCalculator {

    /** As-needed (PRN) logs are kept in history but are not part of scheduled-dose adherence. */
    fun isAsNeeded(dose: ScheduledDoseEntity): Boolean = dose.occurrenceKey.startsWith("prn:")

    fun summarize(doses: List<ScheduledDoseEntity>): AdherenceSummary {
        var onTime = 0
        var late = 0
        var skipped = 0
        var missed = 0
        var pending = 0
        for (dose in doses) {
            if (isAsNeeded(dose)) continue
            when (dose.status) {
                DoseStatus.TAKEN -> onTime++
                DoseStatus.TAKEN_LATE -> late++
                DoseStatus.SKIPPED -> skipped++
                DoseStatus.MISSED -> missed++
                DoseStatus.PENDING, DoseStatus.SNOOZED -> pending++
            }
        }
        return AdherenceSummary(onTime, late, skipped, missed, pending)
    }

    fun perDay(doses: List<ScheduledDoseEntity>): Map<Long, DayAdherence> {
        val grouped = doses.filterNot { isAsNeeded(it) }.groupBy { it.scheduledEpochDay }
        return grouped.mapValues { (day, list) ->
            val summary = summarize(list)
            DayAdherence(
                epochDay = day,
                summary = summary,
                hasDoses = list.isNotEmpty(),
                hasPending = summary.pending > 0
            )
        }
    }
}
