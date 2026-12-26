package com.pillbox.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pillbox.app.ui.components.AppLogo
import com.pillbox.app.ui.components.LabeledField
import com.pillbox.app.ui.components.PrimaryButton
import com.pillbox.app.ui.theme.PillboxDesign
import com.pillbox.app.ui.theme.SystemBarsIcons
import com.pillbox.app.ui.viewmodel.AppViewModel

/**
 * Shown over the whole app when the active profile is PIN-protected and has not been unlocked in
 * this process. The PIN is verified against the locally stored PBKDF2 hash.
 */
@Composable
fun ProfileLockScreen(appViewModel: AppViewModel) {
    val colors = PillboxDesign.colors
    val profile by appViewModel.activeProfile.collectAsState()
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }
    SystemBarsIcons(darkIcons = !colors.isDark)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AppLogo(size = 72.dp)
            Spacer(Modifier.height(18.dp))
            Text(
                text = profile?.displayName ?: "Pillbox",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = colors.textPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "This profile is PIN protected. Enter the 4-digit PIN to continue.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(18.dp))
            LabeledField(
                label = "4-digit PIN",
                value = pin,
                onValueChange = { raw ->
                    pin = raw.filter { it.isDigit() }.take(4)
                    error = null
                },
                placeholder = "••••",
                keyboardType = KeyboardType.NumberPassword,
                visualTransformation = PasswordVisualTransformation(),
                isError = error != null,
                supportingText = error
            )
            Spacer(Modifier.height(16.dp))
            PrimaryButton(
                text = "Unlock",
                onClick = {
                    if (pin.length != 4 || checking) return@PrimaryButton
                    checking = true
                    appViewModel.unlockActiveProfile(pin) { ok ->
                        checking = false
                        if (!ok) {
                            error = "Incorrect PIN. Try again."
                            pin = ""
                        }
                    }
                },
                enabled = pin.length == 4 && !checking,
                loading = checking
            )
            Spacer(Modifier.height(12.dp))
            Text(
                "A profile PIN deters casual switching on a shared device. It does not encrypt the database.",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 17.sp),
                color = colors.textTertiary,
                textAlign = TextAlign.Center
            )
        }
    }
}
