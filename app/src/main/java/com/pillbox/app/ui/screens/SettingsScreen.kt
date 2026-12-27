package com.pillbox.app.ui.screens

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.pillbox.app.BuildConfig
import com.pillbox.app.data.local.ReminderConfigurationEntity
import com.pillbox.app.domain.model.TextSizeSetting
import com.pillbox.app.domain.model.ThemeMode
import com.pillbox.app.reminder.ReminderContract
import com.pillbox.app.ui.components.AppLogo
import com.pillbox.app.ui.components.AppSwitch
import com.pillbox.app.ui.components.ChevronRight
import com.pillbox.app.ui.components.OptionRow
import com.pillbox.app.ui.components.PillTag
import com.pillbox.app.ui.components.PillboxCard
import com.pillbox.app.ui.components.PillboxDialog
import com.pillbox.app.ui.components.PillboxTopBar
import com.pillbox.app.ui.components.SoftButton
import com.pillbox.app.ui.theme.PillboxDesign
import com.pillbox.app.ui.theme.PillboxShapes
import com.pillbox.app.ui.theme.SystemBarsIcons
import com.pillbox.app.ui.viewmodel.AppViewModel
import com.pillbox.app.util.SystemSettings
import com.pillbox.app.util.formatDateTime
import java.util.Locale

