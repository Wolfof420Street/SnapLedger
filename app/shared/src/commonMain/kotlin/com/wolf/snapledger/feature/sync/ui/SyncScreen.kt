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
package com.wolf.snapledger.feature.sync.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.wolf.snapledger.data.sync.DiscoveredLanHub
import com.wolf.snapledger.designsystem.component.SnapButton
import com.wolf.snapledger.designsystem.component.SnapButtonVariant
import com.wolf.snapledger.designsystem.component.SnapCard
import com.wolf.snapledger.designsystem.component.SnapTextField
import com.wolf.snapledger.designsystem.theme.SnapTheme
import com.wolf.snapledger.feature.sync.SyncUiError
import com.wolf.snapledger.feature.sync.SyncUiState
import com.wolf.snapledger.resources.Res
import com.wolf.snapledger.resources.sync_clear_pairing
import com.wolf.snapledger.resources.sync_desktop_name_label
import com.wolf.snapledger.resources.sync_emulator_hint
import com.wolf.snapledger.resources.sync_error_incompatible
import com.wolf.snapledger.resources.sync_error_invalid_code
import com.wolf.snapledger.resources.sync_error_invalid_port
import com.wolf.snapledger.resources.sync_error_locked_out
import com.wolf.snapledger.resources.sync_error_server
import com.wolf.snapledger.resources.sync_error_unauthorized
import com.wolf.snapledger.resources.sync_error_unreachable
import com.wolf.snapledger.resources.sync_host_label
import com.wolf.snapledger.resources.sync_last_report_format
import com.wolf.snapledger.resources.sync_paste_code_label
import com.wolf.snapledger.resources.sync_paste_code_placeholder
import com.wolf.snapledger.resources.sync_port_label
import com.wolf.snapledger.resources.sync_save_and_sync
import com.wolf.snapledger.resources.sync_spoke_title
import com.wolf.snapledger.resources.sync_test_connection
import com.wolf.snapledger.resources.sync_test_success_format
import com.wolf.snapledger.resources.sync_token_label
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Sync screen hosting Desktop Hub controls (when supported) and Spoke pairing/sync actions.
 */
