package com.pillbox.app.util

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Single source of time for the whole app.
 *
 * In the optional demo environment the clock is pinned to Tuesday, 29 December 2026, 12:30 PM
 * so the clearly-labelled sample data always reproduces the intended demonstration state.
 * In normal use the real device clock and time zone are used.
 */
@Singleton
class AppClock @Inject constructor() {
    @Volatile
    var demoMode: Boolean = false

    fun zone(): ZoneId = ZoneId.systemDefault()

    fun nowMillis(): Long =
        if (demoMode) demoInstant().toEpochMilli() else System.currentTimeMillis()

    fun now(): Instant = Instant.ofEpochMilli(nowMillis())

    fun today(): LocalDate = now().atZone(zone()).toLocalDate()

    fun todayEpochDay(): Long = today().toEpochDay()

    /** Date used by the optional demo environment (Tuesday, 29 December 2026). */
    fun todayEpochDayFor(demo: Boolean): Long =
        if (demo) DEMO_DATE.toEpochDay() else LocalDate.now().toEpochDay()

    private fun demoInstant(): Instant =
        DEMO_DATE.atTime(12, 30).atZone(zone()).toInstant()

    companion object {
        val DEMO_DATE: LocalDate = LocalDate.of(2026, 12, 29)
    }
}
