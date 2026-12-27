package com.pillbox.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pillbox.app.R
import com.pillbox.app.data.local.FamilyProfileEntity
import com.pillbox.app.ui.theme.BrandColors
import com.pillbox.app.ui.theme.PillboxDesign
import com.pillbox.app.ui.theme.PillboxShapes
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

// -------------------------------------------------------------------------------------------------
// Surfaces & buttons
// -------------------------------------------------------------------------------------------------

@Composable
fun PillboxCard(
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = PillboxShapes.card,
    containerColor: Color = PillboxDesign.colors.surface,
    borderColor: Color = PillboxDesign.colors.outline.copy(alpha = 0.7f),
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val base = modifier
        .clip(shape)
        .background(containerColor)
        .then(
            if (onClick != null) {
                Modifier.clickable(role = Role.Button, onClick = onClick)
            } else Modifier
        )
        .border(1.dp, borderColor, shape)
        .padding(contentPadding)
    Column(modifier = base, content = content)
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    leadingIcon: ImageVector? = null
) {
    val colors = PillboxDesign.colors
    val height = if (PillboxDesign.simplified) 60.dp else 56.dp
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(PillboxShapes.button)
            .background(if (enabled) colors.primary else colors.primary.copy(alpha = 0.4f))
            .clickable(
                enabled = enabled && !loading,
                role = Role.Button,
                onClick = onClick
            )
            .semantics { role = Role.Button },
        contentAlignment = Alignment.Center
    ) {
        if (loading) {
            CircularProgressIndicator(
                color = colors.onPrimary,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(24.dp)
            )
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                if (leadingIcon != null) {
                    Icon(leadingIcon, contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = text,
                    color = colors.onPrimary,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = if (PillboxDesign.simplified) 17.sp else 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                )
            }
        }
    }
}

@Composable
fun GradientPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null
) {
    val height = if (PillboxDesign.simplified) 62.dp else 58.dp
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(PillboxShapes.button)
            .background(
                brush = Brush.horizontalGradient(
                    listOf(BrandColors.ReminderButtonStart, BrandColors.ReminderButtonEnd)
                )
            )
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (leadingIcon != null) {
                Icon(leadingIcon, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(10.dp))
            }
            Text(
                text = text,
                color = Color.White,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold, fontSize = 20.sp)
            )
        }
    }
}

@Composable
fun SoftButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    containerColor: Color = PillboxDesign.colors.surfaceAlt,
    contentColor: Color = PillboxDesign.colors.textPrimary,
    enabled: Boolean = true,
    height: Dp = if (PillboxDesign.simplified) 58.dp else 54.dp
) {
    val shape = PillboxShapes.optionCard
    Box(
        modifier = modifier
            .height(height)
            .clip(shape)
            .background(if (enabled) containerColor else containerColor.copy(alpha = 0.5f))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 16.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                color = if (enabled) contentColor else contentColor.copy(alpha = 0.5f),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = if (PillboxDesign.simplified) 16.sp else 15.sp
                ),
                maxLines = 2,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun IconActionButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = PillboxDesign.colors.textPrimary,
    enabled: Boolean = true,
    filled: Boolean = false,
    iconSize: Dp = 24.dp
) {
    val colors = PillboxDesign.colors
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .then(if (filled) Modifier.background(colors.surfaceAlt) else Modifier)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) tint else tint.copy(alpha = 0.35f),
            modifier = Modifier.size(iconSize)
        )
    }
}

// -------------------------------------------------------------------------------------------------
// Top bar, tags, text fields
// -------------------------------------------------------------------------------------------------

@Composable
fun PillboxTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val colors = PillboxDesign.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = colors.textPrimary,
                    modifier = Modifier.size(24.dp)
                )
            }
        } else {
            Spacer(Modifier.width(10.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, fontSize = 20.sp),
            color = colors.textPrimary,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        actions()
    }
}

@Composable
fun PillTag(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = PillboxDesign.colors.surfaceMint,
    contentColor: Color = PillboxDesign.colors.primary
) {
    Box(
        modifier = modifier
            .clip(PillboxShapes.pill)
            .background(containerColor)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            color = contentColor,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
        )
    }
}

@Composable
fun SectionTitle(
    text: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = PillboxDesign.colors.textPrimary,
            modifier = Modifier.weight(1f)
        )
        trailing?.invoke()
    }
}

