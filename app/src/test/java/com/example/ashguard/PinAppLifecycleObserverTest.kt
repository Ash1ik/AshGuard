package com.example.ashguard

import androidx.lifecycle.LifecycleOwner
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Test

class PinAppLifecycleObserverTest {

    private val owner = mockk<LifecycleOwner>(relaxed = true)

    @Test
    fun startReportsForeground_stopAndDestroyReportBackground() {
        var foregroundEvents = 0
        var backgroundEvents = 0
        val observer = PinAppLifecycleObserver(
            isConfigurationChange = { false },
            onForeground = { foregroundEvents += 1 },
            onBackground = { backgroundEvents += 1 },
        )

        observer.onStart(owner)
        assertEquals(1, foregroundEvents)
        assertEquals(0, backgroundEvents)

        observer.onStop(owner)
        assertEquals(1, foregroundEvents)
        assertEquals(1, backgroundEvents)

        observer.onDestroy(owner)
        assertEquals(1, foregroundEvents)
        assertEquals(2, backgroundEvents)
    }

    @Test
    fun configurationChange_skipsStopAndDestroyBackgroundCallbacks() {
        var changingConfigurations = true
        var finishing = false
        var foregroundEvents = 0
        var backgroundEvents = 0
        val observer = PinAppLifecycleObserver(
            isConfigurationChange = { changingConfigurations && !finishing },
            onForeground = { foregroundEvents += 1 },
            onBackground = { backgroundEvents += 1 },
        )

        observer.onStart(owner)
        observer.onStop(owner)
        observer.onDestroy(owner)
        assertEquals(1, foregroundEvents)
        assertEquals(0, backgroundEvents)

        changingConfigurations = false
        observer.onStop(owner)
        assertEquals(1, foregroundEvents)
        assertEquals(1, backgroundEvents)
    }

    @Test
    fun finishingActivity_isNotTreatedAsConfigurationChange() {
        var changingConfigurations = true
        var finishing = true
        var foregroundEvents = 0
        var backgroundEvents = 0
        val observer = PinAppLifecycleObserver(
            isConfigurationChange = { changingConfigurations && !finishing },
            onForeground = { foregroundEvents += 1 },
            onBackground = { backgroundEvents += 1 },
        )

        observer.onStart(owner)
        observer.onStop(owner)
        observer.onDestroy(owner)
        assertEquals(1, foregroundEvents)
        assertEquals(2, backgroundEvents)
    }
}
