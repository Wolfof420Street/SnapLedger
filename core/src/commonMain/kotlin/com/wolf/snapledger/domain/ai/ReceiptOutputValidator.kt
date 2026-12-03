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
package com.wolf.snapledger.domain.ai

import com.wolf.snapledger.domain.model.ParsedReceipt
import com.wolf.snapledger.domain.sync.SnapJson

/**
 * Validates and sanitizes AI extraction JSON payloads against strict domain bounds.
 */
object ReceiptOutputValidator {
    /** Maximum accepted expense amount in minor units (`100_000_000.00`). */
    const val MAX_AMOUNT_CENTS = 10_000_000_000L

    /** Maximum sanitized merchant string length. */
    const val MAX_MERCHANT_LENGTH = 120

    private const val MISMATCH_CONFIDENCE_CAP = 0.5f
    private val CURRENCY_REGEX = Regex("^[A-Z]{3}$")
    private val FORMULA_PREFIXES = setOf('=', '+', '-', '@')

    /**
     * Parses and validates [rawJsonText] into an [ExtractionResult].
     *
     * Rejects `isReceipt == false` with [ExtractionFailure.NotAReceipt], clamps confidence,
     * sanitizes merchant text, and flags `needsAmountReview = true` for all image inputs or
     * when text cross-check against [offlineFallback] disagrees on `amountCents`.
     */
    fun validate(
        rawJsonText: String,
        sourceLabel: String,
        isImageInput: Boolean,
        offlineFallback: ParsedReceipt? = null,
    ): Result<ExtractionResult> {
        val payload =
            runCatching {
                SnapJson.decodeFromString(AiExtractionPayload.serializer(), rawJsonText)
            }.getOrElse { error ->
                return Result.failure(ExtractionFailure.ValidationFailed(error.message ?: "Invalid JSON"))
            }

        if (!payload.isReceipt) {
            return Result.failure(ExtractionFailure.NotAReceipt(payload.rejectionReason))
        }

        return validateFields(payload, sourceLabel, isImageInput, offlineFallback)
    }

    private fun validateFields(
        payload: AiExtractionPayload,
        sourceLabel: String,
        isImageInput: Boolean,
        offlineFallback: ParsedReceipt?,
    ): Result<ExtractionResult> {
        val amountCents =
            payload.amountCents?.takeIf { it in 1L..MAX_AMOUNT_CENTS }
                ?: return Result.failure(ExtractionFailure.ValidationFailed("Amount out of bounds"))

        val currency =
            payload.currency
                ?.trim()
                ?.uppercase()
                ?.takeIf { CURRENCY_REGEX.matches(it) }
                ?: return Result.failure(ExtractionFailure.ValidationFailed("Invalid currency code"))

        val merchant =
            sanitizeMerchant(payload.merchant)
                ?: return Result.failure(ExtractionFailure.ValidationFailed("Missing merchant"))

        val hasAmountMismatch =
            !isImageInput &&
                offlineFallback?.amountCents != null &&
                offlineFallback.amountCents != amountCents

        val clampedConfidence = payload.confidence.coerceIn(0f, 1f)
        val finalConfidence =
            if (hasAmountMismatch) {
                minOf(clampedConfidence, MISMATCH_CONFIDENCE_CAP)
            } else {
                clampedConfidence
            }

        return Result.success(
            ExtractionResult(
                parsedReceipt =
                    ParsedReceipt(
                        merchant = merchant,
                        amountCents = amountCents,
                        currency = currency,
                        rawDateText = payload.rawDateText?.trim()?.takeIf { it.isNotEmpty() },
                        confidence = finalConfidence,
                    ),
                category = payload.category,
                sourceLabel = sourceLabel,
                needsAmountReview = isImageInput || hasAmountMismatch,
            ),
        )
    }

    private fun sanitizeMerchant(raw: String?): String? {
        if (raw == null) return null
        val noControls = raw.filter { !it.isISOControl() }.trim()
        val noFormula = noControls.dropWhile { it in FORMULA_PREFIXES }.trim()
        return noFormula.take(MAX_MERCHANT_LENGTH).takeIf { it.isNotBlank() }
    }
}
