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

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToOneOrNull
import com.wolf.snapledger.data.database.SnapLedgerDatabase
import com.wolf.snapledger.domain.model.PairingPayload
import com.wolf.snapledger.domain.sync.PairingConfigStore
import com.wolf.snapledger.domain.sync.SnapJson
import com.wolf.snapledger.domain.util.suspendRunCatching
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * SQLDelight-backed [PairingConfigStore] persisting [PairingPayload] JSON in `app_setting`.
 *
 * @property database Generated [SnapLedgerDatabase] instance.
 * @property ioDispatcher [CoroutineDispatcher] used for database reads and writes.
 */
class SqlDelightPairingConfigStore(
    private val database: SnapLedgerDatabase,
    private val ioDispatcher: CoroutineDispatcher,
) : PairingConfigStore {
    private val queries = database.snapLedgerQueries

    override fun observePairingPayload(): Flow<PairingPayload?> =
        queries
            .selectSetting(KEY_PAIRING_PAYLOAD)
            .asFlow()
            .mapToOneOrNull(ioDispatcher)
            .map { raw -> raw?.let(::decodeSafely) }

    override suspend fun savePairingPayload(payload: PairingPayload): Result<Unit> =
        suspendRunCatching {
            withContext(ioDispatcher) {
                val encoded = SnapJson.encodeToString(PairingPayload.serializer(), payload)
                queries.upsertSetting(KEY_PAIRING_PAYLOAD, encoded)
            }
        }

    override suspend fun clearPairingPayload(): Result<Unit> =
        suspendRunCatching {
            withContext(ioDispatcher) {
                queries.deleteSetting(KEY_PAIRING_PAYLOAD)
            }
        }

    private fun decodeSafely(raw: String): PairingPayload? =
        runCatching { SnapJson.decodeFromString(PairingPayload.serializer(), raw) }.getOrNull()

    /** Key constants for [SqlDelightPairingConfigStore]. */
    companion object {
        private const val KEY_PAIRING_PAYLOAD = "pairing.payload"
    }
}
