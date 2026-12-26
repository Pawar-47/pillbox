package com.pillbox.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.pillbox.app.domain.model.ReportData
import com.pillbox.app.ui.components.EmptyState
import com.pillbox.app.ui.components.PillboxCard
import com.pillbox.app.ui.components.PillboxTopBar
import com.pillbox.app.ui.components.PrimaryButton
import com.pillbox.app.ui.components.SoftButton
import com.pillbox.app.ui.theme.PillboxDesign
import com.pillbox.app.ui.theme.SystemBarsIcons
import com.pillbox.app.ui.viewmodel.ReportViewModel
import com.pillbox.app.util.formatDateLong
import com.pillbox.app.util.formatDateTime

/**
 * Native preview of the doctor-ready report before it is written as a PDF through the Storage
 * Access Framework. The PDF is generated locally from the same ReportData shown here.
 */
@Composable
fun ReportPreviewScreen(
    onBack: () -> Unit,
    viewModel: ReportViewModel = hiltViewModel()
) {
    val colors = PillboxDesign.colors
    val state by viewModel.state.collectAsState()
    SystemBarsIcons(darkIcons = !colors.isDark)
    val createDocument = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) viewModel.savePdf(uri)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        PillboxTopBar(title = "Report preview", onBack = onBack)
        val report = state.report
        when {
            state.loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = colors.primary)
                }
            }
            report == null -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyState(
                        icon = Icons.Rounded.Description,
                        title = "Report not available",
                        message = "Create a profile and add medicines first. A report is built from your locally stored records.",
                        actionLabel = "Go back",
                        onAction = onBack
                    )
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "report_header") {
                        ReportHeaderCard(report)
                    }
                    item(key = "report_formula") {
                        Text(
                            "Adherence = (taken on time + taken late) ÷ (taken on time + taken late + skipped + missed). Pending and as-needed doses are excluded. This preview reflects only the records stored on this device.",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 17.sp),
                            color = colors.textSecondary
                        )
                    }
                    item(key = "report_meds") {
                        PillboxCard(contentPadding = PaddingValues(16.dp)) {
                            Text(
                                "Medications (${report.medications.size})",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.textPrimary
                            )
                            Spacer(Modifier.height(6.dp))
                            if (report.medications.isEmpty()) {
                                Text("No active or paused medicines for this profile.", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                            } else {
                                report.medications.forEachIndexed { index, med ->
                                    if (index > 0) {
                                        HorizontalDivider(color = colors.divider, modifier = Modifier.padding(vertical = 8.dp))
                                    }
                                    Text(
                                        text = listOf(med.name, med.strengthLabel).filter { it.isNotBlank() }.joinToString(" "),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
                                        color = colors.textPrimary
                                    )
                                    Text(
                                        text = "${med.formLabel} · ${med.statusLabel} · ${med.doseLabel}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary
                                    )
                                    Text("Schedule: ${med.scheduleText}", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                                    Text("Instruction: ${med.instruction}", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                                    Text("Treatment: ${med.startDate} → ${med.endDate}", style = MaterialTheme.typography.bodySmall, color = colors.textTertiary)
                                    Text("Stock: ${med.stockText}", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                                }
                            }
                        }
                    }
                    if (report.inventory.isNotEmpty()) {
                        item(key = "report_inventory") {
                            PillboxCard(contentPadding = PaddingValues(16.dp)) {
                                Text(
                                    "Inventory / refill summary",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.textPrimary
                                )
                                Spacer(Modifier.height(6.dp))
                                report.inventory.forEach { item ->
                                    Text(
                                        text = "${item.name}: ${item.quantityText} · ${item.daysText}" + if (item.isLow) " · LOW STOCK" else "",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium, fontSize = 13.sp),
                                        color = if (item.isLow) colors.warningText else colors.textPrimary
                                    )
                                    Text(item.thresholdText, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                                    Spacer(Modifier.height(4.dp))
                                }
                            }
                        }
                    }
                    item(key = "report_events_title") {
                        Text(
                            "Dose event history (${report.events.size})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
                            color = colors.textPrimary
                        )
                    }
                    if (report.events.isEmpty()) {
                        item(key = "report_events_empty") {
                            PillboxCard(contentPadding = PaddingValues(14.dp)) {
                                Text(
                                    "No resolved dose events in this period.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary
                                )
                            }
                        }
                    } else {
                        items(report.events.take(25), key = { "${it.timestamp}-${it.medicationName}-${it.statusLabel}" }) { event ->
                            PillboxCard(
                                shape = com.pillbox.app.ui.theme.PillboxShapes.optionCard,
                                contentPadding = PaddingValues(12.dp)
                            ) {
                                Text(
                                    text = "${event.medicationName} · ${event.doseLabel}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp),
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = "${event.dateText} · ${event.statusLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = when {
                                        event.statusLabel.contains("Missed") -> colors.warningText
                                        event.statusLabel.contains("Skipped") -> colors.textSecondary
                                        else -> colors.primary
                                    }
                                )
                                if (event.note.isNotBlank()) {
                                    Text(event.note, style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp), color = colors.textTertiary)
                                }
                            }
                        }
                        if (report.events.size > 25) {
                            item(key = "report_events_more") {
                                Text(
                                    "Preview shows the first 25 of ${report.events.size} events. The PDF includes every event in the reporting period.",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                                    color = colors.textSecondary
                                )
                            }
                        }
                    }
                }

                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                    PrimaryButton(
                        text = if (state.saving) "Saving PDF…" else "Save PDF",
                        onClick = {
                            val safeName = report.profileName.replace(Regex("[^A-Za-z0-9]+"), "-").trim('-').ifBlank { "profile" }
                            createDocument.launch("pillbox-report-$safeName-${report.fromDate}-to-${report.toDate}.pdf")
                        },
                        loading = state.saving,
                        leadingIcon = Icons.Rounded.Description
                    )
                    Spacer(Modifier.height(6.dp))
                    SoftButton(
                        text = "Back to preview options",
                        onClick = onBack,
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = colors.surface,
                        contentColor = colors.primary,
                        height = 44.dp
                    )
                }
            }
        }
    }
}

@Composable
private fun ReportHeaderCard(report: ReportData) {
    val colors = PillboxDesign.colors
    val summary = report.summary
    PillboxCard(
        containerColor = colors.surfaceMint,
        borderColor = colors.surfaceMintStrong,
        contentPadding = PaddingValues(16.dp)
    ) {
        Text(
            "Medication report",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = colors.primary
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = report.profileName,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = 20.sp),
            color = colors.textPrimary
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "${formatDateLong(report.fromDate)} – ${formatDateLong(report.toDate)} · ${report.periodDays} days",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
            color = colors.textSecondary
        )
        Text(
            text = "Generated ${formatDateTime(report.generatedAt)}",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
            color = colors.textTertiary
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = summary.adherencePercent?.let { "$it% adherence" } ?: "No resolved doses yet",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold, fontSize = 22.sp),
            color = colors.textPrimary
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "${summary.takenTotal} taken (${summary.takenOnTime} on time, ${summary.takenLate} late) · ${summary.skipped} skipped · ${summary.missed} missed" +
                if (summary.pending > 0) " · ${summary.pending} pending" else "",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 18.sp),
            color = colors.textSecondary
        )
    }
}
