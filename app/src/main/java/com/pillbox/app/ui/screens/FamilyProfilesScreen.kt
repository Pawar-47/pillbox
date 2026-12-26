package com.pillbox.app.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.pillbox.app.domain.model.ProfileSummary
import com.pillbox.app.ui.components.AppSwitch
import com.pillbox.app.ui.components.Avatar
import com.pillbox.app.ui.components.LabeledField
import com.pillbox.app.ui.components.PillTag
import com.pillbox.app.ui.components.PillboxCard
import com.pillbox.app.ui.components.PillboxDialog
import com.pillbox.app.ui.components.PillboxTopBar
import com.pillbox.app.ui.components.SoftButton
import com.pillbox.app.ui.theme.PillboxDesign
import com.pillbox.app.ui.theme.PillboxShapes
import com.pillbox.app.ui.theme.SystemBarsIcons
import com.pillbox.app.ui.viewmodel.FamilyViewModel

/**
 * Shared-device family profiles. Each profile owns separate medicines, schedules, history,
 * inventory and reports. Switching is immediate; optional 4-digit PINs deter casual switching.
 */
@Composable
fun FamilyProfilesScreen(
    onBack: () -> Unit,
    viewModel: FamilyViewModel = hiltViewModel()
) {
    val colors = PillboxDesign.colors
    val state by viewModel.uiState.collectAsState()
    var addDialog by remember { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<ProfileSummary?>(null) }
    var pinTarget by remember { mutableStateOf<ProfileSummary?>(null) }
    var archiveTarget by remember { mutableStateOf<ProfileSummary?>(null) }
    SystemBarsIcons(darkIcons = !colors.isDark)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        PillboxTopBar(title = "Family Profiles", onBack = onBack)

        if (state.demoMode) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PillTag("Demo")
                Spacer(Modifier.width(8.dp))
                Text(
                    "Sample family profiles. Real profiles you add are yours alone.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                    color = colors.textSecondary
                )
            }
        }

        when {
            state.loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = colors.primary)
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(state.summaries, key = { it.profile.id }) { summary ->
                        ProfileCard(
                            summary = summary,
                            onSelect = {
                                val profile = summary.profile
                                if (!summary.isSelected) {
                                    if (profile.hasPin) pinTarget = summary else viewModel.selectProfile(profile.id)
                                }
                            },
                            onEdit = { editTarget = summary }
                        )
                    }
                    item(key = "add_member") {
                        Spacer(Modifier.height(2.dp))
                        SoftButton(
                            text = "Add Member",
                            onClick = { addDialog = true },
                            icon = Icons.Rounded.Add,
                            modifier = Modifier.fillMaxWidth(),
                            containerColor = colors.surfaceAlt,
                            contentColor = colors.textPrimary,
                            height = 58.dp
                        )
                    }
                    item(key = "pin_note") {
                        Text(
                            "A profile PIN protects against casual profile switching on a shared device. It does not encrypt the database; encrypted backups protect exported files with your own passphrase.",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 17.sp),
                            color = colors.textTertiary,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                }
            }
        }
    }

    if (addDialog) {
        MemberEditorDialog(
            title = "Add family member",
            initialName = "",
            initialPinEnabled = false,
            hasExistingPin = false,
            confirmLabel = "Add member",
            allowArchive = false,
            onArchive = {},
            onDismiss = { addDialog = false },
            onSave = { name, pinEnabled, pin, onError ->
                if (name.trim().isEmpty()) {
                    onError("Enter a name")
                } else if (pinEnabled && pin.length != 4) {
                    onError("A profile PIN must be 4 digits")
                } else {
                    viewModel.addMember(name, if (pinEnabled) pin else null)
                    addDialog = false
                }
            }
        )
    }

    val editing = editTarget
    if (editing != null) {
        MemberEditorDialog(
            title = "Edit family member",
            initialName = editing.profile.name,
            initialPinEnabled = editing.profile.hasPin,
            hasExistingPin = editing.profile.hasPin,
            confirmLabel = "Save",
            allowArchive = state.summaries.size > 1,
            onArchive = {
                editTarget = null
                archiveTarget = editing
            },
            onDismiss = { editTarget = null },
            onSave = { name, pinEnabled, pin, onError ->
                if (name.trim().isEmpty()) {
                    onError("Enter a name")
                } else if (pinEnabled && (!editing.profile.hasPin || pin.isNotBlank()) && pin.length != 4) {
                    onError("Enter a new 4-digit PIN, or leave it blank to keep the current PIN")
                } else {
                    viewModel.updateMember(
                        profileId = editing.profile.id,
                        name = name,
                        pinEnabled = pinEnabled,
                        existingHasPin = editing.profile.hasPin,
                        newPin = pin,
                        onResult = { ok, error ->
                            if (ok) editTarget = null else onError(error ?: "Could not save")
                        }
                    )
                }
            }
        )
    }

    val pinProfile = pinTarget
    if (pinProfile != null) {
        PinPromptDialog(
            profileName = pinProfile.profile.displayName,
            onDismiss = { pinTarget = null },
            onSubmit = { pin, onResult ->
                viewModel.verifyPinAndSelect(pinProfile.profile.id, pin) { ok ->
                    if (ok) pinTarget = null
                    onResult(ok)
                }
            }
        )
    }

    val archiving = archiveTarget
    if (archiving != null) {
        PillboxDialog(
            title = "Archive ${archiving.profile.name}?",
            message = "Their medicines and history stay stored but are hidden from profile switching, and future reminders stop. This is not permanent deletion of the records.",
            confirmLabel = "Archive",
            destructive = true,
            onConfirm = {
                archiveTarget = null
                viewModel.archiveMember(archiving.profile.id)
            },
            onDismiss = { archiveTarget = null }
        )
    }
}

