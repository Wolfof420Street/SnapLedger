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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import com.wolf.snapledger.domain.repository.ReceiptImageStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Default maximum longest-edge pixel dimension for decoded receipt thumbnails. */
const val DEFAULT_MAX_PREVIEW_PX = 1600

/**
 * Decodes [bytes] into an [ImageBitmap] bounded so its longest edge does not exceed
 * [maxDimensionPx], returning `null` if decoding fails.
 */
expect fun decodeSampledImageBitmap(
    bytes: ByteArray,
    maxDimensionPx: Int = DEFAULT_MAX_PREVIEW_PX,
): ImageBitmap?

/**
 * Async load state for a locally stored receipt thumbnail.
 */
sealed interface ReceiptThumbnailState {
    /** Loading or decoding is in progress. */
    data object Loading : ReceiptThumbnailState

    /** Image was loaded and decoded into [bitmap]. */
    data class Available(
        val bitmap: ImageBitmap,
    ) : ReceiptThumbnailState

    /** Image file is missing locally or could not be decoded. */
    data object Missing : ReceiptThumbnailState
}

/**
 * Decodes [bytes] off the main thread on [Dispatchers.Default], cached by [cacheKey].
 */
@Composable
fun rememberDecodedImageBitmap(
    bytes: ByteArray?,
    cacheKey: Any?,
): ImageBitmap? {
    val decoded by produceState<ImageBitmap?>(initialValue = null, cacheKey, bytes) {
        value =
            if (bytes == null) {
                null
            } else {
                withContext(Dispatchers.Default) { decodeSampledImageBitmap(bytes) }
            }
    }
    return decoded
}

/**
 * Loads and decodes [fileName] from [receiptImageStore] off the main thread, cached by [fileName].
 */
@Composable
fun rememberStoredReceiptThumbnail(
    fileName: String,
    receiptImageStore: ReceiptImageStore,
): ReceiptThumbnailState {
    val state by produceState<ReceiptThumbnailState>(
        initialValue = ReceiptThumbnailState.Loading,
        fileName,
        receiptImageStore,
    ) {
        val bytes = receiptImageStore.read(fileName)
        val bitmap =
            if (bytes == null) {
                null
            } else {
                withContext(Dispatchers.Default) { decodeSampledImageBitmap(bytes) }
            }
        value = if (bitmap != null) ReceiptThumbnailState.Available(bitmap) else ReceiptThumbnailState.Missing
    }
    return state
}
