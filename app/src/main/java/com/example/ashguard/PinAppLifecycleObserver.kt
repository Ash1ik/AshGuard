package com.example.ashguard

import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner

/**
 * Translates Activity visibility lifecycle events into PIN session transitions.
 *
 * [onStart] confirms the app is foreground so the ViewModel may accept authentication work.
 * [onStop] and [onDestroy] require an immediate background lock, except when Android is
 * recreating the Activity for a configuration change (the ViewModel and its locked/unlocked
 * session are retained across that recreation).
 *
 * Only the visibility boundary is observed. `onPause` also fires for transient overlays and
 * multi-window focus changes while the Activity is still visible, which is not a background
 * transition; an Activity minimized or hidden in multi-window still receives `onStop`.
 */
class PinAppLifecycleObserver(
    private val isConfigurationChange: () -> Boolean,
    private val onForeground: () -> Unit,
    private val onBackground: () -> Unit,
) : DefaultLifecycleObserver {

    override fun onStart(owner: LifecycleOwner) {
        onForeground()
    }

    override fun onStop(owner: LifecycleOwner) {
        if (isConfigurationChange()) return
        onBackground()
    }

    override fun onDestroy(owner: LifecycleOwner) {
        if (isConfigurationChange()) return
        onBackground()
    }
}
