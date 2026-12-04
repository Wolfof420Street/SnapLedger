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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ReceiptFileNameTest {
    @Test
    fun when_filename_matches_allowlist_then_is_valid_and_maps_mime_type() {
        assertTrue(ReceiptFileName.isValid("rec_123-abc.jpg"))
        assertTrue(ReceiptFileName.isValid("photo.jpeg"))
        assertTrue(ReceiptFileName.isValid("scan_01.png"))
        assertTrue(ReceiptFileName.isValid("img.webp"))

        assertEquals("image/jpeg", ReceiptFileName.mimeTypeFor("rec_123-abc.jpg"))
        assertEquals("image/png", ReceiptFileName.mimeTypeFor("scan_01.png"))
        assertEquals("image/webp", ReceiptFileName.mimeTypeFor("img.webp"))
        assertEquals("photo.jpeg", ReceiptFileName.requireValid("photo.jpeg"))
    }

    @Test
    fun when_filename_contains_traversal_encoded_separators_or_bad_extension_then_rejected() {
        val invalid =
            listOf(
                "",
                "../secret.jpg",
                "dir/file.jpg",
                "dir\\file.png",
                "%2e%2e%2fsecret.jpg",
                "file%2Fslash.png",
                "script.exe",
                "receipt.JPG",
                "a".repeat(65) + ".jpg",
            )
        invalid.forEach { name ->
            assertFalse(ReceiptFileName.isValid(name), "Expected invalid: $name")
            assertFailsWith<IllegalArgumentException> { ReceiptFileName.requireValid(name) }
        }
    }
}
