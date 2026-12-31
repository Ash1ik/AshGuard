package com.example.ashguard.feature.pin.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.ashguard.R
import com.example.ashguard.core.ui.theme.AshTheme
import com.example.ashguard.core.ui.theme.AshShapes
import com.example.ashguard.core.ui.theme.AshSpacing
import kotlinx.coroutines.launch

/**
 * UI-only helper sheet used to preview the verification states without any PIN checking.
 * This is intentionally isolated so it can be deleted once real verification is wired in.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PinDemoSheet(
    isLockedOut: Boolean,
    onDismissRequest: () -> Unit,
    onSimulateSuccess: () -> Unit,
    onSimulateIncorrect: () -> Unit,
    onSimulateLockout: () -> Unit,
    onReset: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    fun closeThen(action: () -> Unit) {
        scope.launch {
            sheetState.hide()
            action()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        shape = AshShapes.BottomSheet,
        containerColor = AshTheme.colors.surface,
        tonalElevation = 0.dp,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 4.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(AshShapes.Pill)
                    .background(AshTheme.colors.outlineStrong),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(top = 8.dp, bottom = 16.dp),
        ) {
            Box(
                modifier = Modifier
                    .clip(AshShapes.Pill)
                    .background(AshTheme.colors.primaryContainer)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "UI preview only",
                    style = MaterialTheme.typography.labelMedium,
                    color = AshTheme.colors.onPrimaryContainer,
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Preview PIN states",
                style = MaterialTheme.typography.titleLarge,
                color = AshTheme.colors.textPrimary,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Try the temporary screen states used by verification. No PIN is checked or stored.",
                style = MaterialTheme.typography.bodyMedium,
                color = AshTheme.colors.textSecondary,
            )
            Spacer(Modifier.height(16.dp))

            if (isLockedOut) {
                DemoOptionRow(
                    iconRes = R.drawable.ic_rotate_ccw,
                    iconTint = AshTheme.colors.primary,
                    iconContainer = AshTheme.colors.primaryContainer,
                    title = "Reset to PIN entry",
                    description = "Re-enable the keypad and clear the wait message.",
                    onClick = { closeThen(onReset) },
                )
            } else {
                DemoOptionRow(
                    iconRes = R.drawable.ic_check_circle,
                    iconTint = AshTheme.colors.success,
                    iconContainer = AshTheme.colors.successContainer,
                    title = "Simulate successful unlock",
                    description = "Continue to the next screen.",
                    onClick = { closeThen(onSimulateSuccess) },
                )
                Spacer(Modifier.height(8.dp))
                DemoOptionRow(
                    iconRes = R.drawable.ic_error,
                    iconTint = AshTheme.colors.error,
                    iconContainer = AshTheme.colors.errorContainer,
                    title = "Simulate incorrect PIN",
                    description = "Show the error message and reshuffle the keypad.",
                    onClick = { closeThen(onSimulateIncorrect) },
                )
                Spacer(Modifier.height(8.dp))
                DemoOptionRow(
                    iconRes = R.drawable.ic_clock,
                    iconTint = AshTheme.colors.warning,
                    iconContainer = AshTheme.colors.warningContainer,
                    title = "Simulate temporary lockout",
                    description = "Disable the keypad and show the wait message.",
                    onClick = { closeThen(onSimulateLockout) },
                )
            }
        }
    }
}

@Composable
private fun DemoOptionRow(
    @DrawableRes iconRes: Int,
    iconTint: Color,
    iconContainer: Color,
    title: String,
    description: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AshShapes.Feedback)
            .border(1.dp, AshTheme.colors.outline, AshShapes.Feedback)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = AshSpacing.md, vertical = AshSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(AshShapes.IconBadge)
                .background(iconContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.width(AshSpacing.md))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = AshTheme.colors.textPrimary,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = AshTheme.colors.textSecondary,
            )
        }
    }
}
