package com.example.ashguard

import android.content.Context
import com.example.ashguard.core.security.auth.AndroidPinAttemptTimeSource
import com.example.ashguard.core.security.auth.PinAttemptLimiter
import com.example.ashguard.core.security.auth.PinAuthManager
import com.example.ashguard.core.security.auth.PinSetupManager
import com.example.ashguard.core.security.auth.PinVerifier
import com.example.ashguard.core.security.crypto.KeystoreManager
import com.example.ashguard.core.security.crypto.PinHasher
import com.example.ashguard.core.security.crypto.SaltGenerator
import com.example.ashguard.core.security.storage.DataStorePinAttemptStore
import com.example.ashguard.core.security.storage.PinRecordStore
import kotlinx.coroutines.Dispatchers

/**
 * Process-scoped composition root for the PIN security components.
 *
 * Keeping one set of managers in the process ensures UI flows use the same attempt limiter and
 * DataStore instances. Cryptographic work stays on [Dispatchers.Default].
 */
class PinSecurityContainer(context: Context) {
    private val appContext = context.applicationContext ?: context

    val keystoreManager: KeystoreManager = KeystoreManager()

    val pinRecordStore: PinRecordStore = PinRecordStore(
        context = appContext,
        keystoreManager = keystoreManager,
    )

    val pinAttemptStore: DataStorePinAttemptStore = DataStorePinAttemptStore(appContext)

    val pinAttemptTimeSource: AndroidPinAttemptTimeSource = AndroidPinAttemptTimeSource(appContext)

    val pinAttemptLimiter: PinAttemptLimiter = PinAttemptLimiter(
        attemptStore = pinAttemptStore,
        timeSource = pinAttemptTimeSource,
    )

    val pinSetupManager: PinSetupManager = PinSetupManager(
        saltGenerator = SaltGenerator(),
        pinHasher = PinHasher(),
        pinRecordStore = pinRecordStore,
        workDispatcher = Dispatchers.Default,
    )

    val pinAuthManager: PinAuthManager = PinAuthManager(
        pinRecordStore = pinRecordStore,
        pinVerifier = PinVerifier(),
        pinAttemptLimiter = pinAttemptLimiter,
        workDispatcher = Dispatchers.Default,
    )

    companion object {
        @Volatile
        private var instance: PinSecurityContainer? = null

        fun getInstance(context: Context): PinSecurityContainer {
            val appContext = context.applicationContext ?: context
            return instance ?: synchronized(this) {
                instance ?: PinSecurityContainer(appContext).also { instance = it }
            }
        }
    }
}
