package com.example.ashguard.feature.apps.ui

import android.annotation.SuppressLint
import android.content.pm.ResolveInfo
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.ashguard.R
import com.example.ashguard.core.ui.components.AppLockTopBar
import com.example.ashguard.core.ui.components.AshIconButton
import com.example.ashguard.core.ui.components.EmptyState
import com.example.ashguard.core.ui.components.PrimaryButton
import com.example.ashguard.core.ui.components.SectionHeader
import com.example.ashguard.core.ui.theme.AshTheme
import com.example.ashguard.core.ui.theme.AshGuardTheme
import com.example.ashguard.core.ui.theme.AshShapes
import com.example.ashguard.core.ui.theme.AshSpacing
import com.example.ashguard.feature.apps.components.AppSearchField
import com.example.ashguard.feature.apps.components.InstalledAppRow
import com.example.ashguard.feature.apps.components.SaveConfirmationSheet
import com.example.ashguard.feature.apps.components.SelectionSummary
import com.example.ashguard.feature.apps.model.InstalledApp
import com.example.ashguard.feature.apps.model.PreviewInstalledApps
import com.example.ashguard.feature.apps.model.PreviewSelectedAppIds
import com.example.ashguard.feature.apps.model.toInstalledApps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

/**
 * Main working screen: search the launchable apps installed on this device, toggle multiple
 * apps and "save".
 *
 * Raw PackageManager results are mapped off the main thread into display rows with resolved
 * labels, launcher icons and package-based ids. The selection set is owned by the host UI shell.
 */
@SuppressLint("LocalContextResourcesRead")
@Composable
fun AppSelectionScreen(
    apps: List<ResolveInfo>,
    selectedAppIds: Set<String>,
    onToggleApp: (String) -> Unit,
    onClearSelection: () -> Unit,
    onSaveComplete: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }
    var showSaveSheet by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val resolvedApps by produceState<List<InstalledApp>?>(initialValue = null, apps, context) {
        val packageManager = context.packageManager
        val ownPackageName = context.packageName
        val iconSizePx = (48f * context.resources.displayMetrics.density)
            .roundToInt()
            .coerceAtLeast(96)
        value = withContext(Dispatchers.Default) {
            apps.toInstalledApps(
                packageManager = packageManager,
                ownPackageName = ownPackageName,
                iconSizePx = iconSizePx,
            )
        }
    }

    val selectedApps = remember(resolvedApps, selectedAppIds) {
        resolvedApps.orEmpty().filter { it.id in selectedAppIds }
    }

    AppSelectionContent(
        apps = resolvedApps.orEmpty(),
        selectedApps = selectedApps,
        selectedIds = selectedAppIds,
        query = query,
        isLoading = resolvedApps == null,
        isSaving = isSaving,
        onQueryChange = { query = it },
        onClearQuery = { query = "" },
        onToggleApp = { id -> if (!isSaving) onToggleApp(id) },
        onClearSelection = { if (!isSaving) onClearSelection() },
        onOpenSettings = onOpenSettings,
        onLockApps = {
            if (!isSaving && selectedApps.isNotEmpty()) {
                isSaving = true
                // Mock save progress before showing the success sheet.
                scope.launch {
                    delay(650L.milliseconds)
                    isSaving = false
                    showSaveSheet = true
                }
            }
        },
        modifier = modifier,
    )

    if (showSaveSheet) {
        SaveConfirmationSheet(
            lockedApps = selectedApps,
            onDismissRequest = { showSaveSheet = false },
            onDone = {
                showSaveSheet = false
                onSaveComplete()
            },
            onKeepSelecting = { showSaveSheet = false },
        )
    }
}

