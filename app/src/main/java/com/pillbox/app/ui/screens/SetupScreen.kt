package com.pillbox.app.ui.screens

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.pillbox.app.domain.model.TextSizeSetting
import com.pillbox.app.domain.model.ThemeMode
import com.pillbox.app.ui.components.AppSwitch
import com.pillbox.app.ui.components.LabeledField
import com.pillbox.app.ui.components.PillboxCard
import com.pillbox.app.ui.components.PillboxDialog
import com.pillbox.app.ui.components.PrimaryButton
import com.pillbox.app.ui.components.SegmentedToggle
import com.pillbox.app.ui.theme.PillboxDesign
import com.pillbox.app.ui.theme.PillboxShapes
import com.pillbox.app.ui.theme.SystemBarsIcons
import com.pillbox.app.ui.viewmodel.SetupStartMode
import com.pillbox.app.ui.viewmodel.SetupViewModel

@Composable
fun SetupScreen(
    onFinished: () -> Unit,
    viewModel: SetupViewModel = hiltViewModel()
) {
    val colors = PillboxDesign.colors
    val state by viewModel.state.collectAsState()
    SystemBarsIcons(darkIcons = !colors.isDark)

    LaunchedEffect(state.finished) {
        if (state.finished) onFinished()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(18.dp))
            Text(
                text = "Set up Pillbox",
                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                color = colors.textPrimary
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Everything stays on this device. You can change these choices later in Settings.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )

            Spacer(Modifier.height(22.dp))
            SectionLabel("How would you like to begin?")
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StartModeCard(
                    title = "Start fresh",
                    description = "Your own profile and an empty medicine list.",
                    icon = Icons.Rounded.Person,
                    selected = state.mode == SetupStartMode.FRESH,
                    onClick = { viewModel.setMode(SetupStartMode.FRESH) },
                    modifier = Modifier.weight(1f)
                )
                StartModeCard(
                    title = "Explore demo",
                    description = "Hadi's sample family, clearly marked Demo.",
                    icon = Icons.Rounded.Group,
                    selected = state.mode == SetupStartMode.DEMO,
                    onClick = { viewModel.setMode(SetupStartMode.DEMO) },
                    modifier = Modifier.weight(1f)
                )
            }

            if (state.mode == SetupStartMode.FRESH) {
                Spacer(Modifier.height(18.dp))
                LabeledField(
                    label = "Your name",
                    value = state.name,
                    onValueChange = viewModel::setName,
                    placeholder = "e.g. Hadi",
                    supportingText = "Shown on Today and used for reports."
                )
                Spacer(Modifier.height(14.dp))
                LabeledField(
                    label = "Family member (optional)",
                    value = state.familyName,
                    onValueChange = viewModel::setFamilyName,
                    placeholder = "e.g. Ammi",
                    supportingText = "Leave blank to add family members later. Each profile keeps separate medicines and history."
                )
            } else {
                Spacer(Modifier.height(16.dp))
                PillboxCard(containerColor = colors.surfaceMint, borderColor = colors.surfaceMintStrong) {
                    Text(
                        "Demo environment",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "• Three sample profiles: Hadi, Ammi and Ahmed\n• Sample medicines, stock and one month of sample history\n• Clearly labelled Demo throughout the app\n• Reminders are previewed in-app; real alarms run in your own data",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 19.sp),
                        color = colors.textSecondary
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
            SectionLabel("Appearance")
            Spacer(Modifier.height(10.dp))
            SegmentedToggle(
                options = ThemeMode.entries.map { it.label.replace("System default", "System") },
                selectedIndex = state.themeMode.ordinal,
                onSelect = { viewModel.setThemeMode(ThemeMode.entries[it]) }
            )
            Spacer(Modifier.height(16.dp))
            SectionLabel("Text size")
            Spacer(Modifier.height(10.dp))
            SegmentedToggle(
                options = listOf("Small", "Default", "Large", "XL"),
                selectedIndex = state.textSize.ordinal,
                onSelect = { viewModel.setTextSize(TextSizeSetting.entries[it]) }
            )
            Spacer(Modifier.height(12.dp))
            PillboxCard(
                shape = PillboxShapes.optionCard,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Simplified layout",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textPrimary
                        )
                        Text(
                            "Larger buttons and reduced visual density.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                    AppSwitch(checked = state.simplifiedLayout, onCheckedChange = viewModel::setSimplified)
                }
            }
            Spacer(Modifier.height(16.dp))
            SectionLabel("Language")
            Spacer(Modifier.height(10.dp))
            SegmentedToggle(
                options = listOf("System default", "English"),
                selectedIndex = if (state.language == "en") 1 else 0,
                onSelect = { viewModel.setLanguage(if (it == 1) "en" else "system") }
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Pillbox currently speaks English. The language choice is stored so new languages can follow without changing your data.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )

            if (state.error != null) {
                Spacer(Modifier.height(16.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(PillboxShapes.inner)
                        .background(colors.errorContainer)
                        .padding(12.dp)
                ) {
                    Text(state.error.orEmpty(), color = colors.error, style = MaterialTheme.typography.bodyMedium)
                }
            }
            Spacer(Modifier.height(20.dp))
        }

        Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            PrimaryButton(
                text = when (state.mode) {
                    SetupStartMode.DEMO -> "Explore demo"
                    SetupStartMode.FRESH -> "Start using Pillbox"
                },
                onClick = viewModel::finish,
                loading = state.saving
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
        color = PillboxDesign.colors.textPrimary
    )
}

@Composable
private fun StartModeCard(
    title: String,
    description: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PillboxDesign.colors
    Column(
        modifier = modifier
            .clip(PillboxShapes.optionCard)
            .background(if (selected) colors.surfaceMint else colors.surface)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) colors.primary else colors.outline,
                shape = PillboxShapes.optionCard
            )
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (selected) colors.primary else colors.surfaceAlt),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) colors.onPrimary else colors.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.weight(1f))
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(colors.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = colors.onPrimary, modifier = Modifier.size(14.dp))
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = colors.textPrimary)
        Spacer(Modifier.height(4.dp))
        Text(description, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
    }
}
