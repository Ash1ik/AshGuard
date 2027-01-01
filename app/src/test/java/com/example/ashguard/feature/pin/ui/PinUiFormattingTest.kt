package com.example.ashguard.feature.pin.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PinUiFormattingTest {

    @Test
    fun remainingLockoutSeconds_roundsUpWithoutOverflow() {
        assertEquals(0L, remainingLockoutSeconds(0L))
        assertEquals(1L, remainingLockoutSeconds(1L))
        assertEquals(1L, remainingLockoutSeconds(999L))
        assertEquals(1L, remainingLockoutSeconds(1_000L))
        assertEquals(2L, remainingLockoutSeconds(1_001L))
        assertEquals(30L, remainingLockoutSeconds(30_000L))
        assertEquals(30L, remainingLockoutSeconds(29_001L))
        assertEquals(Long.MAX_VALUE / 1_000L + 1L, remainingLockoutSeconds(Long.MAX_VALUE))
        assertEquals(0L, remainingLockoutSeconds(-50L))
    }

    @Test
    fun feedbackMessages_coverRemainingAttemptsAndLockoutTime() {
        assertEquals("Incorrect PIN.", incorrectPinMessage(0))
        assertEquals("Incorrect PIN. 1 attempt remaining.", incorrectPinMessage(1))
        assertEquals("Incorrect PIN. 4 attempts remaining.", incorrectPinMessage(4))
        assertEquals(
            "Too many incorrect attempts. Try again in 30s.",
            lockoutMessage(30_000L),
        )
        assertEquals(
            "Too many incorrect attempts. Try again in 3s.",
            lockoutMessage(2_500L),
        )
    }

    @Test
    fun securityErrors_areControlledAndNeverSuggestReplacingThePin() {
        for (kind in listOf(
            PinSecurityErrorKind.Storage,
            PinSecurityErrorKind.SecurityData,
            null,
        )) {
            assertTrue(securityErrorTitle(kind).isNotBlank())
            val message = securityErrorMessage(kind)
            assertTrue(message.contains("has not been reset"))
            assertFalse(message.contains("Create", ignoreCase = true))
            assertFalse(message.contains("change", ignoreCase = true))
        }
    }
}
