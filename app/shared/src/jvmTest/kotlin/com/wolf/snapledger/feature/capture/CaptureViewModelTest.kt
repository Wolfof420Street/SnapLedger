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
package com.wolf.snapledger.feature.capture

import com.wolf.snapledger.data.sync.LanHubGateway
import com.wolf.snapledger.data.sync.LanHubState
import com.wolf.snapledger.data.sync.SyncCoordinator
import com.wolf.snapledger.data.sync.UnsupportedLanHubGateway
import com.wolf.snapledger.domain.ai.ExtractionFailure
import com.wolf.snapledger.domain.ai.ExtractionResult
import com.wolf.snapledger.domain.ai.ReceiptExtractor
import com.wolf.snapledger.domain.ai.ReceiptInput
import com.wolf.snapledger.domain.model.ExpenseCategory
import com.wolf.snapledger.domain.model.PairingPayload
import com.wolf.snapledger.domain.model.ParsedReceipt
import com.wolf.snapledger.domain.model.SyncStatus
import com.wolf.snapledger.domain.parser.ReceiptTextParser
import com.wolf.snapledger.domain.repository.InMemoryLedgerRepository
import com.wolf.snapledger.domain.repository.InMemoryReceiptImageStore
import com.wolf.snapledger.domain.repository.ReceiptImageStore
import com.wolf.snapledger.domain.sync.HealthResponse
import com.wolf.snapledger.domain.sync.PairingConfigStore
import com.wolf.snapledger.domain.sync.SyncClient
import com.wolf.snapledger.domain.sync.SyncEvent
import com.wolf.snapledger.domain.sync.SyncReport
import com.wolf.snapledger.domain.util.IdGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class CaptureViewModelTest {
    private val testDispatcher = UnconfinedTestDispatcher()
    private val fakeClock = FakeClock()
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
    fun when_loading_mpesa_and_usd_samples_then_auto_parse_populates_fields() {
        val vm = createViewModel(UnsupportedLanHubGateway(), FakeSyncClient())

        vm.onLoadSample(CaptureSamples.MPESA_SAMPLE_SMS)
        assertEquals("JAVA HOUSE", vm.uiState.value.merchant)
        assertEquals("1450.00", vm.uiState.value.amountText)
        assertEquals("KES", vm.uiState.value.currency)

        vm.onLoadSample(CaptureSamples.USD_RECEIPT_SAMPLE)
        assertEquals("ACME CLOUD HARDWARE", vm.uiState.value.merchant)
        assertEquals("31.32", vm.uiState.value.amountText)
        assertEquals("USD", vm.uiState.value.currency)
    }

    @Test
    fun when_saving_blank_merchant_or_invalid_amount_then_sets_validation_error() {
        val vm = createViewModel(UnsupportedLanHubGateway(), FakeSyncClient())
        vm.onSaveEntry()
        assertEquals(CaptureValidationError.BLANK_MERCHANT, vm.uiState.value.validationError)

        vm.onRawTextChange("TEST")
        vm.onCurrencyChange("USD")
        vm.onCategoryChange(com.wolf.snapledger.domain.model.ExpenseCategory.SOFTWARE)
        vm.onBillableChange(true)
        vm.onNotesChange("license")
        vm.onMerchantChange("Coffee")
        vm.onAmountChange("-5")
        vm.onSaveEntry()
        assertEquals(CaptureValidationError.INVALID_AMOUNT, vm.uiState.value.validationError)
    }

    @Test
    fun when_saving_on_spoke_then_persists_pending_requests_sync_and_clears_form() =
        runTest {
            val syncClient = FakeSyncClient()
            val vm = createViewModel(UnsupportedLanHubGateway(), syncClient)

            vm.onMerchantChange("Java House")
            vm.onAmountChange("1450.00")
            vm.onSaveEntry()

            val saved = repository.observeAllEntries().first().single()
            assertEquals(SyncStatus.PENDING_SYNC, saved.syncStatus)
            assertEquals(145_000L, saved.amountCents)
            assertEquals(1, syncClient.syncCalls)
            assertEquals("", vm.uiState.value.merchant)
            assertTrue(vm.uiState.value.lastSavedEntryId != null)
        }

    @Test
    fun when_saving_on_hub_then_persists_synced_and_notifies_entries_changed() =
        runTest {
            val hub = FakeHubGateway()
            val vm = createViewModel(hub, FakeSyncClient())

            vm.onMerchantChange("Hub Office")
            vm.onAmountChange("500.00")
            vm.onSaveEntry()

            val saved = repository.observeAllEntries().first().single()
            assertEquals(SyncStatus.SYNCED, saved.syncStatus)
            assertEquals(1, hub.notifyCount)
        }

    @Test
    fun when_extracting_image_succeeds_then_populates_currency_review_banner_and_clears_on_edit() =
        runTest {
            val fakeExtractor =
                FakeReceiptExtractor(
                    nextResult =
                        Result.success(
                            ExtractionResult(
                                parsedReceipt =
                                    ParsedReceipt(
                                        merchant = "Tokyo Station",
                                        amountCents = 120_000L,
                                        currency = "JPY",
                                        confidence = 0.9f,
                                    ),
                                category = ExpenseCategory.TRAVEL,
                                sourceLabel = "Gemini",
                                needsAmountReview = true,
                            ),
                        ),
                )
            val vm = createViewModel(UnsupportedLanHubGateway(), FakeSyncClient(), fakeExtractor)

            vm.onExtractImage(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte()), "image/jpeg")

            assertEquals("Tokyo Station", vm.uiState.value.merchant)
            assertEquals("JPY", vm.uiState.value.currency)
            assertTrue("JPY" in vm.uiState.value.availableCurrencies)
            assertEquals("Gemini", vm.uiState.value.extractionSourceLabel)
            assertTrue(vm.uiState.value.needsAmountReview)

            vm.onAmountChange("1200.00")
            assertFalse(vm.uiState.value.needsAmountReview)
        }

    @Test
    fun when_extraction_fails_or_is_cancelled_then_updates_ui_state_cleanly() =
        runTest {
            val failingExtractor = FakeReceiptExtractor(nextResult = Result.failure(ExtractionFailure.NotAReceipt()))
            val vm = createViewModel(UnsupportedLanHubGateway(), FakeSyncClient(), failingExtractor)
            vm.onExtractImage(byteArrayOf(1, 2, 3), "image/jpeg")
            assertEquals(ExtractionUiError.NOT_A_RECEIPT, vm.uiState.value.extractionError)

            val slowExtractor = FakeReceiptExtractor(delayMs = 5_000L)
            val slowVm = createViewModel(UnsupportedLanHubGateway(), FakeSyncClient(), slowExtractor)
            slowVm.onRawTextChange("Slow receipt")
            slowVm.onAutoParseRawText()
            assertTrue(slowVm.uiState.value.isExtracting)
            slowVm.onCancelExtraction()
            assertFalse(slowVm.uiState.value.isExtracting)
        }

    private fun createViewModel(
        hub: LanHubGateway,
        syncClient: SyncClient,
        extractor: ReceiptExtractor = FakeReceiptExtractor(),
        imageStore: ReceiptImageStore = InMemoryReceiptImageStore(),
    ): CaptureViewModel {
        val coordinator = SyncCoordinator(FakePairingStore(), syncClient, hub, fakeClock, testDispatcher)
        return CaptureViewModel(
            repository = repository,
            receiptExtractor = extractor,
            lanHubGateway = hub,
            syncCoordinator = coordinator,
            idGenerator = IdGenerator { "cap-1" },
            clock = fakeClock,
            receiptImageStore = imageStore,
        )
    }

    private class FakeReceiptExtractor(
        private val nextResult: Result<ExtractionResult>? = null,
        private val delayMs: Long = 0L,
    ) : ReceiptExtractor {
        private val parser = ReceiptTextParser()

        override suspend fun extract(input: ReceiptInput): Result<ExtractionResult> {
            if (delayMs > 0L) delay(delayMs)
            nextResult?.let { return it }
            val text = (input as? ReceiptInput.Text)?.text.orEmpty()
            return Result.success(
                ExtractionResult(
                    parsedReceipt = parser.parse(text),
                    sourceLabel = "Offline Parser",
                    needsAmountReview = false,
                ),
            )
        }
    }

    private class FakeClock : Clock {
        override fun now(): Instant = Instant.fromEpochMilliseconds(4_000L)
    }

    private class FakePairingStore : PairingConfigStore {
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
            return Result.success(SyncReport(1, 1, 0))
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
