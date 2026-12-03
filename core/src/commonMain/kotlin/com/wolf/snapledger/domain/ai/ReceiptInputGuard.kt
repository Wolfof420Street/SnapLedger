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
 * Validates receipt text and image inputs before any offline or remote extraction runs.
 */
object ReceiptInputGuard {
    /** Maximum permitted character count for raw receipt/SMS text. */
    const val MAX_TEXT_LENGTH = 20_000

    /** Maximum permitted byte size for receipt images (10 MiB). */
    const val MAX_IMAGE_BYTES = 10_485_760

    private const val MIME_JPEG = "image/jpeg"
    private const val MIME_PNG = "image/png"
    private const val MIME_WEBP = "image/webp"
    private const val JPEG_MIN_BYTES = 3
    private const val PNG_MIN_BYTES = 4
    private const val PNG_INDEX_3 = 3
    private const val WEBP_MIN_BYTES = 12
    private const val WEBP_OFFSET = 8

    /**
     * Validates that [text] is non-blank and does not exceed [MAX_TEXT_LENGTH].
     */
    fun validateText(text: String): Result<String> =
        when {
            text.isBlank() -> {
                Result.failure(ExtractionFailure.InvalidInput("Receipt text is blank"))
            }

            text.length > MAX_TEXT_LENGTH -> {
                Result.failure(ExtractionFailure.InvalidInput("Receipt text exceeds $MAX_TEXT_LENGTH chars"))
            }

            else -> {
                Result.success(text)
            }
        }

    /**
     * Validates [bytes] size and magic-byte signature, returning the authoritative MIME type if it
     * matches [claimedMimeType].
     */
    fun validateImage(
        bytes: ByteArray,
        claimedMimeType: String,
    ): Result<String> {
        if (bytes.isEmpty() || bytes.size > MAX_IMAGE_BYTES) {
            return Result.failure(ExtractionFailure.InvalidInput("Image size out of bounds: ${bytes.size}"))
        }
        val detected =
            detectMimeType(bytes)
                ?: return Result.failure(ExtractionFailure.InvalidInput("Unsupported image format"))
        val normalizedClaim = claimedMimeType.trim().lowercase()
        return if (detected == normalizedClaim) {
            Result.success(detected)
        } else {
            Result.failure(
                ExtractionFailure.InvalidInput("MIME mismatch: claimed $normalizedClaim, detected $detected"),
            )
        }
    }

    private fun detectMimeType(bytes: ByteArray): String? =
        when {
            isJpeg(bytes) -> MIME_JPEG
            isPng(bytes) -> MIME_PNG
            isWebp(bytes) -> MIME_WEBP
            else -> null
        }

    private fun isJpeg(bytes: ByteArray): Boolean =
        bytes.size >= JPEG_MIN_BYTES &&
            bytes[0] == 0xFF.toByte() &&
            bytes[1] == 0xD8.toByte() &&
            bytes[2] == 0xFF.toByte()

    private fun isPng(bytes: ByteArray): Boolean =
        bytes.size >= PNG_MIN_BYTES &&
            bytes[0] == 0x89.toByte() &&
            bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() &&
            bytes[PNG_INDEX_3] == 0x47.toByte()

    private fun isWebp(bytes: ByteArray): Boolean =
        bytes.size >= WEBP_MIN_BYTES &&
            matchesAscii(bytes, 0, "RIFF") &&
            matchesAscii(bytes, WEBP_OFFSET, "WEBP")

    private fun matchesAscii(
        bytes: ByteArray,
        offset: Int,
        expected: String,
    ): Boolean = expected.indices.all { i -> bytes[offset + i] == expected[i].code.toByte() }
}
