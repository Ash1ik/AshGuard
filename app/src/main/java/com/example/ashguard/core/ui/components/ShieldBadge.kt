package com.example.ashguard.core.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ashguard.R
import com.example.ashguard.core.ui.theme.AshColors
import com.example.ashguard.core.ui.theme.AshGuardTheme

/**
 * Layered shield illustration used as the quiet hero mark on PIN screens.
 * It is purely decorative and carries no security meaning on its own.
 */
@Composable
fun ShieldBadge(
    modifier: Modifier = Modifier,
    onDark: Boolean = false,
    @DrawableRes iconRes: Int = R.drawable.ic_shield_check,
    size: Dp = 88.dp,
    iconSize: Dp = 34.dp,
) {
    val haloBrush = if (onDark) {
        Brush.radialGradient(
            colors = listOf(
                AshColors.Primary.copy(alpha = 0.34f),
                AshColors.Primary.copy(alpha = 0.10f),
                Color.Transparent,
            ),
        )
    } else {
        Brush.radialGradient(
            colors = listOf(
                AshColors.Primary.copy(alpha = 0.18f),
                AshColors.Primary.copy(alpha = 0.06f),
                Color.Transparent,
            ),
        )
    }

    val ringColor = if (onDark) AshColors.NavyOutline else AshColors.Primary.copy(alpha = 0.10f)
    val badgeBrush = if (onDark) {
        Brush.linearGradient(
            colors = listOf(Color(0xFF2A3E5D), AshColors.NavySurface, Color(0xFF131F33)),
        )
    } else {
        Brush.linearGradient(
            colors = listOf(Color(0xFF4F7FF2), AshColors.Primary, Color(0xFF1D48BE)),
        )
    }
    val badgeBorder = if (onDark) AshColors.PinAccent.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.22f)
    val dotColor = if (onDark) AshColors.PinAccent else Color(0xFF6FD8C0)
    val dotCutout = if (onDark) AshColors.Navy else AshColors.Background

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(haloBrush, CircleShape)
                .border(1.dp, ringColor, CircleShape),
        )

        Box(
            modifier = Modifier
                .size(size * 0.66f)
                .shadow(
                    elevation = 12.dp,
                    shape = CircleShape,
                    clip = false,
                    ambientColor = AshColors.Primary.copy(alpha = 0.45f),
                    spotColor = AshColors.Primary.copy(alpha = 0.45f),
                )
                .clip(CircleShape)
                .background(badgeBrush)
                .border(1.dp, badgeBorder, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(iconSize),
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = -(size * 0.06f), y = size * 0.12f)
                .size(10.dp)
                .clip(CircleShape)
                .background(dotColor)
                .border(2.dp, dotCutout, CircleShape),
        )
    }
}

@Preview(name = "Shield badge – light", showBackground = true, backgroundColor = 0xFFF6F8FC)
@Composable
private fun ShieldBadgeLightPreview() {
    AshGuardTheme {
        Box(modifier = Modifier.size(128.dp), contentAlignment = Alignment.Center) {
            ShieldBadge()
        }
    }
}

@Preview(name = "Shield badge – dark", showBackground = true, backgroundColor = 0xFF101A2C)
@Composable
private fun ShieldBadgeDarkPreview() {
    AshGuardTheme {
        Box(modifier = Modifier.size(128.dp), contentAlignment = Alignment.Center) {
            ShieldBadge(onDark = true, iconRes = R.drawable.ic_lock)
        }
    }
}
