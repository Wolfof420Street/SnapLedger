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

import com.wolf.snapledger.data.sync.SyncCoordinator
import com.wolf.snapledger.data.sync.UnsupportedLanHubGateway
import com.wolf.snapledger.domain.ai.ExtractionResult
import com.wolf.snapledger.domain.ai.ReceiptExtractor
import com.wolf.snapledger.domain.ai.ReceiptInput
import com.wolf.snapledger.domain.model.PairingPayload
import com.wolf.snapledger.domain.model.ParsedReceipt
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class CaptureImagePersistenceTest {
    private val testDispatcher = UnconfinedTestDispatcher()
    private val clock =
        object : Clock {
            override fun now(): Instant = Instant.fromEpochMilliseconds(4_000L)
        }
    private lateinit var repository: InMemoryLedgerRepository

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        repository = InMemoryLedgerRepository(clock)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun when_image_store_save_fails_then_does_not_save_dangling_entry() =
        runTest {
            val failingStore =
                object : ReceiptImageStore {
                    override suspend fun save(
                        fileName: String,
                        bytes: ByteArray,
                    ) = Result.failure<Unit>(IllegalStateException("Disk full"))

                    override suspend fun read(fileName: String) = null

                    override suspend fun exists(fileName: String) = false

                    override suspend fun delete(fileName: String) = Result.success(Unit)
                }
            val vm = createViewModel(failingStore)
            val validJpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())

            vm.onExtractImage(validJpeg, "image/jpeg")
            vm.onMerchantChange("Java House")
            vm.onAmountChange("500.00")
            vm.onSaveEntry()

            assertEquals(CaptureValidationError.SAVE_FAILED, vm.uiState.value.validationError)
            assertTrue(repository.observeAllEntries().first().isEmpty())
        }

    @Test
    fun when_image_saved_or_cleared_then_updates_attachment_and_entry_filename() =
        runTest {
            val store = InMemoryReceiptImageStore()
            val vm = createViewModel(store)
            val validJpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())

            vm.onExtractImage(validJpeg, "image/jpeg")
            assertEquals(
                "id-1.jpg",
                vm.uiState.value.attachedImage
                    ?.fileName,
            )
            vm.onClearAttachedImage()
            assertNull(vm.uiState.value.attachedImage)

            vm.onExtractImage(validJpeg, "image/jpeg")
            vm.onMerchantChange("Java House")
            vm.onAmountChange("500.00")
            vm.onSaveEntry()

            val saved = repository.observeAllEntries().first().single()
            assertEquals("id-2.jpg", saved.receiptFileName)
            assertTrue(store.exists("id-2.jpg"))
        }

    private fun createViewModel(imageStore: ReceiptImageStore): CaptureViewModel {
        val hub = UnsupportedLanHubGateway()
        val pairingStore =
            object : PairingConfigStore {
                override fun observePairingPayload(): Flow<PairingPayload?> = MutableStateFlow(null)

                override suspend fun savePairingPayload(payload: PairingPayload) = Result.success(Unit)

                override suspend fun clearPairingPayload() = Result.success(Unit)
            }
        val syncClient =
            object : SyncClient {
                override suspend fun testConnection(payload: PairingPayload) = Result.success(HealthResponse("H", 0, 1))

                override suspend fun syncOnce(payload: PairingPayload) = Result.success(SyncReport(0, 0, 0))

                override fun observeRemoteEvents(payload: PairingPayload): Flow<SyncEvent> = MutableSharedFlow()
            }
        val extractor =
            object : ReceiptExtractor {
                override suspend fun extract(input: ReceiptInput) =
                    Result.success(
                        ExtractionResult(
                            parsedReceipt = ParsedReceipt("Java House", 50_000L, "KES", confidence = 0.9f),
                            sourceLabel = "Gemini",
                            needsAmountReview = true,
                        ),
                    )
            }
        var nextId = 0
        val coordinator = SyncCoordinator(pairingStore, syncClient, hub, clock, testDispatcher)
        return CaptureViewModel(
            repository = repository,
            receiptExtractor = extractor,
            lanHubGateway = hub,
            syncCoordinator = coordinator,
            idGenerator = IdGenerator { "id-${++nextId}" },
            clock = clock,
            receiptImageStore = imageStore,
        )
    }
}
