package com.example.ashguard.feature.apps.model

/**
 * Preview-only sample rows so Compose previews do not depend on PackageManager.
 * The running app never reads from this list.
 */
internal val PreviewInstalledApps: List<InstalledApp> = listOf(
    InstalledApp(
        id = "com.android.calendar",
        packageName = "com.android.calendar",
        displayName = "Calendar",
        icon = null,
    ),
    InstalledApp(
        id = "com.android.camera",
        packageName = "com.android.camera",
        displayName = "Camera",
        icon = null,
    ),
    InstalledApp(
        id = "com.android.chrome",
        packageName = "com.android.chrome",
        displayName = "Chrome",
        icon = null,
    ),
    InstalledApp(
        id = "com.android.documentsui",
        packageName = "com.android.documentsui",
        displayName = "Files",
        icon = null,
    ),
    InstalledApp(
        id = "com.google.android.gm",
        packageName = "com.google.android.gm",
        displayName = "Gmail",
        icon = null,
    ),
    InstalledApp(
        id = "com.google.android.apps.maps",
        packageName = "com.google.android.apps.maps",
        displayName = "Maps",
        icon = null,
    ),
    InstalledApp(
        id = "com.google.android.apps.messaging",
        packageName = "com.google.android.apps.messaging",
        displayName = "Messages",
        icon = null,
    ),
    InstalledApp(
        id = "com.google.android.apps.photos",
        packageName = "com.google.android.apps.photos",
        displayName = "Photos",
        icon = null,
    ),
    InstalledApp(
        id = "com.android.settings",
        packageName = "com.android.settings",
        displayName = "Settings",
        icon = null,
    ),
    InstalledApp(
        id = "com.google.android.apps.walletnfcrel",
        packageName = "com.google.android.apps.walletnfcrel",
        displayName = "Wallet",
        icon = null,
    ),
)

/** Preview-only selection matching the three-app sample layout. */
internal val PreviewSelectedAppIds: Set<String> = linkedSetOf(
    "com.android.chrome",
    "com.google.android.apps.messaging",
    "com.android.settings",
)
