package com.example.ashguard.feature.settings.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.ashguard.R
import com.example.ashguard.core.ui.components.AppLockTopBar
import com.example.ashguard.core.ui.components.SectionHeader
import com.example.ashguard.core.ui.theme.AshTheme
import com.example.ashguard.core.ui.theme.AshGuardTheme
import com.example.ashguard.core.ui.theme.AshShapes
import com.example.ashguard.core.ui.theme.AshSpacing

/**
 * Settings hub for the current app-lock configuration.
 *
 * Shows the protection summary and app information only. Real PIN management actions
 * (change PIN, unlock all) can be added once PIN storage and verification are implemented.
 */
@Composable
fun SettingsScreen(
    lockedAppCount: Int,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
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
                Spacer(Modifier.height(4.dp))
                ProtectionStatusCard(lockedAppCount = lockedAppCount)

                // Real settings controls (change PIN, unlock all) belong here once
                // PIN storage and verification are implemented.

                SectionHeader(
                    title = "About",
                    modifier = Modifier.padding(top = 20.dp, bottom = 6.dp),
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
        )
    }
}
