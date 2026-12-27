package com.pillbox.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.pillbox.app.data.local.DoseEventEntity
import com.pillbox.app.domain.AdherenceCalculator
import com.pillbox.app.domain.model.AdherenceSummary
import com.pillbox.app.domain.model.DayAdherence
import com.pillbox.app.domain.model.DoseEventType
import com.pillbox.app.domain.model.DoseStatus
import com.pillbox.app.domain.model.formatNumber
import com.pillbox.app.domain.model.pluralizeUnit
import com.pillbox.app.ui.components.CircularProgress
import com.pillbox.app.ui.components.EmptyState
import com.pillbox.app.ui.components.LabeledField
import com.pillbox.app.ui.components.OptionRow
import com.pillbox.app.ui.components.PillTag
import com.pillbox.app.ui.components.PillboxCard
import com.pillbox.app.ui.components.PillboxDialog
import com.pillbox.app.ui.components.PillboxTopBar
import com.pillbox.app.ui.components.PrimaryButton
import com.pillbox.app.ui.components.SegmentedToggle
import com.pillbox.app.ui.components.SoftButton
import com.pillbox.app.ui.theme.PillboxDesign
import com.pillbox.app.ui.theme.PillboxShapes
import com.pillbox.app.ui.theme.SystemBarsIcons
import com.pillbox.app.ui.viewmodel.HistoryTab
import com.pillbox.app.ui.viewmodel.HistoryUiState
import com.pillbox.app.ui.viewmodel.HistoryViewModel
import com.pillbox.app.util.formatDateShort
import com.pillbox.app.util.formatDateTime
import com.pillbox.app.util.formatMonthYear
import com.pillbox.app.util.formatTime
import java.time.LocalDate
import java.time.YearMonth

/**
 * History with three views required by the blueprint:
 * Calendar (monthly overview + daily cues + monthly summary), Timeline (event audit trail with
 * corrections) and Summary (7/30/90-day adherence with formula explanation and PDF report entry).
 */
@Composable
fun HistoryScreen(
    onBack: () -> Unit,
    onOpenReport: (Int) -> Unit,
    viewModel: HistoryViewModel = hiltViewModel()
) {
    val colors = PillboxDesign.colors
    val state by viewModel.uiState.collectAsState()
    SystemBarsIcons(darkIcons = !colors.isDark)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .statusBarsPadding()
    ) {
        PillboxTopBar(title = "History", onBack = onBack)
        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            if (!state.demoMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "For ${state.profile?.displayName ?: "this profile"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                }
            }
            val visibleTabs = if (state.demoMode) {
                listOf(HistoryTab.CALENDAR, HistoryTab.SUMMARY)
            } else HistoryTab.entries.toList()
            val selectedTabIndex = when {
                !state.demoMode -> state.tab.ordinal
                state.tab == HistoryTab.SUMMARY -> 1
                else -> 0
            }
            SegmentedToggle(
                options = visibleTabs.map { it.label },
                selectedIndex = selectedTabIndex,
                onSelect = { viewModel.selectTab(visibleTabs[it]) }
            )
            Spacer(Modifier.height(12.dp))
        }

        when (state.tab) {
            HistoryTab.CALENDAR -> CalendarTab(state = state, viewModel = viewModel)
            HistoryTab.TIMELINE -> TimelineTab(state = state, viewModel = viewModel)
            HistoryTab.SUMMARY -> SummaryTab(state = state, viewModel = viewModel, onOpenReport = onOpenReport)
        }
    }
}

// -------------------------------------------------------------------------------------------------
// Calendar
// -------------------------------------------------------------------------------------------------

