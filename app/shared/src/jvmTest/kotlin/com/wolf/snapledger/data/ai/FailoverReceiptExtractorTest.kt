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
import com.wolf.snapledger.domain.ai.ExtractionFailure
import com.wolf.snapledger.domain.ai.ReceiptInput
import com.wolf.snapledger.domain.parser.ReceiptTextParser
import com.wolf.snapledger.domain.sync.SnapJson
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.content.TextContent
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant

class FailoverReceiptExtractorTest {
    private val geminiConfig =
        AiProviderConfig(
            id = "gem-1",
            displayName = "Gemini",
            providerType = AiProviderType.GEMINI,
            endpointUrl = "https://generativelanguage.googleapis.com",
            modelName = "gemini-2.5-flash",
            apiKey = "gem-secret",
            supportsImages = true,
            isEnabled = true,
        )

    private val openAiConfig =
        AiProviderConfig(
            id = "oai-1",
            displayName = "OpenRouter",
            providerType = AiProviderType.OPENAI_COMPATIBLE,
            endpointUrl = "https://openrouter.ai/api/v1",
            modelName = "google/gemini-2.5-flash",
            apiKey = "oai-secret",
            supportsImages = true,
            isEnabled = true,
        )

    private val validJpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())

    @Test
    fun when_offline_parser_is_confident_then_remote_is_not_called() =
        runBlocking<Unit> {
            var remoteCalls = 0
            val extractor =
                createExtractor(listOf(geminiConfig)) {
                    remoteCalls++
                    error("Remote should not be called")
                }

            val sms = "Confirmed. Ksh1,450.00 paid to JAVA HOUSE on 3/12/26 at 10:15 AM."
            val result = extractor.extract(ReceiptInput.Text(sms)).getOrThrow()

            assertEquals(0, remoteCalls)
            assertEquals("Offline Parser", result.sourceLabel)
            assertEquals("JAVA HOUSE", result.parsedReceipt.merchant)
            assertEquals(145_000L, result.parsedReceipt.amountCents)
        }

    @Test
    fun when_low_confidence_and_no_providers_then_returns_offline_fallback() =
        runBlocking<Unit> {
            val extractor = createExtractor(emptyList()) { error("Unused") }
            val result = extractor.extract(ReceiptInput.Text("Coffee 250")).getOrThrow()
            assertEquals("Offline Parser", result.sourceLabel)
            assertTrue(result.needsAmountReview)
        }

    @Test
    fun when_low_confidence_and_gemini_succeeds_then_returns_gemini_result() =
        runBlocking<Unit> {
            val extractor =
                createExtractor(listOf(geminiConfig)) {
                    respondGeminiJson(
                        """{"isReceipt":true,"merchant":"Artcaffe","amountCents":95000,""" +
                            """"currency":"KES","category":"MEALS","confidence":0.92}""",
                    )
                }

            val result = extractor.extract(ReceiptInput.Text("Paid Artcaffe lunch")).getOrThrow()
            assertEquals("Gemini", result.sourceLabel)
            assertEquals("Artcaffe", result.parsedReceipt.merchant)
            assertEquals(95_000L, result.parsedReceipt.amountCents)
        }

    @Test
    fun when_gemini_rate_limits_then_fails_over_to_openai_and_cools_down_gemini() =
        runBlocking<Unit> {
            var nowMs = 1_000L
            val clock =
                object : Clock {
                    override fun now(): Instant = Instant.fromEpochMilliseconds(nowMs)
                }
            val calledHosts = mutableListOf<String>()
            val extractor =
                createExtractor(listOf(geminiConfig, openAiConfig), clock) { request ->
                    calledHosts += request.url.host
                    if (request.url.host == "generativelanguage.googleapis.com") {
                        respond(
                            content = "{}",
                            status = HttpStatusCode.TooManyRequests,
                            headers = headersOf(HttpHeaders.RetryAfter, "30"),
                        )
                    } else {
                        respondOpenAiJson(
                            """{"isReceipt":true,"merchant":"Java House","amountCents":60000,""" +
                                """"currency":"KES","confidence":0.88}""",
                        )
                    }
                }

            val first = extractor.extract(ReceiptInput.Text("Lunch receipt")).getOrThrow()
            assertEquals("OpenRouter", first.sourceLabel)
            assertEquals(listOf("generativelanguage.googleapis.com", "openrouter.ai"), calledHosts)

            calledHosts.clear()
            val second = extractor.extract(ReceiptInput.Text("Lunch receipt 2")).getOrThrow()
            assertEquals("OpenRouter", second.sourceLabel)
            assertEquals(listOf("openrouter.ai"), calledHosts)

            nowMs += 31_000L
            calledHosts.clear()
            extractor.extract(ReceiptInput.Text("Lunch receipt 3"))
            assertTrue("generativelanguage.googleapis.com" in calledHosts)
        }

    @Test
    fun when_provider_returns_401_or_not_a_receipt_then_returns_terminal_failure() =
        runBlocking<Unit> {
            val unauthorizedExtractor =
                createExtractor(listOf(geminiConfig)) {
                    respond("{}", HttpStatusCode.Unauthorized)
                }
            assertIs<ExtractionFailure.InvalidApiKey>(
                unauthorizedExtractor.extract(ReceiptInput.Image(validJpeg, "image/jpeg")).exceptionOrNull(),
            )

            val notReceiptExtractor =
                createExtractor(listOf(geminiConfig)) {
                    respondGeminiJson("""{"isReceipt":false,"rejectionReason":"Landscape photo"}""")
                }
            assertIs<ExtractionFailure.NotAReceipt>(
                notReceiptExtractor.extract(ReceiptInput.Image(validJpeg, "image/jpeg")).exceptionOrNull(),
            )
        }

    @Test
    fun when_image_sent_to_gemini_and_openai_then_uses_expected_auth_and_payload() =
        runBlocking<Unit> {
            var geminiRequest: HttpRequestData? = null
            val geminiExtractor =
                createExtractor(listOf(geminiConfig)) { request ->
                    geminiRequest = request
                    respondGeminiJson(
                        """{"isReceipt":true,"merchant":"Naivas","amountCents":34000,""" +
                            """"currency":"KES","confidence":0.9}""",
                    )
                }
            val gemResult = geminiExtractor.extract(ReceiptInput.Image(validJpeg, "image/jpeg")).getOrThrow()
            assertTrue(gemResult.needsAmountReview)
            assertEquals("gem-secret", geminiRequest?.headers?.get("x-goog-api-key"))
            val gemBody = (geminiRequest?.body as TextContent).text
            assertTrue(gemBody.contains("inline_data"))

            var openAiRequest: HttpRequestData? = null
            val openAiExtractor =
                createExtractor(listOf(openAiConfig)) { request ->
                    openAiRequest = request
                    respondOpenAiJson(
                        """{"isReceipt":true,"merchant":"Carrefour","amountCents":42000,""" +
                            """"currency":"KES","confidence":0.9}""",
                    )
                }
            val oaiResult = openAiExtractor.extract(ReceiptInput.Image(validJpeg, "image/jpeg")).getOrThrow()
            assertTrue(oaiResult.needsAmountReview)
            assertEquals("Bearer oai-secret", openAiRequest?.headers?.get(HttpHeaders.Authorization))
            val oaiBody = (openAiRequest?.body as TextContent).text
            assertTrue(oaiBody.contains("image_url"))
        }

    @Test
    fun when_no_vision_provider_or_mime_mismatch_then_returns_typed_failure() =
        runBlocking<Unit> {
            val textOnlyProvider = geminiConfig.copy(supportsImages = false)
            val noVisionExtractor = createExtractor(listOf(textOnlyProvider)) { error("Should not call") }
            assertIs<ExtractionFailure.ProviderUnavailable>(
                noVisionExtractor.extract(ReceiptInput.Image(validJpeg, "image/jpeg")).exceptionOrNull(),
            )

            val pngBytes = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D)
            val mismatchExtractor = createExtractor(listOf(geminiConfig)) { error("Should not call") }
            assertIs<ExtractionFailure.InvalidInput>(
                mismatchExtractor.extract(ReceiptInput.Image(pngBytes, "image/jpeg")).exceptionOrNull(),
            )
        }

    @Test
    fun when_text_amount_mismatches_offline_parser_then_flags_review_and_caps_confidence() =
        runBlocking<Unit> {
            val extractor =
                createExtractor(listOf(geminiConfig)) {
                    respondGeminiJson(
                        """{"isReceipt":true,"merchant":"Java House","amountCents":99900,""" +
                            """"currency":"KES","confidence":0.95}""",
                    )
                }
            val result = extractor.extract(ReceiptInput.Text("Paid KES 500")).getOrThrow()
            assertTrue(result.needsAmountReview)
            assertEquals(0.5f, result.parsedReceipt.confidence)
        }

    private fun createExtractor(
        providers: List<AiProviderConfig>,
        clock: Clock = Clock.System,
        handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData,
    ): FailoverReceiptExtractor {
        val client =
            HttpClient(MockEngine) {
                install(ContentNegotiation) { json(SnapJson) }
                install(HttpTimeout)
                engine { addHandler(handler) }
            }
        val store =
            object : AiConfigStore {
                private val flow = MutableStateFlow(providers)

                override fun observeProviders(): Flow<List<AiProviderConfig>> = flow

                override suspend fun saveProviders(providers: List<AiProviderConfig>) = Result.success(Unit)
            }
        return FailoverReceiptExtractor(
            offlineParser = ReceiptTextParser(),
            aiConfigStore = store,
            cooldownTracker = ProviderCooldownTracker(clock),
            geminiProvider = GeminiReceiptProvider(client),
            openAiProvider = OpenAiCompatibleReceiptProvider(client),
        )
    }

    private fun MockRequestHandleScope.respondGeminiJson(innerJson: String): HttpResponseData {
        val escaped = innerJson.replace("\"", "\\\"")
        return respondJson("""{"candidates":[{"content":{"parts":[{"text":"$escaped"}]}}]}""")
    }

    private fun MockRequestHandleScope.respondOpenAiJson(innerJson: String): HttpResponseData {
        val escaped = innerJson.replace("\"", "\\\"")
        return respondJson("""{"choices":[{"message":{"content":"$escaped"}}]}""")
    }

    private fun MockRequestHandleScope.respondJson(body: String): HttpResponseData =
        respond(body, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()))
}
