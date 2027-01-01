package com.example.ashguard.core.security.crypto

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.util.Locale
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PinHasherBenchmarkTest {
    @Test
    fun benchmarkDefaultIterationCount() {
        val hasher = PinHasher()
        val salt = SaltGenerator().generate()
        val testPin = "246810"

        val warmUpStart = System.nanoTime()
        hasher.hash(testPin, salt)
        val warmUpMs = (System.nanoTime() - warmUpStart) / 1_000_000.0
        Log.i(
            TAG,
            String.format(
                Locale.US,
                "iterations=%d warmupMs=%.1f",
                hasher.iterationCount,
                warmUpMs,
            ),
        )

        repeat(MEASURED_RUNS) { index ->
            val start = System.nanoTime()
            hasher.hash(testPin, salt)
            val elapsedMs = (System.nanoTime() - start) / 1_000_000.0
            Log.i(
                TAG,
                String.format(
                    Locale.US,
                    "iterations=%d run=%d timeMs=%.1f",
                    hasher.iterationCount,
                    index + 1,
                    elapsedMs,
                ),
            )
        }
    }

    private companion object {
        const val TAG = "PinHasherBenchmark"
        const val MEASURED_RUNS = 3
    }
}
