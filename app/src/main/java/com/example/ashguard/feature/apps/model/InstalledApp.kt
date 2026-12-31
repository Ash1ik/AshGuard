package com.example.ashguard.feature.apps.model

import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.createBitmap

/**
 * Display model for one launchable app shown in the app picker. A [ResolveInfo] is mapped once
 * so labels and launcher icons do not have to be resolved again on every recomposition.
 */
data class InstalledApp(
    val id: String,
    val packageName: String,
    val displayName: String,
    val icon: ImageBitmap?,
)

/**
 * Maps PackageManager launchable-activity results to sorted, unique, selectable apps.
 *
 * AshGuard is excluded because the app does not lock itself. Each app is keyed by its package
 * name so multiple launcher entries belonging to one package do not create duplicate rows.
 */
fun List<ResolveInfo>.toInstalledApps(
    packageManager: PackageManager,
    ownPackageName: String,
    iconSizePx: Int,
): List<InstalledApp> {
    val seenPackages = HashSet<String>()
    return mapNotNull { resolveInfo ->
        val activityInfo = resolveInfo.activityInfo ?: return@mapNotNull null
        val packageName = activityInfo.packageName
        if (packageName == ownPackageName || !seenPackages.add(packageName)) {
            return@mapNotNull null
        }

        val displayName = runCatching {
            resolveInfo.loadLabel(packageManager).toString().trim()
        }.getOrNull().orEmpty().ifEmpty { packageName }

        val icon = runCatching { resolveInfo.loadIcon(packageManager) }
            .getOrNull()
            ?.toImageBitmap(iconSizePx)

        InstalledApp(
            id = packageName,
            packageName = packageName,
            displayName = displayName,
            icon = icon,
        )
    }.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.displayName })
}

private fun Drawable.toImageBitmap(sizePx: Int): ImageBitmap? = runCatching {
    require(sizePx > 0) { "Icon size must be positive." }
    val bitmap = createBitmap(sizePx, sizePx)
    val canvas = Canvas(bitmap)
    setBounds(0, 0, sizePx, sizePx)
    draw(canvas)
    bitmap.asImageBitmap()
}.getOrNull()
