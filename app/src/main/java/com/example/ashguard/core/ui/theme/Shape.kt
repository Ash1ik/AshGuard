package com.example.ashguard.core.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/** Shape tokens shared by screens, cards, controls and sheets. */
object AshShapes {
    val Small = RoundedCornerShape(10.dp)
    val Card = RoundedCornerShape(16.dp)
    val Button = RoundedCornerShape(14.dp)
    val Large = RoundedCornerShape(24.dp)
    val Dialog = RoundedCornerShape(24.dp)
    val BottomSheet = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    val AppIcon = RoundedCornerShape(13.dp)
    val SmallIcon = RoundedCornerShape(10.dp)
    val IconBadge = RoundedCornerShape(12.dp)
    val Feedback = RoundedCornerShape(14.dp)
    val Checkbox = RoundedCornerShape(8.dp)
    val Pill = RoundedCornerShape(50)
    val Circle = CircleShape
}

val AshMaterialShapes = Shapes(
    small = AshShapes.Small,
    medium = AshShapes.Card,
    large = AshShapes.Large,
)
