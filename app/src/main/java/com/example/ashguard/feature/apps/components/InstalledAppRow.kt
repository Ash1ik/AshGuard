package com.example.ashguard.feature.apps.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.ashguard.R
import com.example.ashguard.core.ui.theme.AshTheme
import com.example.ashguard.core.ui.theme.AshGuardTheme
import com.example.ashguard.core.ui.theme.AshShapes
import com.example.ashguard.feature.apps.model.InstalledApp
import com.example.ashguard.feature.apps.model.PreviewInstalledApps

/**
 * Selectable app row. The whole row is the touch target and announces itself as a checkbox
 * with its selected state, so selection never depends on color alone.
 */
@Composable
fun InstalledAppRow(
    app: InstalledApp,
    selected: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val rowBackground by animateColorAsState(
        targetValue = if (selected) AshTheme.colors.primaryContainer else AshTheme.colors.surface,
        animationSpec = tween(durationMillis = 160),
        label = "InstalledAppRowBackground",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.6f }
            .background(rowBackground)
            .toggleable(
                value = selected,
                enabled = enabled,
                role = Role.Checkbox,
                onValueChange = { onToggle() },
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        InstalledAppIcon(app = app)
        Spacer(Modifier.width(14.dp))
        Text(
            text = app.displayName,
            style = MaterialTheme.typography.titleMedium,
            color = if (selected) AshTheme.colors.onPrimaryContainer else AshTheme.colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(12.dp))
        SelectionCheck(checked = selected)
    }
}

@Composable
private fun SelectionCheck(checked: Boolean) {
    val backgroundColor by animateColorAsState(
        targetValue = if (checked) AshTheme.colors.primary else AshTheme.colors.surface,
        animationSpec = tween(durationMillis = 140),
        label = "SelectionCheckBackground",
    )
    val borderColor by animateColorAsState(
        targetValue = if (checked) AshTheme.colors.primary else AshTheme.colors.outlineStrong,
        animationSpec = tween(durationMillis = 140),
        label = "SelectionCheckBorder",
    )
    val checkScale by animateFloatAsState(
        targetValue = if (checked) 1f else 0.55f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "SelectionCheckScale",
    )
    val checkAlpha by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = tween(durationMillis = 120),
        label = "SelectionCheckAlpha",
    )

    Box(
        modifier = Modifier
            .size(24.dp)
            .clip(AshShapes.Checkbox)
            .background(backgroundColor)
            .border(1.8.dp, borderColor, AshShapes.Checkbox),
        contentAlignment = Alignment.Center,
    ) {
        if (checkAlpha > 0.01f) {
            Icon(
                painter = painterResource(R.drawable.ic_check),
                contentDescription = null,
                tint = AshTheme.colors.onPrimary,
                modifier = Modifier
                    .size(16.dp)
                    .graphicsLayer {
                        scaleX = checkScale
                        scaleY = checkScale
                        alpha = checkAlpha
                    },
            )
        }
    }
}

@Preview(name = "App rows – unselected & selected", showBackground = true, backgroundColor = 0xFFF6F8FC)
@Composable
private fun InstalledAppRowPreview() {
    AshGuardTheme {
        Box(modifier = Modifier.padding(16.dp)) {
            Column(
                modifier = Modifier
                    .clip(AshShapes.Card)
                    .border(1.dp, AshTheme.colors.outline, AshShapes.Card),
            ) {
                InstalledAppRow(
                    app = PreviewInstalledApps[0],
                    selected = false,
                    onToggle = {},
                )
                InstalledAppRow(
                    app = PreviewInstalledApps[2],
                    selected = false,
                    onToggle = {},
                )
                InstalledAppRow(
                    app = PreviewInstalledApps[8],
                    selected = true,
                    onToggle = {},
                )
            }
        }
    }
}
