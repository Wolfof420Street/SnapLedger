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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.wolf.snapledger.designsystem.component.SnapButton
import com.wolf.snapledger.designsystem.component.SnapButtonVariant
import com.wolf.snapledger.designsystem.component.SnapEmptyState
import com.wolf.snapledger.designsystem.component.SnapMetricTile
import com.wolf.snapledger.designsystem.component.SnapTextField
import com.wolf.snapledger.designsystem.theme.SnapTheme
import com.wolf.snapledger.domain.model.ExpenseCategory
import com.wolf.snapledger.domain.model.LedgerEntry
import com.wolf.snapledger.domain.model.LedgerSummary
import com.wolf.snapledger.domain.repository.InMemoryReceiptImageStore
import com.wolf.snapledger.domain.repository.ReceiptImageStore
import com.wolf.snapledger.domain.util.MoneyFormatter
import com.wolf.snapledger.feature.common.labelResource
import com.wolf.snapledger.feature.ledger.LedgerUiState
import com.wolf.snapledger.resources.Res
import com.wolf.snapledger.resources.action_go_to_capture
import com.wolf.snapledger.resources.action_load_samples
import com.wolf.snapledger.resources.category_all
import com.wolf.snapledger.resources.empty_ledger_description
import com.wolf.snapledger.resources.empty_ledger_title
import com.wolf.snapledger.resources.ledger_search_label
import com.wolf.snapledger.resources.ledger_search_placeholder
import com.wolf.snapledger.resources.metric_billable
import com.wolf.snapledger.resources.metric_pending_sync
import com.wolf.snapledger.resources.metric_total_spent
import org.jetbrains.compose.resources.stringResource

private val SPLIT_PANE_BREAKPOINT = 840.dp

/**
 * Adaptive Ledger screen displaying KPI tiles, search/category filters, entry list, and an
 * inline split-pane or dialog editor.
 */
@Composable
fun LedgerScreen(
    uiState: LedgerUiState,
    onSearchQueryChange: (String) -> Unit,
    onCategorySelected: (ExpenseCategory?) -> Unit,
    onSelectEntry: (LedgerEntry) -> Unit,
    onDismissDetail: () -> Unit,
    onSaveEntryEdits: (String, ExpenseCategory, Boolean, String) -> Unit,
    onDeleteEntry: (String) -> Unit,
    onNavigateToCapture: () -> Unit,
    onLoadSampleEntries: () -> Unit,
    modifier: Modifier = Modifier,
    receiptImageStore: ReceiptImageStore = InMemoryReceiptImageStore(),
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize().padding(SnapTheme.spacing.lg)) {
        val isSplitPane = maxWidth >= SPLIT_PANE_BREAKPOINT
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(SnapTheme.spacing.lg),
        ) {
            Column(
                modifier = Modifier.weight(1f).fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(SnapTheme.spacing.md),
            ) {
                LedgerKpiRow(summary = uiState.summary)
                SpendAnalyticsCard(analytics = uiState.analytics)
                LedgerFilterBar(
                    searchQuery = uiState.searchQuery,
                    selectedCategory = uiState.selectedCategory,
                    onSearchQueryChange = onSearchQueryChange,
                    onCategorySelected = onCategorySelected,
                )
                LedgerBody(
                    entries = uiState.entries,
                    onSelectEntry = onSelectEntry,
                    onNavigateToCapture = onNavigateToCapture,
                    onLoadSampleEntries = onLoadSampleEntries,
                    modifier = Modifier.weight(1f),
                )
            }
            if (isSplitPane && uiState.selectedEntry != null) {
                LedgerDetailPanel(
                    entry = uiState.selectedEntry,
                    onSave = { category, billable, notes ->
                        onSaveEntryEdits(uiState.selectedEntry.id, category, billable, notes)
                    },
                    onDelete = { onDeleteEntry(uiState.selectedEntry.id) },
                    onDismiss = onDismissDetail,
                    modifier = Modifier.weight(0.8f).verticalScroll(rememberScrollState()),
                    receiptImageStore = receiptImageStore,
                )
            }
        }

        if (!isSplitPane && uiState.selectedEntry != null) {
            Dialog(onDismissRequest = onDismissDetail) {
                LedgerDetailPanel(
                    entry = uiState.selectedEntry,
                    onSave = { category, billable, notes ->
                        onSaveEntryEdits(uiState.selectedEntry.id, category, billable, notes)
                    },
                    onDelete = { onDeleteEntry(uiState.selectedEntry.id) },
                    onDismiss = onDismissDetail,
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    receiptImageStore = receiptImageStore,
                )
            }
        }
    }
}

@Composable
private fun LedgerKpiRow(summary: LedgerSummary) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(SnapTheme.spacing.sm),
    ) {
        SnapMetricTile(
            label = stringResource(Res.string.metric_total_spent),
            value = MoneyFormatter.formatCents(summary.totalAmountCents, summary.primaryCurrency),
            modifier = Modifier.weight(1f),
            icon = Icons.Rounded.AccountBalanceWallet,
        )
        SnapMetricTile(
            label = stringResource(Res.string.metric_billable),
            value = MoneyFormatter.formatCents(summary.billableAmountCents, summary.primaryCurrency),
            modifier = Modifier.weight(1f),
            icon = Icons.Rounded.Receipt,
        )
        SnapMetricTile(
            label = stringResource(Res.string.metric_pending_sync),
            value = summary.pendingSyncCount.toString(),
            modifier = Modifier.weight(1f),
            icon = Icons.Rounded.Schedule,
        )
    }
}

@Composable
private fun LedgerFilterBar(
    searchQuery: String,
    selectedCategory: ExpenseCategory?,
    onSearchQueryChange: (String) -> Unit,
    onCategorySelected: (ExpenseCategory?) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(SnapTheme.spacing.sm)) {
        SnapTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            label = stringResource(Res.string.ledger_search_label),
            placeholder = stringResource(Res.string.ledger_search_placeholder),
            modifier = Modifier.fillMaxWidth(),
            leadingIcon = Icons.Rounded.Search,
            showClearButton = true,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(SnapTheme.spacing.xs)) {
            item {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { onCategorySelected(null) },
                    label = { Text(text = stringResource(Res.string.category_all)) },
                )
            }
            items(ExpenseCategory.entries) { category ->
                FilterChip(
                    selected = selectedCategory == category,
                    onClick = { onCategorySelected(category) },
                    label = { Text(text = stringResource(category.labelResource())) },
                )
            }
        }
    }
}

@Composable
private fun LedgerBody(
    entries: List<LedgerEntry>,
    onSelectEntry: (LedgerEntry) -> Unit,
    onNavigateToCapture: () -> Unit,
    onLoadSampleEntries: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (entries.isEmpty()) {
        Column(
            modifier = modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SnapEmptyState(
                icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                title = stringResource(Res.string.empty_ledger_title),
                description = stringResource(Res.string.empty_ledger_description),
                actionLabel = stringResource(Res.string.action_go_to_capture),
                onAction = onNavigateToCapture,
            )
            SnapButton(
                text = stringResource(Res.string.action_load_samples),
                onClick = onLoadSampleEntries,
                variant = SnapButtonVariant.OUTLINED,
            )
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(SnapTheme.spacing.sm),
    ) {
        items(entries, key = { it.id }) { entry ->
            LedgerEntryCard(entry = entry, onClick = { onSelectEntry(entry) })
        }
    }
}
