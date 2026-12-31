package com.example.ashguard.feature.pin.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ashguard.R
import com.example.ashguard.core.ui.theme.AshTheme
import com.example.ashguard.core.ui.theme.AshGuardTheme
import com.example.ashguard.core.ui.theme.AshTextStyles

private val PIN_DIGITS: List<Char> = "0123456789".toList()
private val ORDERED_PIN_DIGITS: List<Char> = "1234567890".toList()

/**
 * Returns a freshly shuffled arrangement for a single PIN entry session.
 *
 * This is a presentation-only shuffle for the UI prototype, not a secure random source.
 * Callers remember the returned list so keys stay in place while a PIN is being typed, and
 * request a new arrangement whenever an entry session starts, changes step or retries.
 */
fun shuffledPinDigits(previous: List<Char>? = null): List<Char> {
    while (true) {
        val candidate = PIN_DIGITS.shuffled()
        if (candidate != ORDERED_PIN_DIGITS && candidate != previous) return candidate
    }
}

/** Stable sample layouts for Compose previews and visual tests only. */
val PIN_PREVIEW_LAYOUT: List<Char> = "7290416835".toList()
val PIN_PREVIEW_LAYOUT_ALT: List<Char> = "3829507614".toList()

/**
 * Custom numeric keypad. It only emits the chosen digit or backspace event; it never
 * decides whether a PIN is correct.
 */
@Composable
fun PinKeypad(
    digits: List<Char>,
    onDigit: (Char) -> Unit,
    modifier: Modifier = Modifier,
    onBackspace: (() -> Unit)? = null,
    onDark: Boolean = false,
    enabled: Boolean = true,
    backspaceEnabled: Boolean = true,
    keySize: Dp = 66.dp,
) {
    val safeDigits = remember(digits) { digits.take(10) }
    if (safeDigits.size < 10) return

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        for (row in 0 until 3) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (column in 0 until 3) {
                    val digit = safeDigits[row * 3 + column]
                    PinDigitKey(
                        digit = digit,
                        onDigit = onDigit,
                        onDark = onDark,
                        enabled = enabled,
                        keySize = keySize,
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(Modifier.size(keySize))
            PinDigitKey(
                digit = safeDigits[9],
                onDigit = onDigit,
                onDark = onDark,
                enabled = enabled,
                keySize = keySize,
            )
            if (onBackspace != null) {
                PinBackspaceKey(
                    onClick = onBackspace,
                    onDark = onDark,
                    enabled = enabled && backspaceEnabled,
                    keySize = keySize,
                )
            } else {
                Spacer(Modifier.size(keySize))
            }
        }
    }
}

@Composable
private fun PinDigitKey(
    digit: Char,
    onDigit: (Char) -> Unit,
    onDark: Boolean,
    enabled: Boolean,
    keySize: Dp,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 700f),
        label = "PinKeyScale",
    )
    val containerColor by animateColorAsState(
        targetValue = when {
            onDark && isPressed && enabled -> AshTheme.colors.navyElevated
            onDark -> AshTheme.colors.navySurface
            isPressed && enabled -> AshTheme.colors.primaryContainer
            else -> AshTheme.colors.surface
        },
        label = "PinKeyContainer",
    )
    val borderColor = when {
        onDark && !enabled -> AshTheme.colors.navyOutline.copy(alpha = 0.55f)
        onDark && isPressed -> AshTheme.colors.pinAccent.copy(alpha = 0.55f)
        onDark -> AshTheme.colors.navyOutline
        !enabled -> AshTheme.colors.outline
        isPressed -> AshTheme.colors.primary.copy(alpha = 0.40f)
        else -> AshTheme.colors.outline
    }
    val contentColor = when {
        !enabled && onDark -> AshTheme.colors.pinTextSecondary.copy(alpha = 0.38f)
        !enabled -> AshTheme.colors.disabledContent
        onDark -> AshTheme.colors.pinTextPrimary
        else -> AshTheme.colors.textPrimary
    }

    Box(
        modifier = Modifier
            .size(keySize)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .then(
                if (!onDark && enabled) {
                    Modifier.shadow(
                        elevation = 2.dp,
                        shape = CircleShape,
                        clip = false,
                        ambientColor = AshTheme.colors.textPrimary.copy(alpha = 0.16f),
                        spotColor = AshTheme.colors.textPrimary.copy(alpha = 0.20f),
                    )
                } else {
                    Modifier
                },
            )
            .clip(CircleShape)
            .background(containerColor)
            .border(1.dp, borderColor, CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                enabled = enabled,
                role = Role.Button,
                onClick = { onDigit(digit) },
            )
            .semantics { contentDescription = "Digit $digit" },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = digit.toString(),
            style = AshTextStyles.PinKey,
            color = contentColor,
            textAlign = TextAlign.Center,
            modifier = Modifier.clearAndSetSemantics { },
        )
    }
}

@Composable
private fun PinBackspaceKey(
    onClick: () -> Unit,
    onDark: Boolean,
    enabled: Boolean,
    keySize: Dp,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 700f),
        label = "BackspaceScale",
    )
    val containerColor by animateColorAsState(
        targetValue = when {
            onDark && isPressed && enabled -> AshTheme.colors.navySurface
            onDark -> Color.Transparent
            isPressed && enabled -> AshTheme.colors.primaryContainer
            else -> AshTheme.colors.surface
        },
        label = "BackspaceContainer",
    )
    val borderColor = when {
        onDark && !enabled -> AshTheme.colors.navyOutline.copy(alpha = 0.55f)
        onDark && isPressed -> AshTheme.colors.pinAccent.copy(alpha = 0.55f)
        onDark -> AshTheme.colors.navyOutline
        !enabled -> AshTheme.colors.outline
        isPressed -> AshTheme.colors.primary.copy(alpha = 0.40f)
        else -> AshTheme.colors.outline
    }
    val contentColor = when {
        !enabled && onDark -> AshTheme.colors.pinTextSecondary.copy(alpha = 0.38f)
        !enabled -> AshTheme.colors.disabledContent
        onDark -> AshTheme.colors.pinTextSecondary
        else -> AshTheme.colors.textSecondary
    }

    Box(
        modifier = Modifier
            .size(keySize)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(CircleShape)
            .background(containerColor)
            .border(1.dp, borderColor, CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_backspace),
            contentDescription = "Delete last digit",
            tint = contentColor,
            modifier = Modifier.size(24.dp),
        )
    }
}

@Preview(name = "PIN keypad - shuffled (setup)", showBackground = true, backgroundColor = 0xFFF6F8FC)
@Composable
private fun PinKeypadLightPreview() {
    AshGuardTheme {
        Box(modifier = Modifier.background(AshTheme.colors.background).padding(24.dp)) {
            PinKeypad(
                digits = PIN_PREVIEW_LAYOUT,
                onDigit = {},
                onBackspace = {},
                onDark = false,
            )
        }
    }
}

@Preview(name = "PIN keypad - shuffled (lock)", showBackground = true, backgroundColor = 0xFF101A2C)
@Composable
private fun PinKeypadDarkPreview() {
    AshGuardTheme {
        Box(modifier = Modifier.background(AshTheme.colors.navy).padding(24.dp)) {
            PinKeypad(
                digits = PIN_PREVIEW_LAYOUT_ALT,
                onDigit = {},
                onBackspace = {},
                onDark = true,
            )
        }
    }
}
