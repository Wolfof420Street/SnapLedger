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
package com.wolf.snapledger.designsystem.layout

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.ui.graphics.vector.ImageVector
import com.wolf.snapledger.resources.Res
import com.wolf.snapledger.resources.nav_capture
import com.wolf.snapledger.resources.nav_export
import com.wolf.snapledger.resources.nav_ledger
import com.wolf.snapledger.resources.nav_sync
import org.jetbrains.compose.resources.StringResource

/**
 * Top-level navigation destinations in SnapLedger.
 *
 * @property labelRes Localized string resource for the destination label.
 * @property icon Material vector icon representing the destination.
 */
enum class SnapDestination(
    val labelRes: StringResource,
    val icon: ImageVector,
) {
    /** Primary expense ledger list and summary. */
    LEDGER(
        labelRes = Res.string.nav_ledger,
        icon = Icons.AutoMirrored.Rounded.ReceiptLong,
    ),

    /** Receipt camera capture and OCR entry flow. */
    CAPTURE(
        labelRes = Res.string.nav_capture,
        icon = Icons.Rounded.CameraAlt,
    ),

    /** Peer-to-peer and server synchronization status. */
    SYNC(
        labelRes = Res.string.nav_sync,
        icon = Icons.Rounded.Sync,
    ),

    /** CSV and report export screen. */
    EXPORT(
        labelRes = Res.string.nav_export,
        icon = Icons.Rounded.FileDownload,
    ),
}
