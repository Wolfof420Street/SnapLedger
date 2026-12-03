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
package com.wolf.snapledger.data.sync

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.wolf.snapledger.data.database.SnapLedgerDatabase
import com.wolf.snapledger.data.repository.SqlDelightLedgerRepository
import com.wolf.snapledger.domain.model.ExpenseCategory
import com.wolf.snapledger.domain.model.LedgerEntry
import com.wolf.snapledger.domain.model.SyncStatus
import com.wolf.snapledger.domain.sync.SyncFailure
import com.wolf.snapledger.sync.host.LanAddressResolver
import com.wolf.snapledger.sync.host.LanHostController
import com.wolf.snapledger.sync.host.LanServerState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant

class EndToEndLanSyncTest {
    private lateinit var hubDriver: JdbcSqliteDriver
    private lateinit var mobileDriver: JdbcSqliteDriver
    private lateinit var hubRepo: SqlDelightLedgerRepository
    private lateinit var mobileRepo: SqlDelightLedgerRepository
    private lateinit var hostController: LanHostController
    private val fakeClock = FakeClock(1_000L)
    private val httpClient = createSnapLedgerHttpClient()
    private lateinit var syncClient: KtorLanSyncClient

    @BeforeTest
    fun setUp() {
        hubDriver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        mobileDriver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        SnapLedgerDatabase.Schema.create(hubDriver)
        SnapLedgerDatabase.Schema.create(mobileDriver)

        hubRepo = SqlDelightLedgerRepository(SnapLedgerDatabase(hubDriver), Dispatchers.Unconfined, fakeClock)
        mobileRepo = SqlDelightLedgerRepository(SnapLedgerDatabase(mobileDriver), Dispatchers.Unconfined, fakeClock)
        hostController =
            LanHostController(
                repository = hubRepo,
                desktopName = "E2EHub",
                addressResolver = LanAddressResolver { "127.0.0.1" },
                clock = fakeClock,
            )
        syncClient = KtorLanSyncClient(httpClient, mobileRepo)
    }

    @AfterTest
    fun tearDown() {
        hostController.stop()
        httpClient.close()
        hubDriver.close()
        mobileDriver.close()
    }

    @Test
    fun when_mobile_creates_entry_and_syncs_then_both_hub_and_mobile_store_synced() =
        runTest {
            hostController.start(port = 0)
            val payload = (hostController.state.value as LanServerState.Running).payload
            val created = entry(id = "m1", merchant = "Cafe", updatedAt = 2_000L, syncStatus = SyncStatus.PENDING_SYNC)
            mobileRepo.upsertEntry(created).getOrThrow()

            val report = syncClient.syncOnce(payload).getOrThrow()
            assertEquals(1, report.pushedCount)
            assertEquals(
                SyncStatus.SYNCED,
                hubRepo
                    .observeAllEntries()
                    .first()
                    .single()
                    .syncStatus,
            )
            assertEquals(
                SyncStatus.SYNCED,
                mobileRepo
                    .observeAllEntries()
                    .first()
                    .single()
                    .syncStatus,
            )
        }

    @Test
    fun when_hub_creates_entry_then_mobile_sync_converges_ignoring_sync_status() =
        runTest {
            hostController.start(port = 0)
            val payload = (hostController.state.value as LanServerState.Running).payload
            val hubEntry =
                entry(
                    id = "h1",
                    merchant = "Desktop Expense",
                    updatedAt = 3_000L,
                    syncStatus = SyncStatus.SYNCED,
                )
            hubRepo.upsertEntry(hubEntry).getOrThrow()

            syncClient.syncOnce(payload).getOrThrow()
            val mobileEntries = mobileRepo.observeAllEntries().first()
            assertEquals(1, mobileEntries.size)
            assertEquals(hubEntry.copy(syncStatus = SyncStatus.SYNCED), mobileEntries.single())
        }

    @Test
    fun when_mobile_soft_deletes_and_syncs_then_hub_hides_entry_via_tombstone() =
        runTest {
            hostController.start(port = 0)
            val payload = (hostController.state.value as LanServerState.Running).payload
            val initial =
                entry(
                    id = "d1",
                    merchant = "ToDelete",
                    updatedAt = 2_000L,
                    syncStatus = SyncStatus.PENDING_SYNC,
                )
            mobileRepo.upsertEntry(initial).getOrThrow()
            syncClient.syncOnce(payload).getOrThrow()

            fakeClock.epochMs = 5_000L
            mobileRepo.deleteEntry("d1").getOrThrow()
            syncClient.syncOnce(payload).getOrThrow()

            assertTrue(hubRepo.observeAllEntries().first().isEmpty())
            assertTrue(mobileRepo.observeAllEntries().first().isEmpty())
        }

    @Test
    fun when_mobile_edits_mid_sync_then_row_stays_pending_and_syncs_on_next_cycle() =
        runTest {
            hostController.start(port = 0)
            val payload = (hostController.state.value as LanServerState.Running).payload
            val v1 = entry(id = "cas-1", merchant = "V1", updatedAt = 2_000L, syncStatus = SyncStatus.PENDING_SYNC)
            mobileRepo.upsertEntry(v1).getOrThrow()

            val pending = mobileRepo.getPendingSyncEntries()
            // Simulate mid-sync edit before markEntriesSynced runs
            val v2 = v1.copy(merchant = "V2-Edited", updatedAtEpochMs = 4_000L, syncStatus = SyncStatus.PENDING_SYNC)
            mobileRepo.upsertEntry(v2).getOrThrow()

            // First markEntriesSynced with stale v1 must leave v2 PENDING_SYNC
            mobileRepo.markEntriesSynced(pending).getOrThrow()
            assertEquals(
                SyncStatus.PENDING_SYNC,
                mobileRepo
                    .observeAllEntries()
                    .first()
                    .single()
                    .syncStatus,
            )

            // Next sync pushes v2 to hub
            val report = syncClient.syncOnce(payload).getOrThrow()
            assertEquals(1, report.pushedCount)
            assertEquals(
                "V2-Edited",
                hubRepo
                    .observeAllEntries()
                    .first()
                    .single()
                    .merchant,
            )
            assertEquals(
                SyncStatus.SYNCED,
                mobileRepo
                    .observeAllEntries()
                    .first()
                    .single()
                    .syncStatus,
            )
        }

    @Test
    fun when_wrong_token_used_then_sync_fails_and_local_status_remains_pending() =
        runTest {
            hostController.start(port = 0)
            val payload = (hostController.state.value as LanServerState.Running).payload
            val pending = entry(id = "u1", merchant = "Local", updatedAt = 2_000L, syncStatus = SyncStatus.PENDING_SYNC)
            mobileRepo.upsertEntry(pending).getOrThrow()

            val error = syncClient.syncOnce(payload.copy(sessionToken = "WRONG-TOKN")).exceptionOrNull()
            assertIs<SyncFailure.Unauthorized>(error)
            assertEquals(
                SyncStatus.PENDING_SYNC,
                mobileRepo
                    .observeAllEntries()
                    .first()
                    .single()
                    .syncStatus,
            )
        }

    private fun entry(
        id: String,
        merchant: String,
        updatedAt: Long,
        syncStatus: SyncStatus,
    ): LedgerEntry =
        LedgerEntry(
            id = id,
            merchant = merchant,
            amountCents = 2_500L,
            currency = "USD",
            category = ExpenseCategory.EQUIPMENT,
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
