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

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AssistChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.wolf.snapledger.designsystem.component.SnapButton
import com.wolf.snapledger.designsystem.component.SnapButtonVariant
import com.wolf.snapledger.designsystem.component.SnapTextField
import com.wolf.snapledger.designsystem.theme.SnapTheme
import com.wolf.snapledger.domain.model.ExpenseCategory
import com.wolf.snapledger.feature.capture.AttachedReceiptImage
import com.wolf.snapledger.feature.capture.CaptureSamples
import com.wolf.snapledger.feature.capture.CaptureUiState
import com.wolf.snapledger.feature.capture.CaptureValidationError
import com.wolf.snapledger.feature.common.rememberDecodedImageBitmap
import com.wolf.snapledger.resources.Res
import com.wolf.snapledger.resources.action_save
import com.wolf.snapledger.resources.capture_amount_label
import com.wolf.snapledger.resources.capture_auto_fill
import com.wolf.snapledger.resources.capture_billable_label
import com.wolf.snapledger.resources.capture_error_blank_merchant
import com.wolf.snapledger.resources.capture_error_invalid_amount
import com.wolf.snapledger.resources.capture_error_save_failed
import com.wolf.snapledger.resources.capture_merchant_label
import com.wolf.snapledger.resources.capture_notes_label
import com.wolf.snapledger.resources.capture_raw_label
import com.wolf.snapledger.resources.capture_raw_placeholder
import com.wolf.snapledger.resources.capture_sample_mobile_money
import com.wolf.snapledger.resources.capture_sample_usd
import com.wolf.snapledger.resources.capture_scan_image
import com.wolf.snapledger.resources.cd_receipt_thumbnail
import com.wolf.snapledger.resources.receipt_attached_label
import com.wolf.snapledger.resources.receipt_remove_attachment
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.compose.rememberFilePickerLauncher
import io.github.vinceglb.filekit.name
import io.github.vinceglb.filekit.readBytes
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * Capture screen allowing raw receipt/SMS text auto-fill, image scanning, or manual entry creation.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CaptureScreen(
    uiState: CaptureUiState,
    onRawTextChange: (String) -> Unit,
    onAutoParse: () -> Unit,
    onExtractImage: (ByteArray, String) -> Unit,
    onCancelExtraction: () -> Unit,
    onLoadSample: (String) -> Unit,
    onMerchantChange: (String) -> Unit,
    onAmountChange: (String) -> Unit,
    onCurrencyChange: (String) -> Unit,
    onCategoryChange: (ExpenseCategory) -> Unit,
    onBillableChange: (Boolean) -> Unit,
    onNotesChange: (String) -> Unit,
    onSaveEntry: () -> Unit,
    modifier: Modifier = Modifier,
    onClearAttachedImage: () -> Unit = {},
    aiSettingsSection: @Composable () -> Unit = {},
) {
    val coroutineScope = rememberCoroutineScope()
    val imagePicker =
        rememberFilePickerLauncher(type = FileKitType.Image) { file ->
            if (file != null) {
                coroutineScope.launch {
                    val bytes = file.readBytes()
                    onExtractImage(bytes, inferImageMimeType(file.name))
                }
            }
        }

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(SnapTheme.spacing.lg),
        verticalArrangement = Arrangement.spacedBy(SnapTheme.spacing.md),
    ) {
        if (uiState.lastSavedEntryId != null) {
            SavedBanner()
        }

        SnapTextField(
            value = uiState.rawText,
            onValueChange = onRawTextChange,
            label = stringResource(Res.string.capture_raw_label),
            placeholder = stringResource(Res.string.capture_raw_placeholder),
            modifier = Modifier.fillMaxWidth(),
            singleLine = false,
            showClearButton = true,
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(SnapTheme.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(SnapTheme.spacing.sm),
        ) {
            SnapButton(
                text = stringResource(Res.string.capture_auto_fill),
                onClick = onAutoParse,
                variant = SnapButtonVariant.TONAL,
                leadingIcon = Icons.Rounded.AutoFixHigh,
                enabled = !uiState.isExtracting,
            )
            SnapButton(
                text = stringResource(Res.string.capture_scan_image),
                onClick = { imagePicker.launch() },
                variant = SnapButtonVariant.TONAL,
                leadingIcon = Icons.Rounded.PhotoCamera,
                enabled = !uiState.isExtracting,
            )
            AssistChip(
                onClick = { onLoadSample(CaptureSamples.MPESA_SAMPLE_SMS) },
                label = { Text(text = stringResource(Res.string.capture_sample_mobile_money)) },
            )
            AssistChip(
                onClick = { onLoadSample(CaptureSamples.USD_RECEIPT_SAMPLE) },
                label = { Text(text = stringResource(Res.string.capture_sample_usd)) },
            )
        }

        CaptureStatusSection(
            uiState = uiState,
            onCancelExtraction = onCancelExtraction,
        )

        uiState.attachedImage?.let { attached ->
            AttachedReceiptPreview(
                attached = attached,
                onRemove = onClearAttachedImage,
            )
        }

        SnapTextField(
            value = uiState.merchant,
            onValueChange = onMerchantChange,
            label = stringResource(Res.string.capture_merchant_label),
            modifier = Modifier.fillMaxWidth(),
            errorMessage =
                if (uiState.validationError == CaptureValidationError.BLANK_MERCHANT) {
                    stringResource(Res.string.capture_error_blank_merchant)
                } else {
                    null
                },
        )

        SnapTextField(
            value = uiState.amountText,
            onValueChange = onAmountChange,
            label = stringResource(Res.string.capture_amount_label),
            modifier = Modifier.fillMaxWidth(),
            errorMessage =
                if (uiState.validationError == CaptureValidationError.INVALID_AMOUNT) {
                    stringResource(Res.string.capture_error_invalid_amount)
                } else {
                    null
                },
        )

        CurrencySelector(
            currencies = uiState.availableCurrencies,
            selected = uiState.currency,
            onSelect = onCurrencyChange,
        )
        CategorySelector(selected = uiState.category, onSelect = onCategoryChange)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(Res.string.capture_billable_label),
                style = MaterialTheme.typography.bodyLarge,
            )
            Switch(checked = uiState.isBillable, onCheckedChange = onBillableChange)
        }

        SnapTextField(
            value = uiState.notes,
            onValueChange = onNotesChange,
            label = stringResource(Res.string.capture_notes_label),
            modifier = Modifier.fillMaxWidth(),
            singleLine = false,
        )

        if (uiState.validationError == CaptureValidationError.SAVE_FAILED) {
            Text(
                text = stringResource(Res.string.capture_error_save_failed),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }

        SnapButton(
            text = stringResource(Res.string.action_save),
            onClick = onSaveEntry,
            modifier = Modifier.fillMaxWidth(),
            isLoading = uiState.isSaving,
            leadingIcon = Icons.Rounded.Save,
        )

        aiSettingsSection()
    }
}

@Composable
private fun AttachedReceiptPreview(
    attached: AttachedReceiptImage,
    onRemove: () -> Unit,
) {
    val bitmap = rememberDecodedImageBitmap(bytes = attached.bytes, cacheKey = attached.fileName)
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(SnapTheme.spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(SnapTheme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = stringResource(Res.string.cd_receipt_thumbnail),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(56.dp).clip(SnapTheme.shapes.small),
                )
            }
            Text(
                text = stringResource(Res.string.receipt_attached_label, attached.fileName),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onRemove) {
                Text(text = stringResource(Res.string.receipt_remove_attachment))
            }
        }
    }
}
