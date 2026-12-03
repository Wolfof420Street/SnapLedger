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
package com.wolf.snapledger.feature.export

import com.wolf.snapledger.domain.model.ExpenseCategory
import com.wolf.snapledger.domain.model.LedgerEntry
import com.wolf.snapledger.domain.repository.InMemoryLedgerRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.TimeZone
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ExportViewModelTest {
    private val testDispatcher = UnconfinedTestDispatcher()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun when_observing_entries_then_csv_excludes_tombstones_and_totals_match_primary_currency() =
        runTest {
            val repo = InMemoryLedgerRepository()
            repo.upsertEntry(entry(id = "1", merchant = "Active", amountCents = 15_000L, isDeleted = false))
            repo.upsertEntry(entry(id = "2", merchant = "DeletedRow", amountCents = 99_000L, isDeleted = true))
            val vm = ExportViewModel(repo, TimeZone.UTC)
            val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

            val state = vm.uiState.value
            assertEquals(1, state.entryCount)
            assertEquals("KES 150.00", state.formattedTotal)
            assertTrue(state.csvText.contains("Active"))
            assertFalse(state.csvText.contains("DeletedRow"))
            job.cancel()
        }

    private fun entry(
        id: String,
        merchant: String,
        amountCents: Long,
        isDeleted: Boolean,
    ): LedgerEntry =
        LedgerEntry(
            id = id,
            merchant = merchant,
            amountCents = amountCents,
            currency = "KES",
            category = ExpenseCategory.OFFICE,
            transactionDateEpochMs = 0L,
            isDeleted = isDeleted,
            updatedAtEpochMs = 1_000L,
        )
}
