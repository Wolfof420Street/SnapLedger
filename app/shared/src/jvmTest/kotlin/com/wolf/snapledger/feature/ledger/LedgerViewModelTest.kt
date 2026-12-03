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
package com.wolf.snapledger.feature.ledger

import com.wolf.snapledger.data.sync.LanHubGateway
import com.wolf.snapledger.data.sync.LanHubState
import com.wolf.snapledger.data.sync.SyncCoordinator
import com.wolf.snapledger.data.sync.UnsupportedLanHubGateway
import com.wolf.snapledger.domain.model.ExpenseCategory
import com.wolf.snapledger.domain.model.LedgerEntry
import com.wolf.snapledger.domain.model.PairingPayload
import com.wolf.snapledger.domain.model.SyncStatus
import com.wolf.snapledger.domain.repository.InMemoryLedgerRepository
import com.wolf.snapledger.domain.sync.HealthResponse
import com.wolf.snapledger.domain.sync.PairingConfigStore
import com.wolf.snapledger.domain.sync.SyncClient
import com.wolf.snapledger.domain.sync.SyncEvent
import com.wolf.snapledger.domain.sync.SyncReport
import com.wolf.snapledger.domain.util.IdGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class LedgerViewModelTest {
    private val testDispatcher = UnconfinedTestDispatcher()
    private val fakeClock = FakeClock(1_000L)
    private lateinit var repository: InMemoryLedgerRepository

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repository = InMemoryLedgerRepository(fakeClock)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun when_searching_and_filtering_by_category_then_narrows_visible_entries() =
        runTest {
            repository.upsertEntry(entry("1", "Java House", ExpenseCategory.MEALS, notes = "lunch"))
            repository.upsertEntry(entry("2", "Kenya Airways", ExpenseCategory.TRAVEL, notes = "flight"))
            val vm = createViewModel(UnsupportedLanHubGateway(), FakeSyncClient())
            val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

            vm.onSearchQueryChange("java")
            assertEquals(
                listOf("1"),
                vm.uiState.value.entries
                    .map { it.id },
            )

            vm.onSearchQueryChange("")
            vm.onCategoryFilterSelected(ExpenseCategory.TRAVEL)
            assertEquals(
                listOf("2"),
                vm.uiState.value.entries
                    .map { it.id },
            )
            collector.cancel()
        }

    @Test
    fun when_toggling_billable_and_deleting_on_spoke_then_bumps_timestamp_and_requests_sync() =
        runTest {
            repository.upsertEntry(entry("1", "Cafe", ExpenseCategory.MEALS, updatedAt = 1_000L))
            val syncClient = FakeSyncClient()
            val vm = createViewModel(UnsupportedLanHubGateway(), syncClient)
            val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

            fakeClock.epochMs = 5_000L
            vm.onSelectEntry(
                vm.uiState.value.entries
                    .single(),
            )
            vm.onSaveEntryEdits("1", ExpenseCategory.TRAVEL, true, "client trip")

            val updated = repository.observeAllEntries().first().single()
            assertTrue(updated.isBillable)
            assertEquals(ExpenseCategory.TRAVEL, updated.category)
            assertEquals(5_000L, updated.updatedAtEpochMs)
            assertEquals(SyncStatus.PENDING_SYNC, updated.syncStatus)
            assertEquals(1, syncClient.syncCalls)

            fakeClock.epochMs = 8_000L
            vm.onDeleteEntry("1")
            assertTrue(repository.observeAllEntries().first().isEmpty())
            assertEquals(2, syncClient.syncCalls)
            collector.cancel()
        }

    @Test
    fun when_editing_on_hub_then_marks_synced_and_notifies_peers() =
        runTest {
            repository.upsertEntry(entry("1", "Cafe", ExpenseCategory.MEALS, updatedAt = 1_000L))
            val hub = FakeHubGateway()
            val vm = createViewModel(hub, FakeSyncClient())
            val collector = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

            fakeClock.epochMs = 6_000L
            vm.onSelectEntry(
                vm.uiState.value.entries
                    .single(),
            )
            vm.onDismissDetail()
            assertEquals(null, vm.uiState.value.selectedEntry)

            vm.onSaveEntryEdits("1", ExpenseCategory.OFFICE, true, "supplies")
            val updated = repository.observeAllEntries().first().single()
            assertEquals(SyncStatus.SYNCED, updated.syncStatus)
            assertEquals(1, hub.notifyCount)

            vm.onLoadSampleEntries()
            assertEquals(7, repository.observeAllEntries().first().size)
            collector.cancel()
        }

    private fun createViewModel(
        hubGateway: LanHubGateway,
        syncClient: SyncClient,
    ): LedgerViewModel {
        val store = FakePairingConfigStore()
        val coordinator = SyncCoordinator(store, syncClient, hubGateway, fakeClock, testDispatcher)
        var counter = 0
        return LedgerViewModel(repository, hubGateway, coordinator, IdGenerator { "id-${++counter}" }, fakeClock)
    }

    private fun entry(
        id: String,
        merchant: String,
        category: ExpenseCategory,
        notes: String = "",
        updatedAt: Long = 1_000L,
    ): LedgerEntry =
        LedgerEntry(
            id = id,
            merchant = merchant,
            amountCents = 1_000L,
            currency = "KES",
            category = category,
            transactionDateEpochMs = 1_000L,
            notes = notes,
            updatedAtEpochMs = updatedAt,
        )

    private class FakeClock(
        var epochMs: Long,
    ) : Clock {
        override fun now(): Instant = Instant.fromEpochMilliseconds(epochMs)
    }

    private class FakePairingConfigStore : PairingConfigStore {
        private val flow = MutableStateFlow<PairingPayload?>(PairingPayload("127.0.0.1", 8765, "ABCD-2345", "Hub"))

        override fun observePairingPayload(): Flow<PairingPayload?> = flow

        override suspend fun savePairingPayload(payload: PairingPayload) = Result.success(Unit)

        override suspend fun clearPairingPayload() = Result.success(Unit)
    }

    private class FakeSyncClient : SyncClient {
        var syncCalls = 0

        override suspend fun testConnection(payload: PairingPayload) = Result.success(HealthResponse("Hub", 0, 1))

        override suspend fun syncOnce(payload: PairingPayload): Result<SyncReport> {
            syncCalls++
            return Result.success(SyncReport(0, 0, 0))
        }

        override fun observeRemoteEvents(payload: PairingPayload): Flow<SyncEvent> = MutableSharedFlow()
    }

    private class FakeHubGateway : LanHubGateway {
        var notifyCount = 0
        override val isHubSupported: Boolean = true
        override val state: StateFlow<LanHubState> = MutableStateFlow<LanHubState>(LanHubState.Stopped).asStateFlow()

        override suspend fun start(port: Int) = Unit

        override fun stop() = Unit

        override suspend fun regenerateToken() = Unit

        override fun notifyEntriesChanged() {
            notifyCount++
        }
    }
}
