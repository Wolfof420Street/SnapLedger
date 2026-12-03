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

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wolf.snapledger.data.sync.LanHubGateway
import com.wolf.snapledger.data.sync.SyncCoordinator
import com.wolf.snapledger.domain.ai.ExtractionResult
import com.wolf.snapledger.domain.ai.ReceiptExtractor
import com.wolf.snapledger.domain.ai.ReceiptInput
import com.wolf.snapledger.domain.model.ExpenseCategory
import com.wolf.snapledger.domain.model.LedgerEntry
import com.wolf.snapledger.domain.model.SyncStatus
import com.wolf.snapledger.domain.repository.LedgerRepository
import com.wolf.snapledger.domain.util.IdGenerator
import com.wolf.snapledger.domain.util.MoneyFormatter
import com.wolf.snapledger.domain.util.MoneyParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Clock

/**
 * ViewModel for parsing receipt/SMS text or images and saving new [LedgerEntry] records.
 *
 * New captures assign `transactionDateEpochMs = clock.now().toEpochMilliseconds()` (no date picker).
 */
class CaptureViewModel(
    private val repository: LedgerRepository,
    private val receiptExtractor: ReceiptExtractor,
    private val lanHubGateway: LanHubGateway,
    private val syncCoordinator: SyncCoordinator,
    private val idGenerator: IdGenerator,
    private val clock: Clock,
) : ViewModel() {
    private val _uiState = MutableStateFlow(CaptureUiState())
    private var extractionJob: Job? = null

    /** Observable UI state for the Capture screen. */
    val uiState: StateFlow<CaptureUiState> = _uiState.asStateFlow()

    /** Updates the raw OCR/SMS text input. */
    fun onRawTextChange(text: String) {
        _uiState.update { it.copy(rawText = text, validationError = null, extractionError = null) }
    }

    /** Extracts structured fields from `rawText` via [ReceiptExtractor]. */
    fun onAutoParseRawText() {
        startExtraction(ReceiptInput.Text(_uiState.value.rawText))
    }

    /** Extracts structured fields from a selected receipt image via [ReceiptExtractor]. */
    fun onExtractImage(
        bytes: ByteArray,
        claimedMimeType: String,
    ) {
        startExtraction(ReceiptInput.Image(bytes = bytes, claimedMimeType = claimedMimeType))
    }

    /** Cancels any in-flight extraction request. */
    fun onCancelExtraction() {
        extractionJob?.cancel()
        extractionJob = null
        _uiState.update { it.copy(isExtracting = false) }
    }

    /** Loads a synthetic [sample] into `rawText` and auto-parses it immediately. */
    fun onLoadSample(sample: String) {
        _uiState.update { it.copy(rawText = sample, validationError = null, extractionError = null) }
        onAutoParseRawText()
    }

    /** Updates the merchant name field. */
    fun onMerchantChange(merchant: String) {
        _uiState.update { it.copy(merchant = merchant, validationError = null) }
    }

    /** Updates the editable amount text field. */
    fun onAmountChange(amountText: String) {
        _uiState.update {
            it.copy(
                amountText = amountText,
                validationError = null,
                needsAmountReview = false,
            )
        }
    }

    /** Updates the selected ISO currency code. */
    fun onCurrencyChange(currency: String) {
        _uiState.update { it.copy(currency = currency) }
    }

    /** Updates the selected [ExpenseCategory]. */
    fun onCategoryChange(category: ExpenseCategory) {
        _uiState.update { it.copy(category = category) }
    }

    /** Updates the billable flag. */
    fun onBillableChange(isBillable: Boolean) {
        _uiState.update { it.copy(isBillable = isBillable) }
    }

    /** Updates the optional notes field. */
    fun onNotesChange(notes: String) {
        _uiState.update { it.copy(notes = notes) }
    }

    /** Validates and persists the captured entry, then clears the form on success. */
    fun onSaveEntry() {
        val current = _uiState.value
        val merchant = current.merchant.trim()
        if (merchant.isEmpty()) {
            _uiState.update { it.copy(validationError = CaptureValidationError.BLANK_MERCHANT) }
            return
        }
        val amountCents = MoneyParser.parseToCents(current.amountText)
        if (amountCents == null) {
            _uiState.update { it.copy(validationError = CaptureValidationError.INVALID_AMOUNT) }
            return
        }

        val now = clock.now().toEpochMilliseconds()
        val entry =
            LedgerEntry(
                id = idGenerator.generate(),
                merchant = merchant,
                amountCents = amountCents,
                currency = current.currency,
                category = current.category,
                transactionDateEpochMs = now,
                notes = current.notes.trim(),
                isBillable = current.isBillable,
                syncStatus = if (lanHubGateway.isHubSupported) SyncStatus.SYNCED else SyncStatus.PENDING_SYNC,
                updatedAtEpochMs = now,
            )

        _uiState.update { it.copy(isSaving = true, validationError = null) }
        viewModelScope.launch {
            val result = repository.upsertEntry(entry)
            if (result.isSuccess) {
                if (lanHubGateway.isHubSupported) {
                    lanHubGateway.notifyEntriesChanged()
                } else {
                    syncCoordinator.requestSync()
                }
                _uiState.value = CaptureUiState(lastSavedEntryId = entry.id)
            } else {
                _uiState.update { it.copy(isSaving = false, validationError = CaptureValidationError.SAVE_FAILED) }
            }
        }
    }

    private fun startExtraction(input: ReceiptInput) {
        extractionJob?.cancel()
        _uiState.update { it.copy(isExtracting = true, extractionError = null, validationError = null) }
        extractionJob =
            viewModelScope.launch {
                try {
                    receiptExtractor
                        .extract(input)
                        .onSuccess(::applyExtractionResult)
                        .onFailure { error ->
                            if (error is CancellationException) throw error
                            _uiState.update {
                                it.copy(
                                    isExtracting = false,
                                    extractionError = mapExtractionError(error),
                                )
                            }
                        }
                } catch (e: CancellationException) {
                    _uiState.update { it.copy(isExtracting = false) }
                    throw e
                }
            }
    }

    private fun applyExtractionResult(result: ExtractionResult) {
        val parsed = result.parsedReceipt
        _uiState.update { state ->
            val extractedCurrency = parsed.currency
            val nextCurrency = extractedCurrency ?: state.currency
            val nextCurrencies =
                if (extractedCurrency != null && extractedCurrency !in state.availableCurrencies) {
                    state.availableCurrencies + extractedCurrency
                } else {
                    state.availableCurrencies
                }
            state.copy(
                merchant = parsed.merchant ?: state.merchant,
                amountText = parsed.amountCents?.let(MoneyFormatter::formatAmountInput) ?: state.amountText,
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
    }
}
