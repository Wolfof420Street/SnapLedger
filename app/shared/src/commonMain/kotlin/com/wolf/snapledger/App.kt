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
package com.wolf.snapledger

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.wolf.snapledger.data.sync.CoordinatorState
import com.wolf.snapledger.data.sync.LanHubGateway
import com.wolf.snapledger.data.sync.LanHubState
import com.wolf.snapledger.data.sync.SyncCoordinator
import com.wolf.snapledger.designsystem.component.SnapStatusBadge
import com.wolf.snapledger.designsystem.component.SnapSyncStatus
import com.wolf.snapledger.designsystem.component.SnapTopBar
import com.wolf.snapledger.designsystem.layout.SnapAdaptiveScaffold
import com.wolf.snapledger.designsystem.layout.SnapDestination
import com.wolf.snapledger.designsystem.theme.SnapLedgerTheme
import com.wolf.snapledger.designsystem.theme.SnapTheme
import com.wolf.snapledger.domain.repository.ReceiptImageStore
import com.wolf.snapledger.feature.capture.AiSettingsViewModel
import com.wolf.snapledger.feature.capture.CaptureViewModel
import com.wolf.snapledger.feature.capture.ui.AiProvidersSection
import com.wolf.snapledger.feature.capture.ui.CaptureScreen
import com.wolf.snapledger.feature.export.ExportViewModel
import com.wolf.snapledger.feature.export.ui.ExportScreen
import com.wolf.snapledger.feature.ledger.LedgerViewModel
import com.wolf.snapledger.feature.ledger.ui.LedgerScreen
import com.wolf.snapledger.feature.sync.SyncViewModel
import com.wolf.snapledger.feature.sync.ui.SyncScreen
import com.wolf.snapledger.resources.Res
import com.wolf.snapledger.resources.cd_toggle_theme
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/**
 * Root composable entry point for SnapLedger across Android, Desktop, and iOS.
 */