@Composable
fun LabeledField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    enabled: Boolean = true,
    isError: Boolean = false,
    supportingText: String? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingIcon: (@Composable () -> Unit)? = null
) {
    val colors = PillboxDesign.colors
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = colors.textPrimary
        )
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            enabled = enabled,
            singleLine = singleLine,
            placeholder = {
                if (placeholder.isNotEmpty()) {
                    Text(placeholder, color = colors.textTertiary, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp))
                }
            },
            textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, color = colors.textPrimary),
            shape = PillboxShapes.field,
            isError = isError,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            visualTransformation = visualTransformation,
            trailingIcon = trailingIcon,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = colors.primary,
                unfocusedBorderColor = if (isError) colors.error else colors.outline,
                disabledBorderColor = colors.divider,
                focusedContainerColor = colors.surface,
                unfocusedContainerColor = colors.surface,
                disabledContainerColor = colors.surfaceAlt,
                cursorColor = colors.primary,
                focusedTextColor = colors.textPrimary,
                unfocusedTextColor = colors.textPrimary,
                disabledTextColor = colors.textSecondary,
                errorBorderColor = colors.error
            )
        )
        if (supportingText != null) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = supportingText,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                color = if (isError) colors.error else colors.textSecondary
            )
        }
    }
}

// -------------------------------------------------------------------------------------------------
// Dialogs, switches, toggles
// -------------------------------------------------------------------------------------------------

@Composable
fun PillboxDialog(
    title: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    message: String? = null,
    dismissLabel: String = "Cancel",
    confirmEnabled: Boolean = true,
    destructive: Boolean = false,
    showDismiss: Boolean = true,
    content: (@Composable ColumnScope.() -> Unit)? = null
) {
    val colors = PillboxDesign.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        shape = PillboxShapes.card,
        containerColor = colors.surface,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = colors.textPrimary
            )
        },
        text = {
            Column {
                if (message != null) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
                if (content != null) {
                    if (message != null) Spacer(Modifier.height(12.dp))
                    content()
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = confirmEnabled) {
                Text(
                    text = confirmLabel,
                    color = when {
                        !confirmEnabled -> colors.textTertiary
                        destructive -> colors.error
                        else -> colors.primary
                    },
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = if (showDismiss) {
            {
                TextButton(onClick = onDismiss) {
                    Text(dismissLabel, color = colors.textSecondary)
                }
            }
        } else null
    )
}

@Composable
fun AppSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val colors = PillboxDesign.colors
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        enabled = enabled,
        colors = SwitchDefaults.colors(
            checkedThumbColor = colors.onPrimary,
            checkedTrackColor = colors.primary,
            checkedBorderColor = colors.primary,
            uncheckedThumbColor = colors.surface,
            uncheckedTrackColor = colors.surfaceAlt,
            uncheckedBorderColor = colors.outline
        )
    )
}

@Composable
fun OptionRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null
) {
    val colors = PillboxDesign.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(PillboxShapes.inner)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .border(1.6.dp, if (selected) colors.primary else colors.textTertiary, CircleShape)
                .padding(4.dp),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(colors.primary)
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal),
                color = colors.textPrimary
            )
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
            }
        }
    }
}

@Composable
fun SegmentedToggle(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = PillboxDesign.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(PillboxShapes.pill)
            .background(colors.surfaceAlt)
            .padding(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
                    .clip(PillboxShapes.pill)
                    .background(if (selected) colors.surfaceMintStrong else Color.Transparent)
                    .clickable(role = Role.Tab, onClick = { onSelect(index) })
                    .semantics { this.selected = selected },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = if (selected) colors.primary else colors.textSecondary
                )
            }
        }
    }
}

// -------------------------------------------------------------------------------------------------
// Progress, avatars, empty states
// -------------------------------------------------------------------------------------------------

@Composable
fun CircularProgress(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 78.dp,
    strokeWidth: Dp = 8.dp,
    trackColor: Color = PillboxDesign.colors.surfaceAlt,
    content: @Composable BoxScope.() -> Unit = {}
) {
    val colors = PillboxDesign.colors
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            val stroke = strokeWidth.toPx()
            val inset = stroke / 2f
            val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            val sweep = 360f * progress.coerceIn(0f, 1f)
            if (sweep > 0f) {
                rotate(-90f) {
                    drawArc(
                        brush = Brush.sweepGradient(listOf(colors.primary, colors.primaryBright, colors.primary)),
                        startAngle = 0f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }
            }
        }
        content()
    }
}

@Composable
fun Avatar(profile: FamilyProfileEntity?, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val colors = PillboxDesign.colors
    val resId = when (profile?.avatarKey) {
        "hadi" -> R.drawable.avatar_hadi
        "ammi" -> R.drawable.avatar_ammi
        "ahmed" -> R.drawable.avatar_ahmed
        else -> null
    }
    if (resId != null) {
        Image(
            painter = painterResource(resId),
            contentDescription = profile?.name?.let { "Profile photo of $it" },
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(CircleShape)
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(colors.surfaceMintStrong),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initialsFor(profile?.name),
                color = colors.primaryDark,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
        }
    }
}

