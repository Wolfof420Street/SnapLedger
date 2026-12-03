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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ReceiptInputGuardTest {
    @Test
    fun when_text_is_blank_then_returns_invalid_input() {
        val result = ReceiptInputGuard.validateText("   \n ")
        assertTrue(result.isFailure)
        assertIs<ExtractionFailure.InvalidInput>(result.exceptionOrNull())
    }

    @Test
    fun when_text_exceeds_max_length_then_returns_invalid_input() {
        val oversized = "a".repeat(ReceiptInputGuard.MAX_TEXT_LENGTH + 1)
        val result = ReceiptInputGuard.validateText(oversized)
        assertTrue(result.isFailure)
        assertIs<ExtractionFailure.InvalidInput>(result.exceptionOrNull())
    }

    @Test
    fun when_text_is_valid_then_returns_success() {
        val result = ReceiptInputGuard.validateText("Total KES 500")
        assertEquals("Total KES 500", result.getOrNull())
    }

    @Test
    fun when_image_is_empty_or_oversized_then_returns_invalid_input() {
        val emptyResult = ReceiptInputGuard.validateImage(ByteArray(0), "image/jpeg")
        assertIs<ExtractionFailure.InvalidInput>(emptyResult.exceptionOrNull())

        val tooLarge = ByteArray(ReceiptInputGuard.MAX_IMAGE_BYTES + 1)
        val largeResult = ReceiptInputGuard.validateImage(tooLarge, "image/jpeg")
        assertIs<ExtractionFailure.InvalidInput>(largeResult.exceptionOrNull())
    }

    @Test
    fun when_image_magic_bytes_match_claimed_mime_then_returns_mime() {
        val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())
        val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D)
        val webp = "RIFF\u0000\u0000\u0000\u0000WEBP".encodeToByteArray()

        assertEquals("image/jpeg", ReceiptInputGuard.validateImage(jpeg, "image/jpeg").getOrNull())
        assertEquals("image/png", ReceiptInputGuard.validateImage(png, "image/png").getOrNull())
        assertEquals("image/webp", ReceiptInputGuard.validateImage(webp, "image/webp").getOrNull())
    }

    @Test
    fun when_image_mime_mismatches_or_is_unsupported_then_returns_invalid_input() {
        val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D)
        val mismatch = ReceiptInputGuard.validateImage(png, "image/jpeg")
        assertIs<ExtractionFailure.InvalidInput>(mismatch.exceptionOrNull())

        val garbage = byteArrayOf(0x01, 0x02, 0x03, 0x04)
        val unsupported = ReceiptInputGuard.validateImage(garbage, "image/jpeg")
        assertIs<ExtractionFailure.InvalidInput>(unsupported.exceptionOrNull())
    }
}