@Composable
fun SettingsScreen(
    appViewModel: AppViewModel,
    onBack: () -> Unit,
    onOpenFamily: () -> Unit,
    onOpenReminderHealth: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenBackup: () -> Unit
) {
    val colors = PillboxDesign.colors
    val prefs by appViewModel.preferences.collectAsState()
    val activeProfile by appViewModel.activeProfile.collectAsState()
    val config by appViewModel.reminderConfig.collectAsState()
    val status by appViewModel.systemStatus.collectAsState()
    SystemBarsIcons(darkIcons = !colors.isDark)

    var showReminders by remember { mutableStateOf(false) }
    var showAppearance by remember { mutableStateOf(false) }
    var showTextSize by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var showExitDemo by remember { mutableStateOf(false) }
    var showLoadDemo by remember { mutableStateOf(false) }

    val demoMode = prefs?.demoMode == true
    val healthSummary = when {
        demoMode -> "Demo · in-app reminders only"
        !config.remindersEnabled -> "Reminders turned off"
        !status.notificationsEnabled || !status.channelEnabled -> "Needs attention · notifications"
        !status.exactAlarmAllowed -> "Working with inexact timing"
        else -> "Scheduled and healthy"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .statusBarsPadding()
    ) {
        PillboxTopBar(title = "Settings", onBack = onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (demoMode) {
                item(key = "mockup_card") {
                    // Matches the reference Settings panel: one card, six rows, plain coloured icons.
                    PillboxCard(contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
                        SettingsRow(
                            icon = Icons.Rounded.Notifications,
                            title = "Reminders",
                            tint = colors.morning,
                            onClick = { showReminders = true }
                        )
                        RowDivider()
                        SettingsRow(
                            icon = Icons.Rounded.Palette,
                            title = "Appearance",
                            tint = colors.warning,
                            onClick = { showAppearance = true }
                        )
                        RowDivider()
                        SettingsRow(
                            icon = Icons.Rounded.TextFields,
                            title = "Text size",
                            tint = colors.afternoon,
                            onClick = { showTextSize = true }
                        )
                        RowDivider()
                        SettingsRow(
                            icon = Icons.Rounded.Security,
                            title = "Privacy & data",
                            tint = colors.textPrimary,
                            onClick = onOpenPrivacy
                        )
                        RowDivider()
                        SettingsRow(
                            icon = Icons.Rounded.CloudUpload,
                            title = "Backup & restore",
                            tint = colors.textPrimary,
                            onClick = onOpenBackup
                        )
                        RowDivider()
                        SettingsRow(
                            icon = Icons.Rounded.Info,
                            title = "About",
                            subtitle = "Version ${BuildConfig.VERSION_NAME}",
                            tint = colors.textPrimary,
                            onClick = { showAbout = true }
                        )
                    }
                }
            } else {
            item(key = "label_family") { SettingsLabel("FAMILY & REMINDERS") }
            item(key = "group_family") {
                PillboxCard(contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)) {
                    SettingsRow(
                        icon = Icons.Rounded.Group,
                        title = "Family profiles",
                        subtitle = "Current: ${activeProfile?.displayName ?: "None"}",
                        tint = colors.primary,
                        tintBg = colors.surfaceMint,
                        onClick = onOpenFamily
                    )
                    RowDivider()
                    SettingsRow(
                        icon = Icons.Rounded.Notifications,
                        title = "Reminders",
                        subtitle = "Snooze ${config.defaultSnoozeMinutes} min · undo ${undoLabel(config.undoWindowSeconds)} · sound ${if (config.soundEnabled) "on" else "off"}",
                        tint = colors.morning,
                        tintBg = colors.morning.copy(alpha = 0.14f),
                        onClick = { showReminders = true }
                    )
                    RowDivider()
                    SettingsRow(
                        icon = Icons.Rounded.NotificationsActive,
                        title = "Reminder health",
                        subtitle = healthSummary,
                        tint = colors.info,
                        tintBg = colors.infoContainer,
                        onClick = onOpenReminderHealth
                    )
                }
            }

            item(key = "label_appearance") { SettingsLabel("APPEARANCE") }
            item(key = "group_appearance") {
                PillboxCard(contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)) {
                    SettingsRow(
                        icon = Icons.Rounded.Palette,
                        title = "Appearance",
                        subtitle = "${prefs?.themeMode?.label ?: "Light"}${if (prefs?.simplifiedLayout == true) " · Simplified layout on" else ""}",
                        tint = colors.warning,
                        tintBg = colors.warningContainer,
                        onClick = { showAppearance = true }
                    )
                    RowDivider()
                    SettingsRow(
                        icon = Icons.Rounded.TextFields,
                        title = "Text size",
                        subtitle = prefs?.textSize?.label ?: "Default",
                        tint = colors.afternoon,
                        tintBg = colors.infoContainer,
                        onClick = { showTextSize = true }
                    )
                }
            }

            item(key = "label_privacy") { SettingsLabel("PRIVACY & DATA") }
            item(key = "group_privacy") {
                PillboxCard(contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)) {
                    SettingsRow(
                        icon = Icons.Rounded.Security,
                        title = "Privacy & data",
                        subtitle = "Local-only · no internet · no ads",
                        tint = colors.primary,
                        tintBg = colors.surfaceMint,
                        onClick = onOpenPrivacy
                    )
                    RowDivider()
                    SettingsRow(
                        icon = Icons.Rounded.CloudUpload,
                        title = "Backup & restore",
                        subtitle = prefs?.lastBackupAt?.let { "Last encrypted backup ${formatDateTime(it)}" } ?: "Encrypted local backup",
                        tint = colors.info,
                        tintBg = colors.infoContainer,
                        onClick = onOpenBackup
                    )
                }
            }

            item(key = "label_about") { SettingsLabel("ABOUT") }
            item(key = "group_about") {
                PillboxCard(contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)) {
                    SettingsRow(
                        icon = Icons.Rounded.Info,
                        title = "About",
                        subtitle = "Version ${BuildConfig.VERSION_NAME}",
                        tint = colors.textSecondary,
                        tintBg = colors.surfaceAlt,
                        onClick = { showAbout = true }
                    )
                }
            }
            }
        }
    }

    if (showReminders) {
        RemindersDialog(
            initial = config,
            onDismiss = { showReminders = false },
            onSave = { updated ->
                showReminders = false
                appViewModel.updateReminderConfig(updated)
            }
        )
    }

    if (showAppearance) {
        AppearanceDialog(
            themeMode = prefs?.themeMode ?: ThemeMode.LIGHT,
            simplified = prefs?.simplifiedLayout == true,
            onDismiss = { showAppearance = false },
            onSave = { mode, simplified ->
                showAppearance = false
                appViewModel.setThemeMode(mode)
                appViewModel.setSimplifiedLayout(simplified)
            }
        )
    }

    if (showTextSize) {
        TextSizeDialog(
            current = prefs?.textSize ?: TextSizeSetting.DEFAULT,
            onDismiss = { showTextSize = false },
            onSave = { setting ->
                showTextSize = false
                appViewModel.setTextSize(setting)
            }
        )
    }

    if (showAbout) {
        AboutDialog(
            demoMode = demoMode,
            onDismiss = { showAbout = false },
            onLoadDemo = {
                showAbout = false
                showLoadDemo = true
            },
            onExitDemo = {
                showAbout = false
                showExitDemo = true
            }
        )
    }

    if (showExitDemo) {
        PillboxDialog(
            title = "Exit demo?",
            message = "All sample profiles, medicines, stock and history will be erased, and Pillbox will return to first-time setup.",
            confirmLabel = "Exit demo",
            destructive = true,
            onConfirm = {
                showExitDemo = false
                appViewModel.eraseAllData()
            },
            onDismiss = { showExitDemo = false }
        )
    }

    if (showLoadDemo) {
        PillboxDialog(
            title = "Load demo data?",
            message = "This replaces every current profile, medicine, stock record and history on this device with the clearly labelled sample family. Consider creating an encrypted backup first.",
            confirmLabel = "Load demo",
            destructive = true,
            onConfirm = {
                showLoadDemo = false
                appViewModel.enterDemoEnvironment()
            },
            onDismiss = { showLoadDemo = false }
        )
    }
}

