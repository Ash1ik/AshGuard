package com.example.ashguard.feature.onboarding.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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

private enum class PinSetupStep { Create, Confirm }

/**
 * UI-only PIN creation flow: create a 6-digit PIN, then confirm it.
 *
 * The keypad is freshly shuffled whenever the screen is entered and whenever a new entry step
 * or retry starts, while staying stable during digit entry. The typed digits live only in
 * temporary in-memory UI state and are never logged, rendered or persisted. Submitting the
 * confirmation only demonstrates navigation and UI states.
 */
@Composable
fun PinSetupScreen(
    onPinConfirmed: () -> Unit,
    modifier: Modifier = Modifier,
    isChangingPin: Boolean = false,
    onExit: (() -> Unit)? = null,
) {
    var stepName by rememberSaveable { mutableStateOf(PinSetupStep.Create.name) }
    val step = PinSetupStep.valueOf(stepName)

    // Temporary visual demonstration state only; intentionally not saveable.
    var firstEntry by remember { mutableStateOf("") }
    var currentInput by remember { mutableStateOf("") }
    var showMismatch by remember { mutableStateOf(false) }
    var keypadDigits by remember { mutableStateOf(shuffledPinDigits()) }

    val canGoBack = step == PinSetupStep.Confirm || onExit != null

    fun goBack() {
        if (step == PinSetupStep.Confirm) {
            stepName = PinSetupStep.Create.name
            firstEntry = ""
            currentInput = ""
            showMismatch = false
            keypadDigits = shuffledPinDigits(previous = keypadDigits)
        } else {
            onExit?.invoke()
        }
    }

    BackHandler(enabled = canGoBack) { goBack() }

    val onDigit: (Char) -> Unit = { digit ->
        if (currentInput.length < PIN_LENGTH) {
            if (showMismatch) showMismatch = false
            currentInput += digit
        }
    }

    val onBackspace: () -> Unit = {
        when {
            showMismatch -> showMismatch = false
            currentInput.isNotEmpty() -> currentInput = currentInput.dropLast(1)
        }
    }

    val onContinue: () -> Unit = {
        if (currentInput.length == PIN_LENGTH) {
            when (step) {
                PinSetupStep.Create -> {
                    firstEntry = currentInput
                    currentInput = ""
                    showMismatch = false
                    keypadDigits = shuffledPinDigits(previous = keypadDigits)
                    stepName = PinSetupStep.Confirm.name
                }

                PinSetupStep.Confirm -> {
                    if (currentInput == firstEntry) {
                        // Clear temporary entries before handing control to the host UI.
                        firstEntry = ""
                        currentInput = ""
                        showMismatch = false
                        onPinConfirmed()
                    } else {
                        currentInput = ""
                        showMismatch = true
                        keypadDigits = shuffledPinDigits(previous = keypadDigits)
                    }
                }
            }
        }
    }

    PinSetupContent(
        step = step,
        digits = keypadDigits,
        enteredLength = currentInput.length,
        isError = showMismatch,
        isChangingPin = isChangingPin,
        canGoBack = canGoBack,
        backspaceEnabled = currentInput.isNotEmpty() || showMismatch,
        onBack = ::goBack,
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
    isChangingPin: Boolean,
    canGoBack: Boolean,
    backspaceEnabled: Boolean,
    onBack: () -> Unit,
    onDigit: (Char) -> Unit,
    onBackspace: () -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isConfirm = step == PinSetupStep.Confirm
    val title = when {
        !isConfirm && isChangingPin -> "Create a new PIN"
        !isConfirm -> "Create your PIN"
        isChangingPin -> "Confirm your new PIN"
        else -> "Confirm your PIN"
    }
    val description = when {
        !isConfirm -> "Use at least 6 digits to protect your private apps."
        isChangingPin -> "Re-enter your new PIN to confirm the change."
        else -> "Re-enter your PIN to make sure it matches."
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
                    backspaceEnabled = backspaceEnabled,
                )
                Spacer(Modifier.height(12.dp))
            }

            PrimaryButton(
                text = if (isConfirm) "Confirm PIN" else "Continue",
                onClick = onContinue,
                enabled = enteredLength == PIN_LENGTH,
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
            Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp)) {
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
            isChangingPin = false,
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
            isChangingPin = false,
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
            isChangingPin = false,
            canGoBack = true,
            backspaceEnabled = true,
            onBack = {},
            onDigit = {},
            onBackspace = {},
            onContinue = {},
        )
    }
}
