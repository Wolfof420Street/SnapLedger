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

import com.wolf.snapledger.domain.model.ExpenseCategory
import com.wolf.snapledger.domain.model.LedgerEntry
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LastWriteWinsTest {
    @Test
    fun when_existing_is_null_then_should_apply_returns_true() {
        assertTrue(LastWriteWins.shouldApply(existing = null, incoming = entry(updatedAt = 1_000L)))
    }

    @Test
    fun when_incoming_is_newer_then_should_apply_returns_true() {
        val existing = entry(updatedAt = 1_000L)
        val incoming = entry(updatedAt = 2_000L)
        assertTrue(LastWriteWins.shouldApply(existing, incoming))
    }

    @Test
    fun when_incoming_is_older_or_equal_then_should_apply_returns_false() {
        val existing = entry(updatedAt = 2_000L)
        assertFalse(LastWriteWins.shouldApply(existing, entry(updatedAt = 2_000L)))
        assertFalse(LastWriteWins.shouldApply(existing, entry(updatedAt = 1_000L)))
    }

    private fun entry(updatedAt: Long): LedgerEntry =
        LedgerEntry(
            id = "e1",
            merchant = "Coffee",
            amountCents = 500L,
            currency = "USD",
            category = ExpenseCategory.MEALS,
            transactionDateEpochMs = 1_000L,
            updatedAtEpochMs = updatedAt,
        )
}
