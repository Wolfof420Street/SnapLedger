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
package com.wolf.snapledger.preview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.wolf.snapledger.designsystem.component.SnapButton
import com.wolf.snapledger.designsystem.component.SnapButtonVariant
import com.wolf.snapledger.designsystem.component.SnapEmptyState
import com.wolf.snapledger.designsystem.component.SnapMetricTile
import com.wolf.snapledger.designsystem.component.SnapStatusBadge
import com.wolf.snapledger.designsystem.component.SnapSyncStatus
import com.wolf.snapledger.designsystem.component.SnapTextField
import com.wolf.snapledger.designsystem.component.SnapTopBar
import com.wolf.snapledger.designsystem.layout.SnapAdaptiveScaffold
import com.wolf.snapledger.designsystem.layout.SnapDestination
import com.wolf.snapledger.designsystem.theme.SnapTheme
import com.wolf.snapledger.resources.Res
import com.wolf.snapledger.resources.action_cancel
import com.wolf.snapledger.resources.action_export_csv
import com.wolf.snapledger.resources.action_pair_device
import com.wolf.snapledger.resources.action_retry
import com.wolf.snapledger.resources.action_save
import com.wolf.snapledger.resources.cd_toggle_theme
import com.wolf.snapledger.resources.empty_ledger_description
import com.wolf.snapledger.resources.empty_ledger_title
import com.wolf.snapledger.resources.metric_billable
import com.wolf.snapledger.resources.metric_delta_format
import com.wolf.snapledger.resources.metric_pending_sync
import com.wolf.snapledger.resources.metric_total_spent
import com.wolf.snapledger.resources.preview_input_amount_error
import com.wolf.snapledger.resources.preview_input_amount_label
import com.wolf.snapledger.resources.preview_input_merchant_label
import com.wolf.snapledger.resources.preview_input_merchant_placeholder
import com.wolf.snapledger.resources.preview_input_merchant_value
import com.wolf.snapledger.resources.preview_sample_billable_amount
import com.wolf.snapledger.resources.preview_sample_delta
import com.wolf.snapledger.resources.preview_sample_pending_amount
import com.wolf.snapledger.resources.preview_sample_total_amount
import com.wolf.snapledger.resources.preview_section_buttons
import com.wolf.snapledger.resources.preview_section_empty
import com.wolf.snapledger.resources.preview_section_inputs
import com.wolf.snapledger.resources.preview_section_metrics
import com.wolf.snapledger.resources.preview_section_statuses
import com.wolf.snapledger.resources.preview_title
import org.jetbrains.compose.resources.stringResource

/**
 * Temporary design-system showcase screen displaying all SnapLedger tokens, components, and the
 * adaptive navigation shell with a live Light/Dark theme toggle.
 *
 * @param isDarkTheme Current dark-theme state.
 * @param onToggleTheme Callback invoked when the user toggles between Light and Dark themes.
 * @param modifier Optional [Modifier] for the screen.
 */
@Composable
fun DesignSystemPreviewScreen(
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedDestination by remember { mutableStateOf(SnapDestination.LEDGER) }
    val initialMerchant = stringResource(Res.string.preview_input_merchant_value)
    var merchantText by remember(initialMerchant) { mutableStateOf(initialMerchant) }
    var amountText by remember { mutableStateOf("") }

    SnapAdaptiveScaffold(
        currentDestination = selectedDestination,
        onDestinationSelected = { selectedDestination = it },
        modifier = modifier,
        topBar = {
            SnapTopBar(
                title = stringResource(Res.string.preview_title),
                actions = {
                    IconButton(onClick = onToggleTheme) {
                        Icon(
                            imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = stringResource(Res.string.cd_toggle_theme),
                        )
                    }
                },
            )
        },
    ) { paddingValues ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .verticalScroll(rememberScrollState())
                    .padding(SnapTheme.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(SnapTheme.spacing.xl),
        ) {
            MetricsSection()
            StatusBadgesSection()
            ButtonsSection()
            InputsSection(
                merchantText = merchantText,
                onMerchantChange = { merchantText = it },
                amountText = amountText,
                onAmountChange = { amountText = it },
            )
            EmptyStateSection()
        }
    }
}

