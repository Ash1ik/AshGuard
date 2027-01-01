package com.example.ashguard.core.security.auth

data class PinAttemptStatus(
    val failedAttempts: Int,
    val isLockedOut: Boolean,
    val remainingAttempts: Int,
    val remainingLockoutMillis: Long,
)
