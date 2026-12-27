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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.pillbox.app.data.local.ScheduledDoseEntity
import com.pillbox.app.domain.model.DoseStatus
import com.pillbox.app.domain.model.formatQuantityWithUnit
import com.pillbox.app.ui.components.Avatar
import com.pillbox.app.ui.components.CircularProgress
import com.pillbox.app.ui.components.EmptyState
import com.pillbox.app.ui.components.IconActionButton
import com.pillbox.app.ui.components.LabeledField
import com.pillbox.app.ui.components.MedicineGlyph
import com.pillbox.app.ui.components.PillTag
import com.pillbox.app.ui.components.PillboxCard
import com.pillbox.app.ui.components.PillboxDialog
import com.pillbox.app.ui.components.SectionTitle
import com.pillbox.app.ui.components.SoftButton
import com.pillbox.app.ui.theme.PillboxDesign
import com.pillbox.app.ui.theme.PillboxShapes
import com.pillbox.app.ui.theme.SystemBarsIcons
import com.pillbox.app.ui.viewmodel.AppViewModel
import com.pillbox.app.ui.viewmodel.TodayDoseGroup
import com.pillbox.app.ui.viewmodel.TodayUiState
import com.pillbox.app.ui.viewmodel.TodayViewModel
import com.pillbox.app.util.formatDateHeader
import com.pillbox.app.util.formatDateShort
import com.pillbox.app.util.formatTime
import com.pillbox.app.util.formatTimeWithZone
import com.pillbox.app.util.shortWeekdayLabel
import java.time.LocalDate

/**
 * Today dashboard. The visual hierarchy follows the mock-up (profile chip, date, progress ring,
 * next-dose card, schedule rows) while adding the weekly date strip, overdue section, real
 * Taken/Snooze/Skip actions and low-stock cues required by the product blueprint.
 */
