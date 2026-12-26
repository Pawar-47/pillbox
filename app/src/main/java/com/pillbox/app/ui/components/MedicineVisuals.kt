package com.pillbox.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pillbox.app.data.local.MedicationEntity
import com.pillbox.app.domain.model.MedForm
import com.pillbox.app.ui.theme.BrandColors
import kotlin.math.min

private enum class VisualKind {
    CAPSULE_BLUE, CAPSULE_YELLOW, CAPSULE_TEAL,
    TABLET_PURPLE, TABLET_TEAL, TABLET_ORANGE,
    DROP_BLUE, BOTTLE_TEAL, GENERIC
}

private fun visualKindFor(med: MedicationEntity): VisualKind {
    val n = med.name.lowercase()
    return when {
        n.contains("metformin") -> VisualKind.CAPSULE_BLUE
        n.contains("vitamin") || n.contains("d3") || n.contains("d 3") -> VisualKind.CAPSULE_YELLOW
        n.contains("amlo") -> VisualKind.TABLET_PURPLE
        n.contains("eye") || n.contains("drop") -> VisualKind.DROP_BLUE
        med.form == MedForm.CAPSULE -> if (med.id % 2L == 0L) VisualKind.CAPSULE_TEAL else VisualKind.CAPSULE_BLUE
        med.form == MedForm.TABLET || med.form == MedForm.HALF_TABLET -> when (med.id % 3L) {
            0L -> VisualKind.TABLET_PURPLE
            1L -> VisualKind.TABLET_TEAL
            else -> VisualKind.TABLET_ORANGE
        }
        med.form == MedForm.EYE_DROPS || med.form == MedForm.EAR_DROPS || med.form == MedForm.ORAL_DROPS -> VisualKind.DROP_BLUE
        med.form == MedForm.SYRUP || med.form == MedForm.SUSPENSION -> VisualKind.BOTTLE_TEAL
        med.form == MedForm.CAPSULE -> VisualKind.CAPSULE_TEAL
        else -> when (med.id % 3L) {
            0L -> VisualKind.TABLET_PURPLE
            1L -> VisualKind.CAPSULE_TEAL
            else -> VisualKind.BOTTLE_TEAL
        }
    }
}

/** Colourful medication illustration used in lists and headers. */
@Composable
fun MedicineGlyph(med: MedicationEntity?, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val kind = med?.let { visualKindFor(it) } ?: VisualKind.GENERIC
    Canvas(modifier.size(size)) {
        val s = this.size.minDimension
        when (kind) {
            VisualKind.CAPSULE_BLUE -> drawCapsuleGlyph(
                s, Color(0xFF9FE3F2), Color(0xFF48A9D2), Color(0xFF1F79A6)
            )
            VisualKind.CAPSULE_YELLOW -> drawCapsuleGlyph(
                s, Color(0xFFFFEDB0), Color(0xFFF7C948), Color(0xFFD69B12)
            )
            VisualKind.CAPSULE_TEAL -> drawCapsuleGlyph(
                s, Color(0xFFB8F1DF), Color(0xFF3CBFA0), Color(0xFF167F69)
            )
            VisualKind.TABLET_PURPLE -> drawTabletGlyph(
                s, Color(0xFFD3B5F7), Color(0xFF9962E8), Color(0xFF6C3BC0)
            )
            VisualKind.TABLET_TEAL -> drawTabletGlyph(
                s, Color(0xFFB4EEDD), Color(0xFF3BBF9F), Color(0xFF157F68)
            )
            VisualKind.TABLET_ORANGE -> drawTabletGlyph(
                s, Color(0xFFFFD3A8), Color(0xFFF2954A), Color(0xFFC96A1F)
            )
            VisualKind.DROP_BLUE -> drawDropGlyph(
                s, Color(0xFF9DE3F6), Color(0xFF3498D0), Color(0xFF1C6EA4)
            )
            VisualKind.BOTTLE_TEAL -> drawBottleGlyph(
                s, Color(0xFFA9EADB), Color(0xFF36A88F), Color(0xFF176F5D)
            )
            VisualKind.GENERIC -> drawTabletGlyph(
                s, Color(0xFFBFE7F5), Color(0xFF5EA9C9), Color(0xFF2D7694)
            )
        }
    }
}

