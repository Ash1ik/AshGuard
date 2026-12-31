package com.example.ashguard.feature.apps.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ashguard.feature.apps.model.InstalledApp

/**
 * Renders a real installed-app launcher icon. When PackageManager could not provide a drawable,
 * a deterministic initial tile is shown instead so every row still has a recognisable anchor.
 */
@Composable
fun InstalledAppIcon(
    app: InstalledApp,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    cornerRadius: Dp = 13.dp,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val icon = app.icon
    val containerModifier = if (icon == null) {
        Modifier
            .shadow(elevation = 1.5.dp, shape = shape, clip = false)
            .clip(shape)
            .background(Brush.linearGradient(fallbackColors(app.packageName)))
    } else {
        Modifier.clip(shape)
    }

    Box(
        modifier = modifier
            .size(size)
            .then(containerModifier),
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) {
            Image(
                bitmap = icon,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Text(
                text = app.displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
            )
        }
    }
}

private val fallbackPalette = listOf(
    Color(0xFF3F6BE8),
    Color(0xFF177E9C),
    Color(0xFF2C9468),
    Color(0xFFD17C28),
    Color(0xFFBF4A79),
    Color(0xFF6652D9),
)

private fun fallbackColors(key: String): List<Color> {
    val base = fallbackPalette[(key.hashCode() and Int.MAX_VALUE) % fallbackPalette.size]
    return listOf(base, lerp(base, Color(0xFF122659), 0.35f))
}
