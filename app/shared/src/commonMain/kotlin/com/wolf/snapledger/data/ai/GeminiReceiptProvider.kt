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

import com.wolf.snapledger.domain.ai.AiProviderConfig
import com.wolf.snapledger.domain.ai.ExtractionFailure
import com.wolf.snapledger.domain.ai.ReceiptInput
import com.wolf.snapledger.domain.sync.SnapJson
import io.ktor.client.HttpClient
import io.ktor.client.plugins.timeout
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * Gemini `generateContent` REST client sending API keys exclusively via `x-goog-api-key` header.
 */
@OptIn(ExperimentalEncodingApi::class)
internal class GeminiReceiptProvider(
    private val httpClient: HttpClient,
) : RemoteReceiptProvider {
    override suspend fun extractRawJson(
        config: AiProviderConfig,
        input: ReceiptInput,
        detectedMimeType: String?,
    ): String {
        val url = "${config.endpointUrl.trimEnd('/')}/v1beta/models/${config.modelName}:generateContent"
        val body = buildRequestBody(input, detectedMimeType)

        val response =
            httpClient.post(url) {
                header(HEADER_API_KEY, config.apiKey)
                contentType(ContentType.Application.Json)
                timeout { requestTimeoutMillis = REQUEST_TIMEOUT_MS }
                setBody(body)
            }

        if (response.status != HttpStatusCode.OK) {
            val retryAfter = response.headers[HttpHeaders.RetryAfter]?.toLongOrNull()
            throw ProviderHttpException(response.status.value, retryAfter)
        }

        val responseText = response.bodyAsText()
        val candidateText =
            extractCandidateText(responseText)
                ?: throw ExtractionFailure.ValidationFailed("Empty Gemini candidate response")
        return ReceiptPromptAndJson.extractFirstJsonObject(candidateText)
            ?: throw ExtractionFailure.ValidationFailed("No JSON object in Gemini response")
    }

    private fun buildRequestBody(
        input: ReceiptInput,
        detectedMimeType: String?,
    ): JsonObject =
        buildJsonObject {
            put(
                "system_instruction",
                buildJsonObject {
                    put(
                        "parts",
                        buildJsonArray {
                            add(buildJsonObject { put("text", ReceiptPromptAndJson.RECEIPT_SYSTEM_PROMPT) })
                        },
                    )
                },
            )
            put(
                "contents",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put("parts", buildUserParts(input, detectedMimeType))
                        },
                    )
                },
            )
            put(
                "generationConfig",
                buildJsonObject {
                    put("responseMimeType", "application/json")
                    put("temperature", 0.0)
                    put("maxOutputTokens", MAX_OUTPUT_TOKENS)
                },
            )
        }

    private fun buildUserParts(
        input: ReceiptInput,
        detectedMimeType: String?,
    ): JsonArray =
        buildJsonArray {
            when (input) {
                is ReceiptInput.Text -> {
                    add(buildJsonObject { put("text", input.text) })
                }

                is ReceiptInput.Image -> {
                    add(buildJsonObject { put("text", "Extract receipt fields from this image.") })
                    add(
                        buildJsonObject {
                            put(
                                "inline_data",
                                buildJsonObject {
                                    put("mime_type", detectedMimeType ?: "image/jpeg")
                                    put("data", Base64.encode(input.bytes))
                                },
                            )
                        },
                    )
                }
            }
        }

    private fun extractCandidateText(rawResponse: String): String? =
        runCatching {
            val root = SnapJson.parseToJsonElement(rawResponse).jsonObject
            val candidates = root["candidates"]?.jsonArray ?: return null
            val first = candidates.firstOrNull()?.jsonObject ?: return null
            val content = first["content"]?.jsonObject ?: return null
            val parts = content["parts"]?.jsonArray ?: return null
            parts
                .firstOrNull()
                ?.jsonObject
                ?.get("text")
                ?.jsonPrimitive
                ?.content
        }.getOrNull()

    companion object {
        private const val HEADER_API_KEY = "x-goog-api-key"
        private const val REQUEST_TIMEOUT_MS = 20_000L
        private const val MAX_OUTPUT_TOKENS = 512
    }
}
