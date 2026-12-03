/*
 * Copyright (c) 2026 Bill Odida
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */
package com.wolf.snapledger.feature.capture.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.wolf.snapledger.designsystem.theme.SnapTheme
import com.wolf.snapledger.domain.ai.AiProviderConfig
import com.wolf.snapledger.feature.capture.AiProviderPreset
import com.wolf.snapledger.feature.capture.AiSettingsUiState
import com.wolf.snapledger.resources.Res
import com.wolf.snapledger.resources.action_delete
import com.wolf.snapledger.resources.ai_key_masked_format
import com.wolf.snapledger.resources.ai_no_key_label
import com.wolf.snapledger.resources.ai_settings_disclosure
import com.wolf.snapledger.resources.ai_settings_title
import org.jetbrains.compose.resources.stringResource

private const val KEY_SUFFIX_LENGTH = 4

/**
 * Collapsible settings card for configuring optional local AI/OCR receipt providers.
 */
@Composable
fun AiProvidersSection(
    uiState: AiSettingsUiState,
    onSelectPreset: (AiProviderPreset) -> Unit,
    onDisplayNameChange: (String) -> Unit,
    onEndpointUrlChange: (String) -> Unit,
    onModelNameChange: (String) -> Unit,
    onApiKeyChange: (String) -> Unit,
    onSupportsImagesChange: (Boolean) -> Unit,
    onAddProvider: () -> Unit,
    onToggleProvider: (String) -> Unit,
    onDeleteProvider: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var isExpanded by rememberSaveable { mutableStateOf(false) }

    OutlinedCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(SnapTheme.spacing.md)) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable { isExpanded = !isExpanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(Res.string.ai_settings_title),
                    style = MaterialTheme.typography.titleSmall,
                )
                Icon(
                    imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                )
            }

            if (isExpanded) {
                Column(
                    modifier = Modifier.padding(top = SnapTheme.spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(SnapTheme.spacing.sm),
                ) {
                    Text(
                        text = stringResource(Res.string.ai_settings_disclosure),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    uiState.providers.forEach { provider ->
                        AiProviderRow(
                            provider = provider,
                            onToggle = { onToggleProvider(provider.id) },
                            onDelete = { onDeleteProvider(provider.id) },
                        )
                    }
                    if (uiState.providers.isNotEmpty()) {
                        HorizontalDivider()
                    }
                    AiDraftForm(
                        uiState = uiState,
                        onSelectPreset = onSelectPreset,
                        onDisplayNameChange = onDisplayNameChange,
                        onEndpointUrlChange = onEndpointUrlChange,
                        onModelNameChange = onModelNameChange,
                        onApiKeyChange = onApiKeyChange,
                        onSupportsImagesChange = onSupportsImagesChange,
                        onAddProvider = onAddProvider,
                    )
                }
            }
        }
    }
}

@Composable
private fun AiProviderRow(
    provider: AiProviderConfig,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${provider.displayName} (${provider.modelName})",
                style = MaterialTheme.typography.bodyMedium,
            )
            val keyLabel =
                if (provider.apiKey.isBlank()) {
                    stringResource(Res.string.ai_no_key_label)
                } else {
                    stringResource(
                        Res.string.ai_key_masked_format,
                        provider.apiKey.takeLast(KEY_SUFFIX_LENGTH),
                    )
                }
            Text(
                text = keyLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(checked = provider.isEnabled, onCheckedChange = { onToggle() })
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = stringResource(Res.string.action_delete),
                )
            }
        }
    }
}
