package com.example.ashguard.feature.settings.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.ashguard.R
import com.example.ashguard.core.ui.components.AppLockTopBar
import com.example.ashguard.core.ui.components.ConfirmActionDialog
import com.example.ashguard.core.ui.components.InlineMessage
import com.example.ashguard.core.ui.components.MessageTone
import com.example.ashguard.core.ui.components.SectionHeader
import com.example.ashguard.core.ui.components.SettingsItem
import com.example.ashguard.core.ui.theme.AshTheme
import com.example.ashguard.core.ui.theme.AshGuardTheme
import com.example.ashguard.core.ui.theme.AshShapes
import com.example.ashguard.core.ui.theme.AshSpacing

/**
 * Settings hub for the current app-lock configuration.
 *
 * Every action is a UI-only demonstration flow:
 * - Change PIN asks for the current PIN first, then opens the (mock) setup flow.
 * - Unlock all shows a destructive confirmation and then asks for PIN verification.
 * - Preview lock screen opens the dark verification design from the demo tools.
 */
@Composable
fun SettingsScreen(
    lockedAppCount: Int,
    onBack: () -> Unit,
    onChangePin: () -> Unit,
    onUnlockAll: () -> Unit,
    onPreviewLockScreen: () -> Unit,
    modifier: Modifier = Modifier,
    notice: String? = null,
    onDismissNotice: () -> Unit = {},
) {
    var showUnlockDialog by rememberSaveable { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AshTheme.colors.background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            AppLockTopBar(
                title = "Settings",
                subtitle = "Manage your app security",
                onNavigateBack = onBack,
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = AshSpacing.lg),
            ) {
                if (notice != null) {
                    InlineMessage(
                        text = notice,
                        tone = MessageTone.Success,
                        actionLabel = "Dismiss",
                        onAction = onDismissNotice,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 4.dp),
                    )
                }

                Spacer(Modifier.height(4.dp))
                ProtectionStatusCard(lockedAppCount = lockedAppCount)

                SectionHeader(
                    title = "Security",
                    modifier = Modifier.padding(top = 20.dp, bottom = 6.dp),
                )
                SettingsGroup {
                    SettingsItem(
                        iconRes = R.drawable.ic_key,
                        title = "Change PIN",
                        description = "Update your security PIN",
                        onClick = onChangePin,
                    )
                }

                SectionHeader(
                    title = "Locked apps",
                    modifier = Modifier.padding(top = 18.dp, bottom = 6.dp),
                )
                SettingsGroup {
                    SettingsItem(
                        iconRes = R.drawable.ic_lock_open,
                        title = "Unlock all",
                        description = if (lockedAppCount > 0) {
                            "Remove protection from all selected apps"
                        } else {
                            "No apps are currently protected"
                        },
                        onClick = { if (lockedAppCount > 0) showUnlockDialog = true },
                        enabled = lockedAppCount > 0,
                        iconTint = if (lockedAppCount > 0) AshTheme.colors.error else AshTheme.colors.disabledContent,
                        iconContainerColor = if (lockedAppCount > 0) {
                            AshTheme.colors.errorContainer
                        } else {
                            AshTheme.colors.surfaceMuted
                        },
                    )
                }

                SectionHeader(
                    title = "Preview",
                    modifier = Modifier.padding(top = 18.dp, bottom = 6.dp),
                )
                SettingsGroup {
                    SettingsItem(
                        iconRes = R.drawable.ic_smartphone,
                        title = "Preview lock screen",
                        description = "See the PIN screen shown over locked apps",
                        onClick = onPreviewLockScreen,
                        trailing = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .clip(AshShapes.Pill)
                                        .background(AshTheme.colors.surfaceMuted)
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                ) {
                                    Text(
                                        text = "Demo",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = AshTheme.colors.textSecondary,
                                    )
                                }
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    painter = painterResource(R.drawable.ic_chevron_right),
                                    contentDescription = null,
                                    tint = AshTheme.colors.textSecondary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        },
                    )
                }

                SectionHeader(
                    title = "About",
                    modifier = Modifier.padding(top = 18.dp, bottom = 6.dp),
                )
                AboutCard()

                Text(
                    text = "Designed to deter casual access, not a guarantee against device-level bypass.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AshTheme.colors.textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp, start = 8.dp, end = 8.dp),
                )
                Spacer(Modifier.height(AshSpacing.xl))
            }
        }
    }

    if (showUnlockDialog) {
        ConfirmActionDialog(
            title = "Unlock all apps?",
            message = "All currently protected apps will become accessible without this app's PIN.",
            confirmLabel = "Unlock all",
            dismissLabel = "Cancel",
            supportingNote = "You'll be asked to verify your PIN before apps are unlocked.",
            iconRes = R.drawable.ic_lock_open,
            destructive = true,
            onConfirm = {
                showUnlockDialog = false
                onUnlockAll()
            },
            onDismiss = { showUnlockDialog = false },
        )
    }
}

