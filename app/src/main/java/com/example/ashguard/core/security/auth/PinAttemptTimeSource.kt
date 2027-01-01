package com.example.ashguard.core.security.auth

import android.content.Context
import android.os.SystemClock
import android.provider.Settings

/**
 * Provides monotonic elapsed-real-time and a boot-session marker for lockout enforcement.
 *
 * [currentBootSessionId] returns null when the platform cannot provide a boot marker. Callers must
 * treat the missing marker conservatively rather than resetting lockout state.
 */
interface PinAttemptTimeSource {
    fun elapsedRealtimeMillis(): Long
    fun currentBootSessionId(): String?
}

class AndroidPinAttemptTimeSource(context: Context) : PinAttemptTimeSource {
    private val appContext = context.applicationContext ?: context

    override fun elapsedRealtimeMillis(): Long = SystemClock.elapsedRealtime()

    override fun currentBootSessionId(): String? {
        return try {
            val bootCount = Settings.Global.getInt(
                appContext.contentResolver,
                Settings.Global.BOOT_COUNT,
                -1,
            )
            if (bootCount >= 0) bootCount.toString() else null
        } catch (e: SecurityException) {
            null
        } catch (e: IllegalArgumentException) {
            null
        }
    }
}
