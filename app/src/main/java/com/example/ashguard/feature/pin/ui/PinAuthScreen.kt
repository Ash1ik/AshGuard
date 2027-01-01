package com.example.ashguard.feature.pin.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.example.ashguard.feature.pin.components.PIN_LENGTH
import com.example.ashguard.feature.pin.components.PIN_PREVIEW_LAYOUT
import com.example.ashguard.feature.pin.components.PinDots
import com.example.ashguard.feature.pin.components.PinKeypad
import com.example.ashguard.feature.pin.components.shuffledPinDigits

/**
 * PIN authentication screen on the focused dark lock surface.
 *
 * Entry state, attempt feedback and lockout timing come from [PinUiState]. This composable never
 * receives or renders the entered digits.
 */
@Composable
fun PinAuthScreen(
    uiState: PinUiState,
    onDigit: (Char) -> Unit,
    onBackspace: () -> Unit,
    onUnlock: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val keypadDigits = remember(uiState.keypadGeneration) { shuffledPinDigits() }
    val lockedOut = uiState.isLockedOut
    val feedbackMessage = when {
        lockedOut -> uiState.lockoutRemainingMillis?.let(::lockoutMessage)
        uiState.remainingAttempts != null ->
            incorrectPinMessage(requireNotNull(uiState.remainingAttempts))

        else -> null
    }

    PinAuthContent(
        digits = keypadDigits,
        enteredLength = uiState.enteredLength,
        feedbackMessage = feedbackMessage,
        isWarning = lockedOut,
        isSubmitting = uiState.isSubmitting,
        inputEnabled = uiState.canEnterPin,
        onDigit = onDigit,
        onBackspace = onBackspace,
        onUnlock = onUnlock,
        modifier = modifier,
    )
}

@Composable
private fun PinAuthContent(
    digits: List<Char>,
    enteredLength: Int,
    feedbackMessage: String?,
    isWarning: Boolean,
    isSubmitting: Boolean,
    inputEnabled: Boolean,
    onDigit: (Char) -> Unit,
    onBackspace: () -> Unit,
    onUnlock: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasFeedback = feedbackMessage != null

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AshTheme.colors.navy),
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
                Spacer(Modifier.height(20.dp))
                ShieldBadge(
                    onDark = true,
                    iconRes = R.drawable.ic_lock,
                    size = 80.dp,
                    iconSize = 32.dp,
                )
                Spacer(Modifier.height(12.dp))

                Text(
                    text = "Enter your PIN",
                    style = MaterialTheme.typography.headlineLarge,
                    color = AshTheme.colors.pinTextPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() },
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Unlock AshGuard to continue.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = AshTheme.colors.pinTextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 300.dp),
                )
                Spacer(Modifier.height(18.dp))

                PinDots(
                    length = enteredLength,
                    isError = hasFeedback,
                    onDarkSurface = true,
                )

                AnimatedVisibility(
                    visible = hasFeedback,
                    enter = fadeIn(tween(160)) + expandVertically(tween(200)),
                    exit = fadeOut(tween(120)) + shrinkVertically(tween(160)),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Spacer(Modifier.height(10.dp))
                        InlineMessage(
                            text = feedbackMessage.orEmpty(),
                            tone = if (isWarning) MessageTone.Warning else MessageTone.Error,
                            onDark = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                Spacer(Modifier.height(if (hasFeedback) 12.dp else 18.dp))

                PinKeypad(
                    digits = digits,
                    onDigit = onDigit,
                    onBackspace = onBackspace,
                    onDark = true,
                    enabled = inputEnabled,
                    backspaceEnabled = enteredLength > 0 && inputEnabled,
                )
                Spacer(Modifier.height(12.dp))
            }

            PrimaryButton(
                text = "Unlock",
                onClick = onUnlock,
                enabled = enteredLength == PIN_LENGTH && inputEnabled,
                loading = isSubmitting,
                loadingText = "Verifying...",
                containerColor = AshTheme.colors.primary,
                contentColor = AshTheme.colors.onPrimary,
                pressedContainerColor = AshTheme.colors.primaryPressed,
                disabledContainerColor = AshTheme.colors.navySurface,
                disabledContentColor = AshTheme.colors.pinTextSecondary.copy(alpha = 0.55f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = AshSpacing.sm, bottom = AshSpacing.md),
            )
        }
    }
}

@Preview(name = "PIN unlock – empty", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
private fun PinAuthEmptyPreview() {
    AshGuardTheme {
        PinAuthContent(
            digits = PIN_PREVIEW_LAYOUT,
            enteredLength = 0,
            feedbackMessage = null,
            isWarning = false,
            isSubmitting = false,
            inputEnabled = true,
            onDigit = {},
            onBackspace = {},
            onUnlock = {},
        )
    }
}

@Preview(name = "PIN unlock – incorrect attempt", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
private fun PinAuthIncorrectPreview() {
    AshGuardTheme {
        PinAuthContent(
            digits = PIN_PREVIEW_LAYOUT,
            enteredLength = 0,
            feedbackMessage = incorrectPinMessage(remainingAttempts = 4),
            isWarning = false,
            isSubmitting = false,
            inputEnabled = true,
            onDigit = {},
            onBackspace = {},
            onUnlock = {},
        )
    }
}

@Preview(name = "PIN unlock – lockout", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
private fun PinAuthLockoutPreview() {
    AshGuardTheme {
        PinAuthContent(
            digits = PIN_PREVIEW_LAYOUT,
            enteredLength = 0,
            feedbackMessage = lockoutMessage(remainingMillis = 30_000L),
            isWarning = true,
            isSubmitting = false,
            inputEnabled = false,
            onDigit = {},
            onBackspace = {},
            onUnlock = {},
        )
    }
}
