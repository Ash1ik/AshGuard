package com.example.ashguard

import android.os.Bundle
import androidx.activity.ComponentActivity
import java.util.concurrent.atomic.AtomicInteger

/**
 * Debug-only Activity used by instrumentation tests to verify the real Activity lifecycle
 * mapping for [PinAppLifecycleObserver] without depending on a configured PIN.
 */
class LifecycleProbeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycle.addObserver(
            PinAppLifecycleObserver(
                isConfigurationChange = { isChangingConfigurations && !isFinishing },
                onForeground = { foregroundCount.incrementAndGet() },
                onBackground = { backgroundCount.incrementAndGet() },
            ),
        )
    }

    companion object {
        val foregroundCount = AtomicInteger(0)
        val backgroundCount = AtomicInteger(0)

        fun resetCounts() {
            foregroundCount.set(0)
            backgroundCount.set(0)
        }
    }
}