@Composable
private fun SettingsLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.5.sp,
            letterSpacing = 0.8.sp
        ),
        color = PillboxDesign.colors.textTertiary,
        modifier = Modifier.padding(start = 6.dp, top = 8.dp, bottom = 2.dp)
    )
}

@Composable
private fun RowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 48.dp, end = 8.dp),
        color = PillboxDesign.colors.divider,
        thickness = 1.dp
    )
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    tint: Color,
    onClick: () -> Unit,
    subtitle: String? = null,
    @Suppress("UNUSED_PARAMETER") tintBg: Color = Color.Transparent
) {
    val colors = PillboxDesign.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(PillboxShapes.inner)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(15.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
                color = colors.textPrimary
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                    color = colors.textSecondary
                )
            }
        }
        Spacer(Modifier.width(6.dp))
        ChevronRight(tint = colors.textTertiary)
    }
}

@Composable
private fun RemindersDialog(
    initial: ReminderConfigurationEntity,
    onDismiss: () -> Unit,
    onSave: (ReminderConfigurationEntity) -> Unit
) {
    val colors = PillboxDesign.colors
    val context = LocalContext.current
    var draft by remember { mutableStateOf(initial) }
    PillboxDialog(
        title = "Reminders",
        confirmLabel = "Save",
        onConfirm = { onSave(draft) },
        onDismiss = onDismiss,
        content = {
            Column(
                modifier = Modifier
                    .heightIn(max = 430.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                SwitchLine(
                    title = "Medication reminders",
                    subtitle = "Schedule alarms for future doses",
                    checked = draft.remindersEnabled,
                    onCheckedChange = { draft = draft.copy(remindersEnabled = it) }
                )
                Spacer(Modifier.height(12.dp))
                ChoiceLine(
                    title = "Default snooze",
                    options = listOf(5 to "5 min", 10 to "10 min", 15 to "15 min", 30 to "30 min"),
                    selected = draft.defaultSnoozeMinutes,
                    onSelect = { draft = draft.copy(defaultSnoozeMinutes = it) }
                )
                Spacer(Modifier.height(12.dp))
                ChoiceLine(
                    title = "Undo window after Taken",
                    options = listOf(30 to "30 sec", 120 to "2 min", 300 to "5 min"),
                    selected = draft.undoWindowSeconds,
                    onSelect = { draft = draft.copy(undoWindowSeconds = it) }
                )
                Spacer(Modifier.height(12.dp))
                ChoiceLine(
                    title = "Mark unresolved dose as missed after",
                    options = listOf(120 to "2 hours", 240 to "4 hours", 480 to "8 hours"),
                    selected = draft.missedAfterMinutes,
                    onSelect = { draft = draft.copy(missedAfterMinutes = it) }
                )
                Spacer(Modifier.height(12.dp))
                SwitchLine(
                    title = "Reminder sound",
                    subtitle = "Use sound for new reminder alerts",
                    checked = draft.soundEnabled,
                    onCheckedChange = { draft = draft.copy(soundEnabled = it) }
                )
                SwitchLine(
                    title = "Vibration",
                    subtitle = "Vibrate when a reminder arrives",
                    checked = draft.vibrationEnabled,
                    onCheckedChange = { draft = draft.copy(vibrationEnabled = it) }
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Heads-up style, importance and lock-screen privacy are controlled by Android's notification channel.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 16.sp),
                    color = colors.textSecondary
                )
                Spacer(Modifier.height(8.dp))
                SoftButton(
                    text = "Open notification channel settings",
                    onClick = { SystemSettings.openChannelSettings(context, ReminderContract.CHANNEL_ID) },
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = colors.surfaceAlt,
                    contentColor = colors.primary,
                    height = 44.dp
                )
            }
        }
    )
}

@Composable
private fun SwitchLine(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val colors = PillboxDesign.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp), color = colors.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp), color = colors.textSecondary)
        }
        Spacer(Modifier.width(8.dp))
        AppSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun <T> ChoiceLine(title: String, options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    val colors = PillboxDesign.colors
    Column {
        Text(title, style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp), color = colors.textPrimary)
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            options.forEach { (value, label) ->
                val isSelected = value == selected
                Box(
                    modifier = Modifier
                        .height(40.dp)
                        .clip(PillboxShapes.pill)
                        .background(if (isSelected) colors.surfaceMintStrong else colors.surfaceAlt)
                        .clickable(role = Role.RadioButton) { onSelect(value) }
                        .padding(horizontal = 13.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            fontSize = 12.5.sp
                        ),
                        color = if (isSelected) colors.primary else colors.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun AppearanceDialog(
    themeMode: ThemeMode,
    simplified: Boolean,
    onDismiss: () -> Unit,
    onSave: (ThemeMode, Boolean) -> Unit
) {
    val colors = PillboxDesign.colors
    var mode by remember { mutableStateOf(themeMode) }
    var simple by remember { mutableStateOf(simplified) }
    PillboxDialog(
        title = "Appearance",
        confirmLabel = "Save",
        onConfirm = { onSave(mode, simple) },
        onDismiss = onDismiss,
        content = {
            ThemeMode.entries.forEach { option ->
                OptionRow(
                    title = option.label,
                    subtitle = when (option) {
                        ThemeMode.SYSTEM -> "Follow the phone's light or dark setting"
                        ThemeMode.LIGHT -> "Warm neutral background, emerald accents"
                        ThemeMode.DARK -> "Deep charcoal surfaces with soft highlights"
                    },
                    selected = mode == option,
                    onClick = { mode = option }
                )
            }
            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = colors.divider)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Simplified layout",
                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp),
                        color = colors.textPrimary
                    )
                    Text(
                        "Larger buttons and reduced visual density. Respects your system font scale.",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 16.sp),
                        color = colors.textSecondary
                    )
                }
                Spacer(Modifier.width(8.dp))
                AppSwitch(checked = simple, onCheckedChange = { simple = it })
            }
        }
    )
}

