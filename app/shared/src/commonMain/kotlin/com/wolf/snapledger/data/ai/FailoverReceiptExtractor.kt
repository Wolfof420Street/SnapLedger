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
package com.wolf.snapledger.data.ai

import com.wolf.snapledger.domain.ai.AiConfigStore
import com.wolf.snapledger.domain.ai.AiProviderConfig
import com.wolf.snapledger.domain.ai.AiProviderType
import com.wolf.snapledger.domain.ai.EndpointPolicy
import com.wolf.snapledger.domain.ai.ExtractionFailure
import com.wolf.snapledger.domain.ai.ExtractionResult
import com.wolf.snapledger.domain.ai.ReceiptExtractor
import com.wolf.snapledger.domain.ai.ReceiptInput
import com.wolf.snapledger.domain.ai.ReceiptInputGuard
import com.wolf.snapledger.domain.ai.ReceiptOutputValidator
import com.wolf.snapledger.domain.model.ParsedReceipt
import com.wolf.snapledger.domain.parser.ReceiptTextParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Offline-first [ReceiptExtractor] routing text through deterministic [ReceiptTextParser] first
 * and failing over across user-configured remote/local AI providers when needed.
 */
internal class FailoverReceiptExtractor(
    private val offlineParser: ReceiptTextParser,
    private val aiConfigStore: AiConfigStore,
    private val cooldownTracker: ProviderCooldownTracker,
    private val geminiProvider: RemoteReceiptProvider,
    private val openAiProvider: RemoteReceiptProvider,
) : ReceiptExtractor {
    override suspend fun extract(input: ReceiptInput): Result<ExtractionResult> =
        when (input) {
            is ReceiptInput.Text -> extractFromText(input)
            is ReceiptInput.Image -> extractFromImage(input)
        }

    private suspend fun extractFromText(input: ReceiptInput.Text): Result<ExtractionResult> {
        val validText = ReceiptInputGuard.validateText(input.text).getOrElse { return Result.failure(it) }
        val offlineParsed = offlineParser.parse(validText)
        val candidates = if (isConfidentOfflineParse(offlineParsed)) emptyList() else eligibleProviders(isImage = false)
        if (isConfidentOfflineParse(offlineParsed) || candidates.isEmpty()) {
            return Result.success(offlineFallbackResult(offlineParsed))
        }

        val outcome = runProvidersWithDeadline(candidates, input, null, offlineParsed)
        return when {
            outcome.success != null -> Result.success(outcome.success)
            outcome.terminalFailure != null -> Result.failure(outcome.terminalFailure)
            else -> Result.success(offlineFallbackResult(offlineParsed))
        }
    }

    private suspend fun extractFromImage(input: ReceiptInput.Image): Result<ExtractionResult> {
        val mimeType =
            ReceiptInputGuard
                .validateImage(input.bytes, input.claimedMimeType)
                .getOrElse { return Result.failure(it) }

        val candidates = eligibleProviders(isImage = true)
        if (candidates.isEmpty()) {
            return Result.failure(ExtractionFailure.ProviderUnavailable("No vision-capable provider enabled"))
        }

        val outcome = runProvidersWithDeadline(candidates, input, mimeType, null)
        return when {
            outcome.success != null -> Result.success(outcome.success)
            outcome.terminalFailure != null -> Result.failure(outcome.terminalFailure)
            else -> Result.failure(ExtractionFailure.ProviderUnavailable())
        }
    }

    private suspend fun eligibleProviders(isImage: Boolean): List<AiProviderConfig> =
        aiConfigStore.observeProviders().first().filter { config ->
            config.isEnabled &&
                EndpointPolicy.isAllowed(config.endpointUrl) &&
                (!isImage || config.supportsImages) &&
                !cooldownTracker.isCoolingDown(config.id)
        }

    private suspend fun runProvidersWithDeadline(
        providers: List<AiProviderConfig>,
        input: ReceiptInput,
        detectedMimeType: String?,
        offlineFallback: ParsedReceipt?,
    ): FailoverOutcome {
        val outcome =
            withTimeoutOrNull(OVERALL_DEADLINE_MS) {
                tryProvidersSequentially(providers, input, detectedMimeType, offlineFallback)
            }
        return outcome ?: FailoverOutcome(
            terminalFailure = if (input is ReceiptInput.Image) ExtractionFailure.ProviderUnavailable() else null,
        )
    }

    private suspend fun tryProvidersSequentially(
        providers: List<AiProviderConfig>,
        input: ReceiptInput,
        detectedMimeType: String?,
        offlineFallback: ParsedReceipt?,
    ): FailoverOutcome {
        var lastAuthFailure: ExtractionFailure.InvalidApiKey? = null
        for (provider in providers) {
            val attempt = attemptSingleProvider(provider, input, detectedMimeType, offlineFallback)
            if (attempt.success != null) return attempt
            if (attempt.terminalFailure is ExtractionFailure.NotAReceipt) return attempt
            if (attempt.terminalFailure is ExtractionFailure.InvalidApiKey) {
                lastAuthFailure = attempt.terminalFailure
            }
        }
        return FailoverOutcome(terminalFailure = lastAuthFailure)
    }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun attemptSingleProvider(
        provider: AiProviderConfig,
        input: ReceiptInput,
        detectedMimeType: String?,
        offlineFallback: ParsedReceipt?,
    ): FailoverOutcome =
        try {
            val transport =
                when (provider.providerType) {
                    AiProviderType.GEMINI -> geminiProvider
                    AiProviderType.OPENAI_COMPATIBLE -> openAiProvider
                }
            val rawJson = transport.extractRawJson(provider, input, detectedMimeType)
            val validated =
                ReceiptOutputValidator.validate(
                    rawJsonText = rawJson,
                    sourceLabel = provider.displayName,
                    isImageInput = input is ReceiptInput.Image,
                    offlineFallback = offlineFallback,
                )
            validated.fold(
                onSuccess = { FailoverOutcome(success = it) },
                onFailure = { error ->
                    val notReceipt = error as? ExtractionFailure.NotAReceipt
                    FailoverOutcome(terminalFailure = notReceipt)
                },
            )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (http: ProviderHttpException) {
            handleHttpFailure(provider, http)
        } catch (_: Throwable) {
            cooldownTracker.markCooldown(provider.id)
            FailoverOutcome()
        }

    private fun handleHttpFailure(
        provider: AiProviderConfig,
        http: ProviderHttpException,
    ): FailoverOutcome =
        when (http.statusCode) {
            HTTP_UNAUTHORIZED, HTTP_FORBIDDEN -> {
                FailoverOutcome(terminalFailure = ExtractionFailure.InvalidApiKey(provider.displayName))
            }

            HTTP_TOO_MANY_REQUESTS, HTTP_SERVICE_UNAVAILABLE -> {
                cooldownTracker.markCooldown(provider.id, http.retryAfterSeconds)
                FailoverOutcome()
            }

            else -> {
                FailoverOutcome()
            }
        }

    private fun isConfidentOfflineParse(parsed: ParsedReceipt): Boolean =
        parsed.merchant != null &&
            parsed.amountCents != null &&
            parsed.confidence >= OFFLINE_CONFIDENCE_THRESHOLD

    private fun offlineFallbackResult(parsed: ParsedReceipt): ExtractionResult =
        ExtractionResult(
            parsedReceipt = parsed,
            sourceLabel = OFFLINE_SOURCE_LABEL,
            needsAmountReview = parsed.amountCents == null || parsed.confidence < OFFLINE_CONFIDENCE_THRESHOLD,
        )

    private data class FailoverOutcome(
        val success: ExtractionResult? = null,
        val terminalFailure: ExtractionFailure? = null,
    )

    companion object {
        const val OFFLINE_SOURCE_LABEL = "Offline Parser"
        private const val OFFLINE_CONFIDENCE_THRESHOLD = 0.8f
        private const val OVERALL_DEADLINE_MS = 45_000L
        private const val HTTP_UNAUTHORIZED = 401
        private const val HTTP_FORBIDDEN = 403
        private const val HTTP_TOO_MANY_REQUESTS = 429
        private const val HTTP_SERVICE_UNAVAILABLE = 503
    }
}
