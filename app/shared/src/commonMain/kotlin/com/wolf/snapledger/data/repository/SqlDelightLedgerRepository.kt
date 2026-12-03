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

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.wolf.snapledger.data.database.SnapLedgerDatabase
import com.wolf.snapledger.data.mapper.toDomain
import com.wolf.snapledger.domain.model.ExpenseCategory
import com.wolf.snapledger.domain.model.LedgerEntry
import com.wolf.snapledger.domain.model.LedgerSummary
import com.wolf.snapledger.domain.model.SyncStatus
import com.wolf.snapledger.domain.repository.LedgerRepository
import com.wolf.snapledger.domain.sync.LastWriteWins
import com.wolf.snapledger.domain.util.suspendRunCatching
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlin.time.Clock

/**
 * SQLDelight-backed implementation of [LedgerRepository].
 *
 * @property database Generated [SnapLedgerDatabase] instance.
 * @property ioDispatcher [CoroutineDispatcher] used for database reads and writes.
 * @property clock [Clock] used to timestamp soft-delete tombstones.
 */
class SqlDelightLedgerRepository(
    private val database: SnapLedgerDatabase,
    private val ioDispatcher: CoroutineDispatcher,
    private val clock: Clock,
) : LedgerRepository {
    private val queries = database.snapLedgerQueries

    override fun observeAllEntries(): Flow<List<LedgerEntry>> =
        queries
            .selectAll()
            .asFlow()
            .mapToList(ioDispatcher)
            .map { rows -> rows.map { it.toDomain() } }

    override fun observeEntriesByCategory(category: ExpenseCategory): Flow<List<LedgerEntry>> =
        queries
            .selectByCategory(category.name)
            .asFlow()
            .mapToList(ioDispatcher)
            .map { rows -> rows.map { it.toDomain() } }

    override fun observeSummary(): Flow<LedgerSummary> =
        observeAllEntries().map { entries -> LedgerSummary.from(entries) }

    override suspend fun getPendingSyncEntries(): List<LedgerEntry> =
        withContext(ioDispatcher) {
            queries.selectPendingSync().executeAsList().map { it.toDomain() }
        }

    override suspend fun getAllEntriesForSync(): List<LedgerEntry> =
        withContext(ioDispatcher) {
            queries.selectAllForSync().executeAsList().map { it.toDomain() }
        }

    override suspend fun upsertEntry(entry: LedgerEntry): Result<Unit> =
        suspendRunCatching {
            withContext(ioDispatcher) {
                insertOrReplace(entry)
            }
        }

    override suspend fun upsertAllByLastWriteWins(entries: List<LedgerEntry>): Result<Int> =
        suspendRunCatching {
            withContext(ioDispatcher) {
                database.transactionWithResult {
                    var appliedCount = 0
                    for (incoming in entries) {
                        val existing = queries.selectById(incoming.id).executeAsOneOrNull()?.toDomain()
                        if (LastWriteWins.shouldApply(existing, incoming)) {
                            insertOrReplace(incoming.copy(syncStatus = SyncStatus.SYNCED))
                            appliedCount++
                        }
                    }
                    appliedCount
                }
            }
        }

    override suspend fun markEntriesSynced(pushed: List<LedgerEntry>): Result<Unit> =
        suspendRunCatching {
            withContext(ioDispatcher) {
                database.transaction {
                    for (entry in pushed) {
                        queries.markSyncedIfUnchanged(
                            id = entry.id,
                            updated_at_epoch_ms = entry.updatedAtEpochMs,
                        )
                    }
                }
            }
        }

    override suspend fun deleteEntry(id: String): Result<Unit> =
        suspendRunCatching {
            withContext(ioDispatcher) {
                database.transaction {
                    val existing = queries.selectById(id).executeAsOneOrNull() ?: return@transaction
                    val tombstone =
                        existing.toDomain().copy(
                            isDeleted = true,
                            syncStatus = SyncStatus.PENDING_SYNC,
                            updatedAtEpochMs = clock.now().toEpochMilliseconds(),
                        )
                    insertOrReplace(tombstone)
                }
            }
        }

    private fun insertOrReplace(entry: LedgerEntry) {
        queries.upsertEntry(
            id = entry.id,
            merchant = entry.merchant,
            amount_cents = entry.amountCents,
            currency = entry.currency,
            category = entry.category.name,
            transaction_date_epoch_ms = entry.transactionDateEpochMs,
            notes = entry.notes,
            receipt_file_name = entry.receiptFileName,
            is_billable = if (entry.isBillable) 1L else 0L,
            is_deleted = if (entry.isDeleted) 1L else 0L,
            sync_status = entry.syncStatus.name,
            updated_at_epoch_ms = entry.updatedAtEpochMs,
        )
    }
}