private fun DrawScope.drawCapsuleGlyph(s: Float, light: Color, mid: Color, dark: Color) {
    val w = s * 0.36f
    val h = s * 0.82f
    val r = w / 2f
    rotate(35f) {
        val left = center.x - w / 2f
        val top = center.y - h / 2f
        // soft shadow
        drawRoundRect(
            color = Color(0x22000000),
            topLeft = Offset(left + s * 0.03f, top + s * 0.06f),
            size = Size(w, h),
            cornerRadius = CornerRadius(r, r)
        )
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(light, mid, dark),
                start = Offset(left, top),
                end = Offset(left + w, top + h)
            ),
            topLeft = Offset(left, top),
            size = Size(w, h),
            cornerRadius = CornerRadius(r, r)
        )
        // darker lower half gives the capsule a two-part, glossy look
        clipRect(left = left, top = top + h * 0.52f, right = left + w, bottom = top + h) {
            drawRoundRect(
                color = dark.copy(alpha = 0.55f),
                topLeft = Offset(left, top),
                size = Size(w, h),
                cornerRadius = CornerRadius(r, r)
            )
        }
        // center seam
        drawLine(
            color = Color.White.copy(alpha = 0.65f),
            start = Offset(left + w * 0.06f, center.y),
            end = Offset(left + w * 0.94f, center.y),
            strokeWidth = s * 0.028f,
            cap = StrokeCap.Round
        )
        // highlight on the upper half
        drawRoundRect(
            color = Color.White.copy(alpha = 0.55f),
            topLeft = Offset(left + w * 0.22f, top + h * 0.14f),
            size = Size(w * 0.2f, h * 0.29f),
            cornerRadius = CornerRadius(w * 0.1f, w * 0.1f)
        )
    }
}

private fun DrawScope.drawTabletGlyph(s: Float, light: Color, mid: Color, dark: Color) {
    val half = s * 0.34f
    val cut = half * 0.42f
    val path = Path().apply {
        moveTo(-half + cut, -half)
        lineTo(half - cut, -half)
        lineTo(half, -half + cut)
        lineTo(half, half - cut)
        lineTo(half - cut, half)
        lineTo(-half + cut, half)
        lineTo(-half, half - cut)
        lineTo(-half, -half + cut)
        close()
    }
    withTransform({
        translate(center.x, center.y)
        rotate(20f)
    }) {
        // shadow layer
        withTransform({ translate(s * 0.025f, s * 0.055f) }) {
            drawPath(path, color = Color(0x22000000))
        }
        drawPath(
            path = path,
            brush = Brush.linearGradient(
                colors = listOf(light, mid, dark),
                start = Offset(-half, -half),
                end = Offset(half, half)
            )
        )
        // bevel highlight
        val inset = half * 0.2f
        val inner = Path().apply {
            moveTo(-half + cut + inset * 0.6f, -half + inset)
            lineTo(half - cut - inset * 0.4f, -half + inset)
            lineTo(half - inset, -half + cut)
        }
        drawPath(
            path = inner,
            color = Color.White.copy(alpha = 0.5f),
            style = Stroke(width = s * 0.035f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.22f),
            topLeft = Offset(-half * 0.45f, -half * 0.15f),
            size = Size(half * 0.9f, half * 0.62f),
            cornerRadius = CornerRadius(half * 0.4f, half * 0.4f)
        )
    }
}

private fun DrawScope.drawDropGlyph(s: Float, light: Color, mid: Color, dark: Color) {
    val cx = center.x
    val top = center.y - s * 0.36f
    val bottom = center.y + s * 0.36f
    val r = s * 0.25f
    val path = Path().apply {
        moveTo(cx, top)
        cubicTo(cx + r * 0.35f, top + s * 0.2f, cx + r, bottom - r * 1.15f, cx + r, bottom - r * 0.55f)
        arcTo(Rect(cx - r, bottom - 2f * r, cx + r, bottom), 0f, 180f, false)
        cubicTo(cx - r, bottom - r * 1.15f, cx - r * 0.35f, top + s * 0.2f, cx, top)
        close()
    }
    withTransform({ translate(0f, s * 0.045f) }) {
        drawPath(path, color = Color(0x22000000))
    }
    drawPath(
        path = path,
        brush = Brush.linearGradient(
            colors = listOf(light, mid, dark),
            start = Offset(cx - r, top),
            end = Offset(cx + r, bottom)
        )
    )
    // glossy highlight
    drawOval(
        color = Color.White.copy(alpha = 0.55f),
        topLeft = Offset(cx - r * 0.55f, bottom - r * 1.25f),
        size = Size(r * 0.36f, r * 0.66f)
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.35f),
        radius = s * 0.035f,
        center = Offset(cx + r * 0.25f, bottom - r * 0.55f)
    )
}

