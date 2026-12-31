package com.example.ashguard.core.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.ashguard.R
import com.example.ashguard.core.ui.theme.AshTheme
import com.example.ashguard.core.ui.theme.AshGuardTheme
import com.example.ashguard.core.ui.theme.AshShapes
import com.example.ashguard.core.ui.theme.AshSpacing

enum class MessageTone { Neutral, Success, Warning, Error }

private data class MessagePalette(
    val container: Color,
    val content: Color,
    val outline: Color,
)

@Composable
private fun messagePalette(tone: MessageTone, onDark: Boolean): MessagePalette = when (tone) {
    MessageTone.Neutral -> if (onDark) {
        MessagePalette(AshTheme.colors.navySurface, AshTheme.colors.pinTextSecondary, AshTheme.colors.navyOutline)
    } else {
        MessagePalette(AshTheme.colors.surfaceMuted, AshTheme.colors.textSecondary, AshTheme.colors.outline)
    }

    MessageTone.Success -> if (onDark) {
        MessagePalette(AshTheme.colors.pinSuccessContainer, AshTheme.colors.pinSuccess, AshTheme.colors.pinSuccess.copy(alpha = 0.24f))
    } else {
        MessagePalette(AshTheme.colors.successContainer, AshTheme.colors.success, Color.Transparent)
    }

    MessageTone.Warning -> if (onDark) {
        MessagePalette(AshTheme.colors.pinWarningContainer, AshTheme.colors.pinWarning, AshTheme.colors.pinWarning.copy(alpha = 0.24f))
    } else {
        MessagePalette(AshTheme.colors.warningContainer, AshTheme.colors.warning, Color.Transparent)
    }

    MessageTone.Error -> if (onDark) {
        MessagePalette(AshTheme.colors.pinErrorContainer, AshTheme.colors.pinError, AshTheme.colors.pinError.copy(alpha = 0.24f))
    } else {
        MessagePalette(AshTheme.colors.errorContainer, AshTheme.colors.error, Color.Transparent)
    }
}

private fun defaultMessageIcon(tone: MessageTone): Int = when (tone) {
    MessageTone.Neutral -> R.drawable.ic_info
    MessageTone.Success -> R.drawable.ic_check_circle
    MessageTone.Warning -> R.drawable.ic_warning
    MessageTone.Error -> R.drawable.ic_error
}

/**
 * Inline feedback banner. Tone is always paired with an icon and text, never color alone.
 */
@Composable
fun InlineMessage(
    text: String,
    tone: MessageTone,
    modifier: Modifier = Modifier,
    onDark: Boolean = false,
    @DrawableRes iconRes: Int? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val palette = messagePalette(tone, onDark)
    val hasAction = actionLabel != null && onAction != null

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(AshShapes.Feedback)
            .background(palette.container)
            .then(
                if (palette.outline != Color.Transparent) {
                    Modifier.border(1.dp, palette.outline, AshShapes.Feedback)
                } else {
                    Modifier
                },
            )
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
            .padding(
                start = AshSpacing.md,
                end = if (hasAction) AshSpacing.xs else AshSpacing.md,
                top = if (hasAction) AshSpacing.xs else 10.dp,
                bottom = if (hasAction) AshSpacing.xs else 10.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(iconRes ?: defaultMessageIcon(tone)),
            contentDescription = null,
            tint = palette.content,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = palette.content,
            modifier = Modifier.weight(1f),
        )
        if (hasAction && actionLabel != null && onAction != null) {
            AshTextButton(
                text = actionLabel,
                onClick = onAction,
                contentColor = palette.content,
            )
        }
    }
}

@Preview(name = "Inline messages", showBackground = true, backgroundColor = 0xFFF6F8FC)
@Composable
private fun InlineMessagePreview() {
    AshGuardTheme {
        Box(modifier = Modifier.padding(16.dp)) {
            androidx.compose.foundation.layout.Column(
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
            ) {
                InlineMessage(text = "Your PIN has been updated.", tone = MessageTone.Success)
                InlineMessage(text = "PINs don't match. Try again.", tone = MessageTone.Error)
                InlineMessage(
                    text = "All protected apps have been unlocked.",
                    tone = MessageTone.Success,
                    actionLabel = "Dismiss",
                    onAction = {},
                )
                InlineMessage(text = "A calm neutral note.", tone = MessageTone.Neutral)
            }
        }
    }
}