@Composable
private fun AppSelectionContent(
    apps: List<InstalledApp>,
    selectedApps: List<InstalledApp>,
    selectedIds: Set<String>,
    query: String,
    isLoading: Boolean,
    isSaving: Boolean,
    onQueryChange: (String) -> Unit,
    onClearQuery: () -> Unit,
    onToggleApp: (String) -> Unit,
    onClearSelection: () -> Unit,
    onOpenSettings: () -> Unit,
    onLockApps: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val trimmedQuery = query.trim()
    val isSearching = trimmedQuery.isNotEmpty()
    val visibleApps = remember(apps, trimmedQuery) {
        if (trimmedQuery.isEmpty()) {
            apps
        } else {
            apps.filter { it.displayName.contains(trimmedQuery, ignoreCase = true) }
        }
    }
    val selectedCount = selectedApps.size

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AshTheme.colors.background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            AppLockTopBar(
                title = "Select apps",
                subtitle = "Choose which apps to lock",
                actions = {
                    AshIconButton(
                        iconRes = R.drawable.ic_settings,
                        contentDescription = "Open settings",
                        onClick = onOpenSettings,
                        containerColor = AshTheme.colors.surface,
                        pressedContainerColor = AshTheme.colors.primaryContainer,
                        contentColor = AshTheme.colors.textPrimary,
                        outlineColor = AshTheme.colors.outline,
                        shape = AshShapes.Card,
                    )
                },
            )

            if (isLoading) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    CircularProgressIndicator(
                        color = AshTheme.colors.primary,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(32.dp),
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "Loading installed apps…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AshTheme.colors.textSecondary,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AshSpacing.lg),
                ) {
                    AppSearchField(
                        query = query,
                        onQueryChange = onQueryChange,
                        onClear = onClearQuery,
                    )
                    Spacer(Modifier.height(AshSpacing.sm))
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = AshSpacing.lg),
                ) {
                    when {
                        apps.isEmpty() -> {
                            EmptyState(
                                iconRes = R.drawable.ic_apps,
                                title = "No installed apps available.",
                                description = "Apps you can protect will appear here.",
                                modifier = Modifier.padding(top = 24.dp),
                            )
                        }

                        isSearching -> {
                            SectionHeader(
                                title = "Results",
                                trailingText = if (visibleApps.size == 1) "1 match" else "${visibleApps.size} matches",
                                modifier = Modifier.padding(top = 4.dp, bottom = 6.dp),
                            )
                            if (visibleApps.isEmpty()) {
                                EmptyState(
                                    iconRes = R.drawable.ic_search_off,
                                    title = "No apps found",
                                    description = "Try another name.",
                                    actionLabel = "Clear search",
                                    onAction = onClearQuery,
                                    modifier = Modifier.padding(top = 12.dp),
                                )
                            } else {
                                AppRowsCard(
                                    apps = visibleApps,
                                    selectedIds = selectedIds,
                                    onToggleApp = onToggleApp,
                                    enabled = !isSaving,
                                )
                            }
                        }

                        else -> {
                            SelectionSummary(
                                count = selectedCount,
                                onClear = onClearSelection,
                                enabled = !isSaving,
                                modifier = Modifier.padding(top = 8.dp),
                            )

                            if (selectedApps.isEmpty()) {
                                SelectedEmptyHint()
                            } else {
                                AppRowsCard(
                                    apps = selectedApps,
                                    selectedIds = selectedIds,
                                    onToggleApp = onToggleApp,
                                    enabled = !isSaving,
                                )
                            }

                            SectionHeader(
                                title = "All apps",
                                trailingText = "${apps.size} apps",
                                modifier = Modifier.padding(top = 16.dp, bottom = 6.dp),
                            )
                            AppRowsCard(
                                apps = apps,
                                selectedIds = selectedIds,
                                onToggleApp = onToggleApp,
                                enabled = !isSaving,
                            )
                        }
                    }
                    Spacer(Modifier.height(AshSpacing.xl))
                }

                SaveBar(
                    selectedCount = selectedCount,
                    isSaving = isSaving,
                    onLockApps = onLockApps,
                )
            }
        }
    }
}

