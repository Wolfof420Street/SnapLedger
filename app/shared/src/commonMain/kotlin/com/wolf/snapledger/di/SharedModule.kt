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
package com.wolf.snapledger.di

import com.wolf.snapledger.data.database.DatabaseDriverFactory
import com.wolf.snapledger.data.database.SnapLedgerDatabase
import com.wolf.snapledger.data.repository.SqlDelightLedgerRepository
import com.wolf.snapledger.data.sync.KtorLanSyncClient
import com.wolf.snapledger.data.sync.SqlDelightPairingConfigStore
import com.wolf.snapledger.data.sync.createSnapLedgerHttpClient
import com.wolf.snapledger.domain.parser.ReceiptTextParser
import com.wolf.snapledger.domain.repository.LedgerRepository
import com.wolf.snapledger.domain.sync.PairingConfigStore
import com.wolf.snapledger.domain.sync.SyncClient
import com.wolf.snapledger.domain.util.DefaultIdGenerator
import com.wolf.snapledger.domain.util.IdGenerator
import io.ktor.client.HttpClient
import kotlinx.coroutines.CoroutineDispatcher
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.dsl.onClose
import kotlin.time.Clock

/**
 * Provides platform-specific Koin bindings for [DatabaseDriverFactory] and [CoroutineDispatcher].
 */
expect fun platformSharedModule(): Module

/**
 * Shared Koin module wiring database, repository, parser, sync client, pairing store, clock, and ID generation.
 */
val sharedModule: Module =
    module {
        single<Clock> { Clock.System }
        single<IdGenerator> { DefaultIdGenerator() }
        single { ReceiptTextParser() }
        single { SnapLedgerDatabase(get<DatabaseDriverFactory>().create()) }
        single<LedgerRepository> {
            SqlDelightLedgerRepository(
                database = get(),
                ioDispatcher = get(),
                clock = get(),
            )
        }
        single<HttpClient> { createSnapLedgerHttpClient() } onClose { client -> client?.close() }
        single<PairingConfigStore> {
            SqlDelightPairingConfigStore(
                database = get(),
                ioDispatcher = get(),
            )
        }
        single<SyncClient> {
            KtorLanSyncClient(
                httpClient = get(),
                repository = get(),
            )
        }
    }

/**
 * Returns the full list of Koin modules required by SnapLedger clients.
 */
fun snapLedgerModules(): List<Module> = listOf(platformSharedModule(), sharedModule)
