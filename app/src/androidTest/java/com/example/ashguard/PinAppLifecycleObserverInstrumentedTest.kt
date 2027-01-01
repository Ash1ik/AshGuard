package com.example.ashguard

import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PinAppLifecycleObserverInstrumentedTest {

    @Before
    fun resetCounts() {
        LifecycleProbeActivity.resetCounts()
    }

    @Test
    fun stopAndStart_translateToBackgroundAndForegroundSignals() {
        ActivityScenario.launch(LifecycleProbeActivity::class.java).use { scenario ->
            assertEquals(1, LifecycleProbeActivity.foregroundCount.get())
            assertEquals(0, LifecycleProbeActivity.backgroundCount.get())

            // Moving to CREATED triggers onPause then onStop, matching backgrounding the Activity.
            scenario.moveToState(Lifecycle.State.CREATED)
            assertEquals(1, LifecycleProbeActivity.backgroundCount.get())

            scenario.moveToState(Lifecycle.State.RESUMED)
            assertEquals(2, LifecycleProbeActivity.foregroundCount.get())
            assertEquals(1, LifecycleProbeActivity.backgroundCount.get())
        }
    }

    @Test
    fun pauseOnly_doesNotReportBackground() {
        ActivityScenario.launch(LifecycleProbeActivity::class.java).use { scenario ->
            assertEquals(1, LifecycleProbeActivity.foregroundCount.get())

            // Paused-but-started models transient overlays and an unfocused multi-window pane;
            // the Activity is still visible/started and has not entered the background.
            scenario.moveToState(Lifecycle.State.STARTED)
            assertEquals(0, LifecycleProbeActivity.backgroundCount.get())

            scenario.moveToState(Lifecycle.State.RESUMED)
            assertEquals(0, LifecycleProbeActivity.backgroundCount.get())
            assertEquals(1, LifecycleProbeActivity.foregroundCount.get())
        }
    }

    @Test
    fun configurationChangeRecreation_doesNotReportBackground() {
        ActivityScenario.launch(LifecycleProbeActivity::class.java).use { scenario ->
            assertEquals(1, LifecycleProbeActivity.foregroundCount.get())

            scenario.recreate()

            assertEquals(0, LifecycleProbeActivity.backgroundCount.get())
            assertEquals(2, LifecycleProbeActivity.foregroundCount.get())
        }
    }

    @Test
    fun finishingActivity_reportsBackground() {
        val scenario = ActivityScenario.launch(LifecycleProbeActivity::class.java)
        try {
            assertEquals(1, LifecycleProbeActivity.foregroundCount.get())

            scenario.close()

            assertTrue(LifecycleProbeActivity.backgroundCount.get() >= 1)
        } finally {
            runCatching { scenario.close() }
        }
    }
}
