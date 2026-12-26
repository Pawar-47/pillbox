package com.pillbox.app.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pillbox.app.data.local.ScheduledDoseEntity
import com.pillbox.app.domain.model.DoseStatus
import com.pillbox.app.reminder.ReminderContract
import com.pillbox.app.ui.components.AppSwitch
import com.pillbox.app.ui.components.PillboxCard
import com.pillbox.app.ui.components.PillboxTopBar
import com.pillbox.app.ui.components.PrimaryButton
import com.pillbox.app.ui.components.SoftButton
import com.pillbox.app.ui.theme.PillboxDesign
import com.pillbox.app.ui.theme.PillboxShapes
import com.pillbox.app.ui.theme.SystemBarsIcons
import com.pillbox.app.ui.viewmodel.ReminderHealthUiState
import com.pillbox.app.ui.viewmodel.ReminderHealthViewModel
import com.pillbox.app.util.SystemSettings
import com.pillbox.app.util.formatDateTime
import com.pillbox.app.util.formatTime

/**
 * Reminder health makes Android's real delivery conditions visible instead of claiming perfect
 * reliability: notification permission, channel, exact-alarm special access, battery optimization,
 * the next scheduled reminder and the last reconciliation result, each with a plain explanation and
 * a direct route to the matching Android setting.
 */
@Composable
fun ReminderHealthScreen(
    onBack: () -> Unit,
    viewModel: ReminderHealthViewModel = hiltViewModel()
) {
    val colors = PillboxDesign.colors
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    SystemBarsIcons(darkIcons = !colors.isDark)

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        viewModel.refreshAndReconcile(showMessage = false)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        PillboxTopBar(title = "Reminder health", onBack = onBack)
        if (state.loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = colors.primary)
            }
            return@Column
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (state.demoMode) {
                item(key = "health_demo") {
                    PillboxCard(
                        containerColor = colors.surfaceMint,
                        borderColor = colors.surfaceMintStrong,
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Text(
                            "Demo environment",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.textPrimary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "This sample profile previews reminders inside the app and does not schedule real Android alarms. Your own data uses the real reminder engine described below.",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
                            color = colors.textSecondary
                        )
                    }
                }
            }

            item(key = "health_overview") {
                OverviewCard(state = state, onToggleEnabled = viewModel::setRemindersEnabled)
            }

            item(key = "health_notification_permission") {
                val permissionOk = state.system.notificationsPermissionGranted
                val notificationsOk = state.system.notificationsEnabled
                val ok = permissionOk && notificationsOk
                val detail = when {
                    !permissionOk && state.system.sdkInt >= 33 -> "Not granted. Android will not show reminder notifications until you allow them."
                    !notificationsOk -> "Notifications are turned off for Pillbox in Android settings."
                    else -> "Allowed. Reminder notifications can be posted to the medication channel."
                }
                DiagnosticCard(
                    title = "Notification permission",
                    ok = ok || state.demoMode,
                    detail = detail,
                    actionLabel = when {
                        state.demoMode -> null
                        !permissionOk && state.system.sdkInt >= 33 -> "Allow notifications"
                        !notificationsOk -> "Open notification settings"
                        else -> null
                    },
                    onAction = {
                        if (!permissionOk && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            SystemSettings.openAppNotificationSettings(context)
                        }
                    }
                )
            }

            item(key = "health_channel") {
                val ok = state.system.channelExists && state.system.channelEnabled
                DiagnosticCard(
                    title = "Medication reminders channel",
                    ok = ok || state.demoMode,
                    detail = when {
                        !state.system.channelExists -> "The channel has not been created yet. Turning reminders on or saving a medicine creates it."
                        !state.system.channelEnabled -> "The channel is blocked. Re-enable it so alerting reminders can appear."
                        else -> "Channel exists and is not blocked. You can change its importance, sound or lock-screen privacy in Android settings."
                    },
                    actionLabel = if (state.demoMode) null else "Open channel settings",
                    onAction = { SystemSettings.openChannelSettings(context, ReminderContract.CHANNEL_ID) }
                )
            }

            item(key = "health_exact_alarm") {
                val ok = state.system.exactAlarmAllowed
                DiagnosticCard(
                    title = "Exact alarm access",
                    ok = ok || state.system.sdkInt < Build.VERSION_CODES.S,
                    detail = when {
                        state.system.sdkInt < Build.VERSION_CODES.S -> "This Android version allows exact alarms without special access."
                        ok -> "Granted. Reminders use exact timing and can wake the device from idle (Doze) when permitted."
                        else -> "Not granted. Pillbox uses Android's inexact fallback, which can be delayed by several minutes or more while the phone is idle."
                    },
                    actionLabel = if (!ok && state.system.sdkInt >= Build.VERSION_CODES.S && !state.demoMode) "Allow exact alarms" else null,
                    onAction = { SystemSettings.openExactAlarmSettings(context) }
                )
            }

            item(key = "health_battery") {
                val ok = state.system.batteryOptimizationIgnored
                DiagnosticCard(
                    title = "Battery optimization",
                    ok = ok || state.demoMode,
                    detail = if (ok) {
                        "Pillbox is exempt from battery optimization. This phone is less likely to defer its reminders."
                    } else {
                        "Not exempt. Doze and battery saver can defer reminders, especially with exact alarm access off. You can allow unrestricted battery use for Pillbox in Android settings."
                    },
                    actionLabel = if (state.demoMode) null else "Open battery settings",
                    onAction = { SystemSettings.openBatteryOptimizationSettings(context) }
                )
            }

            item(key = "health_reboot") {
                DiagnosticCard(
                    title = "Reboot and clock-change recovery",
                    ok = true,
                    detail = "Pillbox restores its alarm schedule after a restart, app update, manual clock or time-zone change, and when exact-alarm access changes. Last checked: " +
                        (state.config.lastReconciledAt?.let { formatDateTime(it) } ?: "not yet") + ".",
                    actionLabel = null,
                    onAction = {}
                )
            }

            item(key = "health_limitations") {
                PillboxCard(containerColor = colors.surfaceAlt, borderColor = colors.outline.copy(alpha = 0.4f)) {
                    Text(
                        "What Android cannot guarantee",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        "No app can guarantee alarm delivery on every phone. Aggressive manufacturer battery managers, force-stopping the app from Android settings, revoked permissions or turning reminders off can delay or silence alerts. Pillbox reconciles its schedule whenever the app opens, receives system broadcasts, gets notification actions and periodically through WorkManager, and never claims an alarm is certain.",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.5.sp),
                        color = colors.textSecondary
                    )
                }
            }

            item(key = "health_recheck") {
                PrimaryButton(
                    text = "Re-check and reschedule now",
                    onClick = { viewModel.refreshAndReconcile(showMessage = true) },
                    leadingIcon = Icons.Rounded.NotificationsActive
                )
            }
        }
    }
}