@Composable
fun SyncScreen(
    uiState: SyncUiState,
    onStartHub: () -> Unit,
    onStopHub: () -> Unit,
    onRegenerateToken: () -> Unit,
    onSimulatePhoneSyncDemo: () -> Unit,
    onPairingCodeInput: (String) -> Unit,
    onHostChange: (String) -> Unit,
    onPortChange: (String) -> Unit,
    onTokenChange: (String) -> Unit,
    onDesktopNameChange: (String) -> Unit,
    onTestConnection: () -> Unit,
    onSaveAndSync: () -> Unit,
    onClearPairing: () -> Unit,
    modifier: Modifier = Modifier,
    onSelectDiscoveredHub: (DiscoveredLanHub) -> Unit = {},
) {
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(SnapTheme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(SnapTheme.spacing.lg),
    ) {
        if (uiState.isHubSupported) {
            SyncHubCard(
                hubState = uiState.hubState,
                isDemoSimulating = uiState.isDemoSimulating,
                demoSyncSucceeded = uiState.demoSyncSucceeded,
                onStartHub = onStartHub,
                onStopHub = onStopHub,
                onRegenerateToken = onRegenerateToken,
                onSimulatePhoneSyncDemo = onSimulatePhoneSyncDemo,
            )
        }

        SpokePairingCard(
            uiState = uiState,
            onPairingCodeInput = onPairingCodeInput,
            onHostChange = onHostChange,
            onPortChange = onPortChange,
            onTokenChange = onTokenChange,
            onDesktopNameChange = onDesktopNameChange,
            onTestConnection = onTestConnection,
            onSaveAndSync = onSaveAndSync,
            onClearPairing = onClearPairing,
            onSelectDiscoveredHub = onSelectDiscoveredHub,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpokePairingCard(
    uiState: SyncUiState,
    onPairingCodeInput: (String) -> Unit,
    onHostChange: (String) -> Unit,
    onPortChange: (String) -> Unit,
    onTokenChange: (String) -> Unit,
    onDesktopNameChange: (String) -> Unit,
    onTestConnection: () -> Unit,
    onSaveAndSync: () -> Unit,
    onClearPairing: () -> Unit,
    onSelectDiscoveredHub: (DiscoveredLanHub) -> Unit,
) {
    SnapCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(SnapTheme.spacing.sm)) {
            Text(
                text = stringResource(Res.string.sync_spoke_title),
                style = MaterialTheme.typography.titleLarge,
            )

            NearbyHubsSection(
                discoveredHubs = uiState.discoveredHubs,
                onSelectDiscoveredHub = onSelectDiscoveredHub,
            )

            SnapTextField(
                value = uiState.pairingCodeInput,
                onValueChange = onPairingCodeInput,
                label = stringResource(Res.string.sync_paste_code_label),
                placeholder = stringResource(Res.string.sync_paste_code_placeholder),
                modifier = Modifier.fillMaxWidth(),
                showClearButton = true,
            )
            SnapTextField(
                value = uiState.hostInput,
                onValueChange = onHostChange,
                label = stringResource(Res.string.sync_host_label),
                modifier = Modifier.fillMaxWidth(),
            )
            SnapTextField(
                value = uiState.portInput,
                onValueChange = onPortChange,
                label = stringResource(Res.string.sync_port_label),
                modifier = Modifier.fillMaxWidth(),
            )
            SnapTextField(
                value = uiState.tokenInput,
                onValueChange = onTokenChange,
                label = stringResource(Res.string.sync_token_label),
                modifier = Modifier.fillMaxWidth(),
            )
            SnapTextField(
                value = uiState.desktopNameInput,
                onValueChange = onDesktopNameChange,
                label = stringResource(Res.string.sync_desktop_name_label),
                modifier = Modifier.fillMaxWidth(),
            )

            Text(
                text = stringResource(Res.string.sync_emulator_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            uiState.error?.let { error ->
                Surface(
                    shape = SnapTheme.shapes.small,
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(error.toStringResource()),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(SnapTheme.spacing.sm),
                    )
                }
            }

            uiState.testConnectionHealth?.let { health ->
                Surface(
                    shape = SnapTheme.shapes.small,
                    color = SnapTheme.statusColors.syncedContainer,
                    contentColor = SnapTheme.statusColors.onSyncedContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text =
                            stringResource(
                                Res.string.sync_test_success_format,
                                health.desktopName,
                                health.entryCount,
                            ),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(SnapTheme.spacing.sm),
                    )
                }
            }

            uiState.lastReport?.let { report ->
                Text(
                    text =
                        stringResource(
                            Res.string.sync_last_report_format,
                            report.pushedCount,
                            report.pulledCount,
                            report.appliedCount,
                        ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(SnapTheme.spacing.sm),
                verticalArrangement = Arrangement.spacedBy(SnapTheme.spacing.sm),
            ) {
                SnapButton(
                    text = stringResource(Res.string.sync_test_connection),
                    onClick = onTestConnection,
                    variant = SnapButtonVariant.TONAL,
                    isLoading = uiState.isTesting,
                    leadingIcon = Icons.Rounded.NetworkCheck,
                )
                SnapButton(
                    text = stringResource(Res.string.sync_save_and_sync),
                    onClick = onSaveAndSync,
                    variant = SnapButtonVariant.PRIMARY,
                    isLoading = uiState.isSyncing,
                    leadingIcon = Icons.Rounded.Sync,
                )
                if (uiState.savedPayload != null) {
                    SnapButton(
                        text = stringResource(Res.string.sync_clear_pairing),
                        onClick = onClearPairing,
                        variant = SnapButtonVariant.OUTLINED,
                        leadingIcon = Icons.Rounded.DeleteOutline,
                    )
                }
            }
        }
    }
}

private fun SyncUiError.toStringResource(): StringResource =
    when (this) {
        SyncUiError.UNAUTHORIZED -> Res.string.sync_error_unauthorized
        SyncUiError.LOCKED_OUT -> Res.string.sync_error_locked_out
        SyncUiError.UNREACHABLE -> Res.string.sync_error_unreachable
        SyncUiError.INCOMPATIBLE_PROTOCOL -> Res.string.sync_error_incompatible
        SyncUiError.SERVER_ERROR -> Res.string.sync_error_server
        SyncUiError.INVALID_PAIRING_CODE -> Res.string.sync_error_invalid_code
        SyncUiError.INVALID_PORT -> Res.string.sync_error_invalid_port
    }
