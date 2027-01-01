package com.example.ashguard.feature.pin.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.ashguard.R
import com.example.ashguard.core.ui.components.AshIconButton
import com.example.ashguard.core.ui.components.InlineMessage
import com.example.ashguard.core.ui.components.MessageTone
import com.example.ashguard.core.ui.components.PrimaryButton
import com.example.ashguard.core.ui.components.ShieldBadge
import com.example.ashguard.core.ui.theme.AshTheme
import com.example.ashguard.core.ui.theme.AshGuardTheme
import com.example.ashguard.core.ui.theme.AshShapes
import com.example.ashguard.core.ui.theme.AshSpacing
import com.example.ashguard.feature.pin.components.PIN_LENGTH
import com.example.ashguard.feature.pin.components.PIN_PREVIEW_LAYOUT
import com.example.ashguard.feature.pin.components.PIN_PREVIEW_LAYOUT_ALT
import com.example.ashguard.feature.pin.components.PinDots
import com.example.ashguard.feature.pin.components.PinKeypad
import com.example.ashguard.feature.pin.components.shuffledPinDigits

/**
 * Initial PIN setup flow: collect a 6-digit PIN, then confirm it.
 *
 * All sensitive entry state lives in [PinLockViewModel]; this screen only renders the entered
 * length, controls the keypad and forwards events. The keypad is shuffled when the ViewModel
 * increments [PinUiState.keypadGeneration] for a new step or retry.
 */
@Composable
fun PinSetupScreen(
    uiState: PinUiState,
    onDigit: (Char) -> Unit,
    onBackspace: () -> Unit,
    onBack: () -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val step = uiState.setupStep
    val keypadDigits = remember(uiState.keypadGeneration) { shuffledPinDigits() }
    val canGoBack = step == PinSetupStep.Confirm && !uiState.isSubmitting

    BackHandler(enabled = canGoBack) {
        onBack()
    }

    PinSetupContent(
        step = step,
        digits = keypadDigits,
        enteredLength = uiState.enteredLength,
        isError = uiState.setupMismatch,
        isSubmitting = uiState.isSubmitting,
        inputEnabled = uiState.canEnterPin,
        canGoBack = canGoBack,
        backspaceEnabled = (uiState.enteredLength > 0 || uiState.setupMismatch) &&
            uiState.canEnterPin,
        onBack = onBack,
        onDigit = onDigit,
        onBackspace = onBackspace,
        onContinue = onContinue,
        modifier = modifier,
    )
}

@Composable
private fun PinSetupContent(
    step: PinSetupStep,
    digits: List<Char>,
    enteredLength: Int,
    isError: Boolean,
    isSubmitting: Boolean,
    inputEnabled: Boolean,
    canGoBack: Boolean,
    backspaceEnabled: Boolean,
    onBack: () -> Unit,
    onDigit: (Char) -> Unit,
    onBackspace: () -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isConfirm = step == PinSetupStep.Confirm
    val title = if (isConfirm) "Confirm your PIN" else "Create your PIN"
    val description = if (isConfirm) {
        "Re-enter your PIN to make sure it matches."
    } else {
        "Use at least 6 digits to protect your private apps."
    }
    val stepIndex = if (isConfirm) 1 else 0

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
            SetupProgressHeader(
                stepIndex = stepIndex,
                showBack = canGoBack,
                onBack = onBack,
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ShieldBadge(
                    onDark = false,
                    iconRes = R.drawable.ic_shield_check,
                    size = 80.dp,
                    iconSize = 32.dp,
                )
                Spacer(Modifier.height(10.dp))

                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineLarge,
                    color = AshTheme.colors.textPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() },
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyLarge,
                    color = AshTheme.colors.textSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 300.dp),
                )
                Spacer(Modifier.height(18.dp))

                PinDots(
                    length = enteredLength,
                    isError = isError,
                    onDarkSurface = false,
                )

                AnimatedVisibility(
                    visible = isError,
                    enter = fadeIn(tween(160)) + expandVertically(tween(200)),
                    exit = fadeOut(tween(120)) + shrinkVertically(tween(160)),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Spacer(Modifier.height(10.dp))
                        InlineMessage(
                            text = "PINs don't match. Try again.",
                            tone = MessageTone.Error,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                Spacer(Modifier.height(if (isError) 12.dp else 18.dp))

                PinKeypad(
                    digits = digits,
                    onDigit = onDigit,
                    onBackspace = onBackspace,
                    onDark = false,
                    enabled = inputEnabled,
                    backspaceEnabled = backspaceEnabled,
                )
                Spacer(Modifier.height(12.dp))
            }

            PrimaryButton(
                text = if (isConfirm) "Confirm PIN" else "Continue",
                onClick = onContinue,
                enabled = enteredLength == PIN_LENGTH && inputEnabled,
                loading = isSubmitting,
                loadingText = "Saving PIN...",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = AshSpacing.sm, bottom = AshSpacing.md),
            )
        }
    }
}

