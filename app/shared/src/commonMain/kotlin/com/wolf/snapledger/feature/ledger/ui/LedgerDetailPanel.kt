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

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.wolf.snapledger.designsystem.component.SnapButton
import com.wolf.snapledger.designsystem.component.SnapButtonVariant
import com.wolf.snapledger.designsystem.component.SnapCard
import com.wolf.snapledger.designsystem.component.SnapTextField
import com.wolf.snapledger.designsystem.theme.SnapTheme
import com.wolf.snapledger.domain.model.ExpenseCategory
import com.wolf.snapledger.domain.model.LedgerEntry
import com.wolf.snapledger.domain.repository.InMemoryReceiptImageStore
import com.wolf.snapledger.domain.repository.ReceiptImageStore
import com.wolf.snapledger.domain.util.DateFormatter
import com.wolf.snapledger.domain.util.MoneyFormatter
import com.wolf.snapledger.feature.common.ReceiptThumbnailState
import com.wolf.snapledger.feature.common.labelResource
import com.wolf.snapledger.feature.common.rememberStoredReceiptThumbnail
import com.wolf.snapledger.resources.Res
import com.wolf.snapledger.resources.action_cancel
import com.wolf.snapledger.resources.action_delete
import com.wolf.snapledger.resources.action_save
import com.wolf.snapledger.resources.capture_billable_label
import com.wolf.snapledger.resources.cd_clear_input
import com.wolf.snapledger.resources.cd_receipt_thumbnail
import com.wolf.snapledger.resources.ledger_delete_confirm_body
import com.wolf.snapledger.resources.ledger_delete_confirm_title
import com.wolf.snapledger.resources.ledger_detail_title
import com.wolf.snapledger.resources.ledger_notes_label
import com.wolf.snapledger.resources.receipt_missing_fallback
import com.wolf.snapledger.resources.receipt_preview_title
import org.jetbrains.compose.resources.stringResource

private val DETAIL_THUMBNAIL_MAX_HEIGHT = 180.dp

/**
 * Detail and edit card for inspecting a selected [LedgerEntry], modifying category/billable/notes,
 * or confirming a soft delete.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LedgerDetailPanel(
    entry: LedgerEntry,
    onSave: (ExpenseCategory, Boolean, String) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    receiptImageStore: ReceiptImageStore = InMemoryReceiptImageStore(),
) {
    var category by remember(entry.id) { mutableStateOf(entry.category) }
    var isBillable by remember(entry.id) { mutableStateOf(entry.isBillable) }
    var notes by remember(entry.id) { mutableStateOf(entry.notes) }
    var showDeleteConfirm by remember(entry.id) { mutableStateOf(false) }

    SnapCard(modifier = modifier) {
        DetailHeader(onDismiss = onDismiss)
        Text(
            text = entry.merchant,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = MoneyFormatter.formatCents(entry.amountCents, entry.currency),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = DateFormatter.formatEpochDate(entry.transactionDateEpochMs),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = SnapTheme.spacing.md),
        )

        entry.receiptFileName?.let { fileName ->
            DetailReceiptPreview(fileName = fileName, receiptImageStore = receiptImageStore)
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(SnapTheme.spacing.xs),
            verticalArrangement = Arrangement.spacedBy(SnapTheme.spacing.xs),
        ) {
            ExpenseCategory.entries.forEach { option ->
                FilterChip(
                    selected = category == option,
                    onClick = { category = option },
                    label = { Text(text = stringResource(option.labelResource())) },
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = SnapTheme.spacing.sm),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(Res.string.capture_billable_label),
                style = MaterialTheme.typography.bodyLarge,
            )
            Switch(checked = isBillable, onCheckedChange = { isBillable = it })
        }

        SnapTextField(
            value = notes,
            onValueChange = { notes = it },
            label = stringResource(Res.string.ledger_notes_label),
            modifier = Modifier.fillMaxWidth().padding(bottom = SnapTheme.spacing.md),
            singleLine = false,
            showClearButton = true,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(SnapTheme.spacing.sm),
        ) {
            SnapButton(
                text = stringResource(Res.string.action_save),
                onClick = { onSave(category, isBillable, notes) },
                modifier = Modifier.weight(1f),
                leadingIcon = Icons.Rounded.Save,
            )
            SnapButton(
                text = stringResource(Res.string.action_delete),
                onClick = { showDeleteConfirm = true },
                variant = SnapButtonVariant.OUTLINED,
                leadingIcon = Icons.Rounded.Delete,
            )
        }
    }

    if (showDeleteConfirm) {
        DeleteConfirmationDialog(
            onConfirm = {
                showDeleteConfirm = false
                onDelete()
            },
            onDismiss = { showDeleteConfirm = false },
        )
    }
}

@Composable
private fun DetailReceiptPreview(
    fileName: String,
    receiptImageStore: ReceiptImageStore,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(bottom = SnapTheme.spacing.md),
        verticalArrangement = Arrangement.spacedBy(SnapTheme.spacing.xs),
    ) {
        Text(
            text = stringResource(Res.string.receipt_preview_title),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        when (val state = rememberStoredReceiptThumbnail(fileName, receiptImageStore)) {
            ReceiptThumbnailState.Loading -> {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            is ReceiptThumbnailState.Available -> {
                Image(
                    bitmap = state.bitmap,
                    contentDescription = stringResource(Res.string.cd_receipt_thumbnail),
                    contentScale = ContentScale.Crop,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = DETAIL_THUMBNAIL_MAX_HEIGHT)
                            .clip(SnapTheme.shapes.small),
                )
            }

            ReceiptThumbnailState.Missing -> {
                Surface(
                    shape = SnapTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(Res.string.receipt_missing_fallback),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(SnapTheme.spacing.sm),
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailHeader(onDismiss: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(Res.string.ledger_detail_title),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        IconButton(onClick = onDismiss) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(Res.string.cd_clear_input),
            )
        }
    }
}

@Composable
private fun DeleteConfirmationDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(Res.string.ledger_delete_confirm_title)) },
        text = { Text(text = stringResource(Res.string.ledger_delete_confirm_body)) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = stringResource(Res.string.action_delete),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(Res.string.action_cancel))
            }
        },
    )
}
