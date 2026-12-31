package com.example.ashguard.feature.pin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.ashguard.R
import com.example.ashguard.core.ui.components.AshIconButton
import com.example.ashguard.core.ui.components.InlineMessage
import com.example.ashguard.core.ui.components.MessageTone
import com.example.ashguard.core.ui.components.ShieldBadge
import com.example.ashguard.core.ui.theme.AshTheme
import com.example.ashguard.core.ui.theme.AshGuardTheme
import com.example.ashguard.core.ui.theme.AshShapes
import com.example.ashguard.core.ui.theme.AshSpacing
import com.example.ashguard.feature.pin.components.PIN_LENGTH
import com.example.ashguard.feature.pin.components.PIN_PREVIEW_LAYOUT
import com.example.ashguard.feature.pin.components.PIN_PREVIEW_LAYOUT_ALT
import com.example.ashguard.feature.pin.components.PinDemoSheet
import com.example.ashguard.feature.pin.components.PinDots
import com.example.ashguard.feature.pin.components.PinKeypad
import com.example.ashguard.feature.pin.components.shuffledPinDigits

/**
 * Focused, dark PIN verification screen.
 *
 * UI demonstration only: the keypad starts with a fresh shuffled layout every time this screen
 * is entered, stays stable during one entry, and reshuffles after a failed attempt. It emits
 * digits to temporary state, and six entered digits advance as a mock success. No PIN is
 * verified, compared or stored. A clearly labelled preview sheet lets you inspect the error
 * and lockout visuals.
 */
@Composable
fun PinLockScreen(
    onVerified: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = "App locked",
    description: String = "Enter your PIN to continue.",
) {
    // Temporary UI demonstration state. Digits are never persisted or logged.
    var input by remember { mutableStateOf("") }
    var hasError by remember { mutableStateOf(false) }
    var isLockedOut by remember { mutableStateOf(false) }
    var keypadDigits by remember { mutableStateOf(shuffledPinDigits()) }
    var showDemoSheet by rememberSaveable { mutableStateOf(false) }

    val onDigit: (Char) -> Unit = { digit ->
        if (!isLockedOut) {
            val base = if (hasError) "" else input
            hasError = false
            val next = if (base.length < PIN_LENGTH) base + digit else base
            if (next.length == PIN_LENGTH) {
                // Mock success path for the UI demonstration.
                input = ""
                showDemoSheet = false
                onVerified()
            } else {
                input = next
            }
        }
    }

    val onBackspace: () -> Unit = {
        if (!isLockedOut) {
            when {
                hasError -> {
                    hasError = false
                    input = ""
                }

                input.isNotEmpty() -> input = input.dropLast(1)
            }
        }
    }

    PinLockContent(
        title = title,
        description = description,
        enteredLength = if (hasError) PIN_LENGTH else input.length,
        hasError = hasError,
        isLockedOut = isLockedOut,
        digits = keypadDigits,
        onDigit = onDigit,
        onBackspace = onBackspace,
        backspaceEnabled = input.isNotEmpty() || hasError,
        onBack = {
            showDemoSheet = false
            onBack()
        },
        onPreviewStates = { showDemoSheet = true },
        modifier = modifier,
    )

    if (showDemoSheet) {
        PinDemoSheet(
            isLockedOut = isLockedOut,
            onDismissRequest = { showDemoSheet = false },
            onSimulateSuccess = {
                showDemoSheet = false
                input = ""
                hasError = false
                isLockedOut = false
                onVerified()
            },
            onSimulateIncorrect = {
                showDemoSheet = false
                input = ""
                hasError = true
                isLockedOut = false
                keypadDigits = shuffledPinDigits(previous = keypadDigits)
            },
            onSimulateLockout = {
                showDemoSheet = false
                input = ""
                hasError = false
                isLockedOut = true
            },
            onReset = {
                showDemoSheet = false
                input = ""
                hasError = false
                isLockedOut = false
                keypadDigits = shuffledPinDigits(previous = keypadDigits)
            },
        )
    }
}