@Composable
private fun CalendarTab(state: HistoryUiState, viewModel: HistoryViewModel) {
    val colors = PillboxDesign.colors
    val perDay: Map<Long, DayAdherence> = remember(state.monthDoses) { AdherenceCalculator.perDay(state.monthDoses) }
    val month = state.displayedMonth
    val firstOfMonth = month.atDay(1)
    val leading = firstOfMonth.dayOfWeek.value - 1 // Monday = 0
    val daysInMonth = month.lengthOfMonth()
    val gridRows = (leading + daysInMonth + 6) / 7
    val currentMonth = YearMonth.from(state.today)
    val weekdayLabels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    // In the demo layout the inline daily-summary line is hidden for reference parity; tapping a
    // date opens the same day overview in a compact dialog instead so the calendar stays usable.
    var detailDay by remember { mutableStateOf<LocalDate?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "calendar_card") {
            PillboxCard(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = viewModel::previousMonth) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous month", tint = colors.textSecondary)
                    }
                    Text(
                        text = formatMonthYear(month),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
                        color = colors.textPrimary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = viewModel::nextMonth) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Next month", tint = colors.textSecondary)
                    }
                }
                Spacer(Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    weekdayLabels.forEach { label ->
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                            color = colors.textTertiary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                for (row in 0 until gridRows) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (col in 0 until 7) {
                            val cellIndex = row * 7 + col
                            val dayNumber = cellIndex - leading + 1
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (dayNumber in 1..daysInMonth) {
                                    val date = month.atDay(dayNumber)
                                    val isToday = date == state.today
                                    val selected = date == state.selectedDay
                                    val adherence = perDay[date.toEpochDay()]
                                    val (bg, fg) = calendarColors(date, state.today, adherence)
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(PillboxShapes.calendarDay)
                                            .background(bg)
                                            .then(
                                                if (selected && !isToday) Modifier.border(1.5.dp, colors.primary, PillboxShapes.calendarDay)
                                                else Modifier
                                            )
                                            .clickable(role = Role.Button) {
                                                viewModel.selectDay(date)
                                                if (state.demoMode) detailDay = date
                                            }
                                            .semantics {
                                                this.selected = selected
                                                val statusText = when {
                                                    adherence == null || !adherence.hasDoses -> "no doses recorded"
                                                    adherence.hasMissedOrSkipped -> "${adherence.summary.notTaken} not taken"
                                                    adherence.hasPending -> "${adherence.summary.pending} pending"
                                                    else -> "${adherence.summary.takenTotal} taken"
                                                }
                                                contentDescription = "${formatDateShort(date)}: $statusText"
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = dayNumber.toString(),
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 12.5.sp
                                            ),
                                            color = fg
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                if (!state.demoMode) {
                    Spacer(Modifier.height(4.dp))
                    HorizontalDivider(color = colors.divider)
                    Spacer(Modifier.height(8.dp))
                    val selectedDay = state.selectedDay
                    val selectedSummary = state.selectedDaySummary
                    if (selectedDay != null && selectedSummary != null) {
                        Text(
                            text = "${formatDateShort(selectedDay)} · ${daySummaryText(selectedSummary)}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium, fontSize = 12.sp),
                            color = if (selectedSummary.notTaken > 0) colors.warningText else colors.textSecondary,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                    } else {
                        Text(
                            "Tap a date to see its daily overview.",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                            color = colors.textTertiary,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                    }
                }
                if (month != currentMonth) {
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .padding(horizontal = 6.dp)
                            .clip(PillboxShapes.pill)
                            .background(colors.surfaceMint)
                            .clickable(role = Role.Button, onClick = viewModel::showToday)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            "Back to this month",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.primary
                        )
                    }
                }
            }
        }

        if (!state.demoMode) {
            item(key = "calendar_legend") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LegendDot(color = colors.surfaceMintStrong, label = "Taken")
                    LegendDot(color = colors.surfaceAlt, label = "Missed / skipped", outline = colors.outline)
                    LegendDot(color = colors.primary, label = "Today")
                }
            }
        }

        item(key = "month_summary") {
            val summary = state.monthSummary
            val fraction = summary.adherenceFraction
            val percent = summary.adherencePercent
            PillboxCard(contentPadding = PaddingValues(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgress(progress = fraction, size = 84.dp, strokeWidth = 9.dp) {
                        Text(
                            text = percent?.let { "$it%" } ?: "—",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = 20.sp),
                            color = colors.textPrimary
                        )
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = if (month == currentMonth) "This Month" else formatMonthYear(month),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = 18.sp),
                            color = colors.textPrimary
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = if (summary.resolved == 0) {
                                "No resolved doses yet"
                            } else {
                                "${summary.takenTotal} taken · ${summary.notTaken} missed"
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                            color = colors.textSecondary
                        )
                        if (summary.pending > 0 && !state.demoMode) {
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = "${summary.pending} still pending — not counted yet",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textTertiary
                            )
                        }
                        if (summary.resolved == 0) {
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = "Adherence appears after a scheduled dose is resolved.",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textTertiary
                            )
                        }
                    }
                }
            }
        }
    }

    val openDay = detailDay
    if (state.demoMode && openDay != null) {
        val dayDoses = state.monthDoses
            .filter { it.scheduledEpochDay == openDay.toEpochDay() && !it.occurrenceKey.startsWith("prn:") }
            .sortedBy { it.scheduledMinute }
        val daySummary = AdherenceCalculator.summarize(dayDoses)
        PillboxDialog(
            title = formatDateShort(openDay),
            message = if (dayDoses.isEmpty()) "No doses recorded for this day." else daySummaryText(daySummary),
            confirmLabel = "Close",
            showDismiss = false,
            onConfirm = { detailDay = null },
            onDismiss = { detailDay = null },
            content = {
                dayDoses.forEach { dose ->
                    val name = listOf(dose.medicationName, dose.strengthLabel).filter { it.isNotBlank() }.joinToString(" ")
                    Text(
                        text = "${formatTime(dose.scheduledMinute)} · $name — ${dose.status.label}",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                        color = colors.textPrimary
                    )
                }
            }
        )
    }
}