@Composable
private fun SetupProgressHeader(
    stepIndex: Int,
    showBack: Boolean,
    onBack: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .padding(horizontal = AshSpacing.xs),
        contentAlignment = Alignment.Center,
    ) {
        if (showBack) {
            AshIconButton(
                iconRes = R.drawable.ic_arrow_left,
                contentDescription = stringResource(R.string.cd_go_back),
                onClick = onBack,
                contentColor = AshTheme.colors.textPrimary,
                modifier = Modifier.align(Alignment.CenterStart),
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.clearAndSetSemantics {
                contentDescription = "Step ${stepIndex + 1} of 2"
            },
        ) {
            Text(
                text = "Step ${stepIndex + 1} of 2",
                style = MaterialTheme.typography.labelMedium,
                color = AshTheme.colors.textSecondary,
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(2) { index ->
                    val active = index <= stepIndex
                    val color by animateColorAsState(
                        targetValue = if (active) AshTheme.colors.primary else AshTheme.colors.outline,
                        animationSpec = tween(200),
                        label = "SetupProgressColor",
                    )
                    Box(
                        modifier = Modifier
                            .size(width = 28.dp, height = 4.dp)
                            .clip(AshShapes.Pill)
                            .background(color),
                    )
                }
            }
        }
    }
}

@Preview(name = "PIN setup – empty", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
private fun PinSetupEmptyPreview() {
    AshGuardTheme {
        PinSetupContent(
            step = PinSetupStep.Create,
            digits = PIN_PREVIEW_LAYOUT,
            enteredLength = 0,
            isError = false,
            isSubmitting = false,
            inputEnabled = true,
            canGoBack = false,
            backspaceEnabled = false,
            onBack = {},
            onDigit = {},
            onBackspace = {},
            onContinue = {},
        )
    }
}

@Preview(name = "PIN setup – ready to continue", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
private fun PinSetupReadyPreview() {
    AshGuardTheme {
        PinSetupContent(
            step = PinSetupStep.Create,
            digits = PIN_PREVIEW_LAYOUT,
            enteredLength = PIN_LENGTH,
            isError = false,
            isSubmitting = false,
            inputEnabled = true,
            canGoBack = false,
            backspaceEnabled = true,
            onBack = {},
            onDigit = {},
            onBackspace = {},
            onContinue = {},
        )
    }
}

@Preview(name = "PIN setup – confirmation mismatch", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
private fun PinSetupMismatchPreview() {
    AshGuardTheme {
        PinSetupContent(
            step = PinSetupStep.Confirm,
            digits = PIN_PREVIEW_LAYOUT_ALT,
            enteredLength = 0,
            isError = true,
            isSubmitting = false,
            inputEnabled = true,
            canGoBack = true,
            backspaceEnabled = true,
            onBack = {},
            onDigit = {},
            onBackspace = {},
            onContinue = {},
        )
    }
}
