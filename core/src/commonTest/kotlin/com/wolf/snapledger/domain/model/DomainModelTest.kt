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
package com.wolf.snapledger.domain.model

import com.wolf.snapledger.domain.util.DefaultIdGenerator
import com.wolf.snapledger.domain.util.suspendRunCatching
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class DomainModelTest {
    @Test
    fun when_computing_summary_from_empty_list_then_returns_zeros_and_default_currency() {
        // When
        val summary = LedgerSummary.from(emptyList())

        // Then
        assertEquals(0L, summary.totalAmountCents)
        assertEquals(0L, summary.billableAmountCents)
        assertEquals(0, summary.pendingSyncCount)
        assertEquals(0, summary.entryCount)
        assertEquals("USD", summary.primaryCurrency)
    }

    @Test
    fun when_computing_summary_with_tied_currencies_then_breaks_tie_alphabetically() {
        // Given
        val entries =
            listOf(
                sampleEntry(id = "1", currency = "USD", amountCents = 1000L, isBillable = true),
                sampleEntry(id = "2", currency = "EUR", amountCents = 2500L, isBillable = false),
                sampleEntry(
                    id = "3",
                    currency = "USD",
                    amountCents = 500L,
                    isDeleted = true,
                    syncStatus = SyncStatus.PENDING_SYNC,
                ),
            )

        // When
        val summary = LedgerSummary.from(entries)

        // Then
        assertEquals("EUR", summary.primaryCurrency)
        assertEquals(2500L, summary.totalAmountCents)
        assertEquals(0L, summary.billableAmountCents)
        assertEquals(1, summary.entryCount)
        assertEquals(1, summary.pendingSyncCount)
    }

    @Test
    fun when_calling_pairing_payload_to_string_then_session_token_is_redacted() {
        // Given
        val payload =
            PairingPayload(
                hostIp = "192.168.1.42",
                port = 8443,
                sessionToken = "super-secret-token-999",
                desktopName = "Workstation",
            )

        // When
        val rendered = payload.toString()

        // Then
        assertFalse(rendered.contains("super-secret-token-999"))
        assertTrue(rendered.contains("192.168.1.42"))
        assertTrue(rendered.contains("Workstation"))
    }

    @Test
    fun when_generating_ids_then_returns_distinct_non_blank_strings() {
        // Given
        val generator = DefaultIdGenerator()

        // When
        val first = generator.generate()
        val second = generator.generate()

        // Then
        assertTrue(first.isNotBlank())
        assertNotEquals(first, second)
    }

    @Test
    fun when_suspend_run_catching_throws_cancellation_then_rethrows_cancellation() =
        runTest {
            assertFailsWith<CancellationException> {
                suspendRunCatching {
                    throw CancellationException("cancelled")
                }
            }
        }

    @Test
    fun when_suspend_run_catching_throws_runtime_error_then_returns_failure_result() =
        runTest {
            val result =
                suspendRunCatching<Unit> {
                    error("boom")
                }
            assertTrue(result.isFailure)
        }

    private fun sampleEntry(
        id: String,
        currency: String,
        amountCents: Long,
        isBillable: Boolean = false,
        isDeleted: Boolean = false,
        syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY,
    ): LedgerEntry =
        LedgerEntry(
            id = id,
            merchant = "Merchant $id",
            amountCents = amountCents,
            currency = currency,
            category = ExpenseCategory.TRAVEL,
            transactionDateEpochMs = 1_000L,
            isBillable = isBillable,
            isDeleted = isDeleted,
            syncStatus = syncStatus,
            updatedAtEpochMs = 1_000L,
        )
}
