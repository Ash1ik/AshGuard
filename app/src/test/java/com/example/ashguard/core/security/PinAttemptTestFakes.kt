package com.example.ashguard.core.security

import com.example.ashguard.core.security.auth.PinAttemptTimeSource
import com.example.ashguard.core.security.model.PinAttemptState
import com.example.ashguard.core.security.storage.PinAttemptStore
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class InMemoryPinAttemptStore(
    initial: PinAttemptState = PinAttemptState(),
) : PinAttemptStore {
    private val mutex = Mutex()
    private var state: PinAttemptState = initial

    var loadCount: Int = 0
        private set

    var updateCount: Int = 0
        private set

    override suspend fun load(): PinAttemptState = mutex.withLock {
        loadCount++
        state
    }

    override suspend fun update(
        transform: (PinAttemptState) -> PinAttemptState,
    ): PinAttemptState = mutex.withLock {
        updateCount++
        transform(state).also { state = it }
    }

    suspend fun snapshot(): PinAttemptState = mutex.withLock { state }
}

internal class FakePinAttemptTimeSource(
    var elapsedRealtimeMillis: Long,
    var bootSessionId: String? = "boot-1",
) : PinAttemptTimeSource {
    override fun elapsedRealtimeMillis(): Long = elapsedRealtimeMillis

    override fun currentBootSessionId(): String? = bootSessionId
}