@Composable
@Preview
fun App() {
    val systemDark = isSystemInDarkTheme()
    var isDarkTheme by rememberSaveable { mutableStateOf(systemDark) }
    var destinationName by rememberSaveable { mutableStateOf(SnapDestination.LEDGER.name) }
    val currentDestination =
        SnapDestination.entries.firstOrNull { it.name == destinationName }
            ?: SnapDestination.LEDGER

    val syncCoordinator: SyncCoordinator = koinInject()
    val lanHubGateway: LanHubGateway = koinInject()
    val receiptImageStore: ReceiptImageStore = koinInject()
    val ledgerViewModel: LedgerViewModel = koinViewModel()
    val captureViewModel: CaptureViewModel = koinViewModel()
    val aiSettingsViewModel: AiSettingsViewModel = koinViewModel()
    val syncViewModel: SyncViewModel = koinViewModel()
    val exportViewModel: ExportViewModel = koinViewModel()

    LaunchedEffect(syncCoordinator) { syncCoordinator.start() }
    DisposableEffect(syncCoordinator) { onDispose { syncCoordinator.stop() } }

    val ledgerState by ledgerViewModel.uiState.collectAsState()
    val captureState by captureViewModel.uiState.collectAsState()
    val aiSettingsState by aiSettingsViewModel.uiState.collectAsState()
    val syncState by syncViewModel.uiState.collectAsState()
    val exportState by exportViewModel.uiState.collectAsState()
    val hubState by lanHubGateway.state.collectAsState()
    val coordState by syncCoordinator.state.collectAsState()
    val isSpokeConnected by syncCoordinator.isLiveConnected.collectAsState()

    val topBarStatus =
        resolveTopBarStatus(
            isHubSupported = lanHubGateway.isHubSupported,
            hubState = hubState,
            coordinatorState = coordState,
            isSpokeConnected = isSpokeConnected,
            pendingCount = ledgerState.summary.pendingSyncCount,
        )

    SnapLedgerTheme(darkTheme = isDarkTheme) {
        SnapAdaptiveScaffold(
            currentDestination = currentDestination,
            onDestinationSelected = { destinationName = it.name },
            topBar = {
                SnapTopBar(
                    title = stringResource(currentDestination.labelRes),
                    actions = {
                        SnapStatusBadge(
                            status = topBarStatus,
                            modifier = Modifier.padding(end = SnapTheme.spacing.xs),
                        )
                        IconButton(onClick = { isDarkTheme = !isDarkTheme }) {
                            Icon(
                                imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = stringResource(Res.string.cd_toggle_theme),
                            )
                        }
                    },
                )
            },
        ) { paddingValues ->
            Box(modifier = Modifier.padding(paddingValues)) {
                when (currentDestination) {
                    SnapDestination.LEDGER -> {
                        LedgerScreen(
                            uiState = ledgerState,
                            onSearchQueryChange = ledgerViewModel::onSearchQueryChange,
                            onCategorySelected = ledgerViewModel::onCategoryFilterSelected,
                            onSelectEntry = ledgerViewModel::onSelectEntry,
                            onDismissDetail = ledgerViewModel::onDismissDetail,
                            onSaveEntryEdits = ledgerViewModel::onSaveEntryEdits,
                            onDeleteEntry = ledgerViewModel::onDeleteEntry,
                            onNavigateToCapture = { destinationName = SnapDestination.CAPTURE.name },
                            onLoadSampleEntries = ledgerViewModel::onLoadSampleEntries,
                            receiptImageStore = receiptImageStore,
                        )
                    }

                    SnapDestination.CAPTURE -> {
                        CaptureScreen(
                            uiState = captureState,
                            onRawTextChange = captureViewModel::onRawTextChange,
                            onAutoParse = captureViewModel::onAutoParseRawText,
                            onExtractImage = captureViewModel::onExtractImage,
                            onCancelExtraction = captureViewModel::onCancelExtraction,
                            onLoadSample = captureViewModel::onLoadSample,
                            onMerchantChange = captureViewModel::onMerchantChange,
                            onAmountChange = captureViewModel::onAmountChange,
                            onCurrencyChange = captureViewModel::onCurrencyChange,
                            onCategoryChange = captureViewModel::onCategoryChange,
                            onBillableChange = captureViewModel::onBillableChange,
                            onNotesChange = captureViewModel::onNotesChange,
                            onSaveEntry = captureViewModel::onSaveEntry,
                            onClearAttachedImage = captureViewModel::onClearAttachedImage,
                            aiSettingsSection = {
                                AiProvidersSection(
                                    uiState = aiSettingsState,
                                    onSelectPreset = aiSettingsViewModel::onSelectPreset,
                                    onDisplayNameChange = aiSettingsViewModel::onDisplayNameChange,
                                    onEndpointUrlChange = aiSettingsViewModel::onEndpointUrlChange,
                                    onModelNameChange = aiSettingsViewModel::onModelNameChange,
                                    onApiKeyChange = aiSettingsViewModel::onApiKeyChange,
                                    onSupportsImagesChange = aiSettingsViewModel::onSupportsImagesChange,
                                    onAddProvider = aiSettingsViewModel::onAddProvider,
                                    onToggleProvider = aiSettingsViewModel::onToggleProvider,
                                    onDeleteProvider = aiSettingsViewModel::onDeleteProvider,
                                )
                            },
                        )
                    }

                    SnapDestination.SYNC -> {
                        SyncScreen(
                            uiState = syncState,
                            onStartHub = syncViewModel::onStartHub,
                            onStopHub = syncViewModel::onStopHub,
                            onRegenerateToken = syncViewModel::onRegenerateToken,
                            onSimulatePhoneSyncDemo = syncViewModel::onSimulatePhoneSyncDemo,
                            onPairingCodeInput = syncViewModel::onPairingCodeInput,
                            onHostChange = syncViewModel::onHostChange,
                            onPortChange = syncViewModel::onPortChange,
                            onTokenChange = syncViewModel::onTokenChange,
                            onDesktopNameChange = syncViewModel::onDesktopNameChange,
                            onTestConnection = syncViewModel::onTestConnection,
                            onSaveAndSync = syncViewModel::onSaveAndSync,
                            onClearPairing = syncViewModel::onClearPairing,
                            onSelectDiscoveredHub = syncViewModel::onSelectDiscoveredHub,
                        )
                    }

                    SnapDestination.EXPORT -> {
                        ExportScreen(uiState = exportState)
                    }
                }
            }
        }
    }
}

private fun resolveTopBarStatus(
    isHubSupported: Boolean,
    hubState: LanHubState,
    coordinatorState: CoordinatorState,
    isSpokeConnected: Boolean,
    pendingCount: Int,
): SnapSyncStatus =
    if (isHubSupported) {
        if (hubState is LanHubState.Running) SnapSyncStatus.CONNECTED else SnapSyncStatus.DISCONNECTED
    } else {
        when {
            coordinatorState is CoordinatorState.NotPaired -> SnapSyncStatus.LOCAL_ONLY
            coordinatorState is CoordinatorState.Failed || !isSpokeConnected -> SnapSyncStatus.DISCONNECTED
            coordinatorState is CoordinatorState.Syncing || pendingCount > 0 -> SnapSyncStatus.PENDING
            else -> SnapSyncStatus.SYNCED
        }
    }
