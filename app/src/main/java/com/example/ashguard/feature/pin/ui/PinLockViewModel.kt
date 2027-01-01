package com.example.ashguard.feature.pin.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ashguard.PinSecurityContainer
import com.example.ashguard.core.security.PinSecurityException
import com.example.ashguard.core.security.auth.PinAttemptLimiter
import com.example.ashguard.core.security.auth.PinAttemptStatus
import com.example.ashguard.core.security.auth.PinAttemptTimeSource
import com.example.ashguard.core.security.auth.PinAuthManager
import com.example.ashguard.core.security.auth.PinAuthResult
import com.example.ashguard.core.security.auth.PinSetupManager
import com.example.ashguard.core.security.storage.PinAlreadySetException
import com.example.ashguard.core.security.storage.PinAttemptStorageException
import com.example.ashguard.core.security.storage.PinRecordStorageException
import com.example.ashguard.core.security.storage.PinRecordStore
import com.example.ashguard.feature.pin.components.PIN_LENGTH
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Owns the PIN gate state and serializes setup/verification operations.
 *
 * Raw PIN digits are kept in private temporary char buffers and are overwritten as soon as an
 * entry is consumed or cleared. Only presentation-safe values are published through [uiState].
 *
 * The session fails closed until the owning Activity reports a confirmed foreground lifecycle
 * state. A background transition immediately invalidates any active session and ignores results
 * from operations that started before the transition. Persistent PIN and attempt state are never
 * modified by the background lock; returning to the foreground revalidates them from storage.
 *
 * Lockout countdown presentation derives its remaining time from the injected monotonic time
 * source. The persistent [PinAttemptLimiter] remains authoritative for enforcement.
 */
