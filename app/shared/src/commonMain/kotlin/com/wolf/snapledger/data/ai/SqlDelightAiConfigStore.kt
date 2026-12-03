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
package com.wolf.snapledger.data.ai

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToOneOrNull
import com.wolf.snapledger.data.database.SnapLedgerDatabase
import com.wolf.snapledger.domain.ai.AiConfigStore
import com.wolf.snapledger.domain.ai.AiProviderConfig
import com.wolf.snapledger.domain.sync.SnapJson
import com.wolf.snapledger.domain.util.suspendRunCatching
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer

/**
 * SQLDelight-backed [AiConfigStore] persisting provider configs under `app_setting` key `ai.providers`.
 *
 * Configs remain local to the device and are never synchronized to peers.
 */
class SqlDelightAiConfigStore(
    private val database: SnapLedgerDatabase,
    private val ioDispatcher: CoroutineDispatcher,
) : AiConfigStore {
    private val queries = database.snapLedgerQueries
    private val listSerializer = ListSerializer(AiProviderConfig.serializer())

    override fun observeProviders(): Flow<List<AiProviderConfig>> =
        queries
            .selectSetting(KEY_AI_PROVIDERS)
            .asFlow()
            .mapToOneOrNull(ioDispatcher)
            .map { raw -> raw?.let(::decodeSafely).orEmpty() }

    override suspend fun saveProviders(providers: List<AiProviderConfig>): Result<Unit> =
        suspendRunCatching {
            withContext(ioDispatcher) {
                val encoded = SnapJson.encodeToString(listSerializer, providers)
                queries.upsertSetting(KEY_AI_PROVIDERS, encoded)
            }
        }

    private fun decodeSafely(raw: String): List<AiProviderConfig> =
        runCatching { SnapJson.decodeFromString(listSerializer, raw) }.getOrDefault(emptyList())

    /** Storage key constants for [SqlDelightAiConfigStore]. */
    companion object {
        /** `app_setting` primary key for local AI provider configurations. */
        const val KEY_AI_PROVIDERS = "ai.providers"
    }
}
