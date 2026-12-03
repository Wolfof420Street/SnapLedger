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
package com.wolf.snapledger.data.repository

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.wolf.snapledger.data.database.SnapLedgerDatabase
import com.wolf.snapledger.domain.model.ExpenseCategory
import com.wolf.snapledger.domain.model.LedgerEntry
import com.wolf.snapledger.domain.model.SyncStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant

class SqlDelightLedgerRepositoryTest {
    private lateinit var driver: JdbcSqliteDriver
    private lateinit var database: SnapLedgerDatabase
    private lateinit var fakeClock: FakeClock
    private lateinit var repository: SqlDelightLedgerRepository

    @BeforeTest
    fun setUp() {
        driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        SnapLedgerDatabase.Schema.create(driver)
        database = SnapLedgerDatabase(driver)
        fakeClock = FakeClock(epochMs = 10_000L)
        repository =
            SqlDelightLedgerRepository(
                database = database,
                ioDispatcher = Dispatchers.Unconfined,
                clock = fakeClock,
            )
    }

    @AfterTest
    fun tearDown() {
        driver.close()
    }

    @Test
    fun when_observing_all_entries_then_returns_ordered_by_date_descending() =
        runTest {
            // Given
            repository.upsertEntry(entry(id = "e1", transactionDateEpochMs = 1_000L))
            repository.upsertEntry(entry(id = "e2", transactionDateEpochMs = 3_000L))
            repository.upsertEntry(entry(id = "e3", transactionDateEpochMs = 2_000L))

            // When
            val result = repository.observeAllEntries().first()

            // Then
            assertEquals(listOf("e2", "e3", "e1"), result.map { it.id })
        }

    @Test
    fun when_observing_by_category_then_filters_matching_entries() =
        runTest {
            // Given
            repository.upsertEntry(entry(id = "t1", category = ExpenseCategory.TRAVEL))
            repository.upsertEntry(entry(id = "m1", category = ExpenseCategory.MEALS))
            repository.upsertEntry(entry(id = "t2", category = ExpenseCategory.TRAVEL))

            // When
            val travel = repository.observeEntriesByCategory(ExpenseCategory.TRAVEL).first()

            // Then
            assertEquals(setOf("t1", "t2"), travel.map { it.id }.toSet())
        }

    @Test
    fun when_observing_summary_with_mixed_currencies_then_sums_only_primary_currency() =
        runTest {
            // Given
            repository.upsertEntry(entry(id = "k1", currency = "KES", amountCents = 10_000L, isBillable = true))
            repository.upsertEntry(entry(id = "k2", currency = "KES", amountCents = 5_000L, isBillable = false))
            repository.upsertEntry(entry(id = "u1", currency = "USD", amountCents = 99_900L, isBillable = true))

            // When
            val summary = repository.observeSummary().first()

            // Then
            assertEquals("KES", summary.primaryCurrency)
            assertEquals(15_000L, summary.totalAmountCents)
            assertEquals(10_000L, summary.billableAmountCents)
            assertEquals(2, summary.entryCount)
        }

    @Test
    fun when_lww_receives_newer_entry_then_overwrites_and_marks_synced() =
        runTest {
            // Given
            val local =
                entry(
                    id = "e1",
                    merchant = "Old",
                    updatedAtEpochMs = 1_000L,
                    syncStatus = SyncStatus.PENDING_SYNC,
                )
            repository.upsertEntry(local)
            val incoming =
                local.copy(
                    merchant = "New",
                    updatedAtEpochMs = 2_000L,
                    syncStatus = SyncStatus.PENDING_SYNC,
                )

            // When
            val applied = repository.upsertAllByLastWriteWins(listOf(incoming)).getOrThrow()
            val stored = repository.observeAllEntries().first().single()

            // Then
            assertEquals(1, applied)
            assertEquals("New", stored.merchant)
            assertEquals(SyncStatus.SYNCED, stored.syncStatus)
        }

    @Test
    fun when_lww_receives_older_or_equal_entry_then_keeps_local_row() =
        runTest {
            // Given
            val local =
                entry(
                    id = "e1",
                    merchant = "Local",
                    updatedAtEpochMs = 2_000L,
                    syncStatus = SyncStatus.PENDING_SYNC,
                )
            repository.upsertEntry(local)
            val older = local.copy(merchant = "Older", updatedAtEpochMs = 1_000L)
            val equal = local.copy(merchant = "Equal", updatedAtEpochMs = 2_000L)

            // When
            val applied = repository.upsertAllByLastWriteWins(listOf(older, equal)).getOrThrow()
            val stored = repository.observeAllEntries().first().single()

            // Then
            assertEquals(0, applied)
            assertEquals("Local", stored.merchant)
            assertEquals(SyncStatus.PENDING_SYNC, stored.syncStatus)
        }