@Composable
private fun ProtectionStatusCard(
    lockedAppCount: Int,
    modifier: Modifier = Modifier,
) {
    val hasProtectedApps = lockedAppCount > 0
    val title = when (lockedAppCount) {
        0 -> "No apps protected"
        1 -> "1 app protected"
        else -> "$lockedAppCount apps protected"
    }
    val description = if (hasProtectedApps) {
        "Your PIN is required to open these apps."
    } else {
        "Choose apps to protect them with your PIN."
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = AshShapes.Card,
        color = AshTheme.colors.surface,
        border = BorderStroke(1.dp, AshTheme.colors.outline),
        shadowElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AshSpacing.lg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(AshShapes.Feedback)
                    .background(if (hasProtectedApps) AshTheme.colors.primaryContainer else AshTheme.colors.surfaceMuted),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(
                        if (hasProtectedApps) R.drawable.ic_shield_check else R.drawable.ic_shield,
                    ),
                    contentDescription = null,
                    tint = if (hasProtectedApps) AshTheme.colors.primary else AshTheme.colors.textSecondary,
                    modifier = Modifier.size(26.dp),
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = AshTheme.colors.textPrimary,
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = AshTheme.colors.textSecondary,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun SettingsGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = AshShapes.Card,
        color = AshTheme.colors.surface,
        border = BorderStroke(1.dp, AshTheme.colors.outline),
        shadowElevation = 0.dp,
    ) {
        Column(content = content)
    }
}

@Composable
private fun AboutCard(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = AshShapes.Card,
        color = AshTheme.colors.surface,
        border = BorderStroke(1.dp, AshTheme.colors.outline),
        shadowElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AshSpacing.lg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(AshShapes.Feedback)
                    .background(AshTheme.colors.navy),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_shield_check),
                    contentDescription = null,
                    tint = AshTheme.colors.pinTextPrimary,
                    modifier = Modifier.size(26.dp),
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "AshGuard",
                    style = MaterialTheme.typography.titleLarge,
                    color = AshTheme.colors.textPrimary,
                )
                Text(
                    text = "Personal App Lock",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AshTheme.colors.textSecondary,
                    modifier = Modifier.padding(top = 2.dp),
                )
                Text(
                    text = "Version 1.0",
                    style = MaterialTheme.typography.labelMedium,
                    color = AshTheme.colors.textSecondary,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Previews
// ---------------------------------------------------------------------------------------------

@Preview(name = "Settings – 3 apps protected", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
private fun SettingsDefaultPreview() {
    AshGuardTheme {
        SettingsScreen(
            lockedAppCount = 3,
            onBack = {},
            onChangePin = {},
            onUnlockAll = {},
            onPreviewLockScreen = {},
        )
    }
}

@Preview(name = "Settings – updated notice", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
private fun SettingsNoticePreview() {
    AshGuardTheme {
        SettingsScreen(
            lockedAppCount = 3,
            onBack = {},
            onChangePin = {},
            onUnlockAll = {},
            onPreviewLockScreen = {},
            notice = "Your PIN has been updated.",
            onDismissNotice = {},
        )
    }
}

@Preview(name = "Settings – no apps protected", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
private fun SettingsEmptyPreview() {
    AshGuardTheme {
        SettingsScreen(
            lockedAppCount = 0,
            onBack = {},
            onChangePin = {},
            onUnlockAll = {},
            onPreviewLockScreen = {},
            notice = "All protected apps have been unlocked.",
            onDismissNotice = {},
        )
    }
}
