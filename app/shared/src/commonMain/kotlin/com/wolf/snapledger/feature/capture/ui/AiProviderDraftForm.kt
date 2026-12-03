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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.wolf.snapledger.designsystem.component.SnapButton
import com.wolf.snapledger.designsystem.component.SnapButtonVariant
import com.wolf.snapledger.designsystem.component.SnapTextField
import com.wolf.snapledger.designsystem.theme.SnapTheme
import com.wolf.snapledger.feature.capture.AiProviderPreset
import com.wolf.snapledger.feature.capture.AiSettingsError
import com.wolf.snapledger.feature.capture.AiSettingsUiState
import com.wolf.snapledger.resources.Res
import com.wolf.snapledger.resources.ai_action_add_provider
import com.wolf.snapledger.resources.ai_error_invalid_endpoint
import com.wolf.snapledger.resources.ai_error_missing_fields
import com.wolf.snapledger.resources.ai_field_api_key
import com.wolf.snapledger.resources.ai_field_endpoint
import com.wolf.snapledger.resources.ai_field_model
import com.wolf.snapledger.resources.ai_field_name
import com.wolf.snapledger.resources.ai_field_supports_images
import com.wolf.snapledger.resources.ai_preset_gemini
import com.wolf.snapledger.resources.ai_preset_ollama
import com.wolf.snapledger.resources.ai_preset_openrouter
import com.wolf.snapledger.resources.capture_error_save_failed
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AiDraftForm(
    uiState: AiSettingsUiState,
    onSelectPreset: (AiProviderPreset) -> Unit,
    onDisplayNameChange: (String) -> Unit,
    onEndpointUrlChange: (String) -> Unit,
    onModelNameChange: (String) -> Unit,
    onApiKeyChange: (String) -> Unit,
    onSupportsImagesChange: (Boolean) -> Unit,
    onAddProvider: () -> Unit,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(SnapTheme.spacing.xs)) {
        PresetChip(
            label = stringResource(Res.string.ai_preset_gemini),
            selected = uiState.selectedPreset == AiProviderPreset.GEMINI,
            onClick = { onSelectPreset(AiProviderPreset.GEMINI) },
        )
        PresetChip(
            label = stringResource(Res.string.ai_preset_openrouter),
            selected = uiState.selectedPreset == AiProviderPreset.OPEN_ROUTER,
            onClick = { onSelectPreset(AiProviderPreset.OPEN_ROUTER) },
        )
        PresetChip(
            label = stringResource(Res.string.ai_preset_ollama),
            selected = uiState.selectedPreset == AiProviderPreset.OLLAMA,
            onClick = { onSelectPreset(AiProviderPreset.OLLAMA) },
        )
    }

    SnapTextField(
        value = uiState.displayName,
        onValueChange = onDisplayNameChange,
        label = stringResource(Res.string.ai_field_name),
        modifier = Modifier.fillMaxWidth(),
    )
    SnapTextField(
        value = uiState.endpointUrl,
        onValueChange = onEndpointUrlChange,
        label = stringResource(Res.string.ai_field_endpoint),
        modifier = Modifier.fillMaxWidth(),
    )
    SnapTextField(
        value = uiState.modelName,
        onValueChange = onModelNameChange,
        label = stringResource(Res.string.ai_field_model),
        modifier = Modifier.fillMaxWidth(),
    )
    SnapTextField(
        value = uiState.apiKey,
        onValueChange = onApiKeyChange,
        label = stringResource(Res.string.ai_field_api_key),
        modifier = Modifier.fillMaxWidth(),
        visualTransformation = PasswordVisualTransformation(),
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(Res.string.ai_field_supports_images),
            style = MaterialTheme.typography.bodyMedium,
        )
        Switch(checked = uiState.supportsImages, onCheckedChange = onSupportsImagesChange)
    }

    uiState.error?.let { error ->
        Text(
            text = stringResource(error.toStringRes()),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
    }

    SnapButton(
        text = stringResource(Res.string.ai_action_add_provider),
        onClick = onAddProvider,
        variant = SnapButtonVariant.OUTLINED,
        leadingIcon = Icons.Rounded.Add,
        isLoading = uiState.isSaving,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun PresetChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(text = label) },
    )
}

private fun AiSettingsError.toStringRes() =
    when (this) {
        AiSettingsError.BLANK_NAME,
        AiSettingsError.BLANK_MODEL,
        -> Res.string.ai_error_missing_fields

        AiSettingsError.INVALID_ENDPOINT -> Res.string.ai_error_invalid_endpoint

        AiSettingsError.SAVE_FAILED -> Res.string.capture_error_save_failed
    }