fun initialsFor(name: String?): String {
    val parts = name.orEmpty().trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    return when {
        parts.isEmpty() -> "?"
        parts.size == 1 -> parts[0].take(2).uppercase(Locale.US)
        else -> (parts[0].first().toString() + parts[1].first().toString()).uppercase(Locale.US)
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val colors = PillboxDesign.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(colors.surfaceMint),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.height(14.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(message, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary, textAlign = TextAlign.Center)
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(16.dp))
            SoftButton(
                text = actionLabel,
                onClick = onAction,
                modifier = Modifier.width(220.dp),
                containerColor = colors.primary,
                contentColor = colors.onPrimary
            )
        }
    }
}

// -------------------------------------------------------------------------------------------------
// Date & time pickers
// -------------------------------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimePickerDialogCompat(
    title: String,
    initialMinutes: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    val state = rememberTimePickerState(
        initialHour = (initialMinutes / 60) % 24,
        initialMinute = initialMinutes % 60,
        is24Hour = false
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = PillboxShapes.card,
        containerColor = PillboxDesign.colors.surface,
        title = { Text(title, style = MaterialTheme.typography.titleMedium, color = PillboxDesign.colors.textPrimary) },
        text = { TimePicker(state = state) },
        confirmButton = {
            TextButton(onClick = { onConfirm(state.hour * 60 + state.minute) }) {
                Text("Set time", color = PillboxDesign.colors.primary, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = PillboxDesign.colors.textSecondary)
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePickerDialogCompat(
    title: String,
    initialDate: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit
) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initialDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                val millis = state.selectedDateMillis
                if (millis != null) {
                    onConfirm(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())
                } else onDismiss()
            }) {
                Text("Select", color = PillboxDesign.colors.primary, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = PillboxDesign.colors.textSecondary) }
        },
        shape = PillboxShapes.card,
        colors = androidx.compose.material3.DatePickerDefaults.colors(
            containerColor = PillboxDesign.colors.surface,
            titleContentColor = PillboxDesign.colors.textSecondary,
            headlineContentColor = PillboxDesign.colors.textPrimary,
            weekdayContentColor = PillboxDesign.colors.textSecondary,
            subheadContentColor = PillboxDesign.colors.textPrimary,
            navigationContentColor = PillboxDesign.colors.textSecondary,
            yearContentColor = PillboxDesign.colors.textPrimary,
            currentYearContentColor = PillboxDesign.colors.primary,
            selectedYearContentColor = PillboxDesign.colors.onPrimary,
            selectedYearContainerColor = PillboxDesign.colors.primary,
            dayContentColor = PillboxDesign.colors.textPrimary,
            selectedDayContentColor = PillboxDesign.colors.onPrimary,
            selectedDayContainerColor = PillboxDesign.colors.primary,
            todayContentColor = PillboxDesign.colors.primary,
            todayDateBorderColor = PillboxDesign.colors.primary
        )
    ) {
        DatePicker(state = state, title = { Text(title, modifier = Modifier.padding(start = 16.dp, top = 12.dp)) })
    }
}

// -------------------------------------------------------------------------------------------------
// Bottom navigation
// -------------------------------------------------------------------------------------------------

enum class MainTab(val route: String, val label: String, val icon: ImageVector) {
    TODAY("today", "Today", Icons.Rounded.Home),
    MEDICINES("medicines", "Medicines", Icons.Rounded.Medication),
    HISTORY("history", "History", Icons.Rounded.IosShare),
    MORE("settings", "More", Icons.Rounded.Menu)
}

@Composable
fun PillboxBottomBar(
    currentTab: MainTab?,
    onSelect: (MainTab) -> Unit
) {
    val colors = PillboxDesign.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.navBg)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(colors.divider)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(64.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MainTab.entries.forEach { tab ->
                val selected = tab == currentTab
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(role = Role.Tab, onClick = { onSelect(tab) })
                        .semantics {
                            this.selected = selected
                            contentDescription = tab.label
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = null,
                        tint = if (selected) colors.primary else colors.textSecondary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        color = if (selected) colors.primary else colors.textSecondary,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            fontSize = 10.5.sp
                        )
                    )
                }
            }
        }
    }
}

// -------------------------------------------------------------------------------------------------
// Small helpers
// -------------------------------------------------------------------------------------------------

@Composable
fun ChevronRight(modifier: Modifier = Modifier, tint: Color = PillboxDesign.colors.textSecondary) {
    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = tint, modifier = modifier.size(22.dp))
}

@Composable
fun CheckBadge(modifier: Modifier = Modifier, size: Dp = 26.dp) {
    val colors = PillboxDesign.colors
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(colors.primary),
        contentAlignment = Alignment.Center
    ) {
        Icon(Icons.Rounded.Check, contentDescription = "Taken", tint = colors.onPrimary, modifier = Modifier.size(size * 0.62f))
    }
}

private val shortDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US)
fun LocalDate.shortLabel(): String = format(shortDateFormatter)
