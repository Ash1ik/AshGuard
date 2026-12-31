package com.example.ashguard.feature.pin.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.ashguard.core.ui.theme.AshTheme
import com.example.ashguard.core.ui.theme.AshGuardTheme

/** Default UI PIN length. The real security policy will replace this when logic is wired in. */
const val PIN_LENGTH = 6

/**
 * Displays only how many digits have been entered. Digits themselves are never rendered.
 * Empty, filled and error states are paired with a TalkBack description.
 */
@Composable
fun PinDots(
    length: Int,
    modifier: Modifier = Modifier,
    maxLength: Int = PIN_LENGTH,
    isError: Boolean = false,
    onDarkSurface: Boolean = true,
) {
    val safeLength = length.coerceIn(0, maxLength)
    val description = buildString {
        append("PIN entry, ")
        if (isError) append("error, ")
        append("$safeLength of $maxLength digits entered")
    }

    Row(
        modifier = modifier
            .clearAndSetSemantics { contentDescription = description }
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(maxLength) { index ->
            val filled = index < safeLength
            val fillProgress by animateFloatAsState(
                targetValue = if (filled) 1f else 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
                label = "PinDotFill",
            )
            val dotColor by animateColorAsState(
                targetValue = when {
                    isError -> if (onDarkSurface) AshTheme.colors.pinError else AshTheme.colors.error
                    filled -> if (onDarkSurface) AshTheme.colors.pinTextPrimary else AshTheme.colors.primary
                    else -> if (onDarkSurface) AshTheme.colors.pinDotEmpty else AshTheme.colors.outlineStrong
                },
                animationSpec = tween(durationMillis = 180),
                label = "PinDotColor",
            )

            Canvas(modifier = Modifier.size(20.dp)) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val ringRadius = 5.5.dp.toPx()
                val filledRadius = 6.5.dp.toPx()
                val ringStroke = 1.6.dp.toPx()

                if (fillProgress < 0.98f) {
                    drawCircle(
                        color = dotColor,
                        radius = ringRadius,
                        center = center,
                        alpha = 1f - fillProgress,
                        style = Stroke(width = ringStroke),
                    )
                }
                if (fillProgress > 0.02f) {
                    drawCircle(
                        color = dotColor,
                        radius = filledRadius * fillProgress,
                        center = center,
                    )
                }
            }
        }
    }
}

@Preview(name = "PIN dots – dark states", showBackground = true, backgroundColor = 0xFF101A2C)
@Composable
private fun PinDotsDarkPreview() {
    AshGuardTheme {
        Box(modifier = Modifier.background(AshTheme.colors.navy).padding(24.dp)) {
            androidx.compose.foundation.layout.Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                PinDots(length = 0)
                PinDots(length = 3)
                PinDots(length = 6)
                PinDots(length = 6, isError = true)
            }
        }
    }
}

@Preview(name = "PIN dots – light states", showBackground = true, backgroundColor = 0xFFF6F8FC)
@Composable
private fun PinDotsLightPreview() {
    AshGuardTheme {
        Box(modifier = Modifier.background(AshTheme.colors.background).padding(24.dp)) {
            androidx.compose.foundation.layout.Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                PinDots(length = 0, onDarkSurface = false)
                PinDots(length = 4, onDarkSurface = false)
                PinDots(length = 6, onDarkSurface = false)
                PinDots(length = 0, isError = true, onDarkSurface = false)
            }
        }
    }
}