@Composable
private fun AppRowsCard(
    apps: List<InstalledApp>,
    selectedIds: Set<String>,
    onToggleApp: (String) -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = AshShapes.Card,
        color = AshTheme.colors.surface,
        border = BorderStroke(1.dp, AshTheme.colors.outline),
        shadowElevation = 0.dp,
    ) {
        Column {
            apps.forEachIndexed { index, app ->
                InstalledAppRow(
                    app = app,
                    selected = app.id in selectedIds,
                    onToggle = { onToggleApp(app.id) },
                    enabled = enabled,
                )
                if (index < apps.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 74.dp),
                        thickness = 1.dp,
                        color = AshTheme.colors.outline,
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectedEmptyHint(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(AshShapes.Card)
            .background(AshTheme.colors.surface)
            .border(1.dp, AshTheme.colors.outline, AshShapes.Card)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(AshShapes.IconBadge)
                .background(AshTheme.colors.surfaceMuted),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_shield_check),
                contentDescription = null,
                tint = AshTheme.colors.textSecondary,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(AshSpacing.md))
        Text(
            text = "No apps selected yet. Tap an app below to protect it.",
            style = MaterialTheme.typography.bodyMedium,
            color = AshTheme.colors.textSecondary,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun SaveBar(
    selectedCount: Int,
    isSaving: Boolean,
    onLockApps: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = when (selectedCount) {
        0 -> "Lock apps"
        1 -> "Lock 1 app"
        else -> "Lock $selectedCount apps"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(AshTheme.colors.background)
            .padding(horizontal = AshSpacing.lg)
            .padding(top = AshSpacing.sm, bottom = AshSpacing.md),
    ) {
        PrimaryButton(
            text = label,
            onClick = onLockApps,
            enabled = selectedCount > 0,
            loading = isSaving,
            loadingText = "Saving…",
            leadingIconRes = R.drawable.ic_lock,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Previews
// ---------------------------------------------------------------------------------------------

private fun previewSelectedApps(ids: Set<String>): List<InstalledApp> =
    PreviewInstalledApps.filter { it.id in ids }

@Preview(name = "App selection – default (3 selected)", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
private fun AppSelectionDefaultPreview() {
    AshGuardTheme {
        AppSelectionContent(
            apps = PreviewInstalledApps,
            selectedApps = previewSelectedApps(PreviewSelectedAppIds),
            selectedIds = PreviewSelectedAppIds,
            query = "",
            isLoading = false,
            isSaving = false,
            onQueryChange = {},
            onClearQuery = {},
            onToggleApp = {},
            onClearSelection = {},
            onOpenSettings = {},
            onLockApps = {},
        )
    }
}

@Preview(name = "App selection – loading", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
private fun AppSelectionLoadingPreview() {
    AshGuardTheme {
        AppSelectionContent(
            apps = emptyList(),
            selectedApps = emptyList(),
            selectedIds = emptySet(),
            query = "",
            isLoading = true,
            isSaving = false,
            onQueryChange = {},
            onClearQuery = {},
            onToggleApp = {},
            onClearSelection = {},
            onOpenSettings = {},
            onLockApps = {},
        )
    }
}

@Preview(name = "App selection – no search results", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
private fun AppSelectionNoResultsPreview() {
    AshGuardTheme {
        AppSelectionContent(
            apps = PreviewInstalledApps,
            selectedApps = previewSelectedApps(PreviewSelectedAppIds),
            selectedIds = PreviewSelectedAppIds,
            query = "Vault",
            isLoading = false,
            isSaving = false,
            onQueryChange = {},
            onClearQuery = {},
            onToggleApp = {},
            onClearSelection = {},
            onOpenSettings = {},
            onLockApps = {},
        )
    }
}

@Preview(name = "App selection – no selection", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
private fun AppSelectionNoSelectionPreview() {
    AshGuardTheme {
        AppSelectionContent(
            apps = PreviewInstalledApps,
            selectedApps = emptyList(),
            selectedIds = emptySet(),
            query = "",
            isLoading = false,
            isSaving = false,
            onQueryChange = {},
            onClearQuery = {},
            onToggleApp = {},
            onClearSelection = {},
            onOpenSettings = {},
            onLockApps = {},
        )
    }
}

@Preview(name = "App selection – no apps available", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
private fun AppSelectionNoAppsPreview() {
    AshGuardTheme {
        AppSelectionContent(
            apps = emptyList(),
            selectedApps = emptyList(),
            selectedIds = emptySet(),
            query = "",
            isLoading = false,
            isSaving = false,
            onQueryChange = {},
            onClearQuery = {},
            onToggleApp = {},
            onClearSelection = {},
            onOpenSettings = {},
            onLockApps = {},
        )
    }
}
