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
import com.example.ashguard.feature.settings.ui.SettingsScreen

/**
 * Destinations for the current app shell. State restoration and production navigation will live
 * in the real app architecture later.
 */
private enum class AppRoute {
    PinSetup,
    AppSelection,
    Settings,
}

/**
 * Application shell: hosts the screens and wires the flows together. Installed apps are loaded
 * from PackageManager, while the selection remains in memory. PIN setup only collects the new
 * PIN; secure PIN storage and post-setup navigation are intentionally left for the STEP comments.
 *
 * Launch uses the AndroidX SplashScreen API; no custom Compose splash UI is shown.
 */
@Composable
fun AshGuardApp(modifier: Modifier = Modifier) {
    // STEP 1 — Check whether a PIN is already configured before choosing the first screen.
    // Read your persistent setup flag / stored PIN here:
    //   PIN already saved -> AppRoute.AppSelection (dashboard)
    //   No PIN yet        -> AppRoute.PinSetup
    // Placeholder: every fresh launch starts with PIN setup until Step 4 is implemented.
    var routeName by rememberSaveable { mutableStateOf(AppRoute.PinSetup.name) }
    val route = AppRoute.valueOf(routeName)

    // In-memory selection state only; persistence will be added with the real app-lock logic.
    var selectedAppIds by remember { mutableStateOf(emptySet<String>()) }

    fun navigate(target: AppRoute) {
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

    // Keep the status/navigation bar icons legible for whichever theme is active.
    val useDarkSystemBarIcons = AshTheme.colors.background.luminance() > 0.5f
    SystemBarIconAppearance(darkIcons = useDarkSystemBarIcons)

    BackHandler(enabled = route == AppRoute.Settings) {
        navigate(AppRoute.AppSelection)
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
                    onPinConfirmed = { newPin ->
                        // STEP 4 — Save the confirmed PIN configuration.
                        // Replace this placeholder with real secure storage:
                        //   - validate and hash/stretch `newPin` (never store the raw PIN)
                        //   - persist the hash and mark initial PIN setup as complete
                        //
                        // STEP 5 — Navigate to the dashboard only after saving succeeds.
                        // navigate(AppRoute.AppSelection)
                    },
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
