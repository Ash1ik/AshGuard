package com.example.ashguard.feature.apps.model

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.example.ashguard.R

/**
 * Local-only app model used to design and demonstrate the app selection UI.
 * The real implementation will replace this with installed-app data.
 */
data class MockApp(
    val id: String,
    val packageName: String,
    val displayName: String,
    @DrawableRes val iconRes: Int,
    val iconStartColor: Color,
    val iconEndColor: Color,
)

/**
 * Fixed mock catalog. Nothing here queries Android's PackageManager.
 *
 * AshGuard itself is intentionally absent. Android Settings is selectable like any other app.
 * These sample icons are local stand-ins for real launcher icons.
 */
object MockAppCatalog {
    val initialSelection: Set<String> = linkedSetOf("banking", "wallet", "settings")

    val apps: List<MockApp> = listOf(
        MockApp(
            id = "banking",
            packageName = "com.example.mock.banking",
            displayName = "Banking",
            iconRes = R.drawable.ic_landmark,
            iconStartColor = Color(0xFF4F7DF3),
            iconEndColor = Color(0xFF1E46B8),
        ),
        MockApp(
            id = "browser",
            packageName = "com.example.mock.browser",
            displayName = "Browser",
            iconRes = R.drawable.ic_globe,
            iconStartColor = Color(0xFF2BB3F0),
            iconEndColor = Color(0xFF0878B8),
        ),
        MockApp(
            id = "calendar",
            packageName = "com.example.mock.calendar",
            displayName = "Calendar",
            iconRes = R.drawable.ic_calendar,
            iconStartColor = Color(0xFFF26D6D),
            iconEndColor = Color(0xFFD14646),
        ),
        MockApp(
            id = "camera",
            packageName = "com.example.mock.camera",
            displayName = "Camera",
            iconRes = R.drawable.ic_camera,
            iconStartColor = Color(0xFF6F6CEB),
            iconEndColor = Color(0xFF4A47C4),
        ),
        MockApp(
            id = "contacts",
            packageName = "com.example.mock.contacts",
            displayName = "Contacts",
            iconRes = R.drawable.ic_users,
            iconStartColor = Color(0xFF2BB8A8),
            iconEndColor = Color(0xFF0E8880),
        ),
        MockApp(
            id = "files",
            packageName = "com.example.mock.files",
            displayName = "Files",
            iconRes = R.drawable.ic_folder,
            iconStartColor = Color(0xFFF39A45),
            iconEndColor = Color(0xFFDB7220),
        ),
        MockApp(
            id = "health",
            packageName = "com.example.mock.health",
            displayName = "Health",
            iconRes = R.drawable.ic_heart_pulse,
            iconStartColor = Color(0xFFEF5F8A),
            iconEndColor = Color(0xFFD03864),
        ),
        MockApp(
            id = "mail",
            packageName = "com.example.mock.mail",
            displayName = "Mail",
            iconRes = R.drawable.ic_mail,
            iconStartColor = Color(0xFF4E9CF5),
            iconEndColor = Color(0xFF2373D0),
        ),
        MockApp(
            id = "maps",
            packageName = "com.example.mock.maps",
            displayName = "Maps",
            iconRes = R.drawable.ic_map_pin,
            iconStartColor = Color(0xFF3DBB78),
            iconEndColor = Color(0xFF1E9258),
        ),
        MockApp(
            id = "messages",
            packageName = "com.example.mock.messages",
            displayName = "Messages",
            iconRes = R.drawable.ic_message,
            iconStartColor = Color(0xFF2BC08A),
            iconEndColor = Color(0xFF0D956B),
        ),
        MockApp(
            id = "music",
            packageName = "com.example.mock.music",
            displayName = "Music",
            iconRes = R.drawable.ic_music,
            iconStartColor = Color(0xFF8D67ED),
            iconEndColor = Color(0xFF6841CC),
        ),
        MockApp(
            id = "notes",
            packageName = "com.example.mock.notes",
            displayName = "Notes",
            iconRes = R.drawable.ic_notebook,
            iconStartColor = Color(0xFFE7B23A),
            iconEndColor = Color(0xFFBC8612),
        ),
        MockApp(
            id = "photos",
            packageName = "com.example.mock.photos",
            displayName = "Photos",
            iconRes = R.drawable.ic_image,
            iconStartColor = Color(0xFFF06BA5),
            iconEndColor = Color(0xFFCF3F82),
        ),
        MockApp(
            id = "recorder",
            packageName = "com.example.mock.recorder",
            displayName = "Recorder",
            iconRes = R.drawable.ic_mic,
            iconStartColor = Color(0xFF5A7AEF),
            iconEndColor = Color(0xFF3855CC),
        ),
        MockApp(
            id = "settings",
            packageName = "com.example.mock.settings",
            displayName = "Settings",
            iconRes = R.drawable.ic_settings,
            iconStartColor = Color(0xFF6A7A92),
            iconEndColor = Color(0xFF46556D),
        ),
        MockApp(
            id = "wallet",
            packageName = "com.example.mock.wallet",
            displayName = "Wallet",
            iconRes = R.drawable.ic_wallet,
            iconStartColor = Color(0xFFEB9C2D),
            iconEndColor = Color(0xFFC96F0A),
        ),
    )
}
