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
import kotlinx.serialization.json.JsonElement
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
 * OpenAI-compatible `/v1/chat/completions` client supporting OpenRouter, Groq, Mistral, OpenAI,
 * and local Ollama endpoints.
 */
@OptIn(ExperimentalEncodingApi::class)
internal class OpenAiCompatibleReceiptProvider(
    private val httpClient: HttpClient,
) : RemoteReceiptProvider {
    override suspend fun extractRawJson(
        config: AiProviderConfig,
        input: ReceiptInput,
        detectedMimeType: String?,
    ): String {
        val base = config.endpointUrl.trimEnd('/')
        val url = if (base.endsWith(CHAT_COMPLETIONS_SUFFIX)) base else "$base$CHAT_COMPLETIONS_SUFFIX"
        val body = buildRequestBody(config.modelName, input, detectedMimeType)

        val response =
            httpClient.post(url) {
                if (config.apiKey.isNotBlank()) {
                    header(HttpHeaders.Authorization, "Bearer ${config.apiKey}")
                }
                contentType(ContentType.Application.Json)
                timeout { requestTimeoutMillis = REQUEST_TIMEOUT_MS }
                setBody(body)
            }

        if (response.status != HttpStatusCode.OK) {
            val retryAfter = response.headers[HttpHeaders.RetryAfter]?.toLongOrNull()
            throw ProviderHttpException(response.status.value, retryAfter)
        }

        val responseText = response.bodyAsText()
        val messageContent =
            extractMessageContent(responseText)
                ?: throw ExtractionFailure.ValidationFailed("Empty OpenAI-compatible choice")
        return ReceiptPromptAndJson.extractFirstJsonObject(messageContent)
            ?: throw ExtractionFailure.ValidationFailed("No JSON object in provider response")
    }

    private fun buildRequestBody(
        modelName: String,
        input: ReceiptInput,
        detectedMimeType: String?,
    ): JsonObject =
        buildJsonObject {
            put("model", modelName)
            put("temperature", 0.0)
            put("max_tokens", MAX_TOKENS)
            put("response_format", buildJsonObject { put("type", "json_object") })
            put(
                "messages",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put("role", "system")
                            put("content", ReceiptPromptAndJson.RECEIPT_SYSTEM_PROMPT)
                        },
                    )
                    add(
                        buildJsonObject {
                            put("role", "user")
                            put("content", buildUserContent(input, detectedMimeType))
                        },
                    )
                },
            )
        }

    private fun buildUserContent(
        input: ReceiptInput,
        detectedMimeType: String?,
    ): JsonElement =
        when (input) {
            is ReceiptInput.Text -> JsonPrimitive(input.text)
            is ReceiptInput.Image -> buildImageParts(input.bytes, detectedMimeType ?: "image/jpeg")
        }

    private fun buildImageParts(
        bytes: ByteArray,
        mimeType: String,
    ): JsonArray =
        buildJsonArray {
            add(
                buildJsonObject {
                    put("type", "text")
                    put("text", "Extract receipt fields from this image.")
                },
            )
            add(
                buildJsonObject {
                    put("type", "image_url")
                    put(
                        "image_url",
                        buildJsonObject {
                            put("url", "data:$mimeType;base64,${Base64.encode(bytes)}")
                        },
                    )
                },
            )
        }

    private fun extractMessageContent(rawResponse: String): String? =
        runCatching {
            val root = SnapJson.parseToJsonElement(rawResponse).jsonObject
            val choices = root["choices"]?.jsonArray ?: return null
            val first = choices.firstOrNull()?.jsonObject ?: return null
            val message = first["message"]?.jsonObject ?: return null
            message["content"]?.jsonPrimitive?.content
        }.getOrNull()

    companion object {
        private const val CHAT_COMPLETIONS_SUFFIX = "/v1/chat/completions"
        private const val REQUEST_TIMEOUT_MS = 20_000L
        private const val MAX_TOKENS = 512
    }
}
