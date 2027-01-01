package com.example.ashguard.core.security.auth

sealed interface PinAuthResult {

    data object Success : PinAuthResult

    data class InvalidPin(
        val remainingAttempts: Int
    ) : PinAuthResult

    data class LockedOut(
        val remainingLockoutMillis: Long
    ) : PinAuthResult

    data object PinNotSet : PinAuthResult
}