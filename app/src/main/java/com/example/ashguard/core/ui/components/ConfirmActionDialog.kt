package com.example.ashguard.core.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ashguard.R
import com.example.ashguard.core.ui.theme.AshColors
import com.example.ashguard.core.ui.theme.AshGuardTheme
import com.example.ashguard.core.ui.theme.AshShapes
import com.example.ashguard.core.ui.theme.AshSpacing
import com.example.ashguard.core.ui.theme.AshTextStyles

/**
 * Confirmation for sensitive actions. The destructive action stays visually distinct and
 * never happens without an explicit second tap.
 */
@Composable
fun ConfirmActionDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    dismissLabel: String = "Cancel",
    @DrawableRes iconRes: Int = R.drawable.ic_lock_open,
    destructive: Boolean = true,
    supportingNote: String? = null,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = modifier
                .widthIn(max = 408.dp)
                .fillMaxWidth()
                .padding(horizontal = AshSpacing.xl),
            shape = AshShapes.Dialog,
            color = AshColors.Surface,
            tonalElevation = 0.dp,
            shadowElevation = 24.dp,
        ) {
            Column(modifier = Modifier.padding(AshSpacing.xl)) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(if (destructive) AshColors.ErrorContainer else AshColors.PrimaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(iconRes),
                        contentDescription = null,
                        tint = if (destructive) AshColors.Error else AshColors.Primary,
                        modifier = Modifier.size(26.dp),
                    )
                }

                Spacer(Modifier.height(AshSpacing.lg))
                Text(
                    text = title,
                    style = AshTextStyles.DialogTitle,
                    color = AshColors.TextPrimary,
                )
                Spacer(Modifier.height(AshSpacing.sm))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = AshColors.TextSecondary,
                )

                if (!supportingNote.isNullOrBlank()) {
                    Spacer(Modifier.height(AshSpacing.lg))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(AshShapes.Small)
                            .background(AshColors.Background)
                            .border(1.dp, AshColors.Outline, AshShapes.Small)
                            .padding(horizontal = AshSpacing.md, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_key),
                            contentDescription = null,
                            tint = AshColors.TextSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(AshSpacing.sm))
                        Text(
                            text = supportingNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = AshColors.TextSecondary,
                        )
                    }
                }

                Spacer(Modifier.height(AshSpacing.xl))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(AshSpacing.md),
                ) {
                    SecondaryButton(
                        text = dismissLabel,
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                    )
                    PrimaryButton(
                        text = confirmLabel,
                        onClick = onConfirm,
                        modifier = Modifier.weight(1f),
                        containerColor = if (destructive) AshColors.Error else AshColors.Primary,
                        pressedContainerColor = if (destructive) AshColors.ErrorPressed else AshColors.PrimaryPressed,
                    )
                }
            }
        }
    }
}

@Preview(name = "Unlock all confirmation")
@Composable
private fun ConfirmActionDialogPreview() {
    AshGuardTheme {
        ConfirmActionDialog(
            title = "Unlock all apps?",
            message = "All currently protected apps will become accessible without this app's PIN.",
            confirmLabel = "Unlock all",
            supportingNote = "You'll be asked to verify your PIN before apps are unlocked.",
            onConfirm = {},
            onDismiss = {},
        )
    }
}
