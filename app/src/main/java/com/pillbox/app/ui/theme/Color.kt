package com.pillbox.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class PillboxColors(
    val isDark: Boolean,
    val bg: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val surfaceMint: Color,
    val surfaceMintStrong: Color,
    val primary: Color,
    val primaryBright: Color,
    val primaryDark: Color,
    val onPrimary: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val outline: Color,
    val divider: Color,
    val success: Color,
    val warning: Color,
    val warningContainer: Color,
    val warningText: Color,
    val error: Color,
    val errorContainer: Color,
    val info: Color,
    val infoContainer: Color,
    val morning: Color,
    val afternoon: Color,
    val evening: Color,
    val night: Color,
    val navBg: Color,
    val onboardingBgStart: Color,
    val onboardingBgEnd: Color,
    val waveA: Color,
    val waveB: Color,
    val waveC: Color
)

val LightPillboxColors = PillboxColors(
    isDark = false,
    bg = Color(0xFFF5FAF7),
    surface = Color(0xFFFFFFFF),
    surfaceAlt = Color(0xFFEEF4F1),
    surfaceMint = Color(0xFFDDF1E8),
    surfaceMintStrong = Color(0xFFCBE8DC),
    primary = Color(0xFF0D7A5F),
    primaryBright = Color(0xFF17A580),
    primaryDark = Color(0xFF075642),
    onPrimary = Color(0xFFFFFFFF),
    textPrimary = Color(0xFF10231C),
    textSecondary = Color(0xFF5F7069),
    textTertiary = Color(0xFF93A29C),
    outline = Color(0xFFDCE8E2),
    divider = Color(0xFFE9F1ED),
    success = Color(0xFF0D7A5F),
    warning = Color(0xFFC07A20),
    warningContainer = Color(0xFFFBF1E1),
    warningText = Color(0xFF8C5510),
    error = Color(0xFFB5483E),
    errorContainer = Color(0xFFFBEAE7),
    info = Color(0xFF337BB3),
    infoContainer = Color(0xFFE5F1FA),
    morning = Color(0xFFE0A021),
    afternoon = Color(0xFF2F7CB4),
    evening = Color(0xFF6B67B8),
    night = Color(0xFF4D5E9B),
    navBg = Color(0xFFFFFFFF),
    onboardingBgStart = Color(0xFFF8FCFA),
    onboardingBgEnd = Color(0xFFEFF9F4),
    waveA = Color(0xFFCDEBDD),
    waveB = Color(0xFFB7E1D0),
    waveC = Color(0xFF9ED6C2)
)

val DarkPillboxColors = PillboxColors(
    isDark = true,
    bg = Color(0xFF08110F),
    surface = Color(0xFF101B17),
    surfaceAlt = Color(0xFF192823),
    surfaceMint = Color(0xFF143A30),
    surfaceMintStrong = Color(0xFF1A4A3C),
    primary = Color(0xFF3CC89F),
    primaryBright = Color(0xFF5ADBB4),
    primaryDark = Color(0xFF1E9B7A),
    onPrimary = Color(0xFF032018),
    textPrimary = Color(0xFFECF6F1),
    textSecondary = Color(0xFFA4B6AE),
    textTertiary = Color(0xFF73857E),
    outline = Color(0xFF22362F),
    divider = Color(0xFF1A2B25),
    success = Color(0xFF3CC89F),
    warning = Color(0xFFE0AB5C),
    warningContainer = Color(0xFF382B15),
    warningText = Color(0xFFF0C37B),
    error = Color(0xFFF08B81),
    errorContainer = Color(0xFF3D1F1C),
    info = Color(0xFF6DB3E8),
    infoContainer = Color(0xFF182B3B),
    morning = Color(0xFFF0B84A),
    afternoon = Color(0xFF6DB3E8),
    evening = Color(0xFF9C98E8),
    night = Color(0xFF8C9CD8),
    navBg = Color(0xFF0D1714),
    onboardingBgStart = Color(0xFF08110F),
    onboardingBgEnd = Color(0xFF0C1A16),
    waveA = Color(0xFF123C30),
    waveB = Color(0xFF17483A),
    waveC = Color(0xFF1D5645)
)

/** Colors that are deliberately dark in both themes (the reminder screen and brand mark). */
object BrandColors {
    val ReminderTop = Color(0xFF050B17)
    val ReminderMid = Color(0xFF071522)
    val ReminderBottom = Color(0xFF07201F)
    val ReminderGlow = Color(0xFF0E8A6B)
    val ReminderButtonStart = Color(0xFF0E7A5E)
    val ReminderButtonEnd = Color(0xFF18A580)
    val ReminderSecondary = Color(0xFF17222F)
    val ReminderText = Color(0xFFF4F8F7)
    val ReminderMuted = Color(0xFFA7B4BF)
    val LogoStart = Color(0xFF1FA983)
    val LogoEnd = Color(0xFF075D49)
    val CapsuleLight = Color(0xFFFFFFFF)
    val CapsuleShade = Color(0xFFDCE7E2)
    val OnDarkPrimary = Color(0xFFFFFFFF)
}

val LocalPillboxColors = staticCompositionLocalOf { LightPillboxColors }
