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
package com.wolf.snapledger.domain.repository

import com.wolf.snapledger.domain.model.ExpenseCategory
import com.wolf.snapledger.domain.model.LedgerEntry
import com.wolf.snapledger.domain.model.SyncStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant

class InMemoryLedgerRepositoryTest {
    private val fakeClock = FakeClock(50_000L)
    private val repository = InMemoryLedgerRepository(clock = fakeClock)

    @Test
    fun when_lww_receives_newer_older_and_equal_then_applies_only_newer_and_marks_synced() =
        runTest {
            // Given
            val local = entry(id = "e1", merchant = "Local", updatedAt = 2_000L, syncStatus = SyncStatus.PENDING_SYNC)
            repository.upsertEntry(local).getOrThrow()

            // When
            val ignored =
                repository
                    .upsertAllByLastWriteWins(
                        listOf(
                            local.copy(merchant = "Older", updatedAtEpochMs = 1_000L),
                            local.copy(merchant = "Equal", updatedAtEpochMs = 2_000L),
                        ),
                    ).getOrThrow()
            val applied =
                repository
                    .upsertAllByLastWriteWins(
                        listOf(local.copy(merchant = "Newer", updatedAtEpochMs = 3_000L)),
                    ).getOrThrow()

            // Then
            assertEquals(0, ignored)
            assertEquals(1, applied)
            val stored = repository.observeAllEntries().first().single()
            assertEquals("Newer", stored.merchant)
            assertEquals(SyncStatus.SYNCED, stored.syncStatus)
        }

    @Test
    fun when_soft_deleting_then_hides_from_observe_and_retains_tombstone_for_sync() =
        runTest {
            // Given
            repository.upsertEntry(entry(id = "e1", updatedAt = 1_000L, syncStatus = SyncStatus.SYNCED)).getOrThrow()

            // When
            repository.deleteEntry("e1").getOrThrow()

            // Then
            assertTrue(repository.observeAllEntries().first().isEmpty())
            val pending = repository.getPendingSyncEntries()
            assertEquals(1, pending.size)
            assertTrue(pending.single().isDeleted)
            assertEquals(50_000L, pending.single().updatedAtEpochMs)
            assertEquals(1, repository.getAllEntriesForSync().size)
        }

    @Test
    fun when_marking_entries_synced_then_only_unchanged_timestamps_transition() =
        runTest {
            // Given
            val e1 = entry(id = "e1", updatedAt = 1_000L, syncStatus = SyncStatus.PENDING_SYNC)
            val e2 = entry(id = "e2", updatedAt = 2_000L, syncStatus = SyncStatus.PENDING_SYNC)
            repository.upsertEntry(e1).getOrThrow()
            repository.upsertEntry(e2).getOrThrow()

            // When
            repository.markEntriesSynced(listOf(e1, e2.copy(updatedAtEpochMs = 1_500L))).getOrThrow()
            val byId = repository.observeAllEntries().first().associateBy { it.id }

            // Then
            assertEquals(SyncStatus.SYNCED, byId["e1"]?.syncStatus)
            assertEquals(SyncStatus.PENDING_SYNC, byId["e2"]?.syncStatus)
        }

    private fun entry(
        id: String,
        merchant: String = "Vendor",
        updatedAt: Long = 1_000L,
        syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY,
    ): LedgerEntry =
        LedgerEntry(
            id = id,
            merchant = merchant,
            amountCents = 1_500L,
            currency = "USD",
            category = ExpenseCategory.OFFICE,
            transactionDateEpochMs = 1_000L,
            syncStatus = syncStatus,
            updatedAtEpochMs = updatedAt,
        )

    private class FakeClock(
        var epochMs: Long,
    ) : Clock {
        override fun now(): Instant = Instant.fromEpochMilliseconds(epochMs)
    }
}
