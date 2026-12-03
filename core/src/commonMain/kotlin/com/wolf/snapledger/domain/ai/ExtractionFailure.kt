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

/**
 * Typed failures produced by [ReceiptExtractor] and guardrails for localized UI reporting.
 */
sealed class ExtractionFailure(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause) {
    /**
     * Input failed size, emptiness, or magic-byte MIME checks.
     *
     * @property reason Diagnostic reason for the invalid input.
     */
    class InvalidInput(
        val reason: String,
    ) : ExtractionFailure(reason)

    /**
     * Provider determined the content is not a receipt or payment confirmation.
     *
     * @property reason Optional model-provided rejection explanation.
     */
    class NotAReceipt(
        val reason: String? = null,
    ) : ExtractionFailure(reason ?: "Not a receipt")

    /**
     * Provider returned HTTP 429 or is temporarily in cooldown.
     *
     * @property retryAfterSeconds Optional cooldown duration in seconds.
     */
    class RateLimited(
        val retryAfterSeconds: Long? = null,
    ) : ExtractionFailure("Rate limited")

    /**
     * No suitable provider was available or overall extraction deadline elapsed.
     */
    class ProviderUnavailable(
        message: String = "No receipt extraction provider available",
        cause: Throwable? = null,
    ) : ExtractionFailure(message, cause)

    /**
     * Provider rejected the configured API key (HTTP 401/403).
     *
     * @property providerName Display name of the rejecting provider.
     */
    class InvalidApiKey(
        val providerName: String,
    ) : ExtractionFailure("Invalid API key for $providerName")

    /**
     * Provider response failed JSON or domain-bound validation.
     *
     * @property reason Validation failure description.
     */
    class ValidationFailed(
        val reason: String,
    ) : ExtractionFailure(reason)
}
