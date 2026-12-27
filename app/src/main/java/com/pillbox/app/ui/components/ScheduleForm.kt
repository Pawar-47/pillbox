package com.pillbox.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pillbox.app.domain.model.ScheduleType
import com.pillbox.app.ui.theme.PillboxDesign
import com.pillbox.app.ui.theme.PillboxShapes
import com.pillbox.app.ui.viewmodel.ScheduleFormState
import com.pillbox.app.util.WEEKDAY_MASK_MON_FRI
import com.pillbox.app.util.formatDateLong
import com.pillbox.app.util.formatTime
import com.pillbox.app.util.weekdayLetter
import java.time.LocalDate

/**
 * Full schedule editor used by Add/Edit Medication step 4 and by the standalone Schedule screen.
 * Every visible control updates the real schedule state; start/end dates, treatment cycles, taper,
 * intervals, as-needed and individual times are all supported.
 */
@Composable
fun ScheduleFormFields(
    form: ScheduleFormState,
    onScheduleChange: ((ScheduleFormState) -> ScheduleFormState) -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null
) {
    val colors = PillboxDesign.colors
    var timePickerIndex by remember { mutableStateOf<Int?>(null) }
    var datePickerTarget by remember { mutableStateOf<String?>(null) }
    val usesAdvancedType = form.type == ScheduleType.CYCLES || form.type == ScheduleType.TAPER || form.type == ScheduleType.AS_NEEDED
    var showAdvanced by remember { mutableStateOf(usesAdvancedType) }

    Column(modifier = modifier.fillMaxWidth()) {
        PillboxCard(
            shape = PillboxShapes.cardSmall,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 4.dp)
        ) {
            ScheduleTypeRow("Every day", form.type == ScheduleType.DAILY) {
                onScheduleChange { it.copy(type = ScheduleType.DAILY) }
            }
            MenuDivider()
            ScheduleTypeRow(
                "Weekdays",
                form.type == ScheduleType.SELECTED_WEEKDAYS && (form.weekdaysMask and 0b1111111) == WEEKDAY_MASK_MON_FRI
            ) {
                onScheduleChange {
                    it.copy(type = ScheduleType.SELECTED_WEEKDAYS, weekdaysMask = WEEKDAY_MASK_MON_FRI)
                }
            }
            MenuDivider()
            ScheduleTypeRow(
                "Custom days",
                form.type == ScheduleType.SELECTED_WEEKDAYS && (form.weekdaysMask and 0b1111111) != WEEKDAY_MASK_MON_FRI
            ) {
                onScheduleChange {
                    val currentMask = it.weekdaysMask and 0b1111111
                    val customMask = if (it.type == ScheduleType.SELECTED_WEEKDAYS && currentMask != WEEKDAY_MASK_MON_FRI && currentMask != 0) {
                        currentMask
                    } else 0b0010101 // Mon, Wed, Fri
                    it.copy(type = ScheduleType.SELECTED_WEEKDAYS, weekdaysMask = customMask)
                }
            }
            MenuDivider()
            ScheduleTypeRow("Every X hours", form.type == ScheduleType.EVERY_X_HOURS) {
                onScheduleChange { it.copy(type = ScheduleType.EVERY_X_HOURS) }
            }
            MenuDivider()
            ScheduleTypeRow("Every X days", form.type == ScheduleType.EVERY_X_DAYS) {
                onScheduleChange { it.copy(type = ScheduleType.EVERY_X_DAYS) }
            }
            MenuDivider()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(PillboxShapes.inner)
                    .clickable(role = Role.Button) { showAdvanced = !showAdvanced }
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (showAdvanced) "Fewer schedule options" else "More schedule options",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium, fontSize = 12.5.sp),
                    color = colors.primary,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = if (showAdvanced) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            if (showAdvanced) {
                MenuDivider()
                ScheduleTypeRow("Treatment cycles", form.type == ScheduleType.CYCLES) {
                    onScheduleChange { it.copy(type = ScheduleType.CYCLES) }
                }
                MenuDivider()
                ScheduleTypeRow("Tapering", form.type == ScheduleType.TAPER) {
                    onScheduleChange {
                        it.copy(
                            type = ScheduleType.TAPER,
                            ongoing = false,
                            endDate = if (it.endDate.isBefore(it.startDate.plusDays(1))) it.startDate.plusDays(27) else it.endDate
                        )
                    }
                }
                MenuDivider()
                ScheduleTypeRow("As needed", form.type == ScheduleType.AS_NEEDED) {
                    onScheduleChange { it.copy(type = ScheduleType.AS_NEEDED) }
                }
            }
        }

        if (form.type == ScheduleType.SELECTED_WEEKDAYS) {
            Spacer(Modifier.height(12.dp))
            Text(
                "Days of the week",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textPrimary
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for (index in 0..6) {
                    val selected = (form.weekdaysMask and (1 shl index)) != 0
                    val fullName = com.pillbox.app.util.weekdayOptions()[index].second
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(CircleShape)
                            .background(if (selected) colors.primary else colors.surfaceAlt)
                            .border(1.dp, if (selected) colors.primary else colors.outline, CircleShape)
                            .clickable(role = Role.Checkbox) {
                                onScheduleChange { it.copy(weekdaysMask = it.weekdaysMask xor (1 shl index)) }
                            }
                            .semantics {
                                contentDescription = fullName
                                this.selected = selected
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = weekdayLetter(index),
                            color = if (selected) colors.onPrimary else colors.textSecondary,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
            }
        }

        when (form.type) {
            ScheduleType.EVERY_X_HOURS -> {
                Spacer(Modifier.height(14.dp))
                LabeledField(
                    label = "Repeat every (hours)",
                    value = form.intervalHours,
                    onValueChange = { value ->
                        onScheduleChange { it.copy(intervalHours = value.filter { ch -> ch.isDigit() }.take(3)) }
                    },
                    keyboardType = KeyboardType.Number,
                    supportingText = "For example, 8 gives a dose every 8 hours from the first time below."
                )
            }
            ScheduleType.EVERY_X_DAYS -> {
                Spacer(Modifier.height(14.dp))
                LabeledField(
                    label = "Repeat every (days)",
                    value = form.intervalDays,
                    onValueChange = { value ->
                        onScheduleChange { it.copy(intervalDays = value.filter { ch -> ch.isDigit() }.take(3)) }
                    },
                    keyboardType = KeyboardType.Number,
                    supportingText = "Counted from the start date below."
                )
            }
            ScheduleType.CYCLES -> {
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LabeledField(
                        label = "Days on",
                        value = form.cycleOnDays,
                        onValueChange = { value ->
                            onScheduleChange { it.copy(cycleOnDays = value.filter { ch -> ch.isDigit() }.take(3)) }
                        },
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f)
                    )
                    LabeledField(
                        label = "Days off",
                        value = form.cycleOffDays,
                        onValueChange = { value ->
                            onScheduleChange { it.copy(cycleOffDays = value.filter { ch -> ch.isDigit() }.take(3)) }
                        },
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "Example: 5 days on and 2 days off repeats every 7 days, starting on the start date.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
            ScheduleType.TAPER -> {
                Spacer(Modifier.height(14.dp))
                LabeledField(
                    label = "Starting dose",
                    value = form.taperStartDose,
                    onValueChange = { value ->
                        onScheduleChange { it.copy(taperStartDose = sanitizeDecimal(value)) }
                    },
                    placeholder = "e.g. 1",
                    keyboardType = KeyboardType.Decimal,
                    supportingText = "Enter the first dose amount in the dose unit chosen earlier."
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LabeledField(
                        label = "Reduce by",
                        value = form.taperStepDose,
                        onValueChange = { value ->
                            onScheduleChange { it.copy(taperStepDose = sanitizeDecimal(value)) }
                        },
                        keyboardType = KeyboardType.Decimal,
                        modifier = Modifier.weight(1f)
                    )
                    LabeledField(
                        label = "Every (days)",
                        value = form.taperEveryDays,
                        onValueChange = { value ->
                            onScheduleChange { it.copy(taperEveryDays = value.filter { ch -> ch.isDigit() }.take(3)) }
                        },
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(12.dp))
                LabeledField(
                    label = "Lowest dose (optional)",
                    value = form.taperMinDose,
                    onValueChange = { value ->
                        onScheduleChange { it.copy(taperMinDose = sanitizeDecimal(value)) }
                    },
                    keyboardType = KeyboardType.Decimal
                )
            }
            else -> Unit
        }

        if (form.type == ScheduleType.AS_NEEDED) {
            Spacer(Modifier.height(14.dp))
            PillboxCard(containerColor = colors.surfaceMint, borderColor = colors.surfaceMintStrong) {
                Text(
                    "As-needed medicines never get fabricated recurring alarms. Log a dose from Today or the medicine's page whenever it is taken.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = colors.textPrimary
                )
            }
        } else {
            Spacer(Modifier.height(16.dp))
            Text(
                if (form.type == ScheduleType.EVERY_X_HOURS) "First dose time" else "Time(s)",
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                color = colors.textPrimary
            )
            Spacer(Modifier.height(8.dp))
            val displayedTimes = if (form.type == ScheduleType.EVERY_X_HOURS) {
                listOf(form.times.firstOrNull() ?: (8 * 60))
            } else form.times.ifEmpty { listOf(8 * 60) }
            displayedTimes.forEachIndexed { index, minute ->
                TimeRow(
                    minute = minute,
                    canRemove = form.type != ScheduleType.EVERY_X_HOURS && displayedTimes.size > 1,
                    canAdd = form.type != ScheduleType.EVERY_X_HOURS,
                    onTimeClick = { timePickerIndex = index },
                    onRemove = {
                        if (displayedTimes.size > 1) {
                            val updated = displayedTimes.toMutableList().also { it.removeAt(index) }
                            onScheduleChange { it.copy(times = updated) }
                        }
                    },
                    onAdd = {
                        val updated = displayedTimes.toMutableList()
                        val candidate = nextSuggestedTime(updated)
                        updated.add(candidate)
                        val sorted = updated.sorted()
                        onScheduleChange { it.copy(times = sorted) }
                        timePickerIndex = sorted.indexOf(candidate)
                    }
                )
                Spacer(Modifier.height(8.dp))
            }
            if (form.type == ScheduleType.TAPER) {
                Text(
                    "Doses step down automatically at each interval until the lowest dose or end date.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        DateSelectorRow(
            label = "Start date",
            date = form.startDate,
            onClick = { datePickerTarget = "start" }
        )
        if (form.type != ScheduleType.TAPER) {
            Spacer(Modifier.height(8.dp))
            PillboxCard(
                shape = PillboxShapes.optionCard,
                containerColor = colors.surface,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Ongoing treatment",
                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                            color = colors.textPrimary
                        )
                        Text(
                            if (form.ongoing) "No end date" else "Ends on ${formatDateLong(form.endDate)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                    AppSwitch(
                        checked = form.ongoing,
                        onCheckedChange = { ongoing ->
                            onScheduleChange { current ->
                                if (!ongoing && current.endDate.isBefore(current.startDate)) {
                                    current.copy(ongoing = false, endDate = current.startDate.plusDays(30))
                                } else current.copy(ongoing = ongoing)
                            }
                        }
                    )
                }
            }
        }
        if (!form.ongoing || form.type == ScheduleType.TAPER) {
            Spacer(Modifier.height(8.dp))
            DateSelectorRow(
                label = "End date",
                date = form.endDate,
                onClick = { datePickerTarget = "end" }
            )
        }

        if (error != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = error,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = colors.error
            )
        }
    }

    val pickerIdx = timePickerIndex
    if (pickerIdx != null) {
        val initial = form.times.getOrNull(pickerIdx) ?: (form.type.takeIf { it == ScheduleType.EVERY_X_HOURS }?.let { form.times.firstOrNull() } ?: 480)
        TimePickerDialogCompat(
            title = "Choose time",
            initialMinutes = initial,
            onDismiss = { timePickerIndex = null },
            onConfirm = { minutes ->
                onScheduleChange { current ->
                    val base = if (current.type == ScheduleType.EVERY_X_HOURS) {
                        listOf(minutes)
                    } else {
                        val list = current.times.toMutableList()
                        while (list.size <= pickerIdx) list.add(480)
                        list[pickerIdx] = minutes
                        list.distinct().sorted()
                    }
                    current.copy(times = base)
                }
                timePickerIndex = null
            }
        )
    }

    when (datePickerTarget) {
        "start" -> DatePickerDialogCompat(
            title = "Treatment start date",
            initialDate = form.startDate,
            onDismiss = { datePickerTarget = null },
            onConfirm = { date ->
                onScheduleChange { current ->
                    val adjustedEnd = if (current.endDate.isBefore(date)) date.plusDays(30) else current.endDate
                    current.copy(startDate = date, endDate = adjustedEnd)
                }
                datePickerTarget = null
            }
        )
        "end" -> DatePickerDialogCompat(
            title = "Treatment end date",
            initialDate = form.endDate,
            onDismiss = { datePickerTarget = null },
            onConfirm = { date ->
                onScheduleChange { it.copy(endDate = date, ongoing = false) }
                datePickerTarget = null
            }
        )
    }
}

@Composable
private fun ScheduleTypeRow(label: String, selected: Boolean, onClick: () -> Unit) {
    OptionRow(title = label, selected = selected, onClick = onClick)
}

@Composable
private fun MenuDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 8.dp),
        thickness = 1.dp,
        color = PillboxDesign.colors.divider
    )
}

