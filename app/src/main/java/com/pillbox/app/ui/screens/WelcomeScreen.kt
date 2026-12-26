package com.pillbox.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pillbox.app.ui.components.AppLogo
import com.pillbox.app.ui.components.PrimaryButton
import com.pillbox.app.ui.theme.PillboxDesign
import com.pillbox.app.ui.theme.SystemBarsIcons

/**
 * First-launch welcome screen. Branding, a short promise and a single Get Started action.
 * No permissions are requested here; permissions are explained only where a feature needs them.
 */
@Composable
fun WelcomeScreen(onGetStarted: () -> Unit) {
    val colors = PillboxDesign.colors
    SystemBarsIcons(darkIcons = !colors.isDark)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(colors.onboardingBgStart, colors.onboardingBgEnd)
                )
            )
    ) {
        OnboardingWaves(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(380.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.weight(0.2f))
            AppLogo(size = 86.dp)
            Spacer(Modifier.height(20.dp))
            Text(
                text = "Pillbox",
                style = MaterialTheme.typography.displayMedium.copy(
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp
                ),
                color = colors.textPrimary
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Your daily medication companion",
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                color = colors.textSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "No account  ·  No ads  ·  Works offline",
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                    color = colors.primaryDark
                )
            }
            Spacer(Modifier.weight(0.42f))
            PrimaryButton(
                text = "Get started",
                onClick = onGetStarted
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Private by design. Your medication data stays on this device.",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = colors.textPrimary.copy(alpha = 0.68f),
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun OnboardingWaves(modifier: Modifier = Modifier) {
    val colors = PillboxDesign.colors
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        val back = Path().apply {
            moveTo(0f, h * 0.62f)
            cubicTo(w * 0.20f, h * 0.28f, w * 0.42f, h * 0.14f, w * 0.64f, h * 0.36f)
            cubicTo(w * 0.82f, h * 0.54f, w * 0.92f, h * 0.62f, w, h * 0.52f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(
            path = back,
            brush = Brush.verticalGradient(
                colors = listOf(colors.waveA.copy(alpha = 0.55f), colors.waveA.copy(alpha = 0.9f)),
                start = Offset(0f, h * 0.1f),
                end = Offset(0f, h)
            )
        )

        val middle = Path().apply {
            moveTo(0f, h * 0.72f)
            cubicTo(w * 0.18f, h * 0.52f, w * 0.38f, h * 0.42f, w * 0.58f, h * 0.56f)
            cubicTo(w * 0.76f, h * 0.68f, w * 0.88f, h * 0.8f, w, h * 0.68f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(
            path = middle,
            brush = Brush.verticalGradient(
                colors = listOf(colors.waveB.copy(alpha = 0.75f), colors.waveB),
                start = Offset(0f, h * 0.35f),
                end = Offset(0f, h)
            )
        )

        val front = Path().apply {
            moveTo(0f, h * 0.82f)
            cubicTo(w * 0.22f, h * 0.7f, w * 0.46f, h * 0.72f, w * 0.68f, h * 0.82f)
            cubicTo(w * 0.82f, h * 0.88f, w * 0.92f, h * 0.86f, w, h * 0.8f)
            lineTo(w, h)
            lineTo(0f, h)
            close()
        }
        drawPath(
            path = front,
            brush = Brush.verticalGradient(
                colors = listOf(colors.waveC.copy(alpha = 0.65f), colors.waveC.copy(alpha = 0.95f)),
                start = Offset(0f, h * 0.65f),
                end = Offset(0f, h)
            )
        )
    }
}
