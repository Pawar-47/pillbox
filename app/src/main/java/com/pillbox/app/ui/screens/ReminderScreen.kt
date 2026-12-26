package com.pillbox.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.pillbox.app.ui.components.GradientPrimaryButton
import com.pillbox.app.ui.components.IconActionButton
import com.pillbox.app.ui.components.LabeledField
import com.pillbox.app.ui.components.OptionRow
import com.pillbox.app.ui.components.PillboxDialog
import com.pillbox.app.ui.components.ReminderCapsule
import com.pillbox.app.ui.theme.BrandColors
import com.pillbox.app.ui.theme.PillboxShapes
import com.pillbox.app.ui.theme.SystemBarsIcons
import com.pillbox.app.ui.viewmodel.ReminderViewModel
import com.pillbox.app.util.formatTime

/**
 * Full-screen dose confirmation / reminder screen, matching the dark mock-up panel.
 * Used for scheduled notifications, the "Next dose" card and the "Reminder preview" demo shortcut.
 */
@Composable
fun ReminderScreen(
    onDone: () -> Unit,
    viewModel: ReminderViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsState()
    var showSnooze by remember { mutableStateOf(false) }
    var showSkip by remember { mutableStateOf(false) }
    var skipReason by remember { mutableStateOf("") }
    SystemBarsIcons(darkIcons = false)

    LaunchedEffect(Unit) {
        viewModel.finished.collect { onDone() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        BrandColors.ReminderTop,
                        BrandColors.ReminderMid,
                        BrandColors.ReminderBottom
                    )
                )
            )
    ) {
        // Soft teal glow in the lower half, like the mock-up.
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        BrandColors.ReminderGlow.copy(alpha = 0.52f),
                        BrandColors.ReminderGlow.copy(alpha = 0.16f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.70f),
                    radius = size.width * 0.95f
                )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(8.dp))
            Box(modifier = Modifier.fillMaxWidth()) {
                IconActionButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Close reminder",
                    onClick = onDone,
                    tint = BrandColors.ReminderMuted,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset(x = (-10).dp)
                )
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = BrandColors.ReminderText,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Medication Reminder",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = BrandColors.ReminderText
                    )
                }
            }

            val dose = state.dose
            if (dose != null && state.showProfileLabel && state.profileName.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                com.pillbox.app.ui.components.PillTag(
                    text = "For ${state.profileName}",
                    containerColor = Color.White.copy(alpha = 0.1f),
                    contentColor = BrandColors.ReminderMuted
                )
            }
            if (dose == null) {
                Spacer(Modifier.weight(0.5f))
                ReminderCapsule(size = 108.dp)
                Spacer(Modifier.height(22.dp))
                Text(
                    text = if (state.loading) "Loading…" else "No doses waiting",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold, fontSize = 24.sp),
                    color = BrandColors.ReminderText,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (state.loading) "One moment." else "You're all caught up for this profile.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = BrandColors.ReminderMuted,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.weight(0.6f))
            } else {
                Spacer(Modifier.weight(0.13f))
                ReminderCapsule(size = 118.dp)
                Spacer(Modifier.height(26.dp))
                Text(
                    text = dose.medicationName,
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontSize = 29.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 35.sp
                    ),
                    color = BrandColors.ReminderText,
                    textAlign = TextAlign.Center
                )
                if (dose.strengthLabel.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = dose.strengthLabel,
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontSize = 27.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 33.sp
                        ),
                        color = BrandColors.ReminderText.copy(alpha = 0.95f),
                        textAlign = TextAlign.Center
                    )
                }
                if (dose.instruction.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = dose.instruction,
                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp),
                        color = BrandColors.ReminderMuted,
                        textAlign = TextAlign.Center
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "${dose.doseLabel} · ${formatTime(dose.scheduledMinute)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = BrandColors.ReminderMuted.copy(alpha = 0.8f),
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.weight(0.25f))
                GradientPrimaryButton(
                    text = "Take",
                    onClick = viewModel::take,
                    leadingIcon = Icons.Rounded.Check
                )
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ReminderSecondaryButton(
                        icon = Icons.Rounded.Schedule,
                        label = "Snooze ${state.defaultSnoozeMinutes} min",
                        onClick = { showSnooze = true },
                        modifier = Modifier.weight(1f)
                    )
                    ReminderSecondaryButton(
                        icon = Icons.Rounded.Close,
                        label = "Skip",
                        onClick = { showSkip = true },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }

    if (showSnooze) {
        SnoozePickerDialog(
            initialMinutes = state.defaultSnoozeMinutes,
            onDismiss = { showSnooze = false },
            onSnooze = { minutes ->
                showSnooze = false
                viewModel.snooze(minutes)
            }
        )
    }

    if (showSkip) {
        PillboxDialog(
            title = "Skip this dose?",
            message = "Skipped doses are recorded separately from missed doses and do not reduce stock.",
            confirmLabel = "Skip dose",
            onConfirm = {
                showSkip = false
                viewModel.skip(skipReason.trim().takeIf { it.isNotEmpty() })
                skipReason = ""
            },
            onDismiss = { showSkip = false },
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

@Composable
private fun ReminderSecondaryButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(56.dp)
            .clip(PillboxShapes.button)
            .background(BrandColors.ReminderSecondary.copy(alpha = 0.92f))
            .border(1.dp, Color.White.copy(alpha = 0.08f), PillboxShapes.button)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.08f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = BrandColors.ReminderText, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium, fontSize = 13.sp),
            color = BrandColors.ReminderText,
            maxLines = 1
        )
    }
}

@Composable
fun SnoozePickerDialog(
    onDismiss: () -> Unit,
    onSnooze: (Int) -> Unit,
    initialMinutes: Int = 15
) {
    var selected by remember(initialMinutes) { mutableStateOf(initialMinutes.toString()) }
    PillboxDialog(
        title = "Snooze for…",
        confirmLabel = "Snooze",
        onConfirm = {
            val minutes = selected.toIntOrNull()?.coerceIn(1, 1440) ?: 15
            onSnooze(minutes)
        },
        onDismiss = onDismiss,
        confirmEnabled = (selected.toIntOrNull() ?: 0) in 1..1440,
        content = {
            listOf("5", "10", "15", "30").forEach { option ->
                OptionRow(
                    title = "$option minutes",
                    selected = selected == option,
                    onClick = { selected = option }
                )
            }
            Spacer(Modifier.height(6.dp))
            LabeledField(
                label = "Custom duration (minutes)",
                value = selected.takeIf { it !in setOf("5", "10", "15", "30") }.orEmpty(),
                onValueChange = { value -> selected = value.filter { it.isDigit() }.take(4) },
                placeholder = "Custom minutes",
                keyboardType = KeyboardType.Number
            )
            Text(
                "Snoozing reschedules the same occurrence, so repeated snoozes never create duplicate alarms.",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                color = com.pillbox.app.ui.theme.PillboxDesign.colors.textSecondary
            )
        }
    )
}