@Composable
private fun ProfileCard(
    summary: ProfileSummary,
    onSelect: () -> Unit,
    onEdit: () -> Unit
) {
    val colors = PillboxDesign.colors
    val profile = summary.profile
    PillboxCard(
        shape = PillboxShapes.cardSmall,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        onClick = onSelect
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(profile = profile, size = 50.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = profile.displayName,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
                    color = colors.textPrimary
                )
                Spacer(Modifier.height(2.dp))
                val medicineWord = if (summary.activeMedCount == 1) "medicine" else "medicines"
                Text(
                    text = "${summary.activeMedCount} $medicineWord · ${summary.totalStockLeft} left",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                    color = colors.textSecondary
                )
                if (profile.hasPin) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = colors.textTertiary, modifier = Modifier.size(12.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PIN protected", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
                    }
                }
            }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onEdit)
                    .semantics { contentDescription = "Edit ${profile.name}" },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Edit, contentDescription = null, tint = colors.textTertiary, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(2.dp))
            if (summary.isSelected) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(colors.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = "Current profile", tint = colors.onPrimary, modifier = Modifier.size(17.dp))
                }
            } else {
                Icon(
                    Icons.Rounded.ChevronRight,
                    contentDescription = if (profile.hasPin) "Switch to ${profile.name}, PIN required" else "Switch to ${profile.name}",
                    tint = colors.textTertiary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun MemberEditorDialog(
    title: String,
    initialName: String,
    initialPinEnabled: Boolean,
    hasExistingPin: Boolean,
    confirmLabel: String,
    allowArchive: Boolean,
    onArchive: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (String, Boolean, String, (String) -> Unit) -> Unit
) {
    val colors = PillboxDesign.colors
    var name by remember { mutableStateOf(initialName) }
    var pinEnabled by remember { mutableStateOf(initialPinEnabled) }
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    PillboxDialog(
        title = title,
        confirmLabel = confirmLabel,
        onConfirm = { onSave(name, pinEnabled, pin, { message -> error = message }) },
        onDismiss = onDismiss,
        content = {
            LabeledField(
                label = "Name",
                value = name,
                onValueChange = { name = it.take(40); error = null },
                placeholder = "e.g. Ammi",
                isError = error != null && name.trim().isEmpty()
            )
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Require a PIN",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textPrimary
                    )
                    Text(
                        "4 digits, asked when opening this profile",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
                AppSwitch(checked = pinEnabled, onCheckedChange = { pinEnabled = it; error = null })
            }
            if (pinEnabled) {
                Spacer(Modifier.height(10.dp))
                LabeledField(
                    label = if (hasExistingPin) "New PIN (leave blank to keep current)" else "Choose a 4-digit PIN",
                    value = pin,
                    onValueChange = { raw -> pin = raw.filter { it.isDigit() }.take(4); error = null },
                    placeholder = "••••",
                    keyboardType = KeyboardType.NumberPassword,
                    visualTransformation = PasswordVisualTransformation(),
                    isError = error != null && pin.length != 4
                )
            }
            if (error != null) {
                Spacer(Modifier.height(8.dp))
                Text(error.orEmpty(), color = colors.error, style = MaterialTheme.typography.bodySmall)
            }
            if (allowArchive) {
                Spacer(Modifier.height(12.dp))
                SoftButton(
                    text = "Archive profile",
                    onClick = onArchive,
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = colors.errorContainer,
                    contentColor = colors.error,
                    height = 46.dp
                )
            }
        }
    )
}

@Composable
private fun PinPromptDialog(
    profileName: String,
    onDismiss: () -> Unit,
    onSubmit: (String, (Boolean) -> Unit) -> Unit
) {
    val colors = PillboxDesign.colors
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    PillboxDialog(
        title = "Enter PIN for $profileName",
        confirmLabel = "Unlock",
        confirmEnabled = pin.length == 4,
        onConfirm = {
            onSubmit(pin) { ok ->
                if (!ok) {
                    error = "Incorrect PIN. Try again."
                    pin = ""
                }
            }
        },
        onDismiss = onDismiss,
        content = {
            LabeledField(
                label = "4-digit PIN",
                value = pin,
                onValueChange = { raw -> pin = raw.filter { it.isDigit() }.take(4); error = null },
                placeholder = "••••",
                keyboardType = KeyboardType.NumberPassword,
                visualTransformation = PasswordVisualTransformation(),
                isError = error != null
            )
            if (error != null) {
                Spacer(Modifier.height(8.dp))
                Text(error.orEmpty(), color = colors.error, style = MaterialTheme.typography.bodySmall)
            }
        }
    )
}
