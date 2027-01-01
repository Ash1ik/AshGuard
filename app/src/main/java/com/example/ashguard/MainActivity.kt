package com.example.ashguard

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.example.ashguard.core.ui.theme.AshGuardTheme
import com.example.ashguard.feature.pin.ui.PinLockViewModel

class MainActivity : ComponentActivity() {
    private val pinLockViewModel: PinLockViewModel by viewModels {
        PinLockViewModel.factory(
            PinSecurityContainer.getInstance(applicationContext),
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        val lifecycleObserver = PinAppLifecycleObserver(
            isConfigurationChange = {
                isChangingConfigurations && !isFinishing
            },
            onForeground = pinLockViewModel::onAppForegrounded,
            onBackground = pinLockViewModel::onAppBackgrounded,
        )
        lifecycle.addObserver(lifecycleObserver)

        enableEdgeToEdge()
        setContent {
            AshGuardTheme {
                AshGuardApp(pinViewModel = pinLockViewModel)
            }
        }
    }
}
