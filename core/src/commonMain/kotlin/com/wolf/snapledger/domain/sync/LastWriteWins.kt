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

import com.wolf.snapledger.domain.model.LedgerEntry

/**
 * Pure Last-Write-Wins conflict resolution rule based on `updatedAtEpochMs`.
 */
object LastWriteWins {
    /**
     * Returns `true` if [incoming] should overwrite [existing].
     *
     * Applies when no [existing] entry is present or when `incoming.updatedAtEpochMs > existing.updatedAtEpochMs`.
     * Equal timestamps preserve the local [existing] row.
     */
    fun shouldApply(
        existing: LedgerEntry?,
        incoming: LedgerEntry,
    ): Boolean = existing == null || incoming.updatedAtEpochMs > existing.updatedAtEpochMs
}