@Composable
private fun TimeRow(
    minute: Int,
    canRemove: Boolean,
    canAdd: Boolean,
    onTimeClick: () -> Unit,
    onRemove: () -> Unit,
    onAdd: () -> Unit
) {
    val colors = PillboxDesign.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(PillboxShapes.optionCard)
            .background(colors.surface)
            .border(1.dp, colors.outline, PillboxShapes.optionCard)
            .padding(start = 16.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = formatTime(minute),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
            color = colors.textPrimary,
            modifier = Modifier
                .weight(1f)
                .clip(PillboxShapes.field)
                .clickable(role = Role.Button, onClick = onTimeClick)
                .padding(vertical = 10.dp)
                .semantics { contentDescription = "Change time ${formatTime(minute)}" }
        )
        if (canAdd) {
            RoundMiniButton(icon = Icons.Rounded.Remove, description = "Remove ${formatTime(minute)}", enabled = canRemove, onClick = onRemove)
            Spacer(Modifier.width(8.dp))
            RoundMiniButton(icon = Icons.Rounded.Add, description = "Add another time", enabled = true, onClick = onAdd)
        }
    }
}

@Composable
fun RoundMiniButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PillboxDesign.colors
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(if (enabled) colors.surfaceAlt else colors.surfaceAlt.copy(alpha = 0.5f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) colors.textPrimary else colors.textTertiary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun DateSelectorRow(label: String, date: LocalDate, onClick: () -> Unit) {
    val colors = PillboxDesign.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(PillboxShapes.optionCard)
            .background(colors.surface)
            .border(1.dp, colors.outline, PillboxShapes.optionCard)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(PillboxShapes.iconBox)
                .background(colors.surfaceMint),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.CalendarToday, contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
            Text(
                formatDateLong(date),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textPrimary
            )
        }
        ChevronRight()
    }
}

private fun nextSuggestedTime(existing: List<Int>): Int {
    val commonTimes = listOf(8 * 60, 13 * 60, 20 * 60, 9 * 60, 14 * 60, 18 * 60, 21 * 60, 12 * 60, 19 * 60, 22 * 60)
    commonTimes.firstOrNull { it !in existing }?.let { return it }
    val max = existing.maxOrNull() ?: (8 * 60)
    return ((max + 60) % (24 * 60)).let { if (it == 0) 8 * 60 else it }
}

private fun sanitizeDecimal(value: String): String {
    val filtered = value.filter { it.isDigit() || it == '.' }
    val firstDot = filtered.indexOf('.')
    if (firstDot == -1) return filtered.take(6)
    return (filtered.substring(0, firstDot + 1) + filtered.substring(firstDot + 1).filter { it.isDigit() }).take(7)
}