@Composable
private fun calendarColors(date: LocalDate, today: LocalDate, adherence: DayAdherence?): Pair<Color, Color> {
    val colors = PillboxDesign.colors
    return when {
        date == today -> colors.primary to colors.onPrimary
        date.isAfter(today) -> Color.Transparent to colors.textTertiary
        adherence == null || !adherence.hasDoses -> Color.Transparent to colors.textSecondary
        adherence.hasMissedOrSkipped -> colors.surfaceAlt to colors.textSecondary
        adherence.summary.takenTotal > 0 && !adherence.hasPending -> colors.surfaceMintStrong to colors.textPrimary
        adherence.summary.takenTotal > 0 && adherence.hasPending -> colors.surfaceMint to colors.textPrimary
        else -> colors.surfaceAlt to colors.textSecondary
    }
}

@Composable
private fun LegendDot(color: Color, label: String, outline: Color = Color.Transparent) {
    val colors = PillboxDesign.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(color)
                .then(if (outline != Color.Transparent) Modifier.border(1.dp, outline, CircleShape) else Modifier)
        )
        Spacer(Modifier.width(5.dp))
        Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp), color = colors.textSecondary)
    }
}

// -------------------------------------------------------------------------------------------------
// Timeline
// -------------------------------------------------------------------------------------------------

@Composable
private fun TimelineTab(state: HistoryUiState, viewModel: HistoryViewModel) {
    val colors = PillboxDesign.colors
    var correctionTarget by remember { mutableStateOf<DoseEventEntity?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "timeline_period") {
            Column {
                PeriodChips(selectedDays = state.periodDays, onSelect = viewModel::selectPeriod)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Every recorded event for the selected period, newest first — including snoozes, skipped doses and corrections.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
                    color = colors.textSecondary
                )
            }
        }
        if (state.periodEvents.isEmpty()) {
            item(key = "timeline_empty") {
                PillboxCard(contentPadding = PaddingValues(4.dp)) {
                    EmptyState(
                        icon = Icons.Rounded.History,
                        title = "No events yet",
                        message = "Doses you take, skip or snooze, and corrections you make, will appear here with their exact timestamps."
                    )
                }
            }
        } else {
            items(state.periodEvents, key = { it.id }) { event ->
                EventCard(event = event, onCorrect = { correctionTarget = event })
            }
        }
    }

    val target = correctionTarget
    if (target != null) {
        CorrectionDialog(
            event = target,
            onDismiss = { correctionTarget = null },
            onConfirm = { status, reason ->
                correctionTarget = null
                viewModel.correctOccurrence(target.occurrenceKey, status, reason)
            }
        )
    }
}

