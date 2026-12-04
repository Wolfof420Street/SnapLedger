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

import androidx.compose.ui.graphics.ImageBitmap
import org.jetbrains.compose.resources.decodeToImageBitmap
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * JVM Skia implementation of [decodeSampledImageBitmap] bounding decoded dimensions by [maxDimensionPx].
 */
actual fun decodeSampledImageBitmap(
    bytes: ByteArray,
    maxDimensionPx: Int,
): ImageBitmap? {
    if (bytes.isEmpty() || maxDimensionPx <= 0) return null
    return runCatching {
        val skiaImage = Image.makeFromEncoded(bytes)
        try {
            val longest = max(skiaImage.width, skiaImage.height)
            if (longest <= maxDimensionPx) {
                bytes.decodeToImageBitmap()
            } else {
                val scale = maxDimensionPx.toFloat() / longest.toFloat()
                val targetW = max(1, (skiaImage.width * scale).roundToInt())
                val targetH = max(1, (skiaImage.height * scale).roundToInt())
                val surface = Surface.makeRasterN32Premul(targetW, targetH)
                try {
                    surface.canvas.drawImageRect(skiaImage, Rect.makeWH(targetW.toFloat(), targetH.toFloat()))
                    val snapshot = surface.makeImageSnapshot()
                    try {
                        val encoded = snapshot.encodeToData(EncodedImageFormat.PNG)?.bytes ?: return null
                        encoded.decodeToImageBitmap()
                    } finally {
                        snapshot.close()
                    }
                } finally {
                    surface.close()
                }
            }
        } finally {
            skiaImage.close()
        }
    }.getOrNull()
}
