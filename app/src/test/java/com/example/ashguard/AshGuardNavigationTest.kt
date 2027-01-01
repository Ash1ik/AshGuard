package com.example.ashguard

import com.example.ashguard.feature.pin.ui.PinStage
import org.junit.Assert.assertEquals
import org.junit.Test

class AshGuardNavigationTest {

    @Test
    fun destination_isDerivedFromPinStage() {
        assertEquals(
            AshGuardDestination.Checking,
            resolveAshGuardDestination(PinStage.Checking, AppRoute.AppSelection),
        )
        assertEquals(
            AshGuardDestination.PinSetup,
            resolveAshGuardDestination(PinStage.Setup, AppRoute.AppSelection),
        )
        assertEquals(
            AshGuardDestination.PinAuthentication,
            resolveAshGuardDestination(PinStage.Authenticate, AppRoute.AppSelection),
        )
        assertEquals(
            AshGuardDestination.PinSecurityError,
            resolveAshGuardDestination(PinStage.SecurityError, AppRoute.AppSelection),
        )
        assertEquals(
            AshGuardDestination.AppSelection,
            resolveAshGuardDestination(PinStage.Unlocked, AppRoute.AppSelection),
        )
        assertEquals(
            AshGuardDestination.Settings,
            resolveAshGuardDestination(PinStage.Unlocked, AppRoute.Settings),
        )
    }

    @Test
    fun lockedStages_neverResolveToProtectedScreensEvenWithRestoredSettingsRoute() {
        val lockedStages = listOf(
            PinStage.Checking,
            PinStage.Setup,
            PinStage.Authenticate,
            PinStage.SecurityError,
        )

        for (stage in lockedStages) {
            assertEquals(
                resolveAshGuardDestination(stage, AppRoute.AppSelection),
                resolveAshGuardDestination(stage, AppRoute.Settings),
            )
        }
        assertEquals(
            AshGuardDestination.PinSecurityError,
            resolveAshGuardDestination(PinStage.SecurityError, AppRoute.Settings),
        )
        assertEquals(
            AshGuardDestination.PinAuthentication,
            resolveAshGuardDestination(PinStage.Authenticate, AppRoute.Settings),
        )
    }
}