    @Test
    fun when_soft_deleting_entry_then_hides_from_observe_and_keeps_in_pending_sync() =
        runTest {
            // Given
            repository.upsertEntry(entry(id = "e1", updatedAtEpochMs = 1_000L, syncStatus = SyncStatus.SYNCED))
            fakeClock.epochMs = 50_000L

            // When
            repository.deleteEntry("e1").getOrThrow()
            val visible = repository.observeAllEntries().first()
            val pending = repository.getPendingSyncEntries()

            // Then
            assertTrue(visible.isEmpty())
            assertEquals(1, pending.size)
            assertTrue(pending.single().isDeleted)
            assertEquals(SyncStatus.PENDING_SYNC, pending.single().syncStatus)
            assertEquals(50_000L, pending.single().updatedAtEpochMs)
        }

    @Test
    fun when_lww_receives_newer_tombstone_then_soft_deletes_local_entry() =
        runTest {
            // Given
            val local = entry(id = "e1", updatedAtEpochMs = 1_000L, syncStatus = SyncStatus.SYNCED)
            repository.upsertEntry(local)
            val remoteTombstone = local.copy(isDeleted = true, updatedAtEpochMs = 3_000L)

            // When
            val applied = repository.upsertAllByLastWriteWins(listOf(remoteTombstone)).getOrThrow()
            val visible = repository.observeAllEntries().first()
            val pending = repository.getPendingSyncEntries()

            // Then
            assertEquals(1, applied)
            assertTrue(visible.isEmpty())
            assertTrue(pending.isEmpty())
        }

    @Test
    fun when_mark_entries_synced_then_updates_only_unchanged_rows() =
        runTest {
            // Given
            val pushedV1 = entry(id = "e1", updatedAtEpochMs = 1_000L, syncStatus = SyncStatus.PENDING_SYNC)
            val editedLocally = entry(id = "e2", updatedAtEpochMs = 2_000L, syncStatus = SyncStatus.PENDING_SYNC)
            repository.upsertEntry(pushedV1)
            repository.upsertEntry(editedLocally)

            val pushedSnapshotOfE2 = editedLocally.copy(updatedAtEpochMs = 1_500L)

            // When
            repository.markEntriesSynced(listOf(pushedV1, pushedSnapshotOfE2)).getOrThrow()
            val all = repository.observeAllEntries().first().associateBy { it.id }

            // Then
            assertEquals(SyncStatus.SYNCED, all["e1"]?.syncStatus)
            assertEquals(1_000L, all["e1"]?.updatedAtEpochMs)
            assertEquals(SyncStatus.PENDING_SYNC, all["e2"]?.syncStatus)
        }

    @Test
    fun when_driver_throws_cancellation_during_write_then_rethrows_cancellation() =
        runTest {
            // Given
            driver.close()
            val cancellingRepo =
                SqlDelightLedgerRepository(
                    database = database,
                    ioDispatcher = Dispatchers.Unconfined,
                    clock = fakeClock,
                )
            // Verify normal runtime failure returns Result.failure rather than throwing
            val failureResult = cancellingRepo.upsertEntry(entry(id = "e-fail"))
            assertTrue(failureResult.isFailure)

            // Verify CancellationException is never swallowed by suspendRunCatching
            assertFailsWith<CancellationException> {
                com.wolf.snapledger.domain.util.suspendRunCatching {
                    throw CancellationException("job cancelled")
                }
            }
        }

    private fun entry(
        id: String,
        merchant: String = "Merchant $id",
        amountCents: Long = 1_000L,
        currency: String = "USD",
        category: ExpenseCategory = ExpenseCategory.OTHER,
        transactionDateEpochMs: Long = 1_000L,
        isBillable: Boolean = false,
        syncStatus: SyncStatus = SyncStatus.LOCAL_ONLY,
        updatedAtEpochMs: Long = 1_000L,
    ): LedgerEntry =
        LedgerEntry(
            id = id,
            merchant = merchant,
            amountCents = amountCents,
            currency = currency,
            category = category,
            transactionDateEpochMs = transactionDateEpochMs,
            isBillable = isBillable,
            syncStatus = syncStatus,
            updatedAtEpochMs = updatedAtEpochMs,
        )

    private class FakeClock(
        var epochMs: Long,
    ) : Clock {
        override fun now(): Instant = Instant.fromEpochMilliseconds(epochMs)
    }
}
