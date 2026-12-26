package com.pillbox.app.ui.screens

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteForever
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pillbox.app.ui.components.PillTag
import com.pillbox.app.ui.components.PillboxCard
import com.pillbox.app.ui.components.PillboxDialog
import com.pillbox.app.ui.components.PillboxTopBar
import com.pillbox.app.ui.components.SoftButton
import com.pillbox.app.ui.theme.PillboxDesign
import com.pillbox.app.ui.theme.PillboxShapes
import com.pillbox.app.ui.theme.SystemBarsIcons
import com.pillbox.app.ui.viewmodel.AppViewModel

/**
 * Plain-language privacy explanation stored in the app itself. Also the place to erase all data.
 */
@Composable
fun PrivacyScreen(
    appViewModel: AppViewModel,
    onBack: () -> Unit,
    onOpenBackup: () -> Unit
) {
    val colors = PillboxDesign.colors
    val prefs by appViewModel.preferences.collectAsState()
    var confirmErase by remember { mutableStateOf(false) }
    SystemBarsIcons(darkIcons = !colors.isDark)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        PillboxTopBar(title = "Privacy & data", onBack = onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "privacy_intro") {
                PillboxCard(
                    containerColor = colors.surfaceMint,
                    borderColor = colors.surfaceMintStrong,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Text(
                        "Local-first. Strictly offline.",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        "Pillbox keeps your profiles, medicines, schedules, doses, stock and history in a private database on this phone. There is no account, no cloud sync, no analytics, no advertising SDK — and Pillbox does not request the INTERNET permission at all.",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 18.5.sp),
                        color = colors.textSecondary
                    )
                }
            }

            item(key = "privacy_permissions") {
                PrivacySection(
                    title = "Permissions Pillbox may ask for",
                    body = "• Notifications — show medication reminders (Android 13 and later).\n" +
                        "• Exact alarms — optional special access for precise timing. Without it Pillbox uses Android's inexact fallback and tells you so in Reminder health.\n" +
                        "• Boot completed — restore alarms after a restart.\n" +
                        "• Vibrate — optional reminder vibration.\n\n" +
                        "No contacts, location, camera, microphone or storage permission is requested. Saving backups and PDF reports uses Android's document picker, which needs no permission."
                )
            }

            item(key = "privacy_protection") {
                PrivacySection(
                    title = "Protection on this device",
                    body = "The database lives in Android's app-private storage, protected by the phone's lock screen and the operating system's app sandbox. Exported backups are encrypted with AES-256-GCM using a passphrase that only you know; Pillbox never stores that passphrase. Profile PINs are hashed with PBKDF2 and deter casual switching on a shared device — they do not encrypt the database. Anyone with access to your unlocked phone or a rooted device may be able to read app data. If that matters to you, keep a device lock and use encrypted backups."
                )
            }

            item(key = "privacy_control") {
                PrivacySection(
                    title = "Your control",
                    body = "Edit or archive profiles, pause or archive medicines, correct dose records, add or discard stock, export encrypted backups, generate PDF reports locally, or erase everything below. Nothing leaves this phone unless you choose to save or share a file. Pillbox is free with no medication or profile limits and no paid features."
                )
            }

            item(key = "privacy_data") {
                PillboxCard(contentPadding = PaddingValues(16.dp)) {
                    if (prefs?.demoMode == true) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            PillTag("Demo")
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Sample data is currently active",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.textPrimary
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Hadi, Ammi, Ahmed and their records are clearly labelled sample data. Exiting demo erases them and returns Pillbox to first-time setup.",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.sp),
                            color = colors.textSecondary
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                    SoftButton(
                        text = "Backup & restore",
                        onClick = onOpenBackup,
                        icon = Icons.Rounded.CloudUpload,
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = colors.surfaceAlt,
                        contentColor = colors.primary,
                        height = 50.dp
                    )
                    Spacer(Modifier.height(8.dp))
                    SoftButton(
                        text = "Erase all app data",
                        onClick = { confirmErase = true },
                        icon = Icons.Rounded.DeleteForever,
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = colors.errorContainer,
                        contentColor = colors.error,
                        height = 50.dp
                    )
                }
            }

            item(key = "privacy_footer") {
                Text(
                    "This privacy information is stored locally with the app and is available offline. Pillbox is a medication reminder tool, not a medical device or a substitute for professional advice.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 17.sp),
                    color = colors.textTertiary,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }
    }

    if (confirmErase) {
        PillboxDialog(
            title = "Erase all app data?",
            message = "Every profile, medicine, schedule, dose event, inventory transaction and setting on this device will be deleted. This cannot be undone unless you have an encrypted backup. PDF and backup files already saved in your Files app are not deleted.",
            confirmLabel = "Erase everything",
            destructive = true,
            onConfirm = {
                confirmErase = false
                appViewModel.eraseAllData()
            },
            onDismiss = { confirmErase = false }
        )
    }
}

@Composable
private fun PrivacySection(title: String, body: String) {
    val colors = PillboxDesign.colors
    PillboxCard(contentPadding = PaddingValues(16.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
            color = colors.textPrimary
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 18.5.sp),
            color = colors.textSecondary
        )
    }
}
