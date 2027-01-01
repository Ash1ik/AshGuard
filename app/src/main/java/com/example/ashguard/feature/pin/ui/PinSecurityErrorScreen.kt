package com.example.ashguard.feature.pin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.ashguard.R
import com.example.ashguard.core.ui.components.InlineMessage
import com.example.ashguard.core.ui.components.MessageTone
import com.example.ashguard.core.ui.components.PrimaryButton
import com.example.ashguard.core.ui.components.ShieldBadge
import com.example.ashguard.core.ui.theme.AshGuardTheme
import com.example.ashguard.core.ui.theme.AshSpacing
import com.example.ashguard.core.ui.theme.AshTheme

@Composable
fun PinCheckingScreen(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AshTheme.colors.background),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(24.dp),
        ) {
            ShieldBadge(
                onDark = false,
                iconRes = R.drawable.ic_shield_check,
                size = 80.dp,
                iconSize = 32.dp,
            )
            Spacer(Modifier.height(18.dp))
            CircularProgressIndicator(
                modifier = Modifier
                    .size(28.dp)
                    .semantics { contentDescription = "Checking PIN security" },
                color = AshTheme.colors.primary,
                strokeWidth = 3.dp,
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = "Checking PIN security...",
                style = MaterialTheme.typography.bodyLarge,
                color = AshTheme.colors.textSecondary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * Controlled fail-closed state for storage or cryptographic failures. It never offers PIN setup
 * or change actions, so a damaged or unavailable record cannot be replaced through this screen.
 */
@Composable
fun PinSecurityErrorScreen(
    errorKind: PinSecurityErrorKind?,
    onRetry: () -> Unit,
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
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(32.dp))
                ShieldBadge(
                    onDark = false,
                    iconRes = R.drawable.ic_error,
                    size = 80.dp,
                    iconSize = 32.dp,
                )
                Spacer(Modifier.height(16.dp))

                Text(
                    text = securityErrorTitle(errorKind),
                    style = MaterialTheme.typography.headlineLarge,
                    color = AshTheme.colors.textPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() },
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "AshGuard stopped before accessing your protected screens.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = AshTheme.colors.textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 320.dp),
                )
                Spacer(Modifier.height(20.dp))
                InlineMessage(
                    text = securityErrorMessage(errorKind),
                    tone = MessageTone.Error,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(24.dp))
            }

            PrimaryButton(
                text = "Try again",
                onClick = onRetry,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = AshSpacing.sm, bottom = AshSpacing.md),
            )
        }
    }
}

@Preview(name = "PIN security error", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
private fun PinSecurityErrorPreview() {
    AshGuardTheme {
        PinSecurityErrorScreen(
            errorKind = PinSecurityErrorKind.SecurityData,
            onRetry = {},
        )
    }
}
