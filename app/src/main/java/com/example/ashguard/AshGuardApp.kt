package com.example.ashguard

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.view.WindowCompat
import com.example.ashguard.core.ui.theme.AshGuardTheme
import com.example.ashguard.core.ui.theme.AshTheme
import com.example.ashguard.feature.apps.ui.AppSelectionScreen
import com.example.ashguard.feature.onboarding.ui.PinSetupScreen
import com.example.ashguard.feature.pin.ui.PinLockScreen
import com.example.ashguard.feature.settings.ui.SettingsScreen

/**
 * UI-only destinations for the navigable prototype.
 * Production navigation and state restoration will live in the real app architecture later.
 */
private enum class AppRoute {
    PinSetup,
    AppSelection,
    Settings,
    PinLockPreview,
    PinLockUnlockAll,
    PinLockChangePin,
    PinSetupChange,
}

private val pinRoutes = setOf(
    AppRoute.PinLockPreview,
    AppRoute.PinLockUnlockAll,
    AppRoute.PinLockChangePin,
)

/**
 * Application shell: hosts the screens and wires the flows together. The selectable app list is
 * loaded from PackageManager; PIN entry and lock state remain in-memory UI demonstrations.
 *
 * Launch uses the AndroidX SplashScreen API; no custom Compose splash UI is shown.
 */
@Composable
fun AshGuardApp(modifier: Modifier = Modifier) {
    var routeName by rememberSaveable { mutableStateOf(AppRoute.PinSetup.name) }
    val route = AppRoute.valueOf(routeName)

    // In-memory selection state only; persistence will be added with the real app-lock logic.
    var selectedAppIds by remember { mutableStateOf(emptySet<String>()) }
    var settingsNotice by rememberSaveable { mutableStateOf<String?>(null) }

    fun navigate(target: AppRoute, notice: String? = null) {
        settingsNotice = notice
        routeName = target.name
    }

    val context = LocalContext.current
    val apps = remember(context) {
        runCatching {
            val packageManager = context.packageManager
            val intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            packageManager.queryIntentActivities(intent, 0)
        }.getOrDefault(emptyList())
    }

    // Keep the status/navigation bar icons legible: management screens follow the light/dark
    // palette, while PIN routes always use the fixed dark navy surface.
    val useDarkSystemBarIcons = route !in pinRoutes &&
        AshTheme.colors.background.luminance() > 0.5f
    SystemBarIconAppearance(darkIcons = useDarkSystemBarIcons)

    BackHandler(enabled = route == AppRoute.Settings) {
        navigate(AppRoute.AppSelection)
    }
    BackHandler(enabled = route in pinRoutes) {
        navigate(AppRoute.Settings)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AshTheme.colors.background),
    ) {
        AnimatedContent(
            targetState = route,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = {
                val forward = targetState.ordinal >= initialState.ordinal
                (
                    fadeIn(animationSpec = tween(220)) +
                        slideInHorizontally(animationSpec = tween(260)) { fullWidth ->
                            if (forward) fullWidth / 14 else -fullWidth / 14
                        }
                    ).togetherWith(
                    fadeOut(animationSpec = tween(150)) +
                        slideOutHorizontally(animationSpec = tween(200)) { fullWidth ->
                            if (forward) -fullWidth / 14 else fullWidth / 14
                        },
                )
            },
            label = "AshGuardScreenTransition",
        ) { currentRoute ->
            when (currentRoute) {
                AppRoute.PinSetup -> PinSetupScreen(
                    onPinConfirmed = { navigate(AppRoute.AppSelection) },
                )

                AppRoute.AppSelection -> AppSelectionScreen(
                    apps = apps,
                    selectedAppIds = selectedAppIds,
                    onToggleApp = { id ->
                        selectedAppIds = if (id in selectedAppIds) {
                            selectedAppIds - id
                        } else {
                            selectedAppIds + id
                        }
                    },
                    onClearSelection = { selectedAppIds = emptySet() },
                    onSaveComplete = { navigate(AppRoute.Settings) },
                    onOpenSettings = { navigate(AppRoute.Settings) },
                )

                AppRoute.Settings -> SettingsScreen(
                    lockedAppCount = selectedAppIds.size,
                    onBack = { navigate(AppRoute.AppSelection) },
                    onChangePin = { navigate(AppRoute.PinLockChangePin) },
                    onUnlockAll = { navigate(AppRoute.PinLockUnlockAll) },
                    onPreviewLockScreen = { navigate(AppRoute.PinLockPreview) },
                    notice = settingsNotice,
                    onDismissNotice = { settingsNotice = null },
                )

                AppRoute.PinLockPreview -> PinLockScreen(
                    title = "App locked",
                    description = "Enter your PIN to continue.",
                    onVerified = { navigate(AppRoute.Settings) },
                    onBack = { navigate(AppRoute.Settings) },
                )

                AppRoute.PinLockUnlockAll -> PinLockScreen(
                    title = "Verify your PIN",
                    description = "Enter your PIN to unlock all protected apps.",
                    onVerified = {
                        selectedAppIds = emptySet()
                        navigate(
                            target = AppRoute.Settings,
                            notice = "All protected apps have been unlocked.",
                        )
                    },
                    onBack = { navigate(AppRoute.Settings) },
                )

                AppRoute.PinLockChangePin -> PinLockScreen(
                    title = "Verify your PIN",
                    description = "Enter your current PIN to change it.",
                    onVerified = { navigate(AppRoute.PinSetupChange) },
                    onBack = { navigate(AppRoute.Settings) },
                )

                AppRoute.PinSetupChange -> PinSetupScreen(
                    isChangingPin = true,
                    onExit = { navigate(AppRoute.Settings) },
                    onPinConfirmed = {
                        navigate(
                            target = AppRoute.Settings,
                            notice = "Your PIN has been updated.",
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun SystemBarIconAppearance(darkIcons: Boolean) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = darkIcons
                isAppearanceLightNavigationBars = darkIcons
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Preview(name = "AshGuard - app shell", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
private fun AshGuardAppPreview() {
    AshGuardTheme {
        AshGuardApp()
    }
}
