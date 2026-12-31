package com.example.ashguard.feature.apps.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.ashguard.R
import com.example.ashguard.core.ui.components.AshIconButton
import com.example.ashguard.core.ui.theme.AshTheme
import com.example.ashguard.core.ui.theme.AshGuardTheme
import com.example.ashguard.core.ui.theme.AshShapes

/**
 * Calm search input for the app list. The field filters mock data locally in the screen;
 * this component only renders the query and emits changes/clear actions.
 */
@Composable
fun AppSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Search installed apps",
    imeAction: ImeAction = ImeAction.Search,
    focusManager: FocusManager = LocalFocusManager.current,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val borderColor by animateColorAsState(
        targetValue = if (isFocused) AshTheme.colors.primary else AshTheme.colors.outline,
        label = "SearchFieldBorder",
    )
    val borderWidth by animateDpAsState(
        targetValue = if (isFocused) 1.5.dp else 1.dp,
        label = "SearchFieldBorderWidth",
    )

    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = AshTheme.colors.textPrimary),
        cursorBrush = SolidColor(AshTheme.colors.primary),
        interactionSource = interactionSource,
        keyboardOptions = KeyboardOptions(imeAction = imeAction),
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .clip(AshShapes.Card)
                    .background(AshTheme.colors.surface)
                    .border(borderWidth, borderColor, AshShapes.Card)
                    .padding(start = 14.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_search),
                    contentDescription = null,
                    tint = if (isFocused) AshTheme.colors.primary else AshTheme.colors.textSecondary,
                    modifier = Modifier.size(21.dp),
                )
                Spacer(Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (query.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyLarge,
                            color = AshTheme.colors.textSecondary.copy(alpha = 0.82f),
                            maxLines = 1,
                        )
                    }
                    innerTextField()
                }
                if (query.isNotEmpty()) {
                    AshIconButton(
                        iconRes = R.drawable.ic_close,
                        contentDescription = "Clear search",
                        onClick = onClear,
                        containerColor = AshTheme.colors.surfaceMuted,
                        pressedContainerColor = AshTheme.colors.primaryContainer,
                        contentColor = AshTheme.colors.textSecondary,
                        iconSize = 18.dp,
                    )
                } else {
                    Spacer(Modifier.width(10.dp))
                }
            }
        },
    )
}

@Preview(name = "Search field – empty", showBackground = true, backgroundColor = 0xFFF6F8FC)
@Composable
private fun AppSearchFieldEmptyPreview() {
    AshGuardTheme {
        Box(modifier = Modifier.padding(16.dp)) {
            AppSearchField(query = "", onQueryChange = {}, onClear = {})
        }
    }
}

@Preview(name = "Search field – with query", showBackground = true, backgroundColor = 0xFFF6F8FC)
@Composable
private fun AppSearchFieldQueryPreview() {
    AshGuardTheme {
        Box(modifier = Modifier.padding(16.dp)) {
            AppSearchField(query = "Bank", onQueryChange = {}, onClear = {})
        }
    }
}
