package com.example.ashguard.core.security.auth

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AndroidPinAttemptTimeSourceTest {

    @Test
    fun elapsedRealtimeAndBootSessionAreAvailableOnDevice() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val source = AndroidPinAttemptTimeSource(context)

        val first = source.elapsedRealtimeMillis()
        val second = source.elapsedRealtimeMillis()
        val bootSessionId = source.currentBootSessionId()

        assertTrue(first >= 0L)
        assertTrue(second >= first)
        assertNotNull(bootSessionId)
        assertTrue(requireNotNull(bootSessionId).isNotBlank())
    }
}
