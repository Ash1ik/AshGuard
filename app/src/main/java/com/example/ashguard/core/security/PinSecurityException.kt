package com.example.ashguard.core.security

/**
 * Base type for security-domain failures that must not be treated as an ordinary incorrect PIN or
 * unset PIN at authentication/UI boundaries.
 */
open class PinSecurityException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)
