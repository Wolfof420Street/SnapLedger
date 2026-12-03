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
package com.wolf.snapledger.domain.model

/**
 * Result of deterministic text parsing on a receipt or mobile-money confirmation message.
 *
 * Note: [amountCents] assumes 2-decimal currencies.
 *
 * @property merchant Extracted merchant or payee name, if detected.
 * @property amountCents Extracted total amount in minor units (2-decimal assumption), if detected.
 * @property currency Extracted ISO-4217 currency code, if detected.
 * @property rawDateText Unparsed date substring as found in the input text.
 * @property confidence Heuristic confidence score in `[0.0, 1.0]`.
 */
data class ParsedReceipt(
    val merchant: String? = null,
    val amountCents: Long? = null,
    val currency: String? = null,
    val rawDateText: String? = null,
    val confidence: Float = 0f,
)