@Composable
private fun PreviewSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun MetricsSection() {
    Column(verticalArrangement = Arrangement.spacedBy(SnapTheme.spacing.sm)) {
        PreviewSectionHeader(title = stringResource(Res.string.preview_section_metrics))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(SnapTheme.spacing.md),
        ) {
            SnapMetricTile(
                label = stringResource(Res.string.metric_total_spent),
                value = stringResource(Res.string.preview_sample_total_amount),
                modifier = Modifier.weight(1f),
                delta =
                    stringResource(
                        Res.string.metric_delta_format,
                        stringResource(Res.string.preview_sample_delta),
                    ),
                icon = Icons.Rounded.AccountBalanceWallet,
            )
            SnapMetricTile(
                label = stringResource(Res.string.metric_billable),
                value = stringResource(Res.string.preview_sample_billable_amount),
                modifier = Modifier.weight(1f),
                icon = Icons.AutoMirrored.Rounded.ReceiptLong,
            )
            SnapMetricTile(
                label = stringResource(Res.string.metric_pending_sync),
                value = stringResource(Res.string.preview_sample_pending_amount),
                modifier = Modifier.weight(1f),
                icon = Icons.Rounded.Schedule,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StatusBadgesSection() {
    Column(verticalArrangement = Arrangement.spacedBy(SnapTheme.spacing.sm)) {
        PreviewSectionHeader(title = stringResource(Res.string.preview_section_statuses))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(SnapTheme.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(SnapTheme.spacing.sm),
        ) {
            SnapSyncStatus.entries.forEach { status ->
                SnapStatusBadge(status = status)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ButtonsSection() {
    Column(verticalArrangement = Arrangement.spacedBy(SnapTheme.spacing.sm)) {
        PreviewSectionHeader(title = stringResource(Res.string.preview_section_buttons))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(SnapTheme.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(SnapTheme.spacing.sm),
        ) {
            SnapButton(
                text = stringResource(Res.string.action_save),
                onClick = {},
                variant = SnapButtonVariant.PRIMARY,
                leadingIcon = Icons.Rounded.Save,
            )
            SnapButton(
                text = stringResource(Res.string.action_export_csv),
                onClick = {},
                variant = SnapButtonVariant.TONAL,
                leadingIcon = Icons.Rounded.FileDownload,
            )
            SnapButton(
                text = stringResource(Res.string.action_cancel),
                onClick = {},
                variant = SnapButtonVariant.OUTLINED,
            )
            SnapButton(
                text = stringResource(Res.string.action_pair_device),
                onClick = {},
                variant = SnapButtonVariant.PRIMARY,
                isLoading = true,
                leadingIcon = Icons.Rounded.Sync,
            )
        }
    }
}

@Composable
private fun InputsSection(
    merchantText: String,
    onMerchantChange: (String) -> Unit,
    amountText: String,
    onAmountChange: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(SnapTheme.spacing.sm)) {
        PreviewSectionHeader(title = stringResource(Res.string.preview_section_inputs))
        SnapTextField(
            value = merchantText,
            onValueChange = onMerchantChange,
            label = stringResource(Res.string.preview_input_merchant_label),
            modifier = Modifier.fillMaxWidth(),
            placeholder = stringResource(Res.string.preview_input_merchant_placeholder),
            leadingIcon = Icons.Rounded.Storefront,
            showClearButton = true,
        )
        SnapTextField(
            value = amountText,
            onValueChange = onAmountChange,
            label = stringResource(Res.string.preview_input_amount_label),
            modifier = Modifier.fillMaxWidth(),
            errorMessage = stringResource(Res.string.preview_input_amount_error),
        )
    }
}

@Composable
private fun EmptyStateSection() {
    Column(verticalArrangement = Arrangement.spacedBy(SnapTheme.spacing.sm)) {
        PreviewSectionHeader(title = stringResource(Res.string.preview_section_empty))
        SnapEmptyState(
            icon = Icons.AutoMirrored.Rounded.ReceiptLong,
            title = stringResource(Res.string.empty_ledger_title),
            description = stringResource(Res.string.empty_ledger_description),
            actionLabel = stringResource(Res.string.action_retry),
            onAction = {},
        )
    }
}
