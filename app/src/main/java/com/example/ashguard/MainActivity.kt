package com.example.ashguard

import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.ViewTreeObserver
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.ashguard.core.ui.theme.AshGuardTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            holdSystemSplash(durationMs = SYSTEM_SPLASH_HOLD_MS)
        }
        setContent {
            AshGuardTheme {
                AshGuardApp()
            }
        }
    }

    /**
     * Keeps the Android 12+ system splash on screen just long enough to read before the first
     * app frame replaces it. No work is blocked; only the first draw is deferred briefly.
     */
    private fun holdSystemSplash(durationMs: Long) {
        val decorView = window.decorView
        val startedAt = SystemClock.uptimeMillis()
        val listener = object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (SystemClock.uptimeMillis() - startedAt >= durationMs) {
                    decorView.viewTreeObserver.removeOnPreDrawListener(this)
                    return true
                }
                decorView.postDelayed({ decorView.invalidate() }, 32L)
                return false
            }
        }
        decorView.viewTreeObserver.addOnPreDrawListener(listener)
    }

    private companion object {
        const val SYSTEM_SPLASH_HOLD_MS = 450L
    }
}