private fun DrawScope.drawBottleGlyph(s: Float, light: Color, mid: Color, dark: Color) {
    val bodyW = s * 0.46f
    val bodyH = s * 0.5f
    val left = center.x - bodyW / 2f
    val top = center.y - s * 0.12f
    // body shadow + body
    drawRoundRect(
        color = Color(0x22000000),
        topLeft = Offset(left + s * 0.025f, top + s * 0.055f),
        size = Size(bodyW, bodyH),
        cornerRadius = CornerRadius(s * 0.12f, s * 0.12f)
    )
    drawRoundRect(
        brush = Brush.linearGradient(
            colors = listOf(light, mid, dark),
            start = Offset(left, top),
            end = Offset(left + bodyW, top + bodyH)
        ),
        topLeft = Offset(left, top),
        size = Size(bodyW, bodyH),
        cornerRadius = CornerRadius(s * 0.12f, s * 0.12f)
    )
    // neck
    drawRoundRect(
        color = dark.copy(alpha = 0.85f),
        topLeft = Offset(center.x - bodyW * 0.23f, top - s * 0.1f),
        size = Size(bodyW * 0.46f, s * 0.16f),
        cornerRadius = CornerRadius(s * 0.03f, s * 0.03f)
    )
    // cap
    drawRoundRect(
        color = dark,
        topLeft = Offset(center.x - bodyW * 0.3f, top - s * 0.22f),
        size = Size(bodyW * 0.6f, s * 0.13f),
        cornerRadius = CornerRadius(s * 0.04f, s * 0.04f)
    )
    // label + highlight
    drawRoundRect(
        color = Color.White.copy(alpha = 0.7f),
        topLeft = Offset(left + bodyW * 0.12f, top + bodyH * 0.28f),
        size = Size(bodyW * 0.76f, bodyH * 0.4f),
        cornerRadius = CornerRadius(s * 0.04f, s * 0.04f)
    )
    drawRoundRect(
        color = mid.copy(alpha = 0.6f),
        topLeft = Offset(left + bodyW * 0.22f, top + bodyH * 0.4f),
        size = Size(bodyW * 0.56f, bodyH * 0.08f),
        cornerRadius = CornerRadius(s * 0.03f, s * 0.03f)
    )
}

/** 3D-style white capsule used on the welcome logo, dark reminder, medication detail and About. */
@Composable
fun HeroCapsule(modifier: Modifier = Modifier, size: Dp = 96.dp, shadowAlpha: Float = 0.28f) {
    Canvas(modifier.size(size)) {
        val s = this.size.minDimension
        val w = s * 0.31f
        val h = s * 0.72f
        val r = w / 2f
        rotate(35f) {
            val left = center.x - w / 2f
            val top = center.y - h / 2f
            // soft shadow
            if (shadowAlpha > 0f) {
                drawRoundRect(
                    color = Color.Black.copy(alpha = shadowAlpha),
                    topLeft = Offset(left + s * 0.03f, top + s * 0.055f),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(r, r)
                )
            }
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFFFFFFF), Color(0xFFF3F8F6), Color(0xFFCAD9D3)),
                    start = Offset(left, top),
                    end = Offset(left + w, top + h)
                ),
                topLeft = Offset(left, top),
                size = Size(w, h),
                cornerRadius = CornerRadius(r, r)
            )
            // lower half subtle shade
            clipRect(left = left, top = top + h * 0.52f, right = left + w, bottom = top + h) {
                drawRoundRect(
                    color = Color(0xFF7E948C).copy(alpha = 0.24f),
                    topLeft = Offset(left, top),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(r, r)
                )
            }
            // seam
            drawLine(
                color = Color(0xFF9FB2AB).copy(alpha = 0.55f),
                start = Offset(left + w * 0.05f, center.y),
                end = Offset(left + w * 0.95f, center.y),
                strokeWidth = s * 0.02f,
                cap = StrokeCap.Round
            )
            // highlight
            drawRoundRect(
                color = Color.White.copy(alpha = 0.85f),
                topLeft = Offset(left + w * 0.23f, top + h * 0.12f),
                size = Size(w * 0.18f, h * 0.3f),
                cornerRadius = CornerRadius(w * 0.09f, w * 0.09f)
            )
        }
    }
}