@Composable
private fun OverviewCard(state: ReminderHealthUiState, onToggleEnabled: (Boolean) -> Unit) {
    val colors = PillboxDesign.colors
    val next = state.nextDose
    PillboxCard(contentPadding = PaddingValues(16.dp)) {
        Text(
            "For ${state.profileName.ifBlank { "this profile" }}",
            style = MaterialTheme.typography.labelMedium,
            color = colors.textSecondary
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Medication reminders",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textPrimary
                )
                Text(
                    if (state.config.remindersEnabled) "On" else "Off — no future alarms are scheduled",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
            AppSwitch(checked = state.config.remindersEnabled, onCheckedChange = onToggleEnabled)
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(PillboxShapes.iconBox)
                    .background(colors.surfaceMint),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = colors.primary, modifier = Modifier.size(21.dp))
            }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "Next scheduled reminder",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.primary
                )
                Text(
                    text = if (next != null) nextDoseLine(next) else "No unresolved doses scheduled",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
                    color = colors.textPrimary
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        StatusLine("Last reconciliation", state.config.lastReconciledAt?.let { formatDateTime(it) } ?: "Not reconciled yet")
        StatusLine("Alarm mode", state.config.lastReconcileMode ?: "Not yet reconciled")
        StatusLine("Alarms currently scheduled", state.config.lastReconciledCount.toString())
        if (state.demoMode) {
            StatusLine("Real alarms", "Preview only in demo mode")
        }
    }
}

private fun nextDoseLine(dose: ScheduledDoseEntity): String {
    val effectiveTime = if (dose.status == DoseStatus.SNOOZED && dose.snoozeUntil != null) dose.snoozeUntil else dose.scheduledAt
    val name = listOf(dose.medicationName, dose.strengthLabel).filter { it.isNotBlank() }.joinToString(" ")
    return "$name · ${formatDateTime(effectiveTime)}"
}

@Composable
private fun StatusLine(label: String, value: String) {
    val colors = PillboxDesign.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
            color = colors.textSecondary,
            modifier = Modifier.width(150.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
            color = colors.textPrimary,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun DiagnosticCard(
    title: String,
    ok: Boolean,
    detail: String,
    actionLabel: String?,
    onAction: () -> Unit
) {
    val colors = PillboxDesign.colors
    val icon: ImageVector = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.Warning
    val tint: Color = if (ok) colors.primary else colors.warningText
    PillboxCard(
        shape = PillboxShapes.cardSmall,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(icon, contentDescription = if (ok) "OK" else "Needs attention", tint = tint, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp),
                    color = colors.textPrimary
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.5.sp),
                    color = colors.textSecondary
                )
                if (actionLabel != null) {
                    Spacer(Modifier.height(10.dp))
                    SoftButton(
                        text = actionLabel,
                        onClick = onAction,
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = if (ok) colors.surfaceAlt else colors.warningContainer,
                        contentColor = if (ok) colors.primary else colors.warningText,
                        height = 44.dp
                    )
                }
            }
        }
    }
}
