package com.pillbox.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.pillbox.app.domain.ScheduleEngine
import com.pillbox.app.domain.model.MedicationWithSchedule
import com.pillbox.app.domain.model.formatQuantityWithUnit
import com.pillbox.app.ui.components.Avatar
import com.pillbox.app.ui.components.EmptyState
import com.pillbox.app.ui.components.IconActionButton
import com.pillbox.app.ui.components.MedicineGlyph
import com.pillbox.app.ui.components.PillTag
import com.pillbox.app.ui.components.PillboxCard
import com.pillbox.app.ui.theme.PillboxDesign
import com.pillbox.app.ui.theme.PillboxShapes
import com.pillbox.app.ui.theme.SystemBarsIcons
import com.pillbox.app.ui.viewmodel.MedFilter
import com.pillbox.app.ui.viewmodel.MedSort
import com.pillbox.app.ui.viewmodel.MedicinesUiState
import com.pillbox.app.ui.viewmodel.MedicinesViewModel

/**
 * Medication list with search, sorting, profile filter, All/Active/Paused/Archived views and the
 * prominent add button. The layout mirrors the mock-up list screen.
 */
@Composable
fun MedicinesScreen(
    onOpenMedicine: (Long) -> Unit,
    onAddMedication: () -> Unit,
    onOpenFamily: () -> Unit,
    onOpenInventory: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: MedicinesViewModel = hiltViewModel()
) {
    val colors = PillboxDesign.colors
    val state by viewModel.uiState.collectAsState()
    var menuOpen by remember { mutableStateOf(false) }
    var sortMenuOpen by remember { mutableStateOf(false) }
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
        ) {
            // Title row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 6.dp, top = 2.dp)
                    .height(54.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Medicines",
                    style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold, fontSize = 24.sp),
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                IconActionButton(
                    icon = if (state.searchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                    contentDescription = if (state.searchOpen) "Close search" else "Search medicines",
                    onClick = viewModel::toggleSearch,
                    tint = colors.textPrimary
                )
                Box {
                    IconActionButton(
                        icon = Icons.Rounded.MoreVert,
                        contentDescription = "Medicines menu",
                        onClick = { menuOpen = true },
                        tint = colors.textPrimary
                    )
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Inventory & refills") },
                            leadingIcon = { Icon(Icons.Rounded.Inventory2, contentDescription = null) },
                            onClick = { menuOpen = false; onOpenInventory() }
                        )
                        DropdownMenuItem(
                            text = { Text("Family profiles") },
                            leadingIcon = { Icon(Icons.Rounded.Group, contentDescription = null) },
                            onClick = { menuOpen = false; onOpenFamily() }
                        )
                        DropdownMenuItem(
                            text = { Text("Sort medicines") },
                            leadingIcon = { Icon(Icons.Rounded.MoreVert, contentDescription = null) },
                            onClick = { menuOpen = false; sortMenuOpen = true }
                        )
                        DropdownMenuItem(
                            text = { Text("Settings") },
                            leadingIcon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                            onClick = { menuOpen = false; onOpenSettings() }
                        )
                    }
                    DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                        MedSort.entries.forEach { sort ->
                            DropdownMenuItem(
                                text = { Text(sort.label) },
                                leadingIcon = {
                                    if (state.sort == sort) {
                                        Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = colors.primary)
                                    } else null
                                },
                                onClick = {
                                    viewModel.setSort(sort)
                                    sortMenuOpen = false
                                }
                            )
                        }
                    }
                }
            }

            // Current profile stays unmistakable in real data; the sample demo mirrors the
            // reference screen (title, chips, list) without the extra pill row.
            if (!state.demoMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(top = 2.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clip(PillboxShapes.pill)
                            .background(colors.surface)
                            .border(1.dp, colors.outline, PillboxShapes.pill)
                            .clickable(role = Role.Button, onClick = onOpenFamily)
                            .padding(start = 4.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Avatar(profile = state.profile, size = 26.dp)
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = state.profile?.name ?: "Profile",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.textPrimary
                        )
                        Spacer(Modifier.width(2.dp))
                        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Switch profile", tint = colors.textSecondary, modifier = Modifier.size(17.dp))
                    }
                }
            }

            if (state.searchOpen) {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = viewModel::setQuery,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    singleLine = true,
                    placeholder = { Text("Search by name or brand", color = colors.textTertiary) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.textSecondary) },
                    trailingIcon = {
                        IconButton(onClick = { viewModel.setQuery("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = colors.textSecondary)
                        }
                    },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, color = colors.textPrimary),
                    shape = PillboxShapes.pill,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.primary,
                        unfocusedBorderColor = colors.outline,
                        focusedContainerColor = colors.surface,
                        unfocusedContainerColor = colors.surface,
                        cursorColor = colors.primary
                    )
                )
            }

            // Filter chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MedFilter.entries.filter { filter ->
                    filter != MedFilter.ARCHIVED || (state.counts[MedFilter.ARCHIVED] ?: 0) > 0
                }.forEach { filter ->
                    val selected = state.filter == filter
                    val count = state.counts[filter] ?: 0
                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(PillboxShapes.pill)
                            .clickable(role = Role.Tab, onClick = { viewModel.setFilter(filter) })
                            .padding(horizontal = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(PillboxShapes.pill)
                                .background(if (selected) colors.surfaceMintStrong else colors.surfaceAlt)
                                .padding(horizontal = 14.dp, vertical = 9.dp)
                        ) {
                            Text(
                                text = "${filter.label} ($count)",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    fontSize = 12.5.sp
                                ),
                                color = if (selected) colors.primary else colors.textSecondary
                            )
                        }
                    }
                }
            }

            // List or empty state
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                when {
                    state.loading -> {
                        CircularProgressIndicator(
                            color = colors.primary,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                    state.visible.isEmpty() -> {
                        val hasQuery = state.query.isNotBlank()
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center
                        ) {
                            EmptyState(
                                icon = Icons.Rounded.Medication,
                                title = when {
                                    hasQuery -> "No matches"
                                    state.filter == MedFilter.PAUSED -> "No paused medicines"
                                    state.filter == MedFilter.ARCHIVED -> "No archived medicines"
                                    else -> "No medicines yet"
                                },
                                message = when {
                                    hasQuery -> "Nothing matches \"${state.query.trim()}\" in this view."
                                    state.filter == MedFilter.PAUSED -> "Medicines you pause will wait here with their history intact."
                                    state.filter == MedFilter.ARCHIVED -> "Archived medicines keep their records and can be restored anytime."
                                    else -> "Add a medicine, its prescribed dose and schedule. Everything stays on this device."
                                },
                                actionLabel = when {
                                    hasQuery -> "Clear search"
                                    state.filter == MedFilter.ALL || state.filter == MedFilter.ACTIVE -> "Add medication"
                                    else -> null
                                },
                                onAction = when {
                                    hasQuery -> ({ viewModel.setQuery("") })
                                    state.filter == MedFilter.ALL || state.filter == MedFilter.ACTIVE -> onAddMedication
                                    else -> null
                                }
                            )
                        }
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 106.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(state.visible, key = { it.medication.id }) { item ->
                                MedicineCard(item = item) { onOpenMedicine(item.medication.id) }
                            }
                        }
                    }
                }
            }
        }

        // Add medication FAB
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 18.dp)
                .size(56.dp)
                .shadow(8.dp, CircleShape)
                .clip(CircleShape)
                .background(colors.primary)
                .clickable(role = Role.Button, onClick = onAddMedication),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Rounded.Add,
                contentDescription = "Add medication",
                tint = colors.onPrimary,
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

