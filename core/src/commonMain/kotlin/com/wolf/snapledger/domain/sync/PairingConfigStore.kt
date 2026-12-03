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

import com.wolf.snapledger.domain.model.PairingPayload
import kotlinx.coroutines.flow.Flow

/**
 * Persistent local store for the paired desktop host [PairingPayload].
 */
interface PairingConfigStore {
    /** Observes the currently saved [PairingPayload], or `null` if unpaired. */
    fun observePairingPayload(): Flow<PairingPayload?>

    /** Persists [payload] as the active pairing configuration. */
    suspend fun savePairingPayload(payload: PairingPayload): Result<Unit>

    /** Removes any saved pairing configuration. */
    suspend fun clearPairingPayload(): Result<Unit>
}