/** Green rounded-square app mark with a white capsule, matching the welcome screen. */
@Composable
fun AppLogo(modifier: Modifier = Modifier, size: Dp = 78.dp) {
    Canvas(modifier.size(size)) {
        val s = this.size.minDimension
        val corner = s * 0.27f
        // drop shadow
        drawRoundRect(
            color = Color(0x33204B3E),
            topLeft = Offset(s * 0.02f, s * 0.055f),
            size = Size(s * 0.96f, s * 0.96f),
            cornerRadius = CornerRadius(corner, corner)
        )
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(BrandColors.LogoStart, BrandColors.LogoEnd),
                start = Offset(0f, 0f),
                end = Offset(s, s)
            ),
            topLeft = Offset(0f, 0f),
            size = Size(s, s),
            cornerRadius = CornerRadius(corner, corner)
        )
        // inner rim light
        drawRoundRect(
            color = Color.White.copy(alpha = 0.16f),
            topLeft = Offset(s * 0.04f, s * 0.04f),
            size = Size(s * 0.92f, s * 0.92f),
            cornerRadius = CornerRadius(corner * 0.9f, corner * 0.9f),
            style = Stroke(width = s * 0.02f)
        )
        // smaller capsule drawn directly at 0.52 scale
        val w = s * 0.17f
        val h = s * 0.4f
        val r = w / 2f
        withTransform({
            translate(center.x, center.y)
            rotate(35f)
        }) {
            val left = -w / 2f
            val top = -h / 2f
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.18f),
                topLeft = Offset(left + s * 0.015f, top + s * 0.03f),
                size = Size(w, h),
                cornerRadius = CornerRadius(r, r)
            )
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color.White, Color(0xFFE9F2EE), Color(0xFFC7D8D1)),
                    start = Offset(left, top),
                    end = Offset(left + w, top + h)
                ),
                topLeft = Offset(left, top),
                size = Size(w, h),
                cornerRadius = CornerRadius(r, r)
            )
            drawLine(
                color = Color(0xFF7A948B).copy(alpha = 0.55f),
                start = Offset(left + w * 0.08f, 0f),
                end = Offset(left + w * 0.92f, 0f),
                strokeWidth = s * 0.014f,
                cap = StrokeCap.Round
            )
        }
    }
}

