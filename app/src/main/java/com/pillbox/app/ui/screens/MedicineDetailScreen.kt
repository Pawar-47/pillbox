package com.pillbox.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.pillbox.app.data.local.ScheduledDoseEntity
import com.pillbox.app.domain.DoseRules
import com.pillbox.app.domain.InventoryEstimator
import com.pillbox.app.domain.ScheduleEngine
import com.pillbox.app.domain.model.MedicationWithSchedule
import com.pillbox.app.domain.model.ScheduleType
import com.pillbox.app.domain.model.formatQuantityWithUnit
import com.pillbox.app.ui.components.ChevronRight
import com.pillbox.app.ui.components.EmptyState
import com.pillbox.app.ui.components.HeroCapsule
import com.pillbox.app.ui.components.PillTag
import com.pillbox.app.ui.components.PillboxCard
import com.pillbox.app.ui.components.PillboxDialog
import com.pillbox.app.ui.components.SectionTitle
import com.pillbox.app.ui.components.SoftButton
import com.pillbox.app.ui.components.StockAction
import com.pillbox.app.ui.components.StockActionDialog
import com.pillbox.app.ui.theme.PillboxDesign
import com.pillbox.app.ui.theme.PillboxShapes
import com.pillbox.app.ui.theme.SystemBarsIcons
import com.pillbox.app.ui.viewmodel.MedicineDetailViewModel
import com.pillbox.app.util.formatDateLong
import com.pillbox.app.util.formatDateShort
import com.pillbox.app.util.formatTime
import java.time.LocalDate

/**
 * Medication detail: mock-up summary card and action tiles, plus real prescribed-dose, treatment,
 * inventory and recent-history sections. Pause/resume/archive never delete historical records.
 */
