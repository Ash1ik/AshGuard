package com.example.ashguard.feature.pin.ui

import com.example.ashguard.feature.pin.components.PIN_LENGTH

enum class PinStage {
    Checking,
    Setup,
    Authenticate,
    Unlocked,
    SecurityError,
}

enum class PinSetupStep {
    Create,
    Confirm,
}

enum class PinSecurityErrorKind {
    Storage,
    SecurityData,
}

/**
 * UI state for the PIN gate.
 *
 * This state intentionally contains only presentation-safe values: entry length, status flags,
 * attempt counts and error categories. It never contains the PIN, salt, derived hash, encryption
 * key, ciphertext or raw exception messages.
 */
data class PinUiState(
    val stage: PinStage = PinStage.Checking,
    val setupStep: PinSetupStep = PinSetupStep.Create,
    val enteredLength: Int = 0,
    val isSubmitting: Boolean = false,
    val setupMismatch: Boolean = false,
    val remainingAttempts: Int? = null,
    val lockoutRemainingMillis: Long? = null,
    val securityErrorKind: PinSecurityErrorKind? = null,
    val keypadGeneration: Int = 0,
) {
    val isLockedOut: Boolean
        get() = stage == PinStage.Authenticate && (lockoutRemainingMillis ?: 0L) > 0L

    val canEnterPin: Boolean
        get() = !isSubmitting &&
            !isLockedOut &&
            (stage == PinStage.Setup || stage == PinStage.Authenticate)

    val canContinue: Boolean
        get() = canEnterPin && enteredLength == PIN_LENGTH
}

internal fun remainingLockoutSeconds(remainingMillis: Long): Long {
    val millis = remainingMillis.coerceAtLeast(0L)
    return millis / 1_000L + if (millis % 1_000L == 0L) 0L else 1L
}

internal fun incorrectPinMessage(remainingAttempts: Int): String = when {
    remainingAttempts <= 0 -> "Incorrect PIN."
    remainingAttempts == 1 -> "Incorrect PIN. 1 attempt remaining."
    else -> "Incorrect PIN. $remainingAttempts attempts remaining."
}

internal fun lockoutMessage(remainingMillis: Long): String =
    "Too many incorrect attempts. Try again in ${remainingLockoutSeconds(remainingMillis)}s."

internal fun securityErrorTitle(kind: PinSecurityErrorKind?): String = when (kind) {
    PinSecurityErrorKind.Storage -> "Secure storage unavailable"
    PinSecurityErrorKind.SecurityData, null -> "PIN data couldn't be verified"
}

internal fun securityErrorMessage(kind: PinSecurityErrorKind?): String = when (kind) {
    PinSecurityErrorKind.Storage ->
        "AshGuard can't access its secure PIN storage right now. Your PIN has not been reset. Check device storage and try again."

    PinSecurityErrorKind.SecurityData, null ->
        "AshGuard can't safely open your saved PIN data. Your PIN has not been reset. Try again or restart the app."
}