@Composable
private fun MedicineCard(item: MedicationWithSchedule, onClick: () -> Unit) {
    val colors = PillboxDesign.colors
    val med = item.medication
    val balance = item.balance
    val scheduleLabel = when {
        item.spec.type == com.pillbox.app.domain.model.ScheduleType.DAILY -> "Daily"
        item.spec.type == com.pillbox.app.domain.model.ScheduleType.SELECTED_WEEKDAYS &&
            (item.spec.weekdaysMask and 0b1111111) == 0b1111111 -> "Daily"
        else -> ScheduleEngine.describe(item.spec)
    }
    val subtitle = listOf(item.strengthLabel, item.doseLabel, scheduleLabel)
        .filter { it.isNotBlank() }
        .joinToString(" · ")
    val stockLine = when {
        balance == null || !balance.tracked -> "Stock not tracked"
        balance.quantity <= 0.0 -> "Out of stock"
        balance.isLow -> "${formatQuantityWithUnit(balance.quantity, balance.unit.ifBlank { med.doseUnit })} left · Low stock"
        else -> "${formatQuantityWithUnit(balance.quantity, balance.unit.ifBlank { med.doseUnit })} left"
    }
    val statusLabel = when {
        med.isArchived -> "Archived"
        !med.isActive -> "Paused"
        else -> "Active"
    }
    PillboxCard(
        shape = PillboxShapes.cardSmall,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        onClick = onClick
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MedicineGlyph(med = med, size = 46.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = med.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
                    color = colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val showStateLine = med.isArchived || !med.isActive || balance?.isLow == true
                if (showStateLine) {
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "$statusLabel · $stockLine",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium, fontSize = 11.sp),
                            color = when {
                                med.isArchived -> colors.textTertiary
                                balance?.isLow == true -> colors.warningText
                                !med.isActive -> colors.warningText
                                else -> colors.textSecondary
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (med.isArchived) {
                            Spacer(Modifier.width(6.dp))
                            PillTag("Archived", containerColor = colors.surfaceAlt, contentColor = colors.textSecondary)
                        } else if (!med.isActive) {
                            Spacer(Modifier.width(6.dp))
                            PillTag("Paused", containerColor = colors.warningContainer, contentColor = colors.warningText)
                        }
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.textTertiary, modifier = Modifier.size(22.dp))
        }
    }
}
