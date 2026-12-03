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

import kotlinx.serialization.Serializable

/**
 * User-configured optional AI/OCR provider settings stored locally.
 *
 * @property id Unique configuration identifier.
 * @property displayName Human-readable provider label shown in UI badges.
 * @property providerType API dialect ([AiProviderType]).
 * @property endpointUrl Base endpoint URL validated by [EndpointPolicy].
 * @property modelName Editable model identifier.
 * @property apiKey Optional secret API key (redacted in [toString]).
 * @property supportsImages Whether the configured model supports multimodal image input.
 * @property isEnabled Whether this provider participates in extraction failover.
 */
@Serializable
data class AiProviderConfig(
    val id: String,
    val displayName: String,
    val providerType: AiProviderType,
    val endpointUrl: String,
    val modelName: String,
    val apiKey: String = "",
    val supportsImages: Boolean = true,
    val isEnabled: Boolean = true,
) {
    override fun toString(): String =
        "AiProviderConfig(id=$id, displayName=$displayName, providerType=$providerType, " +
            "endpointUrl=$endpointUrl, modelName=$modelName, apiKey=***, " +
            "supportsImages=$supportsImages, isEnabled=$isEnabled)"
}
