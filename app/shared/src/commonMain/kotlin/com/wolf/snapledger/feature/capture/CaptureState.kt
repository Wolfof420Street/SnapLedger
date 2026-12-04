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
package com.wolf.snapledger.feature.capture

import com.wolf.snapledger.domain.ai.ExtractionFailure
import com.wolf.snapledger.domain.ai.ExtractionResult
import com.wolf.snapledger.domain.model.ExpenseCategory
import com.wolf.snapledger.domain.model.LedgerEntry
import com.wolf.snapledger.domain.model.SyncStatus
import com.wolf.snapledger.domain.util.MoneyFormatter

/**
 * Validation and save errors for the Capture screen.
 */
enum class CaptureValidationError {
    /** Merchant field is blank. */
    BLANK_MERCHANT,

    /** Amount text could not be parsed into a positive minor-unit value. */
    INVALID_AMOUNT,

    /** Local persistence failed. */
    SAVE_FAILED,
}

/**
 * In-memory image attachment staged on the Capture screen prior to saving.
 *
 * @property bytes Validated encoded image bytes.
 * @property fileName Target validated filename under [ReceiptImageStore].
 */
class AttachedReceiptImage(
    val bytes: ByteArray,
    val fileName: String,
)

/**
 * Localized UI error categories mapped from [ExtractionFailure].
 */
enum class ExtractionUiError {
    /** Input was empty, oversized, or an unsupported image format. */
    INVALID_INPUT,

    /** Content was rejected as not a receipt or payment confirmation. */
    NOT_A_RECEIPT,

    /** Extraction provider is rate-limited or in cooldown. */
    RATE_LIMITED,

    /** No extraction provider succeeded or the extraction deadline elapsed. */
    PROVIDER_UNAVAILABLE,

    /** Configured provider rejected the API key. */
    INVALID_API_KEY,

    /** Provider response failed structured output validation. */
    VALIDATION_FAILED,
}

/**
 * UI state for capturing and parsing a new expense entry.
 *
 * @property rawText Raw OCR or SMS text pasted by the user.
 * @property merchant Editable merchant or payee name.
 * @property amountText Editable decimal amount text.
 * @property currency Selected ISO-4217 currency code.
 * @property availableCurrencies Selectable ISO-4217 currency codes for the currency chips.
 * @property category Selected [ExpenseCategory].
 * @property isBillable Whether the expense is billable.
 * @property notes Optional freeform notes.
 * @property parsedConfidence Confidence score from the last auto-parse, if run.
 * @property isExtracting Whether an extraction request is currently in progress.
 * @property attachedImage Receipt image staged for local persistence on save, if any.
 * @property extractionSourceLabel Source label for the most recent extraction result.
 * @property needsAmountReview Whether the extracted amount requires user confirmation.
 * @property extractionError Localized extraction error to display, if any.
 * @property validationError Validation or persistence error to display, if any.
 * @property isSaving Whether a save operation is currently in progress.
 * @property lastSavedEntryId Identifier of the most recently saved entry.
 */
data class CaptureUiState(
    val rawText: String = "",
    val merchant: String = "",
    val amountText: String = "",
    val currency: String = "KES",
    val availableCurrencies: List<String> = DEFAULT_CURRENCIES,
    val category: ExpenseCategory = ExpenseCategory.OTHER,
    val isBillable: Boolean = false,
    val notes: String = "",
    val parsedConfidence: Float? = null,
    val isExtracting: Boolean = false,
    val attachedImage: AttachedReceiptImage? = null,
    val extractionSourceLabel: String? = null,
    val needsAmountReview: Boolean = false,
    val extractionError: ExtractionUiError? = null,
    val validationError: CaptureValidationError? = null,
    val isSaving: Boolean = false,
    val lastSavedEntryId: String? = null,
) {
    /** Default currency choices shown in the Capture form. */
    companion object {
        /** Default currency options shown before dynamic extraction adds extra codes. */
        val DEFAULT_CURRENCIES: List<String> = listOf("KES", "USD", "EUR", "GBP")
    }
}

internal fun mapExtractionError(error: Throwable): ExtractionUiError =
    when (error) {
        is ExtractionFailure.InvalidInput -> ExtractionUiError.INVALID_INPUT
        is ExtractionFailure.NotAReceipt -> ExtractionUiError.NOT_A_RECEIPT
        is ExtractionFailure.RateLimited -> ExtractionUiError.RATE_LIMITED
        is ExtractionFailure.InvalidApiKey -> ExtractionUiError.INVALID_API_KEY
        is ExtractionFailure.ValidationFailed -> ExtractionUiError.VALIDATION_FAILED
        is ExtractionFailure.ProviderUnavailable -> ExtractionUiError.PROVIDER_UNAVAILABLE
        else -> ExtractionUiError.PROVIDER_UNAVAILABLE
    }

internal fun CaptureUiState.toNewLedgerEntry(
    id: String,
    merchant: String,
    amountCents: Long,
    isHubSupported: Boolean,
    nowEpochMs: Long,
): LedgerEntry =
    LedgerEntry(
        id = id,
        merchant = merchant,
        amountCents = amountCents,
        currency = currency,
        category = category,
        transactionDateEpochMs = nowEpochMs,
        notes = notes.trim(),
        isBillable = isBillable,
        receiptFileName = attachedImage?.fileName,
        syncStatus = if (isHubSupported) SyncStatus.SYNCED else SyncStatus.PENDING_SYNC,
        updatedAtEpochMs = nowEpochMs,
    )

internal fun CaptureUiState.withExtractionResult(result: ExtractionResult): CaptureUiState {
    val parsed = result.parsedReceipt
    val extractedCurrency = parsed.currency
    val nextCurrency = extractedCurrency ?: currency
    val nextCurrencies =
        if (extractedCurrency != null && extractedCurrency !in availableCurrencies) {
            availableCurrencies + extractedCurrency
        } else {
            availableCurrencies
        }
    return copy(
        merchant = parsed.merchant ?: merchant,
        amountText = parsed.amountCents?.let(MoneyFormatter::formatAmountInput) ?: amountText,
        currency = nextCurrency,
        availableCurrencies = nextCurrencies,
        category = result.category,
        parsedConfidence = parsed.confidence,
        isExtracting = false,
        extractionSourceLabel = result.sourceLabel,
        needsAmountReview = result.needsAmountReview,
        extractionError = null,
        validationError = null,
    )
}
