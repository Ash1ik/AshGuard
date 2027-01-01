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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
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
import com.example.ashguard.feature.pin.ui.PinAuthScreen
import com.example.ashguard.feature.pin.ui.PinCheckingScreen
import com.example.ashguard.feature.pin.ui.PinLockViewModel
import com.example.ashguard.feature.pin.ui.PinSecurityErrorScreen
import com.example.ashguard.feature.pin.ui.PinSetupScreen
import com.example.ashguard.feature.pin.ui.PinSetupStep
import com.example.ashguard.feature.pin.ui.PinStage
import com.example.ashguard.feature.pin.ui.PinUiState
import com.example.ashguard.feature.settings.ui.SettingsScreen

internal enum class AppRoute {
    AppSelection,
    Settings,
}

internal enum class AshGuardDestination {
    Checking,
    PinSetup,
    PinAuthentication,
    PinSecurityError,
    AppSelection,
    Settings,
}

internal fun resolveAshGuardDestination(
    stage: PinStage,
    unlockedRoute: AppRoute,
): AshGuardDestination = when (stage) {
    PinStage.Checking -> AshGuardDestination.Checking
    PinStage.Setup -> AshGuardDestination.PinSetup
    PinStage.Authenticate -> AshGuardDestination.PinAuthentication
    PinStage.SecurityError -> AshGuardDestination.PinSecurityError
    PinStage.Unlocked -> when (unlockedRoute) {
        AppRoute.AppSelection -> AshGuardDestination.AppSelection
        AppRoute.Settings -> AshGuardDestination.Settings
    }
}

/**
 * Application shell and PIN gate.
 *
 * Startup waits for [PinLockViewModel] to inspect secure storage before choosing setup,
 * authentication or a fail-closed security error. Protected app screens are only rendered while
 * the ViewModel is in [PinStage.Unlocked].
 *
 * The ViewModel is owned by [MainActivity] so its lifecycle observer can lock the session when
 * the Activity moves to the background.
 */
@Composable
fun AshGuardApp(
    pinViewModel: PinLockViewModel,
    modifier: Modifier = Modifier,
) {
    val pinUiState by pinViewModel.uiState.collectAsState()

    AshGuardAppContent(
        pinUiState = pinUiState,
        onPinDigit = pinViewModel::onDigit,
        onPinBackspace = pinViewModel::onBackspace,
        onSetupBack = pinViewModel::onBack,
        onPinContinue = pinViewModel::onContinue,
        onRetrySecurityCheck = pinViewModel::onRetrySecurityCheck,
        modifier = modifier,
    )
}

@Composable
fun AshGuardAppContent(
    pinUiState: PinUiState,
    onPinDigit: (Char) -> Unit,
    onPinBackspace: () -> Unit,
    onSetupBack: () -> Unit,
    onPinContinue: () -> Unit,
    onRetrySecurityCheck: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var routeName by rememberSaveable { mutableStateOf(AppRoute.AppSelection.name) }
    val unlockedRoute = runCatching { AppRoute.valueOf(routeName) }
        .getOrDefault(AppRoute.AppSelection)

    // Locked/checking states always ignore any restored protected-screen route.
    LaunchedEffect(pinUiState.stage) {
        if (pinUiState.stage != PinStage.Unlocked) {
            routeName = AppRoute.AppSelection.name
        }
    }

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

    var selectedAppIds by remember { mutableStateOf(emptySet<String>()) }

    val destination = resolveAshGuardDestination(pinUiState.stage, unlockedRoute)
    val useDarkSystemBarIcons =
        destination != AshGuardDestination.PinAuthentication &&
            AshTheme.colors.background.luminance() > 0.5f
    SystemBarIconAppearance(darkIcons = useDarkSystemBarIcons)

    BackHandler(enabled = destination == AshGuardDestination.Settings) {
        navigate(AppRoute.AppSelection)
    }

    val shellBackground = if (destination == AshGuardDestination.PinAuthentication) {
        AshTheme.colors.navy
    } else {
        AshTheme.colors.background
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(shellBackground),
    ) {
        AnimatedContent(
            targetState = destination,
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
        ) { currentDestination ->
            when (currentDestination) {
                AshGuardDestination.Checking -> PinCheckingScreen()

                AshGuardDestination.PinSetup -> PinSetupScreen(
                    uiState = pinUiState,
                    onDigit = onPinDigit,
                    onBackspace = onPinBackspace,
                    onBack = onSetupBack,
                    onContinue = onPinContinue,
                )

                AshGuardDestination.PinAuthentication -> PinAuthScreen(
                    uiState = pinUiState,
                    onDigit = onPinDigit,
                    onBackspace = onPinBackspace,
                    onUnlock = onPinContinue,
                )

                AshGuardDestination.PinSecurityError -> PinSecurityErrorScreen(
                    errorKind = pinUiState.securityErrorKind,
                    onRetry = onRetrySecurityCheck,
                )

                AshGuardDestination.AppSelection -> AppSelectionScreen(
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

                AshGuardDestination.Settings -> SettingsScreen(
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
        AshGuardAppContent(
            pinUiState = PinUiState(
                stage = PinStage.Setup,
                setupStep = PinSetupStep.Create,
            ),
            onPinDigit = {},
            onPinBackspace = {},
            onSetupBack = {},
            onPinContinue = {},
            onRetrySecurityCheck = {},
        )
    }
}
