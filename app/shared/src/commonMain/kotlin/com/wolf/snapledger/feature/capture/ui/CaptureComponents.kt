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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.wolf.snapledger.designsystem.component.SnapButton
import com.wolf.snapledger.designsystem.component.SnapButtonVariant
import com.wolf.snapledger.designsystem.theme.SnapTheme
import com.wolf.snapledger.domain.model.ExpenseCategory
import com.wolf.snapledger.feature.capture.CaptureUiState
import com.wolf.snapledger.feature.capture.ExtractionUiError
import com.wolf.snapledger.feature.common.labelResource
import com.wolf.snapledger.resources.Res
import com.wolf.snapledger.resources.action_cancel
import com.wolf.snapledger.resources.capture_amount_review_banner
import com.wolf.snapledger.resources.capture_confidence_format
import com.wolf.snapledger.resources.capture_currency_label
import com.wolf.snapledger.resources.capture_extracting
import com.wolf.snapledger.resources.capture_saved_banner
import com.wolf.snapledger.resources.capture_source_format
import com.wolf.snapledger.resources.extraction_error_invalid_api_key
import com.wolf.snapledger.resources.extraction_error_invalid_input
import com.wolf.snapledger.resources.extraction_error_not_a_receipt
import com.wolf.snapledger.resources.extraction_error_provider_unavailable
import com.wolf.snapledger.resources.extraction_error_rate_limited
import com.wolf.snapledger.resources.extraction_error_validation_failed
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private const val PERCENT_SCALE = 100f

@Composable
internal fun SavedBanner() {
    Surface(
        shape = SnapTheme.shapes.small,
        color = SnapTheme.statusColors.syncedContainer,
        contentColor = SnapTheme.statusColors.onSyncedContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = stringResource(Res.string.capture_saved_banner),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(SnapTheme.spacing.md),
        )
    }
}

@Composable
internal fun CaptureStatusSection(
    uiState: CaptureUiState,
    onCancelExtraction: () -> Unit,
) {
    if (uiState.isExtracting) {
        ExtractionProgressBanner(onCancel = onCancelExtraction)
    }

    uiState.extractionError?.let { error ->
        Text(
            text = stringResource(error.toStringRes()),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
        )
    }

    if (uiState.parsedConfidence != null || uiState.extractionSourceLabel != null) {
        ExtractionMetaRow(
            confidence = uiState.parsedConfidence,
            sourceLabel = uiState.extractionSourceLabel,
        )
    }

    if (uiState.needsAmountReview) {
        AmountReviewBanner()
    }
}

@Composable
internal fun ExtractionProgressBanner(onCancel: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(SnapTheme.spacing.xs)) {
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(Res.string.capture_extracting),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SnapButton(
                text = stringResource(Res.string.action_cancel),
                onClick = onCancel,
                variant = SnapButtonVariant.OUTLINED,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ExtractionMetaRow(
    confidence: Float?,
    sourceLabel: String?,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(SnapTheme.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(SnapTheme.spacing.xs),
    ) {
        sourceLabel?.let { source ->
            Surface(
                shape = SnapTheme.shapes.small,
                color = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            ) {
                Text(
                    text = stringResource(Res.string.capture_source_format, source),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = SnapTheme.spacing.md, vertical = SnapTheme.spacing.xs),
                )
            }
        }
        confidence?.let { value ->
            val percent = (value * PERCENT_SCALE).roundToInt()
            Surface(
                shape = SnapTheme.shapes.small,
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ) {
                Text(
                    text = stringResource(Res.string.capture_confidence_format, percent),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = SnapTheme.spacing.md, vertical = SnapTheme.spacing.xs),
                )
            }
        }
    }
}

@Composable
internal fun AmountReviewBanner() {
    Surface(
        shape = SnapTheme.shapes.small,
        color = SnapTheme.statusColors.pendingContainer,
        contentColor = SnapTheme.statusColors.onPendingContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(SnapTheme.spacing.md),
            horizontalArrangement = Arrangement.spacedBy(SnapTheme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Warning,
                contentDescription = null,
            )
            Text(
                text = stringResource(Res.string.capture_amount_review_banner),
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CurrencySelector(
    currencies: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(SnapTheme.spacing.xs)) {
        Text(
            text = stringResource(Res.string.capture_currency_label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(SnapTheme.spacing.xs)) {
            currencies.forEach { code ->
                FilterChip(
                    selected = selected == code,
                    onClick = { onSelect(code) },
                    label = { Text(text = code) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CategorySelector(
    selected: ExpenseCategory,
    onSelect: (ExpenseCategory) -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(SnapTheme.spacing.xs),
        verticalArrangement = Arrangement.spacedBy(SnapTheme.spacing.xs),
    ) {
        ExpenseCategory.entries.forEach { category ->
            FilterChip(
                selected = selected == category,
                onClick = { onSelect(category) },
                label = { Text(text = stringResource(category.labelResource())) },
            )
        }
    }
}

internal fun inferImageMimeType(fileName: String): String =
    when (fileName.substringAfterLast('.', "").lowercase()) {
        "png" -> "image/png"
        "webp" -> "image/webp"
        else -> "image/jpeg"
    }

internal fun ExtractionUiError.toStringRes(): StringResource =
    when (this) {
        ExtractionUiError.INVALID_INPUT -> Res.string.extraction_error_invalid_input
        ExtractionUiError.NOT_A_RECEIPT -> Res.string.extraction_error_not_a_receipt
        ExtractionUiError.RATE_LIMITED -> Res.string.extraction_error_rate_limited
        ExtractionUiError.PROVIDER_UNAVAILABLE -> Res.string.extraction_error_provider_unavailable
        ExtractionUiError.INVALID_API_KEY -> Res.string.extraction_error_invalid_api_key
        ExtractionUiError.VALIDATION_FAILED -> Res.string.extraction_error_validation_failed
    }