@Composable
private fun EventCard(event: DoseEventEntity, onCorrect: () -> Unit) {
    val colors = PillboxDesign.colors
    val (icon, tint, bg) = eventVisual(event.type)
    val correctable = event.type == DoseEventType.TAKEN || event.type == DoseEventType.SKIPPED || event.type == DoseEventType.MISSED || event.type == DoseEventType.CORRECTED
    PillboxCard(
        shape = PillboxShapes.optionCard,
        contentPadding = PaddingValues(12.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(PillboxShapes.iconBox)
                    .background(bg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "${event.medicationName} · ${event.type.label}",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
                    color = colors.textPrimary
                )
                Spacer(Modifier.height(1.dp))
                Text(
                    text = formatDateTime(event.timestamp),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
                val dose = event.doseAmount
                if (dose != null && !event.doseUnit.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "${formatNumber(dose)} ${pluralizeUnit(dose, event.doseUnit)}" +
                            (event.scheduledAt?.let { " · scheduled ${formatDateTime(it)}" } ?: ""),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                        color = colors.textSecondary
                    )
                }
                if (!event.note.isNullOrBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = event.note,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = colors.textSecondary
                    )
                }
                if (correctable) {
                    Spacer(Modifier.height(8.dp))
                    SoftButton(
                        text = "Correct",
                        onClick = onCorrect,
                        modifier = Modifier.width(96.dp),
                        containerColor = colors.surfaceAlt,
                        contentColor = colors.primary,
                        height = 38.dp
                    )
                }
            }
        }
    }
}

@Composable
private fun CorrectionDialog(
    event: DoseEventEntity,
    onDismiss: () -> Unit,
    onConfirm: (DoseStatus, String?) -> Unit
) {
    var status by remember { mutableStateOf(DoseStatus.TAKEN) }
    var reason by remember { mutableStateOf("") }
    PillboxDialog(
        title = "Correct dose record",
        message = "This updates the stored outcome for ${event.medicationName} and logs a correction event. Stock is adjusted automatically if the medicine was tracked.",
        confirmLabel = "Save correction",
        onConfirm = { onConfirm(status, reason.trim().takeIf { it.isNotEmpty() }) },
        onDismiss = onDismiss,
        content = {
            OptionRow("Taken", selected = status == DoseStatus.TAKEN, onClick = { status = DoseStatus.TAKEN })
            OptionRow("Skipped", selected = status == DoseStatus.SKIPPED, onClick = { status = DoseStatus.SKIPPED })
            OptionRow("Missed", selected = status == DoseStatus.MISSED, onClick = { status = DoseStatus.MISSED })
            Spacer(Modifier.height(6.dp))
            LabeledField(
                label = "Reason (optional)",
                value = reason,
                onValueChange = { reason = it.take(120) },
                placeholder = "e.g. confirmed with patient"
            )
        }
    )
}

// -------------------------------------------------------------------------------------------------
// Summary
// -------------------------------------------------------------------------------------------------

