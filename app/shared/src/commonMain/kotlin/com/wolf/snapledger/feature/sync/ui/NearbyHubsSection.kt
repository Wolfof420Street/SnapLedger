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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.AssistChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.wolf.snapledger.data.sync.DiscoveredLanHub
import com.wolf.snapledger.designsystem.theme.SnapTheme
import com.wolf.snapledger.resources.Res
import com.wolf.snapledger.resources.sync_nearby_hub_chip_format
import com.wolf.snapledger.resources.sync_nearby_hubs_label
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun NearbyHubsSection(
    discoveredHubs: List<DiscoveredLanHub>,
    onSelectDiscoveredHub: (DiscoveredLanHub) -> Unit,
) {
    if (discoveredHubs.isEmpty()) return
    Text(
        text = stringResource(Res.string.sync_nearby_hubs_label),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(SnapTheme.spacing.xs),
        verticalArrangement = Arrangement.spacedBy(SnapTheme.spacing.xs),
    ) {
        discoveredHubs.forEach { hub ->
            AssistChip(
                onClick = { onSelectDiscoveredHub(hub) },
                label = {
                    Text(
                        text =
                            stringResource(
                                Res.string.sync_nearby_hub_chip_format,
                                hub.desktopName,
                                hub.hostIp,
                                hub.port,
                            ),
                    )
                },
            )
        }
    }
}
