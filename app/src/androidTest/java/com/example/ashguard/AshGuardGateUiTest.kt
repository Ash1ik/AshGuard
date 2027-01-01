package com.example.ashguard

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.ashguard.core.ui.theme.AshGuardTheme
import com.example.ashguard.feature.pin.ui.PinSecurityErrorKind
import com.example.ashguard.feature.pin.ui.PinSetupStep
import com.example.ashguard.feature.pin.ui.PinStage
import com.example.ashguard.feature.pin.ui.PinUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AshGuardGateUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun startupStates_renderCheckingSetupAndAuthenticationGate() {
        val state = mutableStateOf(PinUiState(stage = PinStage.Checking))
        setGateContent(state)

        composeRule.onNodeWithText("Checking PIN security...").assertExists()
        composeRule.onNodeWithText("Create your PIN").assertDoesNotExist()
        composeRule.onNodeWithText("Enter your PIN").assertDoesNotExist()

        composeRule.runOnIdle {
            state.value = PinUiState(stage = PinStage.Setup, setupStep = PinSetupStep.Create)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Create your PIN").assertExists()
        composeRule.onNodeWithText("Use at least 6 digits to protect your private apps.")
            .assertExists()
        composeRule.onNodeWithText("Enter your PIN").assertDoesNotExist()

        composeRule.runOnIdle {
            state.value = PinUiState(stage = PinStage.Authenticate)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Enter your PIN").assertExists()
        composeRule.onNodeWithText("Create your PIN").assertDoesNotExist()
    }

    @Test
    fun setupCompletion_navigatesFromSetupGateToAppDashboard() {
        val state = mutableStateOf(
            PinUiState(
                stage = PinStage.Setup,
                setupStep = PinSetupStep.Create,
                enteredLength = 6,
            )
        )
        setGateContent(
            state = state,
            onPinContinue = { state.value = PinUiState(stage = PinStage.Unlocked) },
        )

        composeRule.onNodeWithText("Create your PIN").assertExists()
        composeRule.onNodeWithText("Continue").assertIsEnabled().performClick()

        awaitDashboard()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Select apps").assertExists()
        composeRule.onNodeWithText("Create your PIN").assertDoesNotExist()
    }

    @Test
    fun authCompletion_navigatesFromAuthGateToAppDashboard() {
        val state = mutableStateOf(
            PinUiState(
                stage = PinStage.Authenticate,
                enteredLength = 6,
            )
        )
        setGateContent(
            state = state,
            onPinContinue = { state.value = PinUiState(stage = PinStage.Unlocked) },
        )

        composeRule.onNodeWithText("Enter your PIN").assertExists()
        composeRule.onNodeWithText("Unlock").assertIsEnabled().performClick()

        awaitDashboard()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Select apps").assertExists()
        composeRule.onNodeWithText("Enter your PIN").assertDoesNotExist()
    }

    @Test
    fun unlockedShell_keepsExistingSettingsNavigation() {
        val state = mutableStateOf(PinUiState(stage = PinStage.Unlocked))
        setGateContent(state = state)

        awaitDashboard()
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Open settings").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithText("Manage your app security")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.onNodeWithText("Settings").assertExists()

        composeRule.onNodeWithContentDescription("Go back").performClick()
        awaitDashboard()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Select apps").assertExists()
    }

    @Test
    fun lockingFromSettings_clearsProtectedRouteUntilAuthenticatedAgain() {
        val state = mutableStateOf(PinUiState(stage = PinStage.Unlocked))
        setGateContent(state = state)

        awaitDashboard()
        composeRule.onNodeWithContentDescription("Open settings").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithText("Manage your app security")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.onNodeWithText("Settings").assertExists()

        composeRule.runOnIdle {
            state.value = PinUiState(stage = PinStage.Authenticate)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Enter your PIN").assertExists()
        composeRule.onNodeWithText("Settings").assertDoesNotExist()
        composeRule.onNodeWithText("Select apps").assertDoesNotExist()

        composeRule.runOnIdle {
            state.value = PinUiState(stage = PinStage.Unlocked)
        }
        awaitDashboard()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Select apps").assertExists()
        composeRule.onNodeWithText("Settings").assertDoesNotExist()
    }

    @Test
    fun authFeedback_reportsRemainingAttemptsAndLockoutCountdown() {
        val receivedDigits = mutableListOf<Char>()
        val state = mutableStateOf(
            PinUiState(
                stage = PinStage.Authenticate,
                remainingAttempts = 4,
            )
        )
        setGateContent(
            state = state,
            onPinDigit = { receivedDigits += it },
        )

        composeRule.onNodeWithText("Incorrect PIN. 4 attempts remaining.").assertExists()
        composeRule.onNodeWithContentDescription("Digit 1").assertIsEnabled().performClick()
        assertEquals(listOf('1'), receivedDigits)

        composeRule.runOnIdle {
            state.value = PinUiState(
                stage = PinStage.Authenticate,
                lockoutRemainingMillis = 30_000L,
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Too many incorrect attempts. Try again in 30s.")
            .assertExists()
        composeRule.onNodeWithText("Incorrect PIN. 4 attempts remaining.").assertDoesNotExist()
        composeRule.onNodeWithText("Unlock").assertIsNotEnabled()
        composeRule.onNodeWithContentDescription("Digit 1").assertIsNotEnabled()

        composeRule.runOnIdle {
            state.value = PinUiState(
                stage = PinStage.Authenticate,
                lockoutRemainingMillis = 25_000L,
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Too many incorrect attempts. Try again in 25s.")
            .assertExists()
        composeRule.onNodeWithText("Unlock").assertIsNotEnabled()
    }

    @Test
    fun securityError_isControlledAndRetryRechecksWithoutOfferingSetup() {
        val state = mutableStateOf(
            PinUiState(
                stage = PinStage.SecurityError,
                securityErrorKind = PinSecurityErrorKind.Storage,
            )
        )
        var retryClicks = 0
        setGateContent(
            state = state,
            onRetrySecurityCheck = {
                retryClicks += 1
                state.value = PinUiState(stage = PinStage.Checking)
            },
        )

        composeRule.onNodeWithText("Secure storage unavailable").assertExists()
        composeRule.onNodeWithText(
            "AshGuard can't access its secure PIN storage right now. " +
                "Your PIN has not been reset. Check device storage and try again."
        ).assertExists()
        composeRule.onNodeWithText("Create your PIN").assertDoesNotExist()
        composeRule.onNodeWithText("Enter your PIN").assertDoesNotExist()

        composeRule.onNodeWithText("Try again").performClick()
        composeRule.waitForIdle()
        assertEquals(1, retryClicks)
        composeRule.onNodeWithText("Checking PIN security...").assertExists()
        composeRule.onNodeWithText("Secure storage unavailable").assertDoesNotExist()
    }

    private fun setGateContent(
        state: MutableState<PinUiState>,
        onPinDigit: (Char) -> Unit = {},
        onPinBackspace: () -> Unit = {},
        onSetupBack: () -> Unit = {},
        onPinContinue: () -> Unit = {},
        onRetrySecurityCheck: () -> Unit = {},
    ) {
        composeRule.setContent {
            AshGuardTheme {
                AshGuardAppContent(
                    pinUiState = state.value,
                    onPinDigit = onPinDigit,
                    onPinBackspace = onPinBackspace,
                    onSetupBack = onSetupBack,
                    onPinContinue = onPinContinue,
                    onRetrySecurityCheck = onRetrySecurityCheck,
                )
            }
        }
    }

    private fun awaitDashboard() {
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            composeRule.onAllNodesWithText("Select apps")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
    }
}
