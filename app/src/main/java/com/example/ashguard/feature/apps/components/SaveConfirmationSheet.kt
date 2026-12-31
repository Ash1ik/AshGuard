package com.example.ashguard.feature.apps.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.ashguard.R
import com.example.ashguard.core.ui.components.AshTextButton
import com.example.ashguard.core.ui.components.PrimaryButton
import com.example.ashguard.core.ui.theme.AshTheme
import com.example.ashguard.core.ui.theme.AshGuardTheme
import com.example.ashguard.core.ui.theme.AshShapes
import com.example.ashguard.core.ui.theme.AshSpacing
import com.example.ashguard.feature.apps.model.InstalledApp
import com.example.ashguard.feature.apps.model.PreviewInstalledApps
import com.example.ashguard.feature.apps.model.PreviewSelectedAppIds
import kotlinx.coroutines.launch

/**
 * Success bottom sheet shown after the mock save completes. It is a presentation surface only;
 * the host decides where "Done" goes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaveConfirmationSheet(
    lockedApps: List<InstalledApp>,
    onDismissRequest: () -> Unit,
    onDone: () -> Unit,
    onKeepSelecting: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        shape = AshShapes.BottomSheet,
        containerColor = AshTheme.colors.surface,
        tonalElevation = 0.dp,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 4.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(AshShapes.Pill)
                    .background(AshTheme.colors.outlineStrong),
            )
        },
    ) {
        SaveConfirmationContent(
            lockedApps = lockedApps,
            onDone = {
                scope.launch {
                    sheetState.hide()
                    onDone()
                }
            },
            onKeepSelecting = {
                scope.launch {
                    sheetState.hide()
                    onKeepSelecting()
                }
            },
            modifier = Modifier.navigationBarsPadding(),
        )
    }
}

@Composable
fun SaveConfirmationContent(
    lockedApps: List<InstalledApp>,
    onDone: () -> Unit,
    onKeepSelecting: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = when (val count = lockedApps.size) {
        1 -> "1 app is now locked"
        else -> "$count apps are now locked"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = AshSpacing.xl)
            .padding(top = AshSpacing.sm, bottom = AshSpacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(AshTheme.colors.successContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_check_circle),
                contentDescription = null,
                tint = AshTheme.colors.success,
                modifier = Modifier.size(34.dp),
            )
        }
        Spacer(Modifier.height(AshSpacing.lg))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = AshTheme.colors.textPrimary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(AshSpacing.sm))
        Text(
            text = "AshGuard will ask for your PIN whenever you open a protected app.",
            style = MaterialTheme.typography.bodyMedium,
            color = AshTheme.colors.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 300.dp),
        )

        if (lockedApps.isNotEmpty()) {
            Spacer(Modifier.height(18.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                lockedApps.take(4).forEach { app ->
                    InstalledAppIcon(
                        app = app,
                        size = 34.dp,
                        cornerRadius = 10.dp,
                    )
                }
                if (lockedApps.size > 4) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(AshShapes.Pill)
                            .background(AshTheme.colors.surfaceMuted)
                            .border(1.dp, AshTheme.colors.outline, AshShapes.Pill),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "+${lockedApps.size - 4}",
                            style = MaterialTheme.typography.labelMedium,
                            color = AshTheme.colors.textSecondary,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(AshSpacing.xl))
        PrimaryButton(
            text = "Done",
            onClick = onDone,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(4.dp))
        AshTextButton(
            text = "Keep selecting",
            onClick = onKeepSelecting,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Preview(name = "Save confirmation sheet", widthDp = 360, showBackground = true, backgroundColor = 0xFFF6F8FC)
@Composable
private fun SaveConfirmationSheetPreview() {
    val apps = PreviewInstalledApps.filter { it.id in PreviewSelectedAppIds }
    AshGuardTheme {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 24.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Surface(
                shape = AshShapes.BottomSheet,
                color = AshTheme.colors.surface,
            ) {
                Column {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp, bottom = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 36.dp, height = 4.dp)
                                .clip(AshShapes.Pill)
                                .background(AshTheme.colors.outlineStrong),
                        )
                    }
                    SaveConfirmationContent(
                        lockedApps = apps,
                        onDone = {},
                        onKeepSelecting = {},
                    )
                }
            }
        }
    }
}
