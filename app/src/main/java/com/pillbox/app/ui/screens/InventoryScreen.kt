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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Warning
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.pillbox.app.domain.InventoryEstimator
import com.pillbox.app.domain.ScheduleEngine
import com.pillbox.app.domain.model.MedicationWithSchedule
import com.pillbox.app.domain.model.ScheduleType
import com.pillbox.app.domain.model.formatQuantityWithUnit
import com.pillbox.app.ui.components.EmptyState
import com.pillbox.app.ui.components.MedicineGlyph
import com.pillbox.app.ui.components.PillTag
import com.pillbox.app.ui.components.PillboxCard
import com.pillbox.app.ui.components.PillboxTopBar
import com.pillbox.app.ui.components.SoftButton
import com.pillbox.app.ui.components.StockAction
import com.pillbox.app.ui.components.StockActionDialog
import com.pillbox.app.ui.theme.PillboxDesign
import com.pillbox.app.ui.theme.PillboxShapes
import com.pillbox.app.ui.theme.SystemBarsIcons
import com.pillbox.app.ui.viewmodel.InventoryItem
import com.pillbox.app.ui.viewmodel.InventoryViewModel

private data class StockDialogTarget(
    val bundle: MedicationWithSchedule,
    val action: StockAction
)

/**
 * Dedicated inventory view: current quantity, low-stock threshold, estimated days remaining using
 * future scheduled doses, and Add / Correct / Discard actions that each write a transaction.
 */
@Composable
fun InventoryScreen(
    onBack: () -> Unit,
    onOpenMedicine: (Long) -> Unit,
    viewModel: InventoryViewModel = hiltViewModel()
) {
    val colors = PillboxDesign.colors
    val state by viewModel.uiState.collectAsState()
    var dialogTarget by remember { mutableStateOf<StockDialogTarget?>(null) }
    SystemBarsIcons(darkIcons = !colors.isDark)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        PillboxTopBar(title = "Inventory & refills", onBack = onBack)

        when {
            state.loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = colors.primary)
                }
            }
            state.items.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyState(
                        icon = Icons.Rounded.Inventory2,
                        title = "No medicines to track",
                        message = "Add a medicine and choose to track its stock. You will then see quantities, days remaining and low-stock alerts here."
                    )
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item(key = "inventory_intro") {
                        PillboxCard(
                            containerColor = colors.surfaceMint,
                            borderColor = colors.surfaceMintStrong,
                            contentPadding = PaddingValues(14.dp)
                        ) {
                            Text(
                                text = if (state.demoMode) "Demo inventory · ${state.profile?.name ?: "Profile"}" else "For ${state.profile?.name ?: "this profile"}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.primary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Stock changes only when a dose is confirmed taken, or when you add, correct or discard stock. Skipped and missed doses never reduce stock. Days remaining are estimated from future scheduled doses, not a once-daily assumption.",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 17.5.sp),
                                color = colors.textSecondary
                            )
                        }
                    }
                    if (state.lowStockCount > 0) {
                        item(key = "low_stock_banner") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(colors.warningContainer, PillboxShapes.optionCard)
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Warning, contentDescription = null, tint = colors.warningText, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = if (state.lowStockCount == 1) "1 medicine is at or below its low-stock threshold." else "${state.lowStockCount} medicines are at or below their low-stock thresholds.",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium, fontSize = 12.5.sp),
                                    color = colors.warningText
                                )
                            }
                        }
                    }
                    items(state.items, key = { it.bundle.medication.id }) { item ->
                        InventoryCard(
                            item = item,
                            onOpen = { onOpenMedicine(item.bundle.medication.id) },
                            onAction = { action -> dialogTarget = StockDialogTarget(item.bundle, action) }
                        )
                    }
                }
            }
        }
    }

    val target = dialogTarget
    if (target != null) {
        val med = target.bundle.medication
        val balance = target.bundle.balance
        val unit = balance?.unit?.takeIf { it.isNotBlank() } ?: med.doseUnit
        StockActionDialog(
            action = target.action,
            itemName = med.name,
            unit = unit,
            currentQuantity = if (balance?.tracked == true) balance.quantity else 0.0,
            tracked = balance?.tracked == true,
            onDismiss = { dialogTarget = null },
            onConfirm = { amount, note ->
                dialogTarget = null
                when (target.action) {
                    StockAction.ADD -> viewModel.addStock(med.id, amount, note)
                    StockAction.CORRECT -> viewModel.correctStock(med.id, amount, note)
                    StockAction.DISCARD -> viewModel.discardStock(med.id, amount, note)
                }
            }
        )
    }
}

@Composable
private fun InventoryCard(
    item: InventoryItem,
    onOpen: () -> Unit,
    onAction: (StockAction) -> Unit
) {
    val colors = PillboxDesign.colors
    val bundle = item.bundle
    val med = bundle.medication
    val balance = bundle.balance
    val tracked = balance?.tracked == true
    val unit = balance?.unit?.takeIf { it.isNotBlank() } ?: med.doseUnit
    val asNeeded = bundle.spec.type == ScheduleType.AS_NEEDED
    PillboxCard(
        shape = PillboxShapes.cardSmall,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MedicineGlyph(med = med, size = 42.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = listOf(med.name, bundle.strengthLabel).filter { it.isNotBlank() }.joinToString(" "),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
                    color = colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = ScheduleEngine.describe(bundle.spec),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
            if (!med.isActive) {
                PillTag("Paused", containerColor = colors.warningContainer, contentColor = colors.warningText)
            }
        }
        Spacer(Modifier.height(10.dp))
        if (tracked && balance != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = formatQuantityWithUnit(balance.quantity, unit),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = 19.sp),
                        color = colors.textPrimary
                    )
                    Text(
                        text = InventoryEstimator.daysText(item.daysRemaining, true, asNeeded),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (balance.isLow) colors.warningText else colors.textSecondary
                    )
                }
                if (balance.isLow) {
                    PillTag(
                        text = if (balance.quantity <= 0.0) "Out of stock" else "Low stock",
                        containerColor = colors.warningContainer,
                        contentColor = colors.warningText
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "Low-stock alert at ${formatQuantityWithUnit(balance.lowStockThreshold, unit)}",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                color = colors.textSecondary
            )
        } else {
            Text(
                "Stock not tracked for this medicine.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SoftButton(
                text = "Add stock",
                onClick = { onAction(StockAction.ADD) },
                modifier = Modifier.weight(1f),
                containerColor = colors.surfaceMint,
                contentColor = colors.primary,
                height = 46.dp
            )
            SoftButton(
                text = "Correct",
                onClick = { onAction(StockAction.CORRECT) },
                modifier = Modifier.weight(1f),
                height = 46.dp
            )
            SoftButton(
                text = "Discard",
                onClick = { onAction(StockAction.DISCARD) },
                modifier = Modifier.weight(1f),
                height = 46.dp,
                enabled = tracked
            )
        }
        Spacer(Modifier.height(6.dp))
        SoftButton(
            text = "Open medicine details",
            onClick = onOpen,
            modifier = Modifier.fillMaxWidth(),
            containerColor = colors.surface,
            contentColor = colors.primary,
            height = 44.dp
        )
    }
}
