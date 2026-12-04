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
package com.wolf.snapledger.feature.common

import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Surface
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ImageBitmapDecoderTest {
    @Test
    fun when_decoding_valid_and_oversized_png_then_bounds_dimensions_and_rejects_invalid() {
        assertNull(decodeSampledImageBitmap(ByteArray(0)))
        assertNull(decodeSampledImageBitmap(byteArrayOf(1, 2, 3)))
        assertNull(decodeSampledImageBitmap(createPngBytes(10, 10), maxDimensionPx = 0))

        val smallPng = createPngBytes(32, 16)
        val decodedSmall = decodeSampledImageBitmap(smallPng, maxDimensionPx = 64)
        assertNotNull(decodedSmall)
        assertEquals(32, decodedSmall.width)
        assertEquals(16, decodedSmall.height)

        val largePng = createPngBytes(400, 200)
        val decodedBounded = decodeSampledImageBitmap(largePng, maxDimensionPx = 100)
        assertNotNull(decodedBounded)
        assertEquals(100, decodedBounded.width)
        assertEquals(50, decodedBounded.height)
    }

    private fun createPngBytes(
        width: Int,
        height: Int,
    ): ByteArray {
        val surface = Surface.makeRasterN32Premul(width, height)
        return try {
            val snapshot = surface.makeImageSnapshot()
            try {
                snapshot.encodeToData(EncodedImageFormat.PNG)?.bytes ?: ByteArray(0)
            } finally {
                snapshot.close()
            }
        } finally {
            surface.close()
        }
    }
}