@Composable
private fun PinLockContent(
    title: String,
    description: String,
    enteredLength: Int,
    hasError: Boolean,
    isLockedOut: Boolean,
    digits: List<Char>,
    onDigit: (Char) -> Unit,
    onBackspace: () -> Unit,
    backspaceEnabled: Boolean,
    onBack: () -> Unit,
    onPreviewStates: () -> Unit,
    modifier: Modifier = Modifier,
) {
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
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .padding(horizontal = AshSpacing.xs),
                contentAlignment = Alignment.Center,
            ) {
                AshIconButton(
                    iconRes = R.drawable.ic_arrow_left,
                    contentDescription = stringResource(R.string.cd_go_back),
                    onClick = onBack,
                    containerColor = AshTheme.colors.navySurface,
                    pressedContainerColor = AshTheme.colors.navyElevated,
                    contentColor = AshTheme.colors.pinTextPrimary,
                    outlineColor = AshTheme.colors.navyOutline,
                    modifier = Modifier.align(Alignment.CenterStart),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = painterResource(R.drawable.ic_shield_check),
                        contentDescription = null,
                        tint = AshTheme.colors.pinTextSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "AshGuard",
                        style = MaterialTheme.typography.labelLarge,
                        color = AshTheme.colors.pinTextSecondary,
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(6.dp))
                ShieldBadge(
                    onDark = true,
                    iconRes = R.drawable.ic_lock,
                    size = 82.dp,
                    iconSize = 32.dp,
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.displayLarge,
                    color = AshTheme.colors.pinTextPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() },
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyLarge,
                    color = AshTheme.colors.pinTextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 300.dp),
                )
                Spacer(Modifier.height(20.dp))

                PinDots(
                    length = enteredLength,
                    isError = hasError,
                    onDarkSurface = true,
                )
                Spacer(Modifier.height(12.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        hasError -> InlineMessage(
                            text = "Incorrect PIN. Try again.",
                            tone = MessageTone.Error,
                            onDark = true,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        isLockedOut -> InlineMessage(
                            text = "Too many attempts. Try again in 30 seconds.",
                            tone = MessageTone.Warning,
                            onDark = true,
                            iconRes = R.drawable.ic_clock,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))

                PinKeypad(
                    digits = digits,
                    onDigit = onDigit,
                    onBackspace = onBackspace,
                    onDark = true,
                    enabled = !isLockedOut,
                    backspaceEnabled = backspaceEnabled && !isLockedOut,
                )
                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .clip(AshShapes.Pill)
                        .clickable(
                            role = Role.Button,
                            onClick = onPreviewStates,
                        )
                        .defaultMinSize(minHeight = 48.dp)
                        .padding(horizontal = AshSpacing.md, vertical = AshSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_info),
                        contentDescription = null,
                        tint = AshTheme.colors.pinTextSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Preview UI states",
                        style = MaterialTheme.typography.labelMedium,
                        color = AshTheme.colors.pinTextSecondary,
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Preview(name = "PIN lock – empty", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
private fun PinLockEmptyPreview() {
    AshGuardTheme {
        PinLockContent(
            title = "App locked",
            description = "Enter your PIN to continue.",
            enteredLength = 0,
            hasError = false,
            isLockedOut = false,
            digits = PIN_PREVIEW_LAYOUT,
            onDigit = {},
            onBackspace = {},
            backspaceEnabled = false,
            onBack = {},
            onPreviewStates = {},
        )
    }
}

@Preview(name = "PIN lock – typing", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
private fun PinLockTypingPreview() {
    AshGuardTheme {
        PinLockContent(
            title = "App locked",
            description = "Enter your PIN to continue.",
            enteredLength = 4,
            hasError = false,
            isLockedOut = false,
            digits = PIN_PREVIEW_LAYOUT,
            onDigit = {},
            onBackspace = {},
            backspaceEnabled = true,
            onBack = {},
            onPreviewStates = {},
        )
    }
}

@Preview(name = "PIN lock – wrong PIN", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
private fun PinLockErrorPreview() {
    AshGuardTheme {
        PinLockContent(
            title = "App locked",
            description = "Enter your PIN to continue.",
            enteredLength = PIN_LENGTH,
            hasError = true,
            isLockedOut = false,
            digits = PIN_PREVIEW_LAYOUT_ALT,
            onDigit = {},
            onBackspace = {},
            backspaceEnabled = true,
            onBack = {},
            onPreviewStates = {},
        )
    }
}

@Preview(name = "PIN lock – temporary lockout", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
private fun PinLockLockoutPreview() {
    AshGuardTheme {
        PinLockContent(
            title = "App locked",
            description = "Enter your PIN to continue.",
            enteredLength = 0,
            hasError = false,
            isLockedOut = true,
            digits = PIN_PREVIEW_LAYOUT_ALT,
            onDigit = {},
            onBackspace = {},
            backspaceEnabled = false,
            onBack = {},
            onPreviewStates = {},
        )
    }
}
