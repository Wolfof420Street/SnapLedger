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
package com.wolf.snapledger.feature.ledger.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wolf.snapledger.designsystem.component.SnapCard
import com.wolf.snapledger.designsystem.component.SnapStatusBadge
import com.wolf.snapledger.designsystem.component.SnapSyncStatus
import com.wolf.snapledger.designsystem.theme.SnapTheme
import com.wolf.snapledger.domain.model.ExpenseCategory
import com.wolf.snapledger.domain.model.LedgerEntry
import com.wolf.snapledger.domain.model.SyncStatus
import com.wolf.snapledger.domain.util.DateFormatter
import com.wolf.snapledger.domain.util.MoneyFormatter
import com.wolf.snapledger.feature.common.labelResource
import com.wolf.snapledger.resources.Res
import com.wolf.snapledger.resources.cd_billable_icon
import com.wolf.snapledger.resources.ledger_billable_badge
import org.jetbrains.compose.resources.stringResource

/**
 * Interactive ledger row card displaying merchant, local date, formatted amount, category,
 * sync status pill, and optional billable indicator.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LedgerEntryCard(
    entry: LedgerEntry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SnapCard(
        modifier = modifier.fillMaxWidth(),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.merchant,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = DateFormatter.formatEpochDate(entry.transactionDateEpochMs),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = MoneyFormatter.formatCents(entry.amountCents, entry.currency),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Spacer(modifier = Modifier.height(SnapTheme.spacing.sm))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(SnapTheme.spacing.xs),
            verticalArrangement = Arrangement.spacedBy(SnapTheme.spacing.xs),
        ) {
            CategoryPill(category = entry.category)
            SnapStatusBadge(status = entry.syncStatus.toBadgeStatus())
            if (entry.isBillable) {
                BillablePill()
            }
        }
    }
}

@Composable
private fun CategoryPill(category: ExpenseCategory) {
    Surface(
        shape = SnapTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Text(
            text = stringResource(category.labelResource()),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = SnapTheme.spacing.sm, vertical = SnapTheme.spacing.xs),
        )
    }
}

@Composable
private fun BillablePill() {
    Surface(
        shape = SnapTheme.shapes.small,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = SnapTheme.spacing.sm, vertical = SnapTheme.spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(SnapTheme.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Verified,
                contentDescription = stringResource(Res.string.cd_billable_icon),
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = stringResource(Res.string.ledger_billable_badge),
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

private fun SyncStatus.toBadgeStatus(): SnapSyncStatus =
    when (this) {
        SyncStatus.LOCAL_ONLY -> SnapSyncStatus.LOCAL_ONLY
        SyncStatus.PENDING_SYNC -> SnapSyncStatus.PENDING
        SyncStatus.SYNCED -> SnapSyncStatus.SYNCED
    }
