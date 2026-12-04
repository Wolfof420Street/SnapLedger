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
package com.wolf.snapledger.domain.sync

/**
 * Strict allowlist validator for persisted receipt image filenames.
 *
 * Rejects path traversal (`..`, `/`, `\`), URL-encoded separators, and unsupported extensions
 * before any filesystem or HTTP routing access occurs.
 */
object ReceiptFileName {
    private val ALLOWLIST_REGEX = Regex("^[a-zA-Z0-9_-]{1,64}\\.(jpg|jpeg|png|webp)$")

    /** Returns `true` when [fileName] strictly matches the receipt filename allowlist. */
    fun isValid(fileName: String): Boolean = ALLOWLIST_REGEX.matches(fileName)

    /** Returns [fileName] if valid, or throws [IllegalArgumentException]. */
    fun requireValid(fileName: String): String {
        require(isValid(fileName)) { "Invalid receipt filename: $fileName" }
        return fileName
    }

    /** Returns the HTTP MIME type corresponding to the validated extension of [fileName]. */
    fun mimeTypeFor(fileName: String): String =
        when (fileName.substringAfterLast('.', "").lowercase()) {
            "png" -> "image/png"
            "webp" -> "image/webp"
            else -> "image/jpeg"
        }
}
