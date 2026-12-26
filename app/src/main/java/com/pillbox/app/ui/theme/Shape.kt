package com.pillbox.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

object PillboxShapes {
    val card = RoundedCornerShape(22.dp)
    val cardSmall = RoundedCornerShape(18.dp)
    val inner = RoundedCornerShape(14.dp)
    val button = RoundedCornerShape(30.dp)
    val field = RoundedCornerShape(14.dp)
    val chip = RoundedCornerShape(50)
    val pill = RoundedCornerShape(50)
    val sheet = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val circle = RoundedCornerShape(50)
    val iconBox = RoundedCornerShape(12.dp)
    val calendarDay = RoundedCornerShape(11.dp)
    val optionCard = RoundedCornerShape(16.dp)
}

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)
