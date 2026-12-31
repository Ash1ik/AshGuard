package com.example.ashguard.feature.apps.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.ashguard.R
import com.example.ashguard.core.ui.components.AshTextButton
import com.example.ashguard.core.ui.theme.AshTheme
import com.example.ashguard.core.ui.theme.AshGuardTheme
import com.example.ashguard.core.ui.theme.AshShapes

/**
 * Shows how many apps are selected and offers a quick way to clear the current selection.
 * Counts are text, not color-only indicators.
 */
@Composable
fun SelectionSummary(
    count: Int,
    modifier: Modifier = Modifier,
    onClear: (() -> Unit)? = null,
    enabled: Boolean = true,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_shield_check),
            contentDescription = null,
            tint = if (count > 0) AshTheme.colors.primary else AshTheme.colors.textSecondary,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = "Selected",
            style = MaterialTheme.typography.labelLarge,
            color = AshTheme.colors.textSecondary,
        )
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .clip(AshShapes.Pill)
                .background(if (count > 0) AshTheme.colors.primaryContainer else AshTheme.colors.surfaceMuted)
                .padding(horizontal = 8.dp, vertical = 2.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (count > 0) AshTheme.colors.primary else AshTheme.colors.textSecondary,
            )
        }
        Spacer(Modifier.weight(1f))
        if (count > 0 && onClear != null) {
            AshTextButton(
                text = "Clear all",
                onClick = onClear,
                enabled = enabled,
            )
        }
    }
}

@Preview(name = "Selection summary", showBackground = true, backgroundColor = 0xFFF6F8FC)
@Composable
private fun SelectionSummaryPreview() {
    AshGuardTheme {
        Box(modifier = Modifier.padding(16.dp)) {
            androidx.compose.foundation.layout.Column {
                SelectionSummary(count = 3, onClear = {})
                SelectionSummary(count = 0, onClear = {})
            }
        }
    }
}
