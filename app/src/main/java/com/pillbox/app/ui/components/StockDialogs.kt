package com.pillbox.app.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pillbox.app.domain.model.formatNumber
import com.pillbox.app.domain.model.formatQuantityWithUnit
import com.pillbox.app.domain.model.pluralizeUnit
import com.pillbox.app.ui.theme.PillboxDesign

enum class StockAction(val title: String, val confirmLabel: String) {
    ADD("Add stock", "Add stock"),
    CORRECT("Correct stock", "Save quantity"),
    DISCARD("Discard stock", "Record discard")
}

/**
 * One dialog for all inventory movements. Every confirmed action becomes an inventory transaction
 * in the local database; stock is never edited silently.
 */
@Composable
fun StockActionDialog(
    action: StockAction,
    itemName: String,
    unit: String,
    currentQuantity: Double,
    tracked: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Double, String?) -> Unit
) {
    val colors = PillboxDesign.colors
    val safeUnit = unit.ifBlank { "unit" }
    var value by remember(action, currentQuantity) {
        mutableStateOf(if (action == StockAction.CORRECT) formatNumber(currentQuantity) else "")
    }
    var note by remember(action) { mutableStateOf("") }
    val parsed = value.trim().toDoubleOrNull()
    val valid = when (action) {
        StockAction.ADD, StockAction.DISCARD -> parsed != null && parsed > 0.0
        StockAction.CORRECT -> parsed != null && parsed >= 0.0
    }
    val message = when (action) {
        StockAction.ADD -> "$itemName currently has ${formatQuantityWithUnit(currentQuantity, safeUnit)}. Enter how much to add."
        StockAction.CORRECT -> "$itemName currently has ${formatQuantityWithUnit(currentQuantity, safeUnit)}. Enter the counted quantity."
        StockAction.DISCARD -> "$itemName currently has ${formatQuantityWithUnit(currentQuantity, safeUnit)}. Enter how much was discarded or expired."
    }
    PillboxDialog(
        title = action.title,
        message = message,
        confirmLabel = action.confirmLabel,
        confirmEnabled = valid,
        onConfirm = {
            val amount = parsed ?: return@PillboxDialog
            onConfirm(amount, note.trim().takeIf { it.isNotEmpty() })
        },
        onDismiss = onDismiss,
        content = {
            LabeledField(
                label = when (action) {
                    StockAction.ADD -> "Quantity to add (${pluralizeUnit(2.0, safeUnit)})"
                    StockAction.CORRECT -> "Counted quantity (${pluralizeUnit(2.0, safeUnit)})"
                    StockAction.DISCARD -> "Quantity to discard (${pluralizeUnit(2.0, safeUnit)})"
                },
                value = value,
                onValueChange = { raw ->
                    val filtered = raw.filter { it.isDigit() || it == '.' }
                    val firstDot = filtered.indexOf('.')
                    value = if (firstDot == -1) filtered.take(7)
                    else (filtered.substring(0, firstDot + 1) + filtered.substring(firstDot + 1).filter { it.isDigit() }).take(8)
                },
                placeholder = if (action == StockAction.CORRECT) "0" else "e.g. 30",
                keyboardType = KeyboardType.Decimal,
                isError = value.isNotBlank() && !valid
            )
            Spacer(Modifier.height(10.dp))
            LabeledField(
                label = "Note (optional)",
                value = note,
                onValueChange = { note = it.take(120) },
                placeholder = when (action) {
                    StockAction.ADD -> "e.g. pharmacy refill"
                    StockAction.CORRECT -> "e.g. monthly count"
                    StockAction.DISCARD -> "e.g. expired"
                }
            )
            if (!tracked) {
                Spacer(Modifier.height(8.dp))
                Text(
                    "Adding stock will start tracking inventory for this medicine.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        }
    )
}
