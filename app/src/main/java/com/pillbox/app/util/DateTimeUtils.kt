package com.pillbox.app.util

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val LOCALE = Locale.US
private val SHORT_WEEKDAY = DateTimeFormatter.ofPattern("EEE", LOCALE)
private val MONTH_DAY = DateTimeFormatter.ofPattern("MMM d", LOCALE)
private val MONTH_YEAR = DateTimeFormatter.ofPattern("MMMM yyyy", LOCALE)
private val LONG_DATE = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", LOCALE)
private val SHORT_DATE = DateTimeFormatter.ofPattern("EEE, MMM d", LOCALE)
private val CLOCK_TIME = DateTimeFormatter.ofPattern("h:mm a", LOCALE)
private val DATE_TIME = DateTimeFormatter.ofPattern("MMM d, yyyy · h:mm a", LOCALE)

/** Formats minutes-from-midnight as 12-hour time, e.g. 780 -> "1:00 PM". */
fun formatTime(minutesOfDay: Int): String {
    val normalized = ((minutesOfDay % 1440) + 1440) % 1440
    val hour24 = normalized / 60
    val minute = normalized % 60
    val suffix = if (hour24 < 12) "AM" else "PM"
    val hour12 = when {
        hour24 % 12 == 0 -> 12
        else -> hour24 % 12
    }
    return String.format(LOCALE, "%d:%02d %s", hour12, minute, suffix)
}

fun formatTimeWithZone(epochMillis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
    Instant.ofEpochMilli(epochMillis).atZone(zone).format(CLOCK_TIME)

fun formatDateTime(epochMillis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
    Instant.ofEpochMilli(epochMillis).atZone(zone).format(DATE_TIME)

fun formatDateLong(date: LocalDate): String = date.format(LONG_DATE)

fun formatDateShort(date: LocalDate): String = date.format(SHORT_DATE)

fun formatMonthYear(month: java.time.YearMonth): String = month.format(MONTH_YEAR)

fun formatDateHeader(date: LocalDate, today: LocalDate): String = when (date) {
    today -> "Today, ${date.format(DateTimeFormatter.ofPattern("EEE, MMM d", LOCALE))}"
    today.minusDays(1) -> "Yesterday, ${date.format(DateTimeFormatter.ofPattern("EEE, MMM d", LOCALE))}"
    today.plusDays(1) -> "Tomorrow, ${date.format(DateTimeFormatter.ofPattern("EEE, MMM d", LOCALE))}"
    else -> date.format(LONG_DATE)
}

fun formatTimeHeader(date: LocalDate, today: LocalDate): String = when (date) {
    today -> "Today, ${date.format(DateTimeFormatter.ofPattern("EEE, MMM d", LOCALE))}"
    else -> date.format(LONG_DATE)
}

fun epochDayToDate(epochDay: Long): LocalDate = LocalDate.ofEpochDay(epochDay)

fun dateToEpochDay(date: LocalDate): Long = date.toEpochDay()

/** Monday = 0 ... Sunday = 6, matching the weekday bit mask. */
fun dayOfWeekIndex(date: LocalDate): Int = date.dayOfWeek.value - 1

fun isWeekdaySelected(mask: Int, date: LocalDate): Boolean =
    (mask and (1 shl dayOfWeekIndex(date))) != 0

fun weekdayLetter(index: Int): String = listOf("M", "T", "W", "T", "F", "S", "S")[index.coerceIn(0, 6)]

fun weekdayOptions(): List<Pair<Int, String>> =
    listOf(0 to "Mon", 1 to "Tue", 2 to "Wed", 3 to "Thu", 4 to "Fri", 5 to "Sat", 6 to "Sun")

fun weekdaysText(mask: Int): String {
    val days = (0..6).filter { (mask and (1 shl it)) != 0 }.map { weekdayOptions()[it].second }
    return if (days.isEmpty()) "No days selected" else days.joinToString(", ")
}

fun shortWeekdayLabel(date: LocalDate): String = date.format(SHORT_WEEKDAY)

fun shortMonthDay(date: LocalDate): String = date.format(MONTH_DAY)

fun startOfDayMillis(date: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Long =
    date.atStartOfDay(zone).toInstant().toEpochMilli()

fun endOfDayMillis(date: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Long =
    date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1

val WEEKDAY_MASK_MON_FRI = 0b0011111
val WEEKDAY_MASK_WEEKEND = 0b1100000
val WEEKDAY_MASK_EVERY_DAY = 0b1111111

fun isWeekend(date: LocalDate): Boolean =
    date.dayOfWeek == DayOfWeek.SATURDAY || date.dayOfWeek == DayOfWeek.SUNDAY