class PinLockViewModel(
    private val pinSetupManager: PinSetupManager,
    private val pinAuthManager: PinAuthManager,
    private val pinRecordStore: PinRecordStore,
    private val pinAttemptLimiter: PinAttemptLimiter,
    private val pinAttemptTimeSource: PinAttemptTimeSource,
    private val backgroundDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val countdownTickMillis: Long = DEFAULT_COUNTDOWN_TICK_MILLIS,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PinUiState())
    val uiState: StateFlow<PinUiState> = _uiState.asStateFlow()

    private val currentEntry = CharArray(PIN_LENGTH)
    private var currentLength = 0
    private val firstEntry = CharArray(PIN_LENGTH)
    private var firstLength = 0

    // The fields below are guarded by the ViewModel monitor (see @Synchronized methods).
    // Lifecycle state is unknown/fail-closed until the owner explicitly reports foreground.
    private var isForegroundConfirmed = false
    private var isBackgrounded = false
    private var hasEnteredBackground = false
    private var sessionEpoch = 0L
    private var operationActive = false
    private var pendingForegroundRefresh = false
    private var countdownJob: Job? = null

    init {
        require(countdownTickMillis > 0L) {
            "countdownTickMillis must be greater than zero."
        }
        startOperation(
            prepare = { resetForChecking() },
            block = { _, epoch ->
                checkConfigurationAndSetInitialState(epoch)
            },
        )
    }

    /**
     * Reports that the app is visibly in the foreground. Authentication results are only allowed
     * to activate an unlocked session after this signal has been received.
     */
    @Synchronized
    fun onAppForegrounded() {
        if (isForegroundConfirmed) return
        isForegroundConfirmed = true
        isBackgrounded = false
        if (!hasEnteredBackground) return

        pendingForegroundRefresh = true
        if (!operationActive) {
            pendingForegroundRefresh = false
            if (!launchForegroundRefresh()) {
                pendingForegroundRefresh = true
            }
        }
    }

    /**
     * Immediately locks the UI/session after a non-configuration background transition.
     *
     * The in-flight security operation (if any) is intentionally not cancelled so failed attempts
     * and lockout updates finish persisting. Its result is ignored via the session epoch, and the
     * foreground refresh waits for it to complete before re-reading persistent state.
     *
     * `onStop` and `onDestroy` can both report the same background transition. Only the first
     * callback for a transition locks and advances the session epoch; duplicates are ignored until
     * a foreground signal starts the next transition cycle.
     */
    @Synchronized
    fun onAppBackgrounded() {
        if (isBackgrounded) return
        isBackgrounded = true
        isForegroundConfirmed = false
        hasEnteredBackground = true
        sessionEpoch += 1L
        pendingForegroundRefresh = false
        resetForChecking()
    }

    @Synchronized
    fun onDigit(digit: Char) {
        if (!isForegroundConfirmed) return
        if (digit !in '0'..'9') return
        val state = _uiState.value
        if (!state.canEnterPin || currentLength >= PIN_LENGTH) return

        currentEntry[currentLength] = digit
        currentLength += 1
        val updatedLength = currentLength

        _uiState.update { current ->
            if (current.stage != state.stage || !current.canEnterPin) {
                current
            } else {
                current.copy(
                    enteredLength = updatedLength,
                    setupMismatch = if (current.stage == PinStage.Setup) {
                        false
                    } else {
                        current.setupMismatch
                    },
                )
            }
        }
    }

    @Synchronized
    fun onBackspace() {
        if (!isForegroundConfirmed) return
        val state = _uiState.value
        if (!state.canEnterPin) return

        if (state.stage == PinStage.Setup && state.setupMismatch) {
            _uiState.update { it.copy(setupMismatch = false) }
            return
        }
        if (currentLength == 0) return

        currentLength -= 1
        currentEntry[currentLength] = '\u0000'
        val updatedLength = currentLength
        _uiState.update { current ->
            if (current.canEnterPin) current.copy(enteredLength = updatedLength) else current
        }
    }

    @Synchronized
    fun onBack() {
        if (!isForegroundConfirmed) return
        val state = _uiState.value
        if (
            state.stage != PinStage.Setup ||
            state.setupStep != PinSetupStep.Confirm ||
            state.isSubmitting
        ) {
            return
        }

        clearEntryBuffers()
        clearFirstEntry()
        _uiState.update { current ->
            if (
                current.stage == PinStage.Setup &&
                current.setupStep == PinSetupStep.Confirm &&
                !current.isSubmitting
            ) {
                current.copy(
                    setupStep = PinSetupStep.Create,
                    enteredLength = 0,
                    setupMismatch = false,
                    keypadGeneration = nextGeneration(current.keypadGeneration),
                )
            } else {
                current
            }
        }
    }

    @Synchronized
    fun onContinue() {
        if (!isForegroundConfirmed) return
        val state = _uiState.value
        if (!state.canContinue || currentLength != PIN_LENGTH) return

        when (state.stage) {
            PinStage.Setup -> handleSetupContinue(state)
            PinStage.Authenticate -> startAuthSubmission()
            else -> Unit
        }
    }

    @Synchronized
    fun onRetrySecurityCheck() {
        if (!isForegroundConfirmed) return
        if (_uiState.value.stage != PinStage.SecurityError) return
        startOperation(
            prepare = { resetForChecking() },
            block = { _, epoch ->
                checkConfigurationAndSetInitialState(epoch)
            },
        )
    }

    private fun handleSetupContinue(state: PinUiState) {
        when (state.setupStep) {
            PinSetupStep.Create -> {
                firstEntry.fill('\u0000')
                currentEntry.copyInto(firstEntry, 0, 0, PIN_LENGTH)
                firstLength = PIN_LENGTH
                clearCurrentEntry()

                _uiState.update { current ->
                    current.copy(
                        setupStep = PinSetupStep.Confirm,
                        enteredLength = 0,
                        setupMismatch = false,
                        keypadGeneration = nextGeneration(current.keypadGeneration),
                    )
                }
            }

            PinSetupStep.Confirm -> {
                if (firstLength != PIN_LENGTH || !entriesMatch()) {
                    clearCurrentEntry()
                    _uiState.update { current ->
                        current.copy(
                            enteredLength = 0,
                            setupMismatch = true,
                            keypadGeneration = nextGeneration(current.keypadGeneration),
                        )
                    }
                } else {
                    startSetupSubmission()
                }
            }
        }
    }

    private fun startSetupSubmission() {
        startOperation(
            prepare = {
                val pin = consumeCurrentPin()
                clearFirstEntry()
                _uiState.update { current ->
                    current.copy(
                        enteredLength = 0,
                        isSubmitting = true,
                        setupMismatch = false,
                        keypadGeneration = nextGeneration(current.keypadGeneration),
                    )
                }
                pin
            },
        ) { pin, epoch ->
            submitSetup(pin, epoch)
        }
    }

    private fun startAuthSubmission() {
        startOperation(
            prepare = {
                val pin = consumeCurrentPin()
                _uiState.update { current ->
                    current.copy(
                        enteredLength = 0,
                        isSubmitting = true,
                        remainingAttempts = null,
                        keypadGeneration = nextGeneration(current.keypadGeneration),
                    )
                }
                pin
            },
        ) { pin, epoch ->
            submitAuth(pin, epoch)
        }
    }

    private suspend fun submitSetup(pin: String, epoch: Long) {
        try {
            withContext(backgroundDispatcher) {
                pinSetupManager.setupPin(pin)
            }
            withContext(backgroundDispatcher) {
                pinAttemptLimiter.recordSuccessfulAttempt()
            }
            finishSetupSuccess(epoch)
        } catch (e: CancellationException) {
            throw e
        } catch (e: PinAlreadySetException) {
            if (beginSetupConflictRecheck(epoch)) {
                checkConfigurationAndSetInitialState(epoch)
            }
        } catch (e: PinSecurityException) {
            applySecurityError(epoch, e)
        } catch (e: Exception) {
            applySecurityError(epoch, e)
        }
    }

    private suspend fun submitAuth(pin: String, epoch: Long) {
        try {
            val result = withContext(backgroundDispatcher) {
                pinAuthManager.verifyPin(pin)
            }
            when (result) {
                PinAuthResult.Success -> finishAuthenticationSuccess(epoch)

                is PinAuthResult.InvalidPin -> applyInvalidPin(epoch, result.remainingAttempts)

                is PinAuthResult.LockedOut ->
                    applyLockout(epoch, result.remainingLockoutMillis)

                PinAuthResult.PinNotSet -> applyPinNotSet(epoch)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: PinSecurityException) {
            applySecurityError(epoch, e)
        } catch (e: Exception) {
            applySecurityError(epoch, e)
        }
    }

    private suspend fun checkConfigurationAndSetInitialState(epoch: Long) {
        try {
            val record = withContext(backgroundDispatcher) {
                pinRecordStore.getPinSecurityRecord()
            }
            if (record == null) {
                applyConfigurationRequiresSetup(epoch)
                return
            }
            if (!isEpochCurrent(epoch)) return

            val status = withContext(backgroundDispatcher) {
                pinAttemptLimiter.getStatus()
            }
            applyConfigurationRequiresAuthentication(epoch, status)
        } catch (e: CancellationException) {
            throw e
        } catch (e: PinSecurityException) {
            applySecurityError(epoch, e)
        } catch (e: Exception) {
            applySecurityError(epoch, e)
        }
    }

    @Synchronized
    private fun finishSetupSuccess(epoch: Long) {
        if (epoch != sessionEpoch) return
        clearEntryBuffers()
        clearFirstEntry()
        stopCountdown()
        _uiState.value = if (isForegroundConfirmed) {
            PinUiState(stage = PinStage.Unlocked)
        } else {
            PinUiState(stage = PinStage.Authenticate)
        }
    }

    @Synchronized
    private fun beginSetupConflictRecheck(epoch: Long): Boolean {
        if (epoch != sessionEpoch) return false
        resetForChecking()
        return true
    }

    @Synchronized
    private fun finishAuthenticationSuccess(epoch: Long) {
        if (epoch != sessionEpoch) return
        if (_uiState.value.stage != PinStage.Authenticate) return
        clearEntryBuffers()
        clearFirstEntry()
        stopCountdown()
        _uiState.value = if (isForegroundConfirmed) {
            PinUiState(stage = PinStage.Unlocked)
        } else {
            PinUiState(stage = PinStage.Authenticate)
        }
    }

    @Synchronized
    private fun applyInvalidPin(epoch: Long, remainingAttempts: Int) {
        if (epoch != sessionEpoch) return
        _uiState.update { current ->
            if (current.stage != PinStage.Authenticate) {
                current
            } else {
                current.copy(
                    enteredLength = 0,
                    isSubmitting = false,
                    remainingAttempts = remainingAttempts,
                    lockoutRemainingMillis = null,
                    setupMismatch = false,
                )
            }
        }
    }

    @Synchronized
    private fun applyLockout(epoch: Long, remainingLockoutMillis: Long) {
        if (epoch != sessionEpoch) return
        val remainingMillis = remainingLockoutMillis.coerceAtLeast(0L)
        var applied = false
        _uiState.update { current ->
            if (current.stage != PinStage.Authenticate) {
                current
            } else {
                applied = true
                current.copy(
                    enteredLength = 0,
                    isSubmitting = false,
                    remainingAttempts = null,
                    lockoutRemainingMillis = remainingMillis.takeIf { it > 0L },
                )
            }
        }
        if (applied && remainingMillis > 0L) {
            startLockoutCountdown(remainingMillis)
        }
    }

    @Synchronized
    private fun applyPinNotSet(epoch: Long) {
        if (epoch != sessionEpoch) return
        clearEntryBuffers()
        clearFirstEntry()
        stopCountdown()
        _uiState.value = PinUiState(
            stage = PinStage.Setup,
            setupStep = PinSetupStep.Create,
        )
    }

    @Synchronized
    private fun applyConfigurationRequiresSetup(epoch: Long) {
        if (epoch != sessionEpoch) return
        clearEntryBuffers()
        clearFirstEntry()
        stopCountdown()
        _uiState.value = PinUiState(
            stage = PinStage.Setup,
            setupStep = PinSetupStep.Create,
        )
    }

    @Synchronized
    private fun applyConfigurationRequiresAuthentication(
        epoch: Long,
        status: PinAttemptStatus,
    ) {
        if (epoch != sessionEpoch) return
        clearEntryBuffers()
        clearFirstEntry()
        stopCountdown()

        if (status.isLockedOut && status.remainingLockoutMillis > 0L) {
            _uiState.value = PinUiState(
                stage = PinStage.Authenticate,
                lockoutRemainingMillis = status.remainingLockoutMillis,
            )
            startLockoutCountdown(status.remainingLockoutMillis)
        } else {
            _uiState.value = PinUiState(stage = PinStage.Authenticate)
        }
    }

    @Synchronized
    private fun applySecurityError(epoch: Long, error: Throwable) {
        if (epoch != sessionEpoch) return
        clearEntryBuffers()
        clearFirstEntry()
        stopCountdown()
        val kind = when (error) {
            is PinRecordStorageException, is PinAttemptStorageException ->
                PinSecurityErrorKind.Storage

            else -> PinSecurityErrorKind.SecurityData
        }
        _uiState.value = PinUiState(
            stage = PinStage.SecurityError,
            securityErrorKind = kind,
        )
    }

    @Synchronized
    private fun isEpochCurrent(epoch: Long): Boolean = epoch == sessionEpoch

    private fun startLockoutCountdown(initialMillis: Long) {
        countdownJob?.cancel()
        countdownJob = null
        val initial = initialMillis.coerceAtLeast(0L)
        if (initial == 0L) {
            _uiState.update { current ->
                if (current.stage == PinStage.Authenticate) {
                    current.copy(lockoutRemainingMillis = null)
                } else {
                    current
                }
            }
            return
        }

        val deadline = saturatingAdd(pinAttemptTimeSource.elapsedRealtimeMillis(), initial)
        countdownJob = viewModelScope.launch {
            while (isActive) {
                val remaining = remainingMillis(
                    deadline = deadline,
                    now = pinAttemptTimeSource.elapsedRealtimeMillis(),
                )
                _uiState.update { current ->
                    if (current.stage == PinStage.Authenticate) {
                        current.copy(lockoutRemainingMillis = remaining.takeIf { it > 0L })
                    } else {
                        current
                    }
                }
                if (remaining <= 0L) return@launch
                delay(minOf(remaining, countdownTickMillis))
            }
        }
    }

    private fun remainingMillis(
        deadline: Long,
        now: Long,
    ): Long {
        if (now >= deadline) return 0L
        val remaining = deadline - now
        return if (remaining < 0L) Long.MAX_VALUE else remaining
    }

    private fun saturatingAdd(
        base: Long,
        delta: Long,
    ): Long {
        if (delta > 0L && base > Long.MAX_VALUE - delta) {
            return Long.MAX_VALUE
        }
        return base + delta
    }

    private fun launchForegroundRefresh(): Boolean =
        startOperation(
            prepare = { resetForChecking() },
            block = { _, epoch ->
                checkConfigurationAndSetInitialState(epoch)
            },
        )

    private fun resetForChecking() {
        clearEntryBuffers()
        clearFirstEntry()
        stopCountdown()
        _uiState.value = PinUiState(stage = PinStage.Checking)
    }

    private fun <T> startOperation(
        prepare: () -> T,
        block: suspend (T, Long) -> Unit,
    ): Boolean {
        val prepared: T
        val epoch: Long
        synchronized(this) {
            if (operationActive) return false
            epoch = sessionEpoch
            operationActive = true
            prepared = try {
                prepare()
            } catch (error: Throwable) {
                operationActive = false
                throw error
            }
        }
        viewModelScope.launch {
            try {
                block(prepared, epoch)
            } finally {
                finishOperation()
            }
        }
        return true
    }

    @Synchronized
    private fun finishOperation() {
        operationActive = false
        if (pendingForegroundRefresh && isForegroundConfirmed) {
            pendingForegroundRefresh = false
            if (!launchForegroundRefresh()) {
                pendingForegroundRefresh = true
            }
        }
    }

    private fun entriesMatch(): Boolean {
        if (firstLength != PIN_LENGTH || currentLength != PIN_LENGTH) return false
        var matches = true
        for (index in 0 until PIN_LENGTH) {
            if (firstEntry[index] != currentEntry[index]) {
                matches = false
            }
        }
        return matches
    }

    private fun consumeCurrentPin(): String {
        check(currentLength == PIN_LENGTH) {
            "PIN entry must contain exactly $PIN_LENGTH digits."
        }
        val pin = String(currentEntry, 0, PIN_LENGTH)
        clearCurrentEntry()
        return pin
    }

    private fun clearCurrentEntry() {
        currentEntry.fill('\u0000')
        currentLength = 0
    }

    private fun clearEntryBuffers() {
        clearCurrentEntry()
    }

    private fun clearFirstEntry() {
        firstEntry.fill('\u0000')
        firstLength = 0
    }

    private fun stopCountdown() {
        countdownJob?.cancel()
        countdownJob = null
    }

    private fun nextGeneration(current: Int): Int =
        if (current == Int.MAX_VALUE) 0 else current + 1

    override fun onCleared() {
        synchronized(this) {
            if (!isBackgrounded) {
                isBackgrounded = true
                sessionEpoch += 1L
            }
            isForegroundConfirmed = false
            hasEnteredBackground = true
            pendingForegroundRefresh = false
            operationActive = false
            stopCountdown()
            clearEntryBuffers()
            clearFirstEntry()
            _uiState.value = PinUiState(stage = PinStage.Checking)
        }
        super.onCleared()
    }

    companion object {
        private const val DEFAULT_COUNTDOWN_TICK_MILLIS = 1_000L

        fun factory(container: PinSecurityContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    if (modelClass.isAssignableFrom(PinLockViewModel::class.java)) {
                        @Suppress("UNCHECKED_CAST")
                        return PinLockViewModel(
                            pinSetupManager = container.pinSetupManager,
                            pinAuthManager = container.pinAuthManager,
                            pinRecordStore = container.pinRecordStore,
                            pinAttemptLimiter = container.pinAttemptLimiter,
                            pinAttemptTimeSource = container.pinAttemptTimeSource,
                        ) as T
                    }
                    throw IllegalArgumentException(
                        "Unknown ViewModel class: ${modelClass.name}"
                    )
                }
            }
    }
}
