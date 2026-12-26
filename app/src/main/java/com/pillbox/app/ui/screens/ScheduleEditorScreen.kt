package com.pillbox.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.pillbox.app.ui.components.PillTag
import com.pillbox.app.ui.components.PillboxTopBar
import com.pillbox.app.ui.components.PrimaryButton
import com.pillbox.app.ui.components.ScheduleFormFields
import com.pillbox.app.ui.theme.PillboxDesign
import com.pillbox.app.ui.theme.SystemBarsIcons
import com.pillbox.app.ui.viewmodel.ScheduleEditorViewModel

/**
 * Standalone Schedule screen matching the mock-up panel (radio list, time rows with − / +, Save).
 * Also the place where an existing medicine's schedule is edited without touching past records.
 */
@Composable
fun ScheduleEditorScreen(
    onBack: () -> Unit,
    viewModel: ScheduleEditorViewModel = hiltViewModel()
) {
    val colors = PillboxDesign.colors
    val state by viewModel.state.collectAsState()
    SystemBarsIcons(darkIcons = !colors.isDark)

    LaunchedEffect(state.finished) {
        if (state.finished) onBack()
    }
    BackHandler(onBack = onBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        PillboxTopBar(title = "Schedule", onBack = onBack)
        when {
            state.loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = colors.primary)
                }
            }
            else -> {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp)
                ) {
                    Spacer(Modifier.height(6.dp))
                    if (state.medName.isNotBlank()) {
                        PillTag(text = "For ${state.medName}", containerColor = colors.surfaceMint, contentColor = colors.primary)
                        Spacer(Modifier.height(10.dp))
                    }
                    Text(
                        "Changes apply only to future doses. Doses already taken, skipped or missed keep their records untouched.",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 18.sp),
                        color = colors.textSecondary
                    )
                    Spacer(Modifier.height(14.dp))
                    ScheduleFormFields(
                        form = state.form,
                        onScheduleChange = viewModel::updateSchedule,
                        error = state.error
                    )
                    Spacer(Modifier.height(18.dp))
                }
                Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                    PrimaryButton(
                        text = "Save",
                        onClick = viewModel::save,
                        loading = state.saving,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