@Composable
private fun SummaryTab(
    state: HistoryUiState,
    viewModel: HistoryViewModel,
    onOpenReport: (Int) -> Unit
) {
    val colors = PillboxDesign.colors
    val summary = state.periodSummary
    val percent = summary.adherencePercent
    val periodLabel = when (state.periodDays) {
        7 -> "Last 7 days"
        90 -> "Last 90 days"
        else -> "Last 30 days"
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "summary_period") {
            PeriodChips(selectedDays = state.periodDays, onSelect = viewModel::selectPeriod)
        }

        item(key = "summary_stats") {
            PillboxCard(contentPadding = PaddingValues(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgress(progress = summary.adherenceFraction, size = 88.dp, strokeWidth = 9.dp) {
                        Text(
                            text = percent?.let { "$it%" } ?: "—",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = 21.sp),
                            color = colors.textPrimary
                        )
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = periodLabel,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = 18.sp),
                            color = colors.textPrimary
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (summary.resolved == 0) "No resolved doses in this period" else "${summary.takenTotal} taken ÷ ${summary.resolved} resolved doses",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                            color = colors.textSecondary
                        )
                        if (summary.pending > 0) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "${summary.pending} pending — not counted",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textTertiary
                            )
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = colors.divider)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SummaryStatTile("Taken on time", summary.takenOnTime, colors.primary, Modifier.weight(1f))
                    SummaryStatTile("Taken late", summary.takenLate, colors.warningText, Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SummaryStatTile("Skipped", summary.skipped, colors.textSecondary, Modifier.weight(1f))
                    SummaryStatTile("Missed", summary.missed, colors.error, Modifier.weight(1f))
                }
            }
        }

        item(key = "summary_formula") {
            PillboxCard(containerColor = colors.surfaceAlt, borderColor = colors.outline.copy(alpha = 0.4f)) {
                Text(
                    "How adherence is calculated",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textPrimary
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    "Adherence = (taken on time + taken late) ÷ (taken on time + taken late + skipped + missed).\n\nPending, snoozed and as-needed doses are not counted. A dose confirmed more than 60 minutes after its scheduled or snoozed time is recorded as taken late; a dose left unresolved past the overdue window is recorded as missed. Corrections update the stored outcome and leave an audit entry in Timeline and in reports.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 18.sp),
                    color = colors.textSecondary
                )
            }
        }

        item(key = "summary_pdf") {
            PillboxCard(contentPadding = PaddingValues(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(PillboxShapes.iconBox)
                            .background(colors.surfaceMint),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Description, contentDescription = null, tint = colors.primary, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Doctor-ready PDF report",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.textPrimary
                        )
                        Text(
                            "Preview first, then save a locally generated PDF with $periodLabel of events.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                PrimaryButton(
                    text = "Preview PDF report",
                    onClick = { onOpenReport(state.periodDays) },
                    leadingIcon = Icons.Rounded.Description
                )
            }
        }
    }
}

@Composable
private fun SummaryStatTile(label: String, count: Int, color: Color, modifier: Modifier = Modifier) {
    val colors = PillboxDesign.colors
    Column(
        modifier = modifier
            .clip(PillboxShapes.inner)
            .background(colors.surfaceAlt)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = 20.sp),
            color = color
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
            color = colors.textSecondary
        )
    }
}

@Composable
private fun PeriodChips(selectedDays: Int, onSelect: (Int) -> Unit) {
    val colors = PillboxDesign.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        listOf(7, 30, 90).forEach { days ->
            val selected = selectedDays == days
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(PillboxShapes.pill)
                    .clickable(role = Role.Tab) { onSelect(days) }
                    .semantics { this.selected = selected },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                        .clip(PillboxShapes.pill)
                        .background(if (selected) colors.surfaceMintStrong else colors.surfaceAlt),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$days days",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            fontSize = 12.5.sp
                        ),
                        color = if (selected) colors.primary else colors.textSecondary
                    )
                }
            }
        }
    }
}

// -------------------------------------------------------------------------------------------------
// Helpers
// -------------------------------------------------------------------------------------------------

@Composable
private fun eventVisual(type: DoseEventType): Triple<ImageVector, Color, Color> {
    val colors = PillboxDesign.colors
    return when (type) {
        DoseEventType.TAKEN, DoseEventType.PRN_LOGGED -> Triple(Icons.Rounded.Check, colors.primary, colors.surfaceMint)
        DoseEventType.SKIPPED -> Triple(Icons.Rounded.Close, colors.textSecondary, colors.surfaceAlt)
        DoseEventType.MISSED -> Triple(Icons.Rounded.Warning, colors.warningText, colors.warningContainer)
        DoseEventType.SNOOZED -> Triple(Icons.Rounded.Schedule, colors.info, colors.infoContainer)
        DoseEventType.CORRECTED -> Triple(Icons.Rounded.Edit, colors.info, colors.infoContainer)
    }
}

private fun daySummaryText(summary: AdherenceSummary): String {
    val parts = ArrayList<String>()
    if (summary.pending > 0) parts.add("${summary.pending} pending")
    if (summary.takenOnTime > 0) parts.add("${summary.takenOnTime} taken")
    if (summary.takenLate > 0) parts.add("${summary.takenLate} taken late")
    if (summary.skipped > 0) parts.add("${summary.skipped} skipped")
    if (summary.missed > 0) parts.add("${summary.missed} missed")
    return if (parts.isEmpty()) "No doses recorded" else parts.joinToString(" · ")
}