@Composable
fun MedicineDetailScreen(
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    onEditSchedule: (Long) -> Unit,
    onOpenHistory: () -> Unit,
    onOpenReminder: (String) -> Unit,
    viewModel: MedicineDetailViewModel = hiltViewModel()
) {
    val colors = PillboxDesign.colors
    val state by viewModel.uiState.collectAsState()
    var menuOpen by remember { mutableStateOf(false) }
    var confirmArchive by remember { mutableStateOf(false) }
    var stockAction by remember { mutableStateOf<StockAction?>(null) }
    SystemBarsIcons(darkIcons = !colors.isDark)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
                }
                Spacer(Modifier.weight(1f))
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "Medicine options", tint = colors.textPrimary)
                    }
                    val bundle = state.bundle
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        if (bundle != null) {
                            DropdownMenuItem(
                                text = { Text("Edit medicine") },
                                leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                onClick = { menuOpen = false; onEdit(bundle.medication.id) }
                            )
                            DropdownMenuItem(
                                text = { Text("Edit schedule") },
                                leadingIcon = { Icon(Icons.Rounded.Schedule, contentDescription = null) },
                                onClick = { menuOpen = false; onEditSchedule(bundle.medication.id) }
                            )
                            state.nextDose?.let { next ->
                                DropdownMenuItem(
                                    text = { Text("Open reminder") },
                                    leadingIcon = { Icon(Icons.Rounded.NotificationsActive, contentDescription = null) },
                                    onClick = { menuOpen = false; onOpenReminder(next.occurrenceKey) }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("View history") },
                                leadingIcon = { Icon(Icons.Rounded.History, contentDescription = null) },
                                onClick = { menuOpen = false; onOpenHistory() }
                            )
                            if (bundle.medication.isArchived) {
                                DropdownMenuItem(
                                    text = { Text("Restore from archive") },
                                    leadingIcon = { Icon(Icons.Rounded.CheckCircle, contentDescription = null) },
                                    onClick = { menuOpen = false; viewModel.setArchived(false) }
                                )
                            } else {
                                DropdownMenuItem(
                                    text = { Text("Archive medicine") },
                                    leadingIcon = { Icon(Icons.Rounded.Archive, contentDescription = null) },
                                    onClick = { menuOpen = false; confirmArchive = true }
                                )
                            }
                        }
                    }
                }
            }

            when {
                state.loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = colors.primary)
                    }
                }
                state.bundle == null -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        EmptyState(
                            icon = Icons.Rounded.Inventory2,
                            title = "Medicine not found",
                            message = "This medicine may have been removed from this profile.",
                            actionLabel = "Go back",
                            onAction = onBack
                        )
                    }
                }
                else -> {
                    val bundle = state.bundle!!
                    val med = bundle.medication
                    val balance = bundle.balance
                    val asNeeded = bundle.spec.type == ScheduleType.AS_NEEDED
                    val trackedBalance = balance?.takeIf { it.tracked }
                    val unit = balance?.unit?.takeIf { it.isNotBlank() } ?: med.doseUnit
                    val stockValue = when {
                        trackedBalance == null -> "Stock not tracked"
                        trackedBalance.quantity <= 0.0 -> "0 ${com.pillbox.app.domain.model.pluralizeUnit(0.0, unit)} · out of stock"
                        else -> "${formatQuantityWithUnit(trackedBalance.quantity, unit)} (${InventoryEstimator.daysCompact(state.daysRemaining, true, asNeeded)})"
                    }
                    val statusLabel = when {
                        med.isArchived -> "Archived"
                        !med.isActive -> "Paused"
                        else -> "Active"
                    }
                    val scheduleText = buildString {
                        append(ScheduleEngine.detail(bundle.spec))
                        bundle.spec.endEpochDay?.let { append(" · until ${formatDateShort(LocalDate.ofEpochDay(it))}") }
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 2.dp, bottom = 30.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item(key = "header") {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                HeroCapsule(size = 104.dp, shadowAlpha = if (colors.isDark) 0.35f else 0.14f)
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = med.name,
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 24.sp
                                    ),
                                    color = colors.textPrimary,
                                    textAlign = TextAlign.Center
                                )
                                if (bundle.strengthLabel.isNotBlank()) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = bundle.strengthLabel,
                                        style = MaterialTheme.typography.headlineSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 20.sp
                                        ),
                                        color = colors.textPrimary,
                                        textAlign = TextAlign.Center
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                PillTag(
                                    text = statusLabel,
                                    containerColor = when {
                                        med.isArchived -> colors.surfaceAlt
                                        !med.isActive -> colors.warningContainer
                                        else -> colors.surfaceMint
                                    },
                                    contentColor = when {
                                        med.isArchived -> colors.textSecondary
                                        !med.isActive -> colors.warningText
                                        else -> colors.primary
                                    }
                                )
                            }
                        }

                        item(key = "summary_card") {
                            PillboxCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
                                DetailRow(
                                    icon = Icons.Rounded.Schedule,
                                    title = "Schedule",
                                    value = scheduleText
                                )
                                HorizontalDivider(color = colors.divider)
                                DetailRow(
                                    icon = Icons.Rounded.Restaurant,
                                    title = "Instruction",
                                    value = med.instruction.ifBlank { "No specific instruction" }
                                )
                                HorizontalDivider(color = colors.divider)
                                DetailRow(
                                    icon = if (trackedBalance?.isLow == true) Icons.Rounded.Warning else Icons.Rounded.Inventory2,
                                    title = "Stock",
                                    value = stockValue,
                                    valueColor = if (trackedBalance?.isLow == true) colors.warningText else colors.textPrimary
                                )
                            }
                        }

                        item(key = "actions") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (med.isArchived) {
                                    DetailActionTile(
                                        icon = Icons.Rounded.CheckCircle,
                                        label = "Restore",
                                        onClick = { viewModel.setArchived(false) },
                                        modifier = Modifier.weight(1f)
                                    )
                                } else {
                                    DetailActionTile(
                                        icon = if (med.isActive) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        label = if (med.isActive) "Pause" else "Resume",
                                        onClick = viewModel::toggleActive,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                DetailActionTile(
                                    icon = Icons.Rounded.Edit,
                                    label = "Edit",
                                    onClick = { onEdit(med.id) },
                                    modifier = Modifier.weight(1f)
                                )
                                DetailActionTile(
                                    icon = Icons.Rounded.MoreHoriz,
                                    label = "More",
                                    onClick = { menuOpen = true },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        if (asNeeded && !med.isArchived) {
                            item(key = "prn_action") {
                                SoftButton(
                                    text = "Log an as-needed dose now",
                                    onClick = viewModel::logAsNeeded,
                                    icon = Icons.Rounded.Add,
                                    modifier = Modifier.fillMaxWidth(),
                                    containerColor = colors.primary,
                                    contentColor = colors.onPrimary
                                )
                            }
                        }

                        item(key = "dose_section") {
                            Column {
                                SectionTitle("Dose & treatment")
                                Spacer(Modifier.height(8.dp))
                                PillboxCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)) {
                                    KeyValueRow("Prescribed dose", bundle.doseLabel)
                                    KeyValueRow("Form", med.form.label + if (med.brand.isNotBlank()) " · ${med.brand}" else "")
                                    KeyValueRow("Strength", bundle.strengthLabel.ifBlank { "Not specified" })
                                    val next = state.nextDose
                                    KeyValueRow(
                                        "Next dose",
                                        when {
                                            next != null -> "${formatDateShort(LocalDate.ofEpochDay(next.scheduledEpochDay))} · ${formatTime(next.scheduledMinute)}"
                                            asNeeded -> "As needed — log it when taken"
                                            med.isArchived -> "Not scheduled while archived"
                                            !med.isActive -> "Paused"
                                            else -> "No upcoming doses"
                                        },
                                        valueColor = if (next != null && DoseRules.isOverdue(next, System.currentTimeMillis()) && !state.demoMode) colors.warningText else colors.textPrimary
                                    )
                                    KeyValueRow(
                                        "Treatment",
                                        buildString {
                                            append("Starts ${formatDateLong(LocalDate.ofEpochDay(bundle.spec.startEpochDay))}")
                                            append(" · ")
                                            append(bundle.spec.endEpochDay?.let { "ends ${formatDateLong(LocalDate.ofEpochDay(it))}" } ?: "ongoing")
                                        }
                                    )
                                }
                            }
                        }

                        item(key = "inventory_section") {
                            Column {
                                SectionTitle("Inventory")
                                Spacer(Modifier.height(8.dp))
                                PillboxCard(contentPadding = PaddingValues(16.dp)) {
                                    if (trackedBalance != null) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Column(Modifier.weight(1f)) {
                                                Text(
                                                    text = formatQuantityWithUnit(trackedBalance.quantity, unit),
                                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = 20.sp),
                                                    color = colors.textPrimary
                                                )
                                                Text(
                                                    text = InventoryEstimator.daysText(state.daysRemaining, true, asNeeded),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = if (trackedBalance.isLow) colors.warningText else colors.textSecondary
                                                )
                                            }
                                            if (trackedBalance.isLow) {
                                                PillTag(
                                                    text = if (trackedBalance.quantity <= 0.0) "Out of stock" else "Low stock",
                                                    containerColor = colors.warningContainer,
                                                    contentColor = colors.warningText
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            "Low-stock alert at ${formatQuantityWithUnit(trackedBalance.lowStockThreshold, unit)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textSecondary
                                        )
                                        Spacer(Modifier.height(12.dp))
                                    } else {
                                        Text(
                                            "Stock is not tracked for this medicine. Start tracking to see days remaining and low-stock alerts.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textSecondary
                                        )
                                        Spacer(Modifier.height(12.dp))
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        SoftButton(
                                            text = "Add stock",
                                            onClick = { stockAction = StockAction.ADD },
                                            modifier = Modifier.weight(1f),
                                            containerColor = colors.surfaceMint,
                                            contentColor = colors.primary,
                                            height = 48.dp
                                        )
                                        SoftButton(
                                            text = "Correct",
                                            onClick = { stockAction = StockAction.CORRECT },
                                            modifier = Modifier.weight(1f),
                                            height = 48.dp
                                        )
                                        SoftButton(
                                            text = "Discard",
                                            onClick = { stockAction = StockAction.DISCARD },
                                            modifier = Modifier.weight(1f),
                                            height = 48.dp
                                        )
                                    }
                                    if (state.stockHistory.isNotEmpty()) {
                                        Spacer(Modifier.height(12.dp))
                                        HorizontalDivider(color = colors.divider)
                                        Spacer(Modifier.height(10.dp))
                                        Text(
                                            "Recent stock movements",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = colors.textSecondary
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        state.stockHistory.take(6).forEach { tx ->
                                            val signed = (if (tx.delta > 0.0) "+" else "") +
                                                com.pillbox.app.domain.model.formatNumber(tx.delta) + " " +
                                                com.pillbox.app.domain.model.pluralizeUnit(kotlin.math.abs(tx.delta), tx.unit)
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 5.dp),
                                                verticalAlignment = Alignment.Top
                                            ) {
                                                Column(Modifier.weight(1f)) {
                                                    val notePart = tx.note
                                                        ?.takeIf { it.isNotBlank() && !it.equals(tx.type.label, ignoreCase = true) }
                                                        ?.let { " · $it" }
                                                        .orEmpty()
                                                    Text(
                                                        text = tx.type.label + notePart,
                                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium, fontSize = 12.sp),
                                                        color = colors.textPrimary
                                                    )
                                                    Text(
                                                        text = com.pillbox.app.util.formatDateTime(tx.timestamp),
                                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                                        color = colors.textTertiary
                                                    )
                                                }
                                                Column(horizontalAlignment = Alignment.End) {
                                                    Text(
                                                        text = signed,
                                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 12.sp),
                                                        color = if (tx.delta > 0.0) colors.primary else colors.textSecondary
                                                    )
                                                    Text(
                                                        text = "Balance ${formatQuantityWithUnit(tx.balanceAfter, tx.unit)}",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                                        color = colors.textTertiary
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "history_section") {
                            Column {
                                SectionTitle("Recent history")
                                Spacer(Modifier.height(8.dp))
                                PillboxCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)) {
                                    if (state.recent.isEmpty()) {
                                        Text(
                                            "No doses recorded for this medicine yet.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colors.textSecondary,
                                            modifier = Modifier.padding(vertical = 10.dp)
                                        )
                                    } else {
                                        state.recent.take(4).forEachIndexed { index, dose ->
                                            HistoryLine(dose = dose)
                                            if (index < minOf(3, state.recent.size - 1)) {
                                                HorizontalDivider(color = colors.divider)
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    SoftButton(
                                        text = "View full history",
                                        onClick = onOpenHistory,
                                        modifier = Modifier.fillMaxWidth(),
                                        icon = Icons.Rounded.History,
                                        height = 48.dp
                                    )
                                }
                            }
                        }
                    }

                    val action = stockAction
                    if (action != null) {
                        StockActionDialog(
                            action = action,
                            itemName = med.name,
                            unit = unit,
                            currentQuantity = trackedBalance?.quantity ?: 0.0,
                            tracked = trackedBalance != null,
                            onDismiss = { stockAction = null },
                            onConfirm = { amount, note ->
                                stockAction = null
                                when (action) {
                                    StockAction.ADD -> viewModel.addStock(amount, note)
                                    StockAction.CORRECT -> viewModel.correctStock(amount, note)
                                    StockAction.DISCARD -> viewModel.discardStock(amount, note)
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    if (confirmArchive) {
        PillboxDialog(
            title = "Archive medicine?",
            message = "Future reminders stop and the medicine moves to Archived. All past doses, stock history and reports are kept and you can restore it anytime.",
            confirmLabel = "Archive",
            onConfirm = {
                confirmArchive = false
                viewModel.setArchived(true)
            },
            onDismiss = { confirmArchive = false }
        )
    }
}

@Composable
private fun DetailRow(
    icon: ImageVector,
    title: String,
    value: String,
    valueColor: Color = PillboxDesign.colors.textPrimary
) {
    val colors = PillboxDesign.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(PillboxShapes.iconBox)
                .background(colors.surfaceMint),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp),
                color = colors.textSecondary
            )
            Spacer(Modifier.height(1.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
                color = valueColor,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DetailActionTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PillboxDesign.colors
    Column(
        modifier = modifier
            .height(74.dp)
            .clip(PillboxShapes.optionCard)
            .background(colors.surface)
            .border(1.dp, colors.outline, PillboxShapes.optionCard)
            .clickable(role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium, fontSize = 12.5.sp),
            color = colors.textPrimary
        )
    }
}

@Composable
private fun KeyValueRow(label: String, value: String, valueColor: Color = PillboxDesign.colors.textPrimary) {
    val colors = PillboxDesign.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
            color = colors.textSecondary,
            modifier = Modifier.width(112.dp)
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium, fontSize = 13.5.sp),
            color = valueColor,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun HistoryLine(dose: ScheduledDoseEntity) {
    val colors = PillboxDesign.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = "${formatDateShort(LocalDate.ofEpochDay(dose.scheduledEpochDay))} · ${formatTime(dose.scheduledMinute)}",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary
            )
            Text(
                text = "${dose.doseLabel} · " + DoseRules.statusLabelForHistory(dose),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium, fontSize = 13.5.sp),
                color = colors.textPrimary
            )
        }
        val (bg, fg) = when {
            dose.corrected -> colors.infoContainer to colors.info
            dose.status.isTaken -> colors.surfaceMint to colors.primary
            dose.status == com.pillbox.app.domain.model.DoseStatus.MISSED -> colors.warningContainer to colors.warningText
            else -> colors.surfaceAlt to colors.textSecondary
        }
        PillTag(
            text = if (dose.corrected) "Corrected" else dose.status.label,
            containerColor = bg,
            contentColor = fg
        )
    }
}