/** Simple line icon for each medication form, used in the Add Medication form picker. */
@Composable
fun FormGlyph(form: MedForm, tint: Color, modifier: Modifier = Modifier, size: Dp = 24.dp) {
    Canvas(modifier.size(size)) {
        val s = this.size.minDimension
        val stroke = s * 0.085f
        val style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (form) {
            MedForm.TABLET, MedForm.HALF_TABLET -> {
                withTransform({
                    translate(center.x, center.y)
                    rotate(-25f)
                }) {
                    val w = s * 0.72f
                    val h = s * 0.42f
                    drawRoundRect(
                        color = tint,
                        topLeft = Offset(-w / 2f, -h / 2f),
                        size = Size(w, h),
                        cornerRadius = CornerRadius(h / 2f, h / 2f),
                        style = style
                    )
                    if (form == MedForm.HALF_TABLET) {
                        clipRect(left = -w / 2f, top = -h / 2f, right = 0f, bottom = h / 2f) {
                            drawRoundRect(
                                color = tint,
                                topLeft = Offset(-w / 2f, -h / 2f),
                                size = Size(w, h),
                                cornerRadius = CornerRadius(h / 2f, h / 2f)
                            )
                        }
                    } else {
                        drawLine(color = tint, start = Offset(0f, -h * 0.32f), end = Offset(0f, h * 0.32f), strokeWidth = stroke, cap = StrokeCap.Round)
                    }
                }
            }
            MedForm.CAPSULE -> {
                withTransform({
                    translate(center.x, center.y)
                    rotate(35f)
                }) {
                    val w = s * 0.36f
                    val h = s * 0.76f
                    drawRoundRect(
                        color = tint,
                        topLeft = Offset(-w / 2f, -h / 2f),
                        size = Size(w, h),
                        cornerRadius = CornerRadius(w / 2f, w / 2f),
                        style = style
                    )
                    drawLine(color = tint, start = Offset(-w * 0.36f, 0f), end = Offset(w * 0.36f, 0f), strokeWidth = stroke, cap = StrokeCap.Round)
                }
            }
            MedForm.SYRUP, MedForm.SUSPENSION -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(s * 0.3f, s * 0.28f),
                    size = Size(s * 0.4f, s * 0.56f),
                    cornerRadius = CornerRadius(s * 0.1f, s * 0.1f),
                    style = style
                )
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(s * 0.38f, s * 0.12f),
                    size = Size(s * 0.24f, s * 0.16f),
                    cornerRadius = CornerRadius(s * 0.04f, s * 0.04f),
                    style = style
                )
                drawLine(color = tint, start = Offset(s * 0.38f, s * 0.52f), end = Offset(s * 0.62f, s * 0.52f), strokeWidth = stroke, cap = StrokeCap.Round)
            }
            MedForm.ORAL_DROPS, MedForm.EYE_DROPS, MedForm.EAR_DROPS -> {
                val cx = center.x
                val top = center.y - s * 0.34f
                val bottom = center.y + s * 0.36f
                val r = s * 0.22f
                val path = Path().apply {
                    moveTo(cx, top)
                    cubicTo(cx + r * 0.3f, top + s * 0.22f, cx + r, bottom - r * 1.2f, cx + r, bottom - r * 0.5f)
                    arcTo(Rect(cx - r, bottom - 2f * r, cx + r, bottom), 0f, 180f, false)
                    cubicTo(cx - r, bottom - r * 1.2f, cx - r * 0.3f, top + s * 0.22f, cx, top)
                    close()
                }
                drawPath(path, color = tint, style = style)
            }
            MedForm.INJECTION -> {
                withTransform({
                    translate(center.x, center.y)
                    rotate(-40f)
                }) {
                    drawRoundRect(
                        color = tint,
                        topLeft = Offset(-s * 0.14f, -s * 0.34f),
                        size = Size(s * 0.28f, s * 0.46f),
                        cornerRadius = CornerRadius(s * 0.05f, s * 0.05f),
                        style = style
                    )
                    drawLine(color = tint, start = Offset(0f, -s * 0.34f), end = Offset(0f, -s * 0.46f), strokeWidth = stroke, cap = StrokeCap.Round)
                    drawLine(color = tint, start = Offset(-s * 0.16f, -s * 0.46f), end = Offset(s * 0.16f, -s * 0.46f), strokeWidth = stroke, cap = StrokeCap.Round)
                    drawLine(color = tint, start = Offset(0f, s * 0.12f), end = Offset(0f, s * 0.44f), strokeWidth = stroke, cap = StrokeCap.Round)
                    drawLine(color = tint, start = Offset(-s * 0.2f, s * 0.12f), end = Offset(s * 0.2f, s * 0.12f), strokeWidth = stroke, cap = StrokeCap.Round)
                }
            }
            MedForm.INHALER -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(s * 0.28f, s * 0.14f),
                    size = Size(s * 0.3f, s * 0.7f),
                    cornerRadius = CornerRadius(s * 0.12f, s * 0.12f),
                    style = style
                )
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(s * 0.5f, s * 0.46f),
                    size = Size(s * 0.26f, s * 0.2f),
                    cornerRadius = CornerRadius(s * 0.06f, s * 0.06f),
                    style = style
                )
            }
            MedForm.TOPICAL -> {
                withTransform({
                    translate(center.x, center.y)
                    rotate(-35f)
                }) {
                    drawRoundRect(
                        color = tint,
                        topLeft = Offset(-s * 0.15f, -s * 0.28f),
                        size = Size(s * 0.3f, s * 0.58f),
                        cornerRadius = CornerRadius(s * 0.06f, s * 0.06f),
                        style = style
                    )
                    drawLine(color = tint, start = Offset(-s * 0.15f, s * 0.3f), end = Offset(s * 0.15f, s * 0.3f), strokeWidth = stroke * 1.4f, cap = StrokeCap.Round)
                    drawLine(color = tint, start = Offset(0f, -s * 0.4f), end = Offset(0f, -s * 0.28f), strokeWidth = stroke, cap = StrokeCap.Round)
                }
            }
            MedForm.OTHER -> {
                drawCircle(color = tint, radius = s * 0.3f, center = center, style = style)
                drawLine(color = tint, start = Offset(center.x - s * 0.14f, center.y), end = Offset(center.x + s * 0.14f, center.y), strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(color = tint, start = Offset(center.x, center.y - s * 0.14f), end = Offset(center.x, center.y + s * 0.14f), strokeWidth = stroke, cap = StrokeCap.Round)
            }
        }
    }
}

/** Small capsule used on the dark reminder screen. */
@Composable
fun ReminderCapsule(modifier: Modifier = Modifier, size: Dp = 112.dp) {
    HeroCapsule(modifier = modifier, size = size, shadowAlpha = 0.35f)
}

fun formColorIndex(form: MedForm): Int = when (form) {
    MedForm.TABLET, MedForm.CAPSULE -> 0
    MedForm.SYRUP, MedForm.SUSPENSION -> 1
    MedForm.EYE_DROPS, MedForm.ORAL_DROPS, MedForm.EAR_DROPS -> 2
    else -> 3
}

private fun clampColor(c: Color): Color = Color(min(c.red, 1f), min(c.green, 1f), min(c.blue, 1f), c.alpha)