@Composable
private fun TextSizeDialog(
    current: TextSizeSetting,
    onDismiss: () -> Unit,
    onSave: (TextSizeSetting) -> Unit
) {
    val colors = PillboxDesign.colors
    var selected by remember { mutableStateOf(current) }
    PillboxDialog(
        title = "Text size",
        confirmLabel = "Save",
        onConfirm = { onSave(selected) },
        onDismiss = onDismiss,
        content = {
            TextSizeSetting.entries.forEach { option ->
                OptionRow(
                    title = option.label,
                    subtitle = "Preview: Metformin 500 mg · 1 tablet",
                    selected = selected == option,
                    onClick = { selected = option }
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Text size multiplies with your Android system font size, so accessibility settings keep working. Some layouts scroll more at the largest sizes.",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 16.sp),
                color = colors.textSecondary
            )
        }
    )
}

@Composable
private fun AboutDialog(
    demoMode: Boolean,
    onDismiss: () -> Unit,
    onLoadDemo: () -> Unit,
    onExitDemo: () -> Unit
) {
    val colors = PillboxDesign.colors
    PillboxDialog(
        title = "About Pillbox",
        confirmLabel = "Close",
        showDismiss = false,
        onConfirm = onDismiss,
        onDismiss = onDismiss,
        content = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AppLogo(size = 62.dp)
                Spacer(Modifier.height(10.dp))
                Text(
                    "Pillbox ${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "A calm, dependable daily medication companion for individuals and families. Free, unlimited, ad-free and local-first.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 18.sp),
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "• No account, no advertising, no analytics\n• No INTERNET permission; works fully offline\n• Encryption for backups uses your passphrase\n• Typeface: Inter (SIL Open Font License)",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 18.sp),
                    color = colors.textSecondary
                )
                if (!demoMode) {
                    Spacer(Modifier.height(12.dp))
                    SoftButton(
                        text = "Load clearly-labelled demo data",
                        onClick = onLoadDemo,
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = colors.surfaceAlt,
                        contentColor = colors.primary,
                        height = 44.dp
                    )
                } else {
                    Spacer(Modifier.height(12.dp))
                    SoftButton(
                        text = "Exit demo & start fresh",
                        onClick = onExitDemo,
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = colors.surfaceAlt,
                        contentColor = colors.primary,
                        height = 44.dp
                    )
                }
            }
        }
    )
}

private fun undoLabel(seconds: Int): String = when {
    seconds % 60 == 0 -> "${seconds / 60} min"
    else -> "$seconds sec"
}

// Keeps Locale import used if the file is edited later without formatting helpers.
@Suppress("unused")
private fun lower(text: String): String = text.lowercase(Locale.US)
