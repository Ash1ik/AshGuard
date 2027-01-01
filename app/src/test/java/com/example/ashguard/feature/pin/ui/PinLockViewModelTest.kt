package com.example.ashguard.feature.pin.ui

import com.example.ashguard.MainDispatcherRule
import com.example.ashguard.core.security.FakePinAttemptTimeSource
import com.example.ashguard.core.security.InMemoryPinAttemptStore
import com.example.ashguard.core.security.auth.PinAttemptLimiter
import com.example.ashguard.core.security.auth.PinAttemptStatus
import com.example.ashguard.core.security.auth.PinAuthManager
import com.example.ashguard.core.security.auth.PinAuthResult
import com.example.ashguard.core.security.auth.PinSetupManager
import com.example.ashguard.core.security.crypto.KeystoreException
import com.example.ashguard.core.security.crypto.PinRecordCryptoException
import com.example.ashguard.core.security.model.PinAttemptState
import com.example.ashguard.core.security.model.PinSecurityRecord
import com.example.ashguard.core.security.storage.PinAlreadySetException
import com.example.ashguard.core.security.storage.PinAttemptStorageException
import com.example.ashguard.core.security.storage.PinIncompleteRecordException
import com.example.ashguard.core.security.storage.PinRecordFormatException
import com.example.ashguard.core.security.storage.PinRecordStorageException
import com.example.ashguard.core.security.storage.PinRecordStore
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.coroutines.CoroutineContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PinLockViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val testDispatcher get() = mainDispatcherRule.testDispatcher

    private lateinit var pinSetupManager: PinSetupManager
    private lateinit var pinAuthManager: PinAuthManager
    private lateinit var pinRecordStore: PinRecordStore
    private lateinit var pinAttemptLimiter: PinAttemptLimiter
    private lateinit var monotonicTimeSource: FakePinAttemptTimeSource

    private val testRecord = PinSecurityRecord(
        salt = ByteArray(16) { index -> (index + 1).toByte() },
        derivedPinHash = ByteArray(32) { index -> (0xA0 + index).toByte() },
        hashAlgorithm = PinSecurityRecord.HASH_ALGORITHM_PBKDF2_HMAC_SHA256,
        iterationCount = 1_000,
        formatVersion = PinSecurityRecord.CURRENT_FORMAT_VERSION,
    )

    @Before
    fun setUp() {
        pinSetupManager = mockk()
        pinAuthManager = mockk()
        pinRecordStore = mockk()
        pinAttemptLimiter = mockk()
        monotonicTimeSource = FakePinAttemptTimeSource(elapsedRealtimeMillis = 0L)
    }

    @Test
    fun startup_withoutRecord_showsCheckingThenSetup() = runTest(testDispatcher) {
        stubStartupRequiresSetup()

        val viewModel = createViewModel()
        assertEquals(PinStage.Checking, viewModel.uiState.value.stage)

        advanceUntilIdle()

        assertEquals(
            PinUiState(stage = PinStage.Setup, setupStep = PinSetupStep.Create),
            viewModel.uiState.value,
        )
        coVerify(exactly = 1) { pinRecordStore.getPinSecurityRecord() }
        coVerify(exactly = 0) { pinAttemptLimiter.getStatus() }
        coVerify(exactly = 0) { pinSetupManager.setupPin(any()) }
        coVerify(exactly = 0) { pinAuthManager.verifyPin(any()) }
    }

    @Test
    fun startup_withRecord_showsAuthentication() = runTest(testDispatcher) {
        val viewModel = startAuthViewModel()

        assertEquals(
            PinUiState(stage = PinStage.Authenticate),
            viewModel.uiState.value,
        )
        coVerify(exactly = 1) { pinRecordStore.getPinSecurityRecord() }
        coVerify(exactly = 1) { pinAttemptLimiter.getStatus() }
        coVerify(exactly = 0) { pinSetupManager.setupPin(any()) }
    }

    @Test
    fun startup_withActiveLockout_showsRemainingTimeAndBlocksInput() = runTest(testDispatcher) {
        stubStartupRequiresAuth(
            status = PinAttemptStatus(
                failedAttempts = 5,
                isLockedOut = true,
                remainingAttempts = 0,
                remainingLockoutMillis = 30_000L,
            )
        )
        val viewModel = createViewModel()
        viewModel.onAppForegrounded()
        runCurrent()

        var state = viewModel.uiState.value
        assertEquals(PinStage.Authenticate, state.stage)
        assertTrue(state.isLockedOut)
        assertEquals(30_000L, state.lockoutRemainingMillis)
        assertFalse(state.canEnterPin)
        assertNull(state.remainingAttempts)

        viewModel.onDigit('1')
        viewModel.onBackspace()
        viewModel.onContinue()
        assertEquals(0, viewModel.uiState.value.enteredLength)
        coVerify(exactly = 0) { pinAuthManager.verifyPin(any()) }
        coVerify(exactly = 0) { pinSetupManager.setupPin(any()) }

        advanceCountdown(1_000L)
        assertEquals(29_000L, viewModel.uiState.value.lockoutRemainingMillis)

        advanceCountdown(29_000L)
        state = viewModel.uiState.value
        assertNull(state.lockoutRemainingMillis)
        assertFalse(state.isLockedOut)
        assertTrue(state.canEnterPin)

        coVerify(exactly = 0) { pinAuthManager.verifyPin(any()) }
    }

    @Test
    fun lockoutCountdown_derivesRemainingTimeFromMonotonicClock() = runTest(testDispatcher) {
        monotonicTimeSource.elapsedRealtimeMillis = 100_000L
        stubStartupRequiresAuth(
            status = PinAttemptStatus(
                failedAttempts = 5,
                isLockedOut = true,
                remainingAttempts = 0,
                remainingLockoutMillis = 30_000L,
            )
        )
        val viewModel = createViewModel()
        viewModel.onAppForegrounded()
        runCurrent()

        assertEquals(30_000L, viewModel.uiState.value.lockoutRemainingMillis)

        // One scheduled tick fires, but the monotonic clock advanced 7.5 seconds since the
        // authoritative status was read. A local decrement-by-tick counter would show 29 seconds.
        monotonicTimeSource.elapsedRealtimeMillis = 107_500L
        advanceTimeBy(1_000L)
        runCurrent()
        assertEquals(22_500L, viewModel.uiState.value.lockoutRemainingMillis)
        assertTrue(viewModel.uiState.value.isLockedOut)

        // Simulate a stalled/woken scheduler: the displayed remaining time catches up from the
        // monotonic deadline instead of losing or retaining stale local counts.
        monotonicTimeSource.elapsedRealtimeMillis = 129_500L
        advanceTimeBy(1_000L)
        runCurrent()
        assertEquals(500L, viewModel.uiState.value.lockoutRemainingMillis)
        assertTrue(viewModel.uiState.value.isLockedOut)

        monotonicTimeSource.elapsedRealtimeMillis = 130_000L
        advanceTimeBy(500L)
        runCurrent()
        val state = viewModel.uiState.value
        assertNull(state.lockoutRemainingMillis)
        assertFalse(state.isLockedOut)
        assertTrue(state.canEnterPin)
        coVerify(exactly = 0) { pinAuthManager.verifyPin(any()) }
    }

    @Test
    fun startup_corruptedOrUnavailableStorage_showsControlledSecurityError() = runTest(testDispatcher) {
        val cases = listOf(
            PinRecordStorageException("record storage failed") to PinSecurityErrorKind.Storage,
            PinAttemptStorageException("attempt storage failed") to PinSecurityErrorKind.Storage,
            PinIncompleteRecordException() to PinSecurityErrorKind.SecurityData,
            PinRecordFormatException("bad format") to PinSecurityErrorKind.SecurityData,
            PinRecordCryptoException("decrypt failed") to PinSecurityErrorKind.SecurityData,
            KeystoreException("key retrieval failed") to PinSecurityErrorKind.SecurityData,
            IllegalStateException("unexpected failure") to PinSecurityErrorKind.SecurityData,
        )

        for ((failure, expectedKind) in cases) {
            coEvery { pinRecordStore.getPinSecurityRecord() } throws failure
            val viewModel = createViewModel()
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(PinStage.SecurityError, state.stage)
            assertEquals(expectedKind, state.securityErrorKind)
            assertFalse(state.stage == PinStage.Setup)
            assertFalse(state.stage == PinStage.Unlocked)
            coVerify(exactly = 0) { pinSetupManager.setupPin(any()) }
            coVerify(exactly = 0) { pinAuthManager.verifyPin(any()) }
        }
    }

    @Test
    fun startup_attemptStatusFailure_showsStorageSecurityError() = runTest(testDispatcher) {
        coEvery { pinRecordStore.getPinSecurityRecord() } returns testRecord
        coEvery { pinAttemptLimiter.getStatus() } throws PinAttemptStorageException(
            "attempt state malformed"
        )

        val viewModel = createViewModel()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(PinStage.SecurityError, state.stage)
        assertEquals(PinSecurityErrorKind.Storage, state.securityErrorKind)
        assertFalse(state.stage == PinStage.Setup)
    }

    @Test
    fun securityError_retryRechecksStorageAndRecovers() = runTest(testDispatcher) {
        coEvery { pinRecordStore.getPinSecurityRecord() } throws PinRecordStorageException(
            "temporarily unavailable"
        )
        val viewModel = createViewModel()
        viewModel.onAppForegrounded()
        advanceUntilIdle()
        assertEquals(PinStage.SecurityError, viewModel.uiState.value.stage)

        coEvery { pinRecordStore.getPinSecurityRecord() } returns null
        viewModel.onRetrySecurityCheck()
        assertEquals(PinStage.Checking, viewModel.uiState.value.stage)

        advanceUntilIdle()
        assertEquals(PinStage.Setup, viewModel.uiState.value.stage)
        assertEquals(PinSetupStep.Create, viewModel.uiState.value.setupStep)
    }

    @Test
    fun setup_matchingEntries_submitsOnceAndUnlocks() = runTest(testDispatcher) {
        coEvery { pinSetupManager.setupPin(PIN_A) } returns Unit
        coEvery { pinAttemptLimiter.recordSuccessfulAttempt() } returns PinAttemptState()
        val viewModel = startSetupViewModel()

        enterPin(viewModel, PIN_A)
        assertEquals(6, viewModel.uiState.value.enteredLength)
        assertFalse(viewModel.uiState.value.toString().contains(PIN_A))

        viewModel.onContinue()
        val confirmState = viewModel.uiState.value
        assertEquals(PinSetupStep.Confirm, confirmState.setupStep)
        assertEquals(0, confirmState.enteredLength)
        assertEquals(1, confirmState.keypadGeneration)
        assertFalse(confirmState.setupMismatch)
        assertFalse(confirmState.toString().contains(PIN_A))

        enterPin(viewModel, PIN_A)
        viewModel.onContinue()
        assertTrue(viewModel.uiState.value.isSubmitting)
        assertFalse(viewModel.uiState.value.canEnterPin)
        assertEquals(0, viewModel.uiState.value.enteredLength)

        advanceUntilIdle()

        assertEquals(PinUiState(stage = PinStage.Unlocked), viewModel.uiState.value)
        coVerify(exactly = 1) { pinSetupManager.setupPin(PIN_A) }
        coVerify(exactly = 1) { pinAttemptLimiter.recordSuccessfulAttempt() }
        coVerify(exactly = 0) { pinAuthManager.verifyPin(any()) }
    }

    @Test
    fun setup_mismatchBackspaceAndBack_neverSubmitsUntilMatch() = runTest(testDispatcher) {
        coEvery { pinSetupManager.setupPin(PIN_B) } returns Unit
        coEvery { pinAttemptLimiter.recordSuccessfulAttempt() } returns PinAttemptState()
        val viewModel = startSetupViewModel()

        enterPin(viewModel, PIN_A)
        viewModel.onContinue()

        enterPin(viewModel, PIN_B)
        viewModel.onContinue()
        var state = viewModel.uiState.value
        assertEquals(PinSetupStep.Confirm, state.setupStep)
        assertTrue(state.setupMismatch)
        assertEquals(0, state.enteredLength)
        assertFalse(state.isSubmitting)
        coVerify(exactly = 0) { pinSetupManager.setupPin(any()) }

        viewModel.onBackspace()
        assertFalse(viewModel.uiState.value.setupMismatch)

        enterPin(viewModel, PIN_B)
        viewModel.onContinue()
        assertTrue(viewModel.uiState.value.setupMismatch)

        viewModel.onBack()
        state = viewModel.uiState.value
        assertEquals(PinSetupStep.Create, state.setupStep)
        assertFalse(state.setupMismatch)
        assertEquals(0, state.enteredLength)

        // Re-enter a different PIN to prove the previous first entry was cleared.
        enterPin(viewModel, PIN_B)
        viewModel.onContinue()
        enterPin(viewModel, PIN_A)
        viewModel.onContinue()
        assertTrue(viewModel.uiState.value.setupMismatch)
        coVerify(exactly = 0) { pinSetupManager.setupPin(any()) }

        viewModel.onBack()
        enterPin(viewModel, PIN_B)
        viewModel.onContinue()
        enterPin(viewModel, PIN_B)
        viewModel.onContinue()
        advanceUntilIdle()

        assertEquals(PinStage.Unlocked, viewModel.uiState.value.stage)
        coVerify(exactly = 1) { pinSetupManager.setupPin(PIN_B) }
    }

    @Test
    fun setup_whenPinAlreadyExists_transitionsToAuthenticationWithoutReplacingPin() =
        runTest(testDispatcher) {
            coEvery { pinSetupManager.setupPin(PIN_A) } throws PinAlreadySetException()
            coEvery { pinAttemptLimiter.getStatus() } returns unlockedStatus()
            val viewModel = startSetupViewModel()

            enterPin(viewModel, PIN_A)
            viewModel.onContinue()
            enterPin(viewModel, PIN_A)
            coEvery { pinRecordStore.getPinSecurityRecord() } returns testRecord
            viewModel.onContinue()
            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertEquals(PinStage.Authenticate, state.stage)
            assertFalse(state.stage == PinStage.Unlocked)
            assertFalse(state.isSubmitting)
            coVerify(exactly = 1) { pinSetupManager.setupPin(PIN_A) }
            coVerify(exactly = 1) { pinAttemptLimiter.getStatus() }
            coVerify(exactly = 0) { pinAttemptLimiter.recordSuccessfulAttempt() }
        }

    @Test
    fun setup_securityFailure_showsSecurityErrorAndNotUnlocked() = runTest(testDispatcher) {
        val sensitiveMessage = "SENSITIVE_KEYSTORE_DETAIL"
        coEvery { pinSetupManager.setupPin(PIN_A) } throws KeystoreException(sensitiveMessage)
        val viewModel = startSetupViewModel()

        enterPin(viewModel, PIN_A)
        viewModel.onContinue()
        enterPin(viewModel, PIN_A)
        viewModel.onContinue()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(PinStage.SecurityError, state.stage)
        assertEquals(PinSecurityErrorKind.SecurityData, state.securityErrorKind)
        assertFalse(state.stage == PinStage.Unlocked)
        assertEquals(0, state.enteredLength)
        assertFalse(state.toString().contains(PIN_A))
        assertFalse(state.toString().contains(sensitiveMessage))
        coVerify(exactly = 1) { pinSetupManager.setupPin(PIN_A) }
        coVerify(exactly = 0) { pinAttemptLimiter.recordSuccessfulAttempt() }
    }

    @Test
    fun setup_repeatedEventsWhileSubmitting_onlyOneSetupOperationRuns() = runTest(testDispatcher) {
        coEvery { pinSetupManager.setupPin(PIN_A) } coAnswers { delay(500L) }
        coEvery { pinAttemptLimiter.recordSuccessfulAttempt() } returns PinAttemptState()
        val viewModel = startSetupViewModel()

        enterPin(viewModel, PIN_A)
        viewModel.onContinue()
        enterPin(viewModel, PIN_A)
        viewModel.onContinue()
        assertTrue(viewModel.uiState.value.isSubmitting)

        repeat(10) {
            viewModel.onContinue()
            viewModel.onDigit('9')
            viewModel.onBackspace()
            viewModel.onBack()
            viewModel.onRetrySecurityCheck()
        }
        assertEquals(0, viewModel.uiState.value.enteredLength)
        assertTrue(viewModel.uiState.value.isSubmitting)

        advanceTimeBy(500L)
        runCurrent()

        assertEquals(PinStage.Unlocked, viewModel.uiState.value.stage)
        coVerify(exactly = 1) { pinSetupManager.setupPin(PIN_A) }
        coVerify(exactly = 1) { pinAttemptLimiter.recordSuccessfulAttempt() }
    }

    @Test
    fun auth_success_unlocks() = runTest(testDispatcher) {
        val viewModel = startAuthViewModel()
        coEvery { pinAuthManager.verifyPin(PIN_A) } returns PinAuthResult.Success

        enterPin(viewModel, PIN_A)
        viewModel.onContinue()
        assertTrue(viewModel.uiState.value.isSubmitting)
        assertFalse(viewModel.uiState.value.canEnterPin)
        assertEquals(0, viewModel.uiState.value.enteredLength)

        advanceUntilIdle()

        assertEquals(PinUiState(stage = PinStage.Unlocked), viewModel.uiState.value)
        coVerify(exactly = 1) { pinAuthManager.verifyPin(PIN_A) }
        coVerify(exactly = 0) { pinSetupManager.setupPin(any()) }
    }

    @Test
    fun auth_invalidPin_showsRemainingAttempts_andRequiresFreshEntry() =
        runTest(testDispatcher) {
            val viewModel = startAuthViewModel()
            coEvery { pinAuthManager.verifyPin(PIN_B) } returns PinAuthResult.InvalidPin(4)

            enterPin(viewModel, PIN_B)
            viewModel.onContinue()
            assertTrue(viewModel.uiState.value.isSubmitting)
            advanceUntilIdle()

            var state = viewModel.uiState.value
            assertEquals(PinStage.Authenticate, state.stage)
            assertFalse(state.isSubmitting)
            assertEquals(0, state.enteredLength)
            assertEquals(4, state.remainingAttempts)
            assertNull(state.lockoutRemainingMillis)
            assertTrue(state.canEnterPin)
            assertEquals("Incorrect PIN. 4 attempts remaining.", incorrectPinMessage(4))

            // A stale repeated Continue with no fresh digits must be ignored.
            viewModel.onContinue()
            advanceUntilIdle()
            coVerify(exactly = 1) { pinAuthManager.verifyPin(PIN_B) }

            coEvery { pinAuthManager.verifyPin(PIN_A) } returns PinAuthResult.Success
            enterPin(viewModel, PIN_A.take(5))
            viewModel.onContinue()
            assertFalse(viewModel.uiState.value.isSubmitting)
            assertEquals(5, viewModel.uiState.value.enteredLength)

            viewModel.onDigit(PIN_A.last())
            viewModel.onContinue()
            advanceUntilIdle()

            assertEquals(PinStage.Unlocked, viewModel.uiState.value.stage)
            coVerify(exactly = 1) { pinAuthManager.verifyPin(PIN_A) }
        }

    @Test
    fun auth_lockedOut_countsDownBlocksInputAndAllowsRetryAfterExpiry() =
        runTest(testDispatcher) {
            val viewModel = startAuthViewModel()
            coEvery { pinAuthManager.verifyPin(PIN_B) } returns PinAuthResult.LockedOut(2_500L)

            enterPin(viewModel, PIN_B)
            viewModel.onContinue()
            runCurrent()

            var state = viewModel.uiState.value
            assertEquals(PinStage.Authenticate, state.stage)
            assertFalse(state.isSubmitting)
            assertTrue(state.isLockedOut)
            assertEquals(2_500L, state.lockoutRemainingMillis)
            assertNull(state.remainingAttempts)
            assertFalse(state.canEnterPin)
            assertEquals(0, state.enteredLength)

            repeat(5) {
                viewModel.onDigit('1')
                viewModel.onBackspace()
                viewModel.onContinue()
            }
            assertEquals(0, viewModel.uiState.value.enteredLength)
            coVerify(exactly = 1) { pinAuthManager.verifyPin(PIN_B) }

            advanceCountdown(1_000L)
            assertEquals(1_500L, viewModel.uiState.value.lockoutRemainingMillis)
            assertTrue(viewModel.uiState.value.isLockedOut)

            advanceCountdown(1_500L)
            state = viewModel.uiState.value
            assertNull(state.lockoutRemainingMillis)
            assertFalse(state.isLockedOut)
            assertTrue(state.canEnterPin)
            coVerify(exactly = 1) { pinAuthManager.verifyPin(PIN_B) }

            coEvery { pinAuthManager.verifyPin(PIN_A) } returns PinAuthResult.Success
            enterPin(viewModel, PIN_A)
            viewModel.onContinue()
            advanceUntilIdle()

            assertEquals(PinStage.Unlocked, viewModel.uiState.value.stage)
            coVerify(exactly = 1) { pinAuthManager.verifyPin(PIN_A) }
        }

    @Test
    fun auth_pinNotSet_transitionsToSetup() = runTest(testDispatcher) {
        val viewModel = startAuthViewModel()
        coEvery { pinAuthManager.verifyPin(PIN_A) } returns PinAuthResult.PinNotSet

        enterPin(viewModel, PIN_A)
        viewModel.onContinue()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(PinStage.Setup, state.stage)
        assertEquals(PinSetupStep.Create, state.setupStep)
        assertFalse(state.stage == PinStage.Unlocked)
        assertNull(state.remainingAttempts)
        coVerify(exactly = 1) { pinAuthManager.verifyPin(PIN_A) }
        coVerify(exactly = 0) { pinSetupManager.setupPin(any()) }
    }

    @Test
    fun auth_securityFailures_showControlledSecurityErrorNeverOrdinaryResults() =
        runTest(testDispatcher) {
            val cases = listOf(
                PinIncompleteRecordException() to PinSecurityErrorKind.SecurityData,
                PinRecordFormatException("bad format") to PinSecurityErrorKind.SecurityData,
                PinRecordCryptoException("bad ciphertext") to PinSecurityErrorKind.SecurityData,
                KeystoreException("key unavailable") to PinSecurityErrorKind.SecurityData,
                PinRecordStorageException("record read failed") to PinSecurityErrorKind.Storage,
                PinAttemptStorageException("attempt write failed") to PinSecurityErrorKind.Storage,
                IllegalArgumentException("unexpected") to PinSecurityErrorKind.SecurityData,
            )

            for ((failure, expectedKind) in cases) {
                coEvery { pinAuthManager.verifyPin(PIN_A) } throws failure
                val viewModel = startAuthViewModel()
                assertEquals(PinStage.Authenticate, viewModel.uiState.value.stage)

                enterPin(viewModel, PIN_A)
                assertFalse(viewModel.uiState.value.toString().contains(PIN_A))
                viewModel.onContinue()
                advanceUntilIdle()

                val state = viewModel.uiState.value
                assertEquals(PinStage.SecurityError, state.stage)
                assertEquals(expectedKind, state.securityErrorKind)
                assertFalse(state.stage == PinStage.Unlocked)
                assertFalse(state.stage == PinStage.Setup)
                assertNull(state.remainingAttempts)
                assertEquals(0, state.enteredLength)
                assertFalse(state.toString().contains(PIN_A))
                assertFalse(state.toString().contains(failure.message.orEmpty()))
            }
        }

    @Test
    fun auth_repeatedAndPostUnlockEvents_doNotTriggerExtraOperations() = runTest(testDispatcher) {
        val viewModel = startAuthViewModel()
        coEvery { pinAuthManager.verifyPin(PIN_A) } coAnswers {
            delay(500L)
            PinAuthResult.Success
        }

        enterPin(viewModel, PIN_A)
        viewModel.onContinue()
        assertTrue(viewModel.uiState.value.isSubmitting)

        repeat(10) {
            viewModel.onContinue()
            viewModel.onDigit('9')
            viewModel.onBackspace()
            viewModel.onBack()
            viewModel.onRetrySecurityCheck()
        }
        assertTrue(viewModel.uiState.value.isSubmitting)
        assertEquals(0, viewModel.uiState.value.enteredLength)

        advanceTimeBy(500L)
        runCurrent()
        assertEquals(PinStage.Unlocked, viewModel.uiState.value.stage)
        coVerify(exactly = 1) { pinAuthManager.verifyPin(PIN_A) }

        repeat(5) {
            viewModel.onContinue()
            viewModel.onDigit('9')
            viewModel.onBackspace()
            viewModel.onBack()
            viewModel.onRetrySecurityCheck()
        }
        advanceUntilIdle()

        assertEquals(PinStage.Unlocked, viewModel.uiState.value.stage)
        coVerify(exactly = 1) { pinAuthManager.verifyPin(PIN_A) }
        coVerify(exactly = 1) { pinAuthManager.verifyPin(any()) }
    }

    @Test
    fun securityOperations_areDispatchedToBackgroundDispatcher() = runTest(testDispatcher) {
        val recordingDispatcher = RecordingDispatcher(testDispatcher)
        stubStartupRequiresAuth()
        val viewModel = createViewModel(backgroundDispatcher = recordingDispatcher)
        viewModel.onAppForegrounded()
        advanceUntilIdle()
        val afterStartup = recordingDispatcher.dispatchCount
        assertTrue(afterStartup > 0)

        coEvery { pinAuthManager.verifyPin(PIN_A) } returns PinAuthResult.Success
        enterPin(viewModel, PIN_A)
        viewModel.onContinue()
        assertTrue(viewModel.uiState.value.isSubmitting)
        advanceUntilIdle()

        assertEquals(PinStage.Unlocked, viewModel.uiState.value.stage)
        assertTrue(recordingDispatcher.dispatchCount > afterStartup)
    }

    @Test
    fun inputValidation_ignoresNonDigitsAndShortSubmission() = runTest(testDispatcher) {
        val viewModel = startSetupViewModel()

        viewModel.onDigit('a')
        viewModel.onDigit(' ')
        viewModel.onContinue()
        assertEquals(0, viewModel.uiState.value.enteredLength)

        enterPin(viewModel, PIN_A)
        viewModel.onDigit('9')
        assertEquals(6, viewModel.uiState.value.enteredLength)
        viewModel.onBackspace()
        assertEquals(5, viewModel.uiState.value.enteredLength)
        viewModel.onContinue()
        assertFalse(viewModel.uiState.value.isSubmitting)
        assertEquals(5, viewModel.uiState.value.enteredLength)
        coVerify(exactly = 0) { pinSetupManager.setupPin(any()) }
    }

    @Test
    fun lifecycle_beforeForegroundSignal_ignoresInputAndCannotUnlock() =
        runTest(testDispatcher) {
            stubStartupRequiresAuth()
            val viewModel = createViewModel()
            advanceUntilIdle()
            assertEquals(PinStage.Authenticate, viewModel.uiState.value.stage)

            enterPin(viewModel, PIN_A)
            assertEquals(0, viewModel.uiState.value.enteredLength)
            viewModel.onContinue()
            advanceUntilIdle()
            coVerify(exactly = 0) { pinAuthManager.verifyPin(any()) }
            coVerify(exactly = 0) { pinSetupManager.setupPin(any()) }
            assertEquals(PinStage.Authenticate, viewModel.uiState.value.stage)

            coEvery { pinAuthManager.verifyPin(PIN_A) } returns PinAuthResult.Success
            viewModel.onAppForegrounded()
            enterPin(viewModel, PIN_A)
            assertEquals(6, viewModel.uiState.value.enteredLength)
            viewModel.onContinue()
            advanceUntilIdle()

            assertEquals(PinStage.Unlocked, viewModel.uiState.value.stage)
            coVerify(exactly = 1) { pinAuthManager.verifyPin(PIN_A) }
        }

    @Test
    fun background_afterAuthSuccess_locksImmediatelyAndRequiresAuthenticationOnReturn() =
        runTest(testDispatcher) {
            val viewModel = startAuthViewModel()
            coEvery { pinAuthManager.verifyPin(PIN_A) } returns PinAuthResult.Success
            enterPin(viewModel, PIN_A)
            viewModel.onContinue()
            advanceUntilIdle()
            assertEquals(PinStage.Unlocked, viewModel.uiState.value.stage)

            viewModel.onAppBackgrounded()
            assertEquals(PinUiState(stage = PinStage.Checking), viewModel.uiState.value)

            // Input cannot be accepted while backgrounded.
            enterPin(viewModel, PIN_A)
            viewModel.onContinue()
            assertEquals(PinUiState(stage = PinStage.Checking), viewModel.uiState.value)
            coVerify(exactly = 1) { pinAuthManager.verifyPin(PIN_A) }

            viewModel.onAppForegrounded()
            advanceUntilIdle()
            assertEquals(PinUiState(stage = PinStage.Authenticate), viewModel.uiState.value)
            coVerify(exactly = 2) { pinRecordStore.getPinSecurityRecord() }
            coVerify(exactly = 2) { pinAttemptLimiter.getStatus() }
            coVerify(exactly = 0) { pinSetupManager.setupPin(any()) }

            enterPin(viewModel, PIN_A)
            viewModel.onContinue()
            advanceUntilIdle()
            assertEquals(PinStage.Unlocked, viewModel.uiState.value.stage)
            coVerify(exactly = 2) { pinAuthManager.verifyPin(PIN_A) }
        }

    @Test
    fun background_repeatedEventsAndRepeatedForeground_areIdempotent() =
        runTest(testDispatcher) {
            val viewModel = startAuthViewModel()
            coEvery { pinAuthManager.verifyPin(PIN_A) } returns PinAuthResult.Success
            enterPin(viewModel, PIN_A)
            viewModel.onContinue()
            advanceUntilIdle()
            assertEquals(PinStage.Unlocked, viewModel.uiState.value.stage)

            repeat(4) {
                viewModel.onAppBackgrounded()
                assertEquals(PinUiState(stage = PinStage.Checking), viewModel.uiState.value)
            }
            coVerify(exactly = 1) { pinRecordStore.getPinSecurityRecord() }
            coVerify(exactly = 1) { pinAttemptLimiter.getStatus() }

            viewModel.onAppForegrounded()
            viewModel.onAppForegrounded()
            advanceUntilIdle()
            viewModel.onAppForegrounded()
            advanceUntilIdle()

            assertEquals(PinUiState(stage = PinStage.Authenticate), viewModel.uiState.value)
            coVerify(exactly = 2) { pinRecordStore.getPinSecurityRecord() }
            coVerify(exactly = 2) { pinAttemptLimiter.getStatus() }
            coVerify(exactly = 0) { pinSetupManager.setupPin(any()) }
        }

    @Test
    fun background_duringAuthVerification_ignoresStaleSuccess() =
        runTest(testDispatcher) {
            val verification = CompletableDeferred<PinAuthResult>()
            coEvery { pinAuthManager.verifyPin(PIN_A) } coAnswers { verification.await() }
            val viewModel = startAuthViewModel()

            enterPin(viewModel, PIN_A)
            viewModel.onContinue()
            runCurrent()
            assertTrue(viewModel.uiState.value.isSubmitting)

            viewModel.onAppBackgrounded()
            assertEquals(PinStage.Checking, viewModel.uiState.value.stage)

            verification.complete(PinAuthResult.Success)
            advanceUntilIdle()

            assertEquals(PinStage.Checking, viewModel.uiState.value.stage)
            coVerify(exactly = 1) { pinAuthManager.verifyPin(PIN_A) }

            viewModel.onAppForegrounded()
            advanceUntilIdle()

            assertEquals(PinStage.Authenticate, viewModel.uiState.value.stage)
            coVerify(exactly = 2) { pinRecordStore.getPinSecurityRecord() }
            coVerify(exactly = 2) { pinAttemptLimiter.getStatus() }
        }

    @Test
    fun background_duringAuthVerification_foregroundBeforeCompletion_waitsThenRequiresAuth() =
        runTest(testDispatcher) {
            val verification = CompletableDeferred<PinAuthResult>()
            coEvery { pinAuthManager.verifyPin(PIN_A) } coAnswers { verification.await() }
            val viewModel = startAuthViewModel()

            enterPin(viewModel, PIN_A)
            viewModel.onContinue()
            runCurrent()
            assertTrue(viewModel.uiState.value.isSubmitting)

            viewModel.onAppBackgrounded()
            viewModel.onAppForegrounded()
            runCurrent()

            assertEquals(PinStage.Checking, viewModel.uiState.value.stage)
            coVerify(exactly = 1) { pinRecordStore.getPinSecurityRecord() }
            coVerify(exactly = 1) { pinAttemptLimiter.getStatus() }

            verification.complete(PinAuthResult.Success)
            advanceUntilIdle()

            assertEquals(PinStage.Authenticate, viewModel.uiState.value.stage)
            coVerify(exactly = 1) { pinAuthManager.verifyPin(PIN_A) }
            coVerify(exactly = 2) { pinRecordStore.getPinSecurityRecord() }
            coVerify(exactly = 2) { pinAttemptLimiter.getStatus() }
        }

    @Test
    fun background_duringSetup_foregroundBeforeCompletion_neverUnlocks() =
        runTest(testDispatcher) {
            val setupGate = CompletableDeferred<Unit>()
            coEvery { pinSetupManager.setupPin(PIN_A) } coAnswers { setupGate.await() }
            coEvery { pinAttemptLimiter.recordSuccessfulAttempt() } returns PinAttemptState()
            val viewModel = startSetupViewModel()

            enterPin(viewModel, PIN_A)
            viewModel.onContinue()
            enterPin(viewModel, PIN_A)
            viewModel.onContinue()
            runCurrent()
            assertTrue(viewModel.uiState.value.isSubmitting)

            viewModel.onAppBackgrounded()
            viewModel.onAppForegrounded()
            runCurrent()
            assertEquals(PinStage.Checking, viewModel.uiState.value.stage)
            coVerify(exactly = 1) { pinRecordStore.getPinSecurityRecord() }

            coEvery { pinRecordStore.getPinSecurityRecord() } returns testRecord
            coEvery { pinAttemptLimiter.getStatus() } returns unlockedStatus()
            setupGate.complete(Unit)
            advanceUntilIdle()

            assertEquals(PinStage.Authenticate, viewModel.uiState.value.stage)
            coVerify(exactly = 1) { pinSetupManager.setupPin(PIN_A) }
            coVerify(exactly = 1) { pinAttemptLimiter.recordSuccessfulAttempt() }
            coVerify(exactly = 0) { pinAuthManager.verifyPin(any()) }
            coVerify(exactly = 2) { pinRecordStore.getPinSecurityRecord() }
            coVerify(exactly = 1) { pinAttemptLimiter.getStatus() }
        }

    @Test
    fun background_preservesRealLockoutStateAndResumesRemainingCountdown() =
        runTest(testDispatcher) {
            val attemptStore = InMemoryPinAttemptStore(
                initial = PinAttemptState(
                    failedAttempts = 5,
                    lockoutUntilElapsedRealtimeMillis = 30_000L,
                    lockoutBootSessionId = "boot-1",
                ),
            )
            monotonicTimeSource = FakePinAttemptTimeSource(elapsedRealtimeMillis = 0L)
            pinAttemptLimiter = PinAttemptLimiter(
                attemptStore = attemptStore,
                timeSource = monotonicTimeSource,
            )
            coEvery { pinRecordStore.getPinSecurityRecord() } returns testRecord
            val viewModel = createViewModel()
            viewModel.onAppForegrounded()
            runCurrent()

            assertEquals(PinStage.Authenticate, viewModel.uiState.value.stage)
            assertEquals(30_000L, viewModel.uiState.value.lockoutRemainingMillis)
            val persistedBefore = attemptStore.snapshot()
            val updatesBefore = attemptStore.updateCount

            viewModel.onAppBackgrounded()
            assertEquals(PinUiState(stage = PinStage.Checking), viewModel.uiState.value)
            monotonicTimeSource.elapsedRealtimeMillis = 10_000L

            viewModel.onAppForegrounded()
            runCurrent()

            var state = viewModel.uiState.value
            assertEquals(PinStage.Authenticate, state.stage)
            assertTrue(state.isLockedOut)
            assertEquals(20_000L, state.lockoutRemainingMillis)
            assertFalse(state.canEnterPin)
            enterPin(viewModel, PIN_A)
            viewModel.onContinue()
            coVerify(exactly = 0) { pinAuthManager.verifyPin(any()) }
            coVerify(exactly = 0) { pinSetupManager.setupPin(any()) }

            advanceCountdown(1_000L)
            state = viewModel.uiState.value
            assertEquals(19_000L, state.lockoutRemainingMillis)
            assertTrue(state.isLockedOut)

            assertEquals(persistedBefore, attemptStore.snapshot())
            assertEquals(updatesBefore, attemptStore.updateCount)
            coVerify(exactly = 2) { pinRecordStore.getPinSecurityRecord() }
            assertEquals(2, attemptStore.loadCount)

            viewModel.onAppBackgrounded()
        }

    @Test
    fun duplicateBackgroundCallbacks_forSameTransition_incrementEpochOnce() =
        runTest(testDispatcher) {
            val viewModel = startAuthViewModel()
            val initialEpoch = sessionEpochOf(viewModel)

            viewModel.onAppBackgrounded()
            val stateAfterFirstCallback = viewModel.uiState.value
            val epochAfterFirstCallback = sessionEpochOf(viewModel)
            assertEquals(initialEpoch + 1L, epochAfterFirstCallback)
            assertEquals(PinUiState(stage = PinStage.Checking), stateAfterFirstCallback)

            // onDestroy arrives after onStop for the same background transition. It must neither
            // advance the epoch again nor publish a fresh reset state.
            viewModel.onAppBackgrounded()
            assertEquals(epochAfterFirstCallback, sessionEpochOf(viewModel))
            assertSame(stateAfterFirstCallback, viewModel.uiState.value)

            // A foreground cycle ends idempotency for the previous transition; the next background
            // transition locks once more.
            viewModel.onAppForegrounded()
            advanceUntilIdle()
            assertEquals(epochAfterFirstCallback, sessionEpochOf(viewModel))
            viewModel.onAppBackgrounded()
            val epochAfterSecondTransition = epochAfterFirstCallback + 1L
            val stateAfterSecondTransition = viewModel.uiState.value
            assertEquals(epochAfterSecondTransition, sessionEpochOf(viewModel))
            viewModel.onAppBackgrounded()
            assertEquals(epochAfterSecondTransition, sessionEpochOf(viewModel))
            assertSame(stateAfterSecondTransition, viewModel.uiState.value)
        }

    @Test
    fun background_duringAuthVerification_ignoresStaleInvalidPinResult() =
        runTest(testDispatcher) {
            val (viewModel, verification) = startPendingAuthVerification()
            viewModel.onAppBackgrounded()
            verification.complete(PinAuthResult.InvalidPin(3))
            advanceUntilIdle()

            assertEquals(PinUiState(stage = PinStage.Checking), viewModel.uiState.value)

            viewModel.onAppForegrounded()
            advanceUntilIdle()
            assertEquals(PinUiState(stage = PinStage.Authenticate), viewModel.uiState.value)
        }

    @Test
    fun background_duringAuthVerification_ignoresStaleLockoutResult() =
        runTest(testDispatcher) {
            val (viewModel, verification) = startPendingAuthVerification()
            viewModel.onAppBackgrounded()
            verification.complete(PinAuthResult.LockedOut(30_000L))
            advanceUntilIdle()

            assertEquals(PinUiState(stage = PinStage.Checking), viewModel.uiState.value)
            advanceCountdown(1_000L)
            assertEquals(PinUiState(stage = PinStage.Checking), viewModel.uiState.value)

            viewModel.onAppForegrounded()
            advanceUntilIdle()
            assertEquals(PinUiState(stage = PinStage.Authenticate), viewModel.uiState.value)
        }

    @Test
    fun background_duringAuthVerification_ignoresStalePinNotSetResult() =
        runTest(testDispatcher) {
            val (viewModel, verification) = startPendingAuthVerification()
            viewModel.onAppBackgrounded()
            verification.complete(PinAuthResult.PinNotSet)
            advanceUntilIdle()

            assertEquals(PinUiState(stage = PinStage.Checking), viewModel.uiState.value)

            viewModel.onAppForegrounded()
            advanceUntilIdle()
            assertEquals(PinUiState(stage = PinStage.Authenticate), viewModel.uiState.value)
        }

    @Test
    fun background_duringAuthVerification_ignoresStaleSecurityError() =
        runTest(testDispatcher) {
            val (viewModel, verification) = startPendingAuthVerification()
            viewModel.onAppBackgrounded()
            verification.completeExceptionally(PinRecordCryptoException("stale crypto failure"))
            advanceUntilIdle()

            assertEquals(PinUiState(stage = PinStage.Checking), viewModel.uiState.value)

            viewModel.onAppForegrounded()
            advanceUntilIdle()
            assertEquals(PinUiState(stage = PinStage.Authenticate), viewModel.uiState.value)
        }

    @Test
    fun staleForegroundRevalidation_afterAnotherBackground_isRejected() =
        runTest(testDispatcher) {
            val statusGate = CompletableDeferred<PinAttemptStatus>()
            val viewModel = startAuthViewModel()
            coEvery { pinAttemptLimiter.getStatus() } coAnswers { statusGate.await() }

            viewModel.onAppBackgrounded()
            viewModel.onAppForegrounded()
            runCurrent()
            assertEquals(PinStage.Checking, viewModel.uiState.value.stage)

            // A second background transition makes the in-flight revalidation's captured epoch
            // stale before its status read completes.
            viewModel.onAppBackgrounded()
            statusGate.complete(unlockedStatus())
            advanceUntilIdle()
            assertEquals(PinUiState(stage = PinStage.Checking), viewModel.uiState.value)

            coEvery { pinAttemptLimiter.getStatus() } returns unlockedStatus()
            viewModel.onAppForegrounded()
            advanceUntilIdle()
            assertEquals(PinUiState(stage = PinStage.Authenticate), viewModel.uiState.value)
            coVerify(exactly = 3) { pinRecordStore.getPinSecurityRecord() }
            coVerify(exactly = 3) { pinAttemptLimiter.getStatus() }
        }

    @Test
    fun configurationChange_repeatedForeground_keepsUnlockedSessionWithoutRefresh() =
        runTest(testDispatcher) {
            val viewModel = startAuthViewModel()
            coEvery { pinAuthManager.verifyPin(PIN_A) } returns PinAuthResult.Success
            enterPin(viewModel, PIN_A)
            viewModel.onContinue()
            advanceUntilIdle()
            assertEquals(PinStage.Unlocked, viewModel.uiState.value.stage)

            // A configuration change skips the background callback; the recreated Activity's
            // onStart reports foreground again while the ViewModel is already foreground-confirmed.
            viewModel.onAppForegrounded()
            advanceUntilIdle()

            assertEquals(PinStage.Unlocked, viewModel.uiState.value.stage)
            coVerify(exactly = 1) { pinRecordStore.getPinSecurityRecord() }
            coVerify(exactly = 1) { pinAttemptLimiter.getStatus() }
            coVerify(exactly = 0) { pinSetupManager.setupPin(any()) }
        }

    @Test
    fun processRecreation_newViewModel_startsLockedAtAuthentication() =
        runTest(testDispatcher) {
            val unlockedViewModel = startAuthViewModel()
            coEvery { pinAuthManager.verifyPin(PIN_A) } returns PinAuthResult.Success
            enterPin(unlockedViewModel, PIN_A)
            unlockedViewModel.onContinue()
            advanceUntilIdle()
            assertEquals(PinStage.Unlocked, unlockedViewModel.uiState.value.stage)

            val recreated = createViewModel()
            assertEquals(PinStage.Checking, recreated.uiState.value.stage)
            recreated.onAppForegrounded()
            advanceUntilIdle()

            assertEquals(PinUiState(stage = PinStage.Authenticate), recreated.uiState.value)
            // Only the pre-recreation unlock verified the PIN; startup of the new ViewModel did not.
            coVerify(exactly = 1) { pinAuthManager.verifyPin(PIN_A) }
        }

    @Test
    fun backgroundAfterSecurityError_revalidatesStorageOnReturn() =
        runTest(testDispatcher) {
            coEvery { pinRecordStore.getPinSecurityRecord() } throws PinRecordStorageException(
                "temporarily unavailable"
            )
            val viewModel = createViewModel()
            viewModel.onAppForegrounded()
            advanceUntilIdle()
            assertEquals(PinStage.SecurityError, viewModel.uiState.value.stage)

            viewModel.onAppBackgrounded()
            assertEquals(PinStage.Checking, viewModel.uiState.value.stage)

            coEvery { pinRecordStore.getPinSecurityRecord() } returns testRecord
            coEvery { pinAttemptLimiter.getStatus() } returns unlockedStatus()
            viewModel.onAppForegrounded()
            advanceUntilIdle()

            assertEquals(PinUiState(stage = PinStage.Authenticate), viewModel.uiState.value)
            coVerify(exactly = 2) { pinRecordStore.getPinSecurityRecord() }
            coVerify(exactly = 0) { pinSetupManager.setupPin(any()) }
        }

    private fun createViewModel(
        backgroundDispatcher: CoroutineDispatcher = testDispatcher,
        countdownTickMillis: Long = 1_000L,
    ): PinLockViewModel = PinLockViewModel(
        pinSetupManager = pinSetupManager,
        pinAuthManager = pinAuthManager,
        pinRecordStore = pinRecordStore,
        pinAttemptLimiter = pinAttemptLimiter,
        pinAttemptTimeSource = monotonicTimeSource,
        backgroundDispatcher = backgroundDispatcher,
        countdownTickMillis = countdownTickMillis,
    )

    private fun TestScope.advanceCountdown(millis: Long) {
        monotonicTimeSource.elapsedRealtimeMillis += millis
        advanceTimeBy(millis)
        runCurrent()
    }

    private fun TestScope.startPendingAuthVerification():
        Pair<PinLockViewModel, CompletableDeferred<PinAuthResult>> {
        val verification = CompletableDeferred<PinAuthResult>()
        val viewModel = startAuthViewModel()
        coEvery { pinAuthManager.verifyPin(PIN_A) } coAnswers { verification.await() }
        enterPin(viewModel, PIN_A)
        viewModel.onContinue()
        runCurrent()
        assertTrue(viewModel.uiState.value.isSubmitting)
        return viewModel to verification
    }

    private fun sessionEpochOf(viewModel: PinLockViewModel): Long {
        val field = PinLockViewModel::class.java.getDeclaredField("sessionEpoch")
        field.isAccessible = true
        return field.getLong(viewModel)
    }

    private fun stubStartupRequiresSetup() {
        coEvery { pinRecordStore.getPinSecurityRecord() } returns null
    }

    private fun stubStartupRequiresAuth(
        status: PinAttemptStatus = unlockedStatus(),
        record: PinSecurityRecord = testRecord,
    ) {
        coEvery { pinRecordStore.getPinSecurityRecord() } returns record
        coEvery { pinAttemptLimiter.getStatus() } returns status
    }

    private fun unlockedStatus(): PinAttemptStatus = PinAttemptStatus(
        failedAttempts = 0,
        isLockedOut = false,
        remainingAttempts = 5,
        remainingLockoutMillis = 0L,
    )

    private fun TestScope.startSetupViewModel(): PinLockViewModel {
        stubStartupRequiresSetup()
        val viewModel = createViewModel()
        viewModel.onAppForegrounded()
        advanceUntilIdle()
        assertEquals(PinStage.Setup, viewModel.uiState.value.stage)
        assertEquals(PinSetupStep.Create, viewModel.uiState.value.setupStep)
        return viewModel
    }

    private fun TestScope.startAuthViewModel(): PinLockViewModel {
        stubStartupRequiresAuth()
        val viewModel = createViewModel()
        viewModel.onAppForegrounded()
        advanceUntilIdle()
        assertEquals(PinStage.Authenticate, viewModel.uiState.value.stage)
        return viewModel
    }

    private fun enterPin(viewModel: PinLockViewModel, pin: String) {
        pin.forEach(viewModel::onDigit)
    }

    private class RecordingDispatcher(
        private val delegate: CoroutineDispatcher,
    ) : CoroutineDispatcher() {
        var dispatchCount: Int = 0
            private set

        override fun dispatch(context: CoroutineContext, block: Runnable) {
            dispatchCount += 1
            delegate.dispatch(context, block)
        }
    }

    private companion object {
        const val PIN_A = "123456"
        const val PIN_B = "654321"
    }
}
