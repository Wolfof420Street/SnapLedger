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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import com.wolf.snapledger.data.sync.LanHubState
import com.wolf.snapledger.designsystem.component.SnapButton
import com.wolf.snapledger.designsystem.component.SnapButtonVariant
import com.wolf.snapledger.designsystem.component.SnapCard
import com.wolf.snapledger.designsystem.component.SnapStatusBadge
import com.wolf.snapledger.designsystem.component.SnapSyncStatus
import com.wolf.snapledger.designsystem.theme.SnapTheme
import com.wolf.snapledger.domain.sync.PairingCode
import com.wolf.snapledger.feature.common.textClipEntry
import com.wolf.snapledger.resources.Res
import com.wolf.snapledger.resources.sync_hub_code_copied
import com.wolf.snapledger.resources.sync_hub_copy_code
import com.wolf.snapledger.resources.sync_hub_demo_success
import com.wolf.snapledger.resources.sync_hub_ip_port
import com.wolf.snapledger.resources.sync_hub_regenerate
import com.wolf.snapledger.resources.sync_hub_simulate_demo
import com.wolf.snapledger.resources.sync_hub_start
import com.wolf.snapledger.resources.sync_hub_stop
import com.wolf.snapledger.resources.sync_hub_title
import com.wolf.snapledger.resources.sync_hub_token_label
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * Desktop-only LAN Hub control card displaying connection status, address, token,
 * pairing-code copy button, and the P2 single-machine demo sync trigger.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SyncHubCard(
    hubState: LanHubState,
    isDemoSimulating: Boolean,
    demoSyncSucceeded: Boolean,
    onStartHub: () -> Unit,
    onStopHub: () -> Unit,
    onRegenerateToken: () -> Unit,
    onSimulatePhoneSyncDemo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var copied by remember { mutableStateOf(false) }

    SnapCard(modifier = modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(SnapTheme.spacing.sm)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(Res.string.sync_hub_title),
                    style = MaterialTheme.typography.titleLarge,
                )
                SnapStatusBadge(
                    status =
                        if (hubState is LanHubState.Running) {
                            SnapSyncStatus.CONNECTED
                        } else {
                            SnapSyncStatus.DISCONNECTED
                        },
                )
            }

            when (hubState) {
                is LanHubState.Running -> {
                    val payload = hubState.payload
                    Text(
                        text = stringResource(Res.string.sync_hub_ip_port, payload.hostIp, payload.port),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(
                        text = stringResource(Res.string.sync_hub_token_label, payload.sessionToken),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(SnapTheme.spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(SnapTheme.spacing.sm),
                    ) {
                        SnapButton(
                            text = stringResource(Res.string.sync_hub_stop),
                            onClick = onStopHub,
                            variant = SnapButtonVariant.OUTLINED,
                            leadingIcon = Icons.Rounded.Stop,
                        )
                        SnapButton(
                            text = stringResource(Res.string.sync_hub_regenerate),
                            onClick = onRegenerateToken,
                            variant = SnapButtonVariant.TONAL,
                            leadingIcon = Icons.Rounded.Refresh,
                        )
                        SnapButton(
                            text = stringResource(Res.string.sync_hub_copy_code),
                            onClick = {
                                val code = PairingCode.encode(payload)
                                scope.launch {
                                    clipboard.setClipEntry(textClipEntry(code))
                                    copied = true
                                }
                            },
                            variant = SnapButtonVariant.TONAL,
                            leadingIcon = Icons.Rounded.ContentCopy,
                        )
                        SnapButton(
                            text = stringResource(Res.string.sync_hub_simulate_demo),
                            onClick = onSimulatePhoneSyncDemo,
                            variant = SnapButtonVariant.PRIMARY,
                            isLoading = isDemoSimulating,
                            leadingIcon = Icons.Rounded.Sync,
                        )
                    }
                    if (copied) {
                        Text(
                            text = stringResource(Res.string.sync_hub_code_copied),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    if (demoSyncSucceeded) {
                        Surface(
                            shape = SnapTheme.shapes.small,
                            color = SnapTheme.statusColors.syncedContainer,
                            contentColor = SnapTheme.statusColors.onSyncedContainer,
                        ) {
                            Text(
                                text = stringResource(Res.string.sync_hub_demo_success),
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(SnapTheme.spacing.sm),
                            )
                        }
                    }
                }

                LanHubState.Stopped -> {
                    SnapButton(
                        text = stringResource(Res.string.sync_hub_start),
                        onClick = onStartHub,
                        leadingIcon = Icons.Rounded.PlayArrow,
                    )
                }

                is LanHubState.Failed -> {
                    Text(
                        text = hubState.reason,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                    SnapButton(
                        text = stringResource(Res.string.sync_hub_start),
                        onClick = onStartHub,
                        leadingIcon = Icons.Rounded.PlayArrow,
                    )
                }
            }
        }
    }
}
