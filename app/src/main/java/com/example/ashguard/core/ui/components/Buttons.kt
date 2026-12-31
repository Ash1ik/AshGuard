package com.example.ashguard.core.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ashguard.core.ui.theme.AshTheme
import com.example.ashguard.core.ui.theme.AshShapes

/**
 * Full-width primary action with enabled, disabled, pressed and loading states.
 * UI-only building block; callers own the action itself.
 */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    loadingText: String? = null,
    @DrawableRes leadingIconRes: Int? = null,
    containerColor: Color = AshTheme.colors.primary,
    contentColor: Color = AshTheme.colors.onPrimary,
    pressedContainerColor: Color = AshTheme.colors.primaryPressed,
    disabledContainerColor: Color = AshTheme.colors.disabledContainer,
    disabledContentColor: Color = AshTheme.colors.disabledContent,
    shadowElevation: Dp = 0.dp,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isInteractive = enabled && !loading

    val backgroundColor by animateColorAsState(
        targetValue = when {
            !enabled && !loading -> disabledContainerColor
            loading -> containerColor
            isPressed -> pressedContainerColor
            else -> containerColor
        },
        label = "PrimaryButtonBackground",
    )
    val foregroundColor by animateColorAsState(
        targetValue = if (!enabled && !loading) disabledContentColor else contentColor,
        label = "PrimaryButtonForeground",
    )

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 56.dp)
            .shadow(
                elevation = if (enabled || loading) shadowElevation else 0.dp,
                shape = AshShapes.Button,
                clip = false,
            )
            .clip(AshShapes.Button)
            .background(backgroundColor)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                enabled = isInteractive,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { if (loading) stateDescription = "Loading" }
            .padding(horizontal = 20.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = foregroundColor,
                    strokeWidth = 2.dp,
                )
                if (!loadingText.isNullOrBlank()) {
                    Spacer(Modifier.width(10.dp))
                }
            } else if (leadingIconRes != null) {
                Icon(
                    painter = painterResource(leadingIconRes),
                    contentDescription = null,
                    tint = foregroundColor,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = if (loading) loadingText ?: text else text,
                style = MaterialTheme.typography.labelLarge,
                color = foregroundColor,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * Quiet, outlined companion action. Keeps the primary action on each screen unambiguous.
 */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    @DrawableRes leadingIconRes: Int? = null,
    containerColor: Color = AshTheme.colors.surface,
    contentColor: Color = AshTheme.colors.textPrimary,
    pressedContainerColor: Color = AshTheme.colors.surfaceMuted,
    outlineColor: Color = AshTheme.colors.outlineStrong,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val backgroundColor by animateColorAsState(
        targetValue = when {
            !enabled -> AshTheme.colors.disabledContainer
            isPressed -> pressedContainerColor
            else -> containerColor
        },
        label = "SecondaryButtonBackground",
    )
    val foregroundColor = if (enabled) contentColor else AshTheme.colors.disabledContent

    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 56.dp)
            .clip(AshShapes.Button)
            .background(backgroundColor)
            .border(BorderStroke(1.dp, if (enabled) outlineColor else AshTheme.colors.outline), AshShapes.Button)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIconRes != null) {
            Icon(
                painter = painterResource(leadingIconRes),
                contentDescription = null,
                tint = foregroundColor,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = foregroundColor,
            textAlign = TextAlign.Center,
        )
    }
}

/** Compact text-only action with a 48dp touch target. */
@Composable
fun AshTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentColor: Color = AshTheme.colors.primary,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val color = if (enabled) contentColor else AshTheme.colors.disabledContent

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(AshShapes.Small)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = color,
        )
    }
}

/** Circular icon action used in top bars and on the dark PIN surface. */
@Composable
fun AshIconButton(
    @DrawableRes iconRes: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = Color.Transparent,
    pressedContainerColor: Color = AshTheme.colors.surfaceMuted,
    contentColor: Color = AshTheme.colors.textPrimary,
    outlineColor: Color? = null,
    shape: Shape = CircleShape,
    iconSize: Dp = 22.dp,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val backgroundColor by animateColorAsState(
        targetValue = when {
            !enabled -> containerColor
            isPressed -> pressedContainerColor
            else -> containerColor
        },
        label = "IconButtonBackground",
    )

    Box(
        modifier = modifier
            .size(48.dp)
            .clip(shape)
            .background(backgroundColor)
            .then(
                if (outlineColor != null) {
                    Modifier.border(BorderStroke(1.dp, outlineColor), shape)
                } else {
                    Modifier
                },
            )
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
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = if (enabled) contentColor else AshTheme.colors.disabledContent,
            modifier = Modifier.size(iconSize),
        )
    }
}
