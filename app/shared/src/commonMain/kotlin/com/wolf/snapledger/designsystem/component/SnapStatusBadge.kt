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
@file:Suppress("MatchingDeclarationName")

package com.wolf.snapledger.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.wolf.snapledger.designsystem.theme.SnapTheme
import com.wolf.snapledger.resources.Res
import com.wolf.snapledger.resources.cd_sync_status_icon
import com.wolf.snapledger.resources.sync_status_connected
import com.wolf.snapledger.resources.sync_status_disconnected
import com.wolf.snapledger.resources.sync_status_local_only
import com.wolf.snapledger.resources.sync_status_pending
import com.wolf.snapledger.resources.sync_status_synced
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Synchronization and connectivity states represented by [SnapStatusBadge].
 */
enum class SnapSyncStatus {
    /** Entry or ledger is synchronized. */
    SYNCED,

    /** Changes are queued for synchronization. */
    PENDING,

    /** Stored only on the local device. */
    LOCAL_ONLY,

    /** Peer or server connection is active. */
    CONNECTED,

    /** Peer or server connection is unavailable. */
    DISCONNECTED,
}

private data class StatusBadgeStyle(
    val labelRes: StringResource,
    val icon: ImageVector,
    val containerColor: Color,
    val contentColor: Color,
)

/**
 * Accessible status pill pairing an icon and text label with semantic status colors.
 *
 * @param status Current [SnapSyncStatus] to display.
 * @param modifier Optional [Modifier] for the badge.
 */
@Composable
fun SnapStatusBadge(
    status: SnapSyncStatus,
    modifier: Modifier = Modifier,
) {
    val style = resolveStatusBadgeStyle(status)
    val label = stringResource(style.labelRes)
    val accessibleDescription = stringResource(Res.string.cd_sync_status_icon, label)

    Surface(
        modifier =
            modifier.semantics(mergeDescendants = true) {
                contentDescription = accessibleDescription
            },
        shape = SnapTheme.shapes.small,
        color = style.containerColor,
        contentColor = style.contentColor,
    ) {
        Row(
            modifier =
                Modifier.padding(
                    horizontal = SnapTheme.spacing.sm,
                    vertical = SnapTheme.spacing.xs,
                ),
            horizontalArrangement = Arrangement.spacedBy(SnapTheme.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = style.icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

@Composable
private fun resolveStatusBadgeStyle(status: SnapSyncStatus): StatusBadgeStyle {
    val statusColors = SnapTheme.statusColors
    return when (status) {
        SnapSyncStatus.SYNCED -> {
            StatusBadgeStyle(
                labelRes = Res.string.sync_status_synced,
                icon = Icons.Rounded.CheckCircle,
                containerColor = statusColors.syncedContainer,
                contentColor = statusColors.onSyncedContainer,
            )
        }

        SnapSyncStatus.PENDING -> {
            StatusBadgeStyle(
                labelRes = Res.string.sync_status_pending,
                icon = Icons.Rounded.Schedule,
                containerColor = statusColors.pendingContainer,
                contentColor = statusColors.onPendingContainer,
            )
        }

        SnapSyncStatus.LOCAL_ONLY -> {
            StatusBadgeStyle(
                labelRes = Res.string.sync_status_local_only,
                icon = Icons.Rounded.PhoneAndroid,
                containerColor = statusColors.localOnlyContainer,
                contentColor = statusColors.onLocalOnlyContainer,
            )
        }

        SnapSyncStatus.CONNECTED -> {
            StatusBadgeStyle(
                labelRes = Res.string.sync_status_connected,
                icon = Icons.Rounded.CloudDone,
                containerColor = statusColors.syncedContainer,
                contentColor = statusColors.onSyncedContainer,
            )
        }

        SnapSyncStatus.DISCONNECTED -> {
            StatusBadgeStyle(
                labelRes = Res.string.sync_status_disconnected,
                icon = Icons.Rounded.CloudOff,
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
            )
        }
    }
}
