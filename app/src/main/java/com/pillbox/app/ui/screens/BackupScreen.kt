package com.pillbox.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.pillbox.app.ui.components.LabeledField
import com.pillbox.app.ui.components.PillboxCard
import com.pillbox.app.ui.components.PillboxDialog
import com.pillbox.app.ui.components.PillboxTopBar
import com.pillbox.app.ui.components.PrimaryButton
import com.pillbox.app.ui.components.SoftButton
import com.pillbox.app.ui.theme.PillboxDesign
import com.pillbox.app.ui.theme.SystemBarsIcons
import com.pillbox.app.ui.viewmodel.BackupViewModel
import com.pillbox.app.util.formatDateTime
import java.time.LocalDate

private enum class PassphraseMode { CREATE, RESTORE }

/**
 * Encrypted local backup and explicit restore through Android's Storage Access Framework.
 * No INTERNET permission is needed; the chosen document is written/read directly by the app.
 */
@Composable
fun BackupScreen(
    onBack: () -> Unit,
    viewModel: BackupViewModel = hiltViewModel()
) {
    val colors = PillboxDesign.colors
    val state by viewModel.uiState.collectAsState()
    var passphraseMode by remember { mutableStateOf<PassphraseMode?>(null) }
    var exportPassphrase by remember { mutableStateOf<String?>(null) }
    var restoreUri by remember { mutableStateOf<Uri?>(null) }
    SystemBarsIcons(darkIcons = !colors.isDark)

    val createDocument = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val passphrase = exportPassphrase
        exportPassphrase = null
        if (uri != null && passphrase != null) {
            viewModel.export(uri, passphrase)
        }
    }
    val openDocument = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            restoreUri = uri
            passphraseMode = PassphraseMode.RESTORE
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        PillboxTopBar(title = "Backup & restore", onBack = onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "backup_intro") {
                PillboxCard(
                    containerColor = colors.surfaceMint,
                    borderColor = colors.surfaceMintStrong,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Text(
                        "Encrypted, portable, local.",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        "A backup contains every profile, medicine, schedule, dose event, inventory transaction and setting. It is encrypted on this phone with AES-256-GCM using a passphrase you choose, then saved wherever you pick in Android's document picker. The same file restores on this phone or a new one — Pillbox never sees or stores your passphrase, so it cannot be recovered if forgotten.",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 18.5.sp),
                        color = colors.textSecondary
                    )
                }
            }

            item(key = "backup_status") {
                PillboxCard(contentPadding = PaddingValues(16.dp)) {
                    Text(
                        "Last backup on this device",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textSecondary
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = state.lastBackupAt?.let { formatDateTime(it) } ?: "No backup created yet",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
                        color = colors.textPrimary
                    )
                    if (state.busy) {
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(color = colors.primary, strokeWidth = 2.5.dp, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Working with your encrypted file…", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                        }
                    }
                }
            }

            item(key = "backup_export") {
                Column {
                    PrimaryButton(
                        text = "Create encrypted backup",
                        onClick = { passphraseMode = PassphraseMode.CREATE },
                        enabled = !state.busy,
                        loading = state.busy,
                        leadingIcon = Icons.Rounded.CloudUpload
                    )
                    Spacer(Modifier.height(10.dp))
                    SoftButton(
                        text = "Restore from backup",
                        onClick = { openDocument.launch(arrayOf("application/json", "application/octet-stream", "text/plain", "*/*")) },
                        icon = Icons.Rounded.CloudDownload,
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = colors.surfaceMint,
                        contentColor = colors.primary,
                        enabled = !state.busy,
                        height = 56.dp
                    )
                }
            }

            item(key = "backup_notes") {
                PillboxCard(containerColor = colors.surfaceAlt, borderColor = colors.outline.copy(alpha = 0.4f)) {
                    Text(
                        "Good to know",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        "• Restoring replaces all current Pillbox data with the contents of the backup. Create a fresh backup first if you might want today's data back.\n" +
                            "• A wrong passphrase or a damaged file leaves your current data untouched and explains what went wrong.\n" +
                            "• After restoring, profiles that use a PIN require that PIN again.\n" +
                            "• Demo-mode backups restore the sample demo environment as Demo; real backups restore your own records and settings.\n" +
                            "• Files stay wherever you save them. Pillbox cannot reach or upload them on its own.",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 18.sp),
                        color = colors.textSecondary
                    )
                }
            }
        }
    }

    when (passphraseMode) {
        PassphraseMode.CREATE -> PassphraseDialog(
            title = "Choose a backup passphrase",
            confirmLabel = "Choose file location",
            requireConfirm = true,
            onDismiss = { passphraseMode = null },
            onConfirm = { passphrase ->
                passphraseMode = null
                exportPassphrase = passphrase
                val suggested = "pillbox-backup-${LocalDate.now()}.json"
                createDocument.launch(suggested)
            }
        )
        PassphraseMode.RESTORE -> {
            val uri = restoreUri
            if (uri != null) {
                PassphraseDialog(
                    title = "Enter backup passphrase",
                    confirmLabel = "Restore backup",
                    requireConfirm = false,
                    onDismiss = { passphraseMode = null; restoreUri = null },
                    onConfirm = { passphrase ->
                        passphraseMode = null
                        val target = uri
                        restoreUri = null
                        viewModel.restore(target, passphrase)
                    }
                )
            }
        }
        null -> Unit
    }
}

@Composable
private fun PassphraseDialog(
    title: String,
    confirmLabel: String,
    requireConfirm: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val colors = PillboxDesign.colors
    var passphrase by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var showMismatch by remember { mutableStateOf(false) }
    val lengthOk = passphrase.length >= 4
    val matchOk = !requireConfirm || confirmation == passphrase
    PillboxDialog(
        title = title,
        confirmLabel = confirmLabel,
        confirmEnabled = lengthOk && matchOk,
        onConfirm = {
            if (!lengthOk) return@PillboxDialog
            if (requireConfirm && confirmation != passphrase) {
                showMismatch = true
            } else {
                onConfirm(passphrase)
            }
        },
        onDismiss = onDismiss,
        content = {
            Text(
                if (requireConfirm) {
                    "Use at least 4 characters. You will need this exact passphrase to restore the backup; it is never stored and cannot be reset by Pillbox."
                } else {
                    "Enter the passphrase you chose when creating this encrypted backup."
                },
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 18.sp),
                color = colors.textSecondary
            )
            Spacer(Modifier.height(12.dp))
            LabeledField(
                label = "Passphrase",
                value = passphrase,
                onValueChange = { passphrase = it.take(64); showMismatch = false },
                placeholder = "At least 4 characters",
                keyboardType = KeyboardType.Password,
                visualTransformation = PasswordVisualTransformation(),
                supportingText = if (passphrase.isNotEmpty() && !lengthOk) "Use at least 4 characters" else null,
                isError = passphrase.isNotEmpty() && !lengthOk
            )
            if (requireConfirm) {
                Spacer(Modifier.height(10.dp))
                LabeledField(
                    label = "Confirm passphrase",
                    value = confirmation,
                    onValueChange = { confirmation = it.take(64); showMismatch = false },
                    placeholder = "Type it again",
                    keyboardType = KeyboardType.Password,
                    visualTransformation = PasswordVisualTransformation(),
                    isError = showMismatch,
                    supportingText = if (showMismatch) "The passphrases do not match" else null
                )
            }
        }
    )
}