@Composable
fun TodayScreen(
    appViewModel: AppViewModel,
    onOpenReminder: (String) -> Unit,
    onOpenFamily: () -> Unit,
    onOpenInventory: () -> Unit,
    onOpenReminderHealth: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAddMedication: () -> Unit,
    viewModel: TodayViewModel = hiltViewModel()
) {
    val colors = PillboxDesign.colors
    val state by viewModel.uiState.collectAsState()
    val systemStatus by appViewModel.systemStatus.collectAsState()
    val reminderConfig by appViewModel.reminderConfig.collectAsState()
    val haptics = LocalHapticFeedback.current
    var topMenuOpen by remember { mutableStateOf(false) }
    var snoozeTarget by remember { mutableStateOf<ScheduledDoseEntity?>(null) }
    var skipTarget by remember { mutableStateOf<ScheduledDoseEntity?>(null) }
    var skipReason by remember { mutableStateOf("") }
    SystemBarsIcons(darkIcons = !colors.isDark)

    // A missing exact-alarm grant still delivers reminders (inexact fallback), so it turns the
    // health dot amber but does not keep a banner on Today. Blocked notifications or reminders
    // switched off do warrant the visible banner.
    val criticalHealthy = state.demoMode || (
        reminderConfig.remindersEnabled && systemStatus.notificationsEnabled && systemStatus.channelEnabled
        )
    val healthy = criticalHealthy && (state.demoMode || systemStatus.exactAlarmAllowed)
    val healthColor = when {
        state.demoMode -> colors.primary
        healthy -> colors.primary
        else -> colors.warning
    }
    val d3PreviewDose = state.dayDoses.firstOrNull { it.medicationName.contains("Vitamin D3", ignoreCase = true) }
    // The sample Hadi profile reproduces the reference Today layout (no extra week strip or
    // health icon; compact two-row schedule). Real profiles keep the full blueprint dashboard.
    val compactDemo = state.demoMode && state.profile?.avatarKey == "hadi"

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 2.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // ---------------------------------------------------------------------------------------
        // Header
        // ---------------------------------------------------------------------------------------
        item(key = "top_bar") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Pillbox",
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp
                    ),
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                if (!state.demoMode) {
                    Box {
                        IconActionButton(
                            icon = if (healthy) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsNone,
                            contentDescription = "Reminder health",
                            onClick = onOpenReminderHealth,
                            tint = colors.textPrimary
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 8.dp, end = 8.dp)
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(healthColor)
                                .border(1.5.dp, colors.bg, CircleShape)
                        )
                    }
                }
                Box {
                    IconActionButton(
                        icon = Icons.Rounded.MoreVert,
                        contentDescription = "More options",
                        onClick = { topMenuOpen = true },
                        tint = colors.textPrimary
                    )
                    DropdownMenu(expanded = topMenuOpen, onDismissRequest = { topMenuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Family profiles") },
                            leadingIcon = { Icon(Icons.Rounded.Group, contentDescription = null) },
                            onClick = { topMenuOpen = false; onOpenFamily() }
                        )
                        DropdownMenuItem(
                            text = { Text("Inventory & refills") },
                            leadingIcon = { Icon(Icons.Rounded.Inventory2, contentDescription = null) },
                            onClick = { topMenuOpen = false; onOpenInventory() }
                        )
                        DropdownMenuItem(
                            text = { Text("Reminder health") },
                            leadingIcon = { Icon(Icons.Rounded.NotificationsActive, contentDescription = null) },
                            onClick = { topMenuOpen = false; onOpenReminderHealth() }
                        )
                        if (state.demoMode && d3PreviewDose != null) {
                            DropdownMenuItem(
                                text = { Text("Preview Vitamin D3 reminder") },
                                leadingIcon = { Icon(Icons.Rounded.Schedule, contentDescription = null) },
                                onClick = { topMenuOpen = false; onOpenReminder(d3PreviewDose.occurrenceKey) }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Settings") },
                            leadingIcon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                            onClick = { topMenuOpen = false; onOpenSettings() }
                        )
                    }
                }
            }
        }

        item(key = "profile_and_date") {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val profile = state.profile
                    Row(
                        modifier = Modifier
                            .clip(PillboxShapes.pill)
                            .background(colors.surface)
                            .border(1.dp, colors.outline, PillboxShapes.pill)
                            .clickable(role = Role.Button, onClick = onOpenFamily)
                            .padding(start = 5.dp, end = 11.dp, top = 5.dp, bottom = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Avatar(profile = profile, size = 30.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = profile?.name ?: "Profile",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.width(2.dp))
                        Icon(
                            Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Switch profile",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (compactDemo) "Today, Mon, Dec 29" else formatDateHeader(state.selectedDate, state.today),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 23.sp
                        ),
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    if (!state.selectedIsToday) {
                        Box(
                            modifier = Modifier
                                .clip(PillboxShapes.pill)
                                .background(colors.surfaceMint)
                                .clickable(role = Role.Button, onClick = viewModel::goToToday)
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text(
                                "Back to today",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.primary
                            )
                        }
                    }
                }
            }
        }

        // ---------------------------------------------------------------------------------------
        // Weekly date strip
        // ---------------------------------------------------------------------------------------
        if (!state.demoMode) {
            item(key = "week_strip") {
                if (state.weekDates.isNotEmpty()) {
                    WeekStrip(
                        weekDates = state.weekDates,
                        selectedDate = state.selectedDate,
                        today = state.today,
                        weekDoses = state.weekDoses,
                        onSelectDate = viewModel::selectDate,
                        onPreviousWeek = viewModel::previousWeek,
                        onNextWeek = viewModel::nextWeek
                    )
                }
            }
        }

        // Profile switching lock / loading
        if (state.loading) {
            item(key = "loading") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgress(progress = 0.35f, size = 56.dp, strokeWidth = 6.dp)
                }
            }
            return@LazyColumn
        }

        // ---------------------------------------------------------------------------------------
        // Daily overview
        // ---------------------------------------------------------------------------------------
        item(key = "progress") {
            val progress = if (state.totalCount > 0) state.takenCount.toFloat() / state.totalCount else 0f
            val percent = (progress * 100f).toInt()
            PillboxCard(contentPadding = PaddingValues(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgress(progress = progress, size = 84.dp, strokeWidth = 9.dp) {
                        Text(
                            text = "$percent%",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = 20.sp),
                            color = colors.textPrimary
                        )
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "${state.takenCount} taken",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = 18.sp),
                            color = colors.textPrimary
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = when {
                                state.totalCount == 0 -> "No doses scheduled"
                                state.remainingCount > 0 -> "${state.remainingCount} remaining"
                                state.takenCount == state.totalCount -> "All doses taken"
                                else -> "${state.notTakenCount} not taken"
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                            color = if (state.totalCount > 0 && state.remainingCount == 0 && state.takenCount < state.totalCount) {
                                colors.warningText
                            } else colors.textSecondary
                        )
                        if (state.overdue.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${state.overdue.size} overdue",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.warningText
                            )
                        } else if (state.totalCount > 0 && state.remainingCount == 0) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (state.takenCount == state.totalCount) {
                                    "Great job — today is complete"
                                } else {
                                    "Doses resolved — not all were taken"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (state.takenCount == state.totalCount) colors.primary else colors.warningText
                            )
                        }
                    }
                }
            }
        }

        // Real-mode reminder-health cue when Android permissions/access need attention.
        if (!state.loading && !state.demoMode && !criticalHealthy) {
            item(key = "health_banner") {
                val issue = when {
                    !reminderConfig.remindersEnabled -> "Medication reminders are turned off."
                    !systemStatus.notificationsEnabled || !systemStatus.channelEnabled -> "Notifications are turned off for Pillbox in Android settings."
                    !systemStatus.exactAlarmAllowed -> "Exact alarm access is off, so timing may be delayed while the phone is idle."
                    else -> "Open Reminder health to check reminder delivery."
                }
                PillboxCard(
                    shape = PillboxShapes.cardSmall,
                    containerColor = colors.warningContainer,
                    borderColor = colors.warning.copy(alpha = 0.25f),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    onClick = onOpenReminderHealth
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Warning, contentDescription = null, tint = colors.warningText, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Reminders need attention",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp),
                                color = colors.warningText
                            )
                            Text(
                                issue,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.warningText.copy(alpha = 0.9f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        ChevronArrow(tint = colors.warningText)
                    }
                }
            }
        }

        // Low stock cue
        if (state.lowStockMeds.isNotEmpty()) {
            item(key = "low_stock") {
                val names = state.lowStockMeds.joinToString(", ") { it.medication.name }
                PillboxCard(
                    shape = PillboxShapes.cardSmall,
                    containerColor = colors.warningContainer,
                    borderColor = colors.warning.copy(alpha = 0.25f),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    onClick = onOpenInventory
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Warning, contentDescription = null, tint = colors.warningText, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = if (state.lowStockMeds.size == 1) "1 medicine is running low" else "${state.lowStockMeds.size} medicines are running low",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp),
                                color = colors.warningText
                            )
                            Text(
                                text = names,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.warningText.copy(alpha = 0.9f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        ChevronArrow(tint = colors.warningText)
                    }
                }
            }
        }

        // Next dose
        if (state.selectedIsToday) {
            val nextDose = state.nextDose
            if (nextDose != null) {
                item(key = "next_dose") {
                    val isOverdue = state.overdue.any { it.occurrenceKey == nextDose.occurrenceKey }
                    PillboxCard(
                        shape = PillboxShapes.cardSmall,
                        containerColor = colors.surfaceMint,
                        borderColor = colors.surfaceMintStrong,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 13.dp),
                        onClick = {
                            // In the demo layout this opens the reference Vitamin D3 reminder;
                            // real profiles open the reminder for the actual next dose.
                            val key = if (compactDemo && d3PreviewDose != null) {
                                d3PreviewDose.occurrenceKey
                            } else nextDose.occurrenceKey
                            onOpenReminder(key)
                        }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(colors.surface.copy(alpha = 0.62f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = null,
                                    tint = if (isOverdue) colors.warningText else colors.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = if (isOverdue) "Overdue dose" else "Next dose",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp),
                                    color = if (isOverdue) colors.warningText else colors.primary
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = listOf(nextDose.medicationName, nextDose.strengthLabel).filter { it.isNotBlank() }.joinToString(" "),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
                                    color = colors.textPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = listOf(formatTime(nextDose.scheduledMinute), nextDose.instruction).filter { it.isNotBlank() }.joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                    color = colors.textSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            ChevronArrow(tint = if (isOverdue) colors.warningText else colors.primary)
                        }
                    }
                }
            } else if (state.totalCount > 0) {
                val allTaken = state.takenCount == state.totalCount
                item(key = "all_done") {
                    PillboxCard(
                        shape = PillboxShapes.cardSmall,
                        containerColor = if (allTaken) colors.surfaceMint else colors.warningContainer,
                        borderColor = if (allTaken) colors.surfaceMintStrong else colors.warning.copy(alpha = 0.25f),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (allTaken) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                                contentDescription = null,
                                tint = if (allTaken) colors.primary else colors.warningText,
                                modifier = Modifier.size(30.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    if (allTaken) "All doses taken" else "Today's doses are resolved",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
                                    color = if (allTaken) colors.textPrimary else colors.warningText
                                )
                                Text(
                                    if (allTaken) "You're all caught up for today." else "${state.notTakenCount} not taken · ${state.takenCount} taken",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (allTaken) colors.textSecondary else colors.warningText.copy(alpha = 0.9f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // ---------------------------------------------------------------------------------------
        // Timeline
        // ---------------------------------------------------------------------------------------
        item(key = "schedule_title") {
            SectionTitle(
                text = if (state.selectedIsToday) "Today's schedule" else "Schedule for ${formatDateShort(state.selectedDate)}"
            )
        }

        if (state.overdue.isNotEmpty()) {
            item(key = "overdue_header") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Warning, contentDescription = null, tint = colors.warningText, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "Overdue — resolve or acknowledge",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.warningText
                    )
                }
            }
            items(state.overdue, key = { "overdue_${it.occurrenceKey}" }) { dose ->
                DoseRow(
                    dose = dose,
                    isOverdue = true,
                    periodColor = colors.warningText,
                    periodIcon = Icons.Rounded.Warning,
                    showDetails = !compactDemo,
                    compact = compactDemo,
                    onTake = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.takeDose(dose)
                    },
                    onOpenReminder = { onOpenReminder(dose.occurrenceKey) },
                    onSnooze = { snoozeTarget = dose },
                    onSkip = { skipTarget = dose; skipReason = "" }
                )
            }
        }

        if (state.groups.isEmpty() && state.overdue.isEmpty() && state.dayDoses.isNotEmpty()) {
            // Every dose for the selected day is already in the overdue list.
            item(key = "overdue_only_note") {
                Text(
                    "All doses for this day are listed above.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        }

        for (group in state.groups) {
            if (group.label.isNotBlank()) {
                item(key = "group_header_${group.label}") {
                    val (icon, color) = periodVisual(group.label)
                    Row(
                        modifier = Modifier.padding(start = 4.dp, top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = group.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp),
                            color = colors.textSecondary
                        )
                    }
                }
            }
            items(group.doses, key = { "dose_${it.occurrenceKey}" }) { dose ->
                val (icon, color) = periodVisualForMinute(dose.scheduledMinute)
                DoseRow(
                    dose = dose,
                    isOverdue = false,
                    periodColor = color,
                    periodIcon = icon,
                    showDetails = !compactDemo,
                    compact = compactDemo,
                    onTake = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.takeDose(dose)
                    },
                    onOpenReminder = { onOpenReminder(dose.occurrenceKey) },
                    onSnooze = { snoozeTarget = dose },
                    onSkip = { skipTarget = dose; skipReason = "" }
                )
            }
        }

        // Empty day
        if (state.groups.isEmpty() && state.overdue.isEmpty()) {
            item(key = "empty_day") {
                PillboxCard(contentPadding = PaddingValues(4.dp)) {
                    EmptyState(
                        icon = Icons.Rounded.Medication,
                        title = if (state.selectedIsToday) "Nothing scheduled today" else "No doses for this day",
                        message = if (state.selectedIsToday) {
                            "Add a medicine and its schedule, or log an as-needed dose below."
                        } else {
                            "There were no scheduled doses recorded for ${formatDateShort(state.selectedDate)}."
                        },
                        actionLabel = if (state.selectedIsToday) "Add medication" else null,
                        onAction = if (state.selectedIsToday) onOpenAddMedication else null
                    )
                }
            }
        }

        // As-needed medicines
        if (state.prnMeds.isNotEmpty()) {
            item(key = "prn_header") { SectionTitle("As needed") }
            items(state.prnMeds, key = { "prn_${it.medication.id}" }) { item ->
                PillboxCard(
                    shape = PillboxShapes.cardSmall,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MedicineGlyph(med = item.medication, size = 38.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "${item.medication.name} ${item.strengthLabel}".trim(),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.textPrimary
                            )
                            Text(
                                text = item.doseLabel + (item.balance?.let { b -> if (b.tracked) " · ${formatQuantityWithUnit(b.quantity, b.unit)} left" else "" } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                        SoftButton(
                            text = "Log dose",
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.logAsNeeded(item.medication.id)
                            },
                            modifier = Modifier.width(104.dp),
                            containerColor = colors.surfaceMint,
                            contentColor = colors.primary,
                            height = 42.dp
                        )
                    }
                }
            }
        }
    }

    // Snooze chooser
    val pendingSnooze = snoozeTarget
    if (pendingSnooze != null) {
        SnoozePickerDialog(
            initialMinutes = reminderConfig.defaultSnoozeMinutes,
            onDismiss = { snoozeTarget = null },
            onSnooze = { minutes ->
                snoozeTarget = null
                viewModel.snoozeDose(pendingSnooze.occurrenceKey, minutes)
            }
        )
    }

    // Skip dialog
    val pendingSkip = skipTarget
    if (pendingSkip != null) {
        PillboxDialog(
            title = "Skip ${pendingSkip.medicationName}?",
            message = "Skipped doses are kept separate from missed doses and do not reduce stock.",
            confirmLabel = "Skip dose",
            onConfirm = {
                val key = pendingSkip.occurrenceKey
                val reason = skipReason.trim().takeIf { it.isNotEmpty() }
                skipTarget = null
                skipReason = ""
                viewModel.skipDose(key, reason)
            },
            onDismiss = { skipTarget = null; skipReason = "" },
            dismissLabel = "Keep it",
            content = {
                LabeledField(
                    label = "Reason (optional)",
                    value = skipReason,
                    onValueChange = { skipReason = it.take(120) },
                    placeholder = "e.g. felt unwell"
                )
            }
        )
    }
}

