package com.example.ashguard.feature.splash.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.ashguard.R
import com.example.ashguard.core.ui.components.ShieldBadge
import com.example.ashguard.core.ui.theme.AshColors
import com.example.ashguard.core.ui.theme.AshGuardTheme
import com.example.ashguard.core.ui.theme.AshSpacing

/**
 * Branded launch screen shown on Android 11 and below while the prototype starts.
 *
 * Android 12+ uses the platform splash screen with the same artwork and background defined in
 * `values-v31/themes.xml`, so the emblem lands on an identical surface there.
 */
@Composable
fun AshGuardSplashScreen(modifier: Modifier = Modifier) {
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }

    val emblemScale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.94f,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "SplashEmblemScale",
    )
    val emblemAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = 280),
        label = "SplashEmblemAlpha",
    )
    val wordmarkAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = 300, delayMillis = 70),
        label = "SplashWordmarkAlpha",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AshColors.Background)
            .safeDrawingPadding(),
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = AshSpacing.xxl),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ShieldBadge(
                modifier = Modifier.graphicsLayer {
                    alpha = emblemAlpha
                    scaleX = emblemScale
                    scaleY = emblemScale
                },
                size = 128.dp,
                iconSize = 48.dp,
            )
            Spacer(modifier = Modifier.height(AshSpacing.xl))
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.displayMedium,
                color = AshColors.TextPrimary,
                modifier = Modifier
                    .graphicsLayer { alpha = wordmarkAlpha }
                    .semantics { heading() },
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.splash_tagline),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                color = AshColors.TextSecondary,
                modifier = Modifier.graphicsLayer { alpha = wordmarkAlpha },
            )
        }

        Text(
            text = stringResource(R.string.splash_caption),
            style = MaterialTheme.typography.labelMedium,
            color = AshColors.TextSecondary,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = AshSpacing.xl)
                .graphicsLayer { alpha = wordmarkAlpha },
        )
    }
}

@Preview(name = "Splash", widthDp = 360, heightDp = 800, showBackground = true, backgroundColor = 0xFFF6F8FC)
@Composable
private fun AshGuardSplashPreview() {
    AshGuardTheme {
        AshGuardSplashScreen()
    }
}

@Preview(
    name = "Splash - large text",
    widthDp = 360,
    heightDp = 800,
    fontScale = 1.5f,
    showBackground = true,
    backgroundColor = 0xFFF6F8FC,
)
@Composable
private fun AshGuardSplashLargeTextPreview() {
    AshGuardTheme {
        AshGuardSplashScreen()
    }
}