// -------------------------------------------------------------------------------------------------
// Timeline pieces
// -------------------------------------------------------------------------------------------------

@Composable
private fun periodVisual(label: String): Pair<ImageVector, Color> {
    val colors = PillboxDesign.colors
    return when (label) {
        "Morning" -> Icons.Rounded.WbSunny to colors.morning
        "Afternoon" -> Icons.Rounded.Restaurant to colors.afternoon
        "Evening" -> Icons.Rounded.DarkMode to colors.evening
        else -> Icons.Rounded.DarkMode to colors.night
    }
}

@Composable
private fun periodVisualForMinute(minuteOfDay: Int): Pair<ImageVector, Color> {
    val colors = PillboxDesign.colors
    return when {
        minuteOfDay < 12 * 60 -> Icons.Rounded.WbSunny to colors.morning
        minuteOfDay < 17 * 60 -> Icons.Rounded.Restaurant to colors.afternoon
        minuteOfDay < 21 * 60 -> Icons.Rounded.DarkMode to colors.evening
        else -> Icons.Rounded.DarkMode to colors.night
    }
}

@Composable
private fun DoseRow(
    dose: ScheduledDoseEntity,
    isOverdue: Boolean,
    periodColor: Color,
    periodIcon: ImageVector,
    showDetails: Boolean = true,
    compact: Boolean = false,
    onTake: () -> Unit,
    onOpenReminder: () -> Unit,
    onSnooze: () -> Unit,
    onSkip: () -> Unit
) {
    val colors = PillboxDesign.colors
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(PillboxShapes.inner)
            .then(
                if (isOverdue) Modifier.background(colors.warningContainer.copy(alpha = 0.55f)) else Modifier
            )
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = periodIcon,
            contentDescription = null,
            tint = periodColor,
            modifier = Modifier.size(24.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = listOf(dose.medicationName, dose.strengthLabel).filter { it.isNotBlank() }.joinToString(" "),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
                color = colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(1.dp))
            val subtitle = buildString {
                append(formatTime(dose.scheduledMinute))
                if (showDetails) {
                    append(" · ")
                    append(dose.doseLabel)
                    if (dose.instruction.isNotBlank()) append(" · ${dose.instruction}")
                }
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = if (isOverdue) colors.warningText else colors.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (dose.status == DoseStatus.SNOOZED && dose.snoozeUntil != null) {
                Text(
                    text = "Snoozed until ${formatTimeWithZone(dose.snoozeUntil)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = colors.warningText
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        when {
            dose.status.isTaken -> {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(colors.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Taken",
                        tint = colors.onPrimary,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
            dose.status == DoseStatus.SKIPPED || dose.status == DoseStatus.MISSED -> {
                PillTag(
                    text = dose.status.label,
                    containerColor = if (dose.status == DoseStatus.MISSED) colors.warningContainer else colors.surfaceAlt,
                    contentColor = if (dose.status == DoseStatus.MISSED) colors.warningText else colors.textSecondary
                )
            }
            else -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(PillboxShapes.pill)
                            .clickable(role = Role.Button, onClick = onTake),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .height(34.dp)
                                .clip(PillboxShapes.pill)
                                .background(if (isOverdue) colors.warningContainer else colors.surfaceMint)
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Take",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.5.sp
                                ),
                                color = if (isOverdue) colors.warningText else colors.primary
                            )
                        }
                    }
                    if (!compact) {
                        Box {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable(role = Role.Button, onClick = { menuOpen = true })
                                    .semantics { contentDescription = "More actions for ${dose.medicationName}" },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.MoreHoriz, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(20.dp))
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(text = { Text("Take with confirmation") }, onClick = { menuOpen = false; onOpenReminder() })
                                DropdownMenuItem(text = { Text("Snooze…") }, onClick = { menuOpen = false; onSnooze() })
                                DropdownMenuItem(text = { Text("Skip…") }, onClick = { menuOpen = false; onSkip() })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChevronArrow(tint: Color) {
    Icon(
        imageVector = Icons.Rounded.ChevronRight,
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(22.dp)
    )
}

// -------------------------------------------------------------------------------------------------
// Weekly calendar strip
// -------------------------------------------------------------------------------------------------

@Composable
private fun WeekStrip(
    weekDates: List<LocalDate>,
    selectedDate: LocalDate,
    today: LocalDate,
    weekDoses: List<ScheduledDoseEntity>,
    onSelectDate: (LocalDate) -> Unit,
    onPreviousWeek: () -> Unit,
    onNextWeek: () -> Unit
) {
    val colors = PillboxDesign.colors
    val doseDays = remember(weekDoses) {
        weekDoses.filterNot { it.occurrenceKey.startsWith("prn:") }.map { it.scheduledEpochDay }.toSet()
    }
    PillboxCard(
        shape = PillboxShapes.cardSmall,
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            WeekArrow(icon = Icons.Rounded.ChevronLeft, description = "Previous week", onClick = onPreviousWeek)
            weekDates.forEach { date ->
                val selected = date == selectedDate
                val isToday = date == today
                val hasDoses = date.toEpochDay() in doseDays
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(PillboxShapes.calendarDay)
                        .background(
                            when {
                                selected -> colors.primary
                                else -> Color.Transparent
                            }
                        )
                        .then(
                            if (isToday && !selected) Modifier.border(1.dp, colors.primary.copy(alpha = 0.55f), PillboxShapes.calendarDay) else Modifier
                        )
                        .clickable(role = Role.Button) { onSelectDate(date) }
                        .padding(vertical = 6.dp)
                        .semantics {
                            val todayPart = if (isToday) ", today" else ""
                            val dosePart = if (hasDoses) ", doses scheduled" else ""
                            contentDescription = "${shortWeekdayLabel(date)} ${date.dayOfMonth}$todayPart$dosePart"
                        },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = shortWeekdayLabel(date).take(1),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 10.sp),
                        color = when {
                            selected -> colors.onPrimary.copy(alpha = 0.85f)
                            isToday -> colors.primary
                            else -> colors.textSecondary
                        }
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = date.dayOfMonth.toString(),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
                        color = when {
                            selected -> colors.onPrimary
                            isToday -> colors.primary
                            else -> colors.textPrimary
                        }
                    )
                    Spacer(Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    hasDoses && selected -> colors.onPrimary
                                    hasDoses -> colors.primary
                                    else -> Color.Transparent
                                }
                            )
                    )
                }
            }
            WeekArrow(icon = Icons.Rounded.ChevronRight, description = "Next week", onClick = onNextWeek)
        }
    }
}

@Composable
private fun WeekArrow(icon: ImageVector, description: String, onClick: () -> Unit) {
    val colors = PillboxDesign.colors
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(20.dp))
    }
}
