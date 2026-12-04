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
import com.wolf.snapledger.data.database.JvmDatabaseDriverFactory
import com.wolf.snapledger.data.sync.JvmLanHubGateway
import com.wolf.snapledger.data.sync.LanHubDiscovery
import com.wolf.snapledger.data.sync.LanHubGateway
import com.wolf.snapledger.data.sync.UdpLanHubDiscovery
import com.wolf.snapledger.domain.repository.ReceiptImageStore
import com.wolf.snapledger.sync.host.FileReceiptImageStore
import com.wolf.snapledger.sync.host.LanHostController
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import org.koin.core.module.Module
import org.koin.dsl.module
import java.nio.file.Path

/**
 * Desktop JVM Koin bindings for [DatabaseDriverFactory], [Dispatchers.IO], [LanHostController],
 * and [LanHubGateway].
 */
actual fun platformSharedModule(): Module =
    module {
        single<DatabaseDriverFactory> { JvmDatabaseDriverFactory() }
        single<CoroutineDispatcher> { Dispatchers.IO }
        single<ReceiptImageStore> {
            FileReceiptImageStore(
                rootDir = Path.of(System.getProperty("user.home"), ".snapledger", "receipts"),
                ioDispatcher = get(),
            )
        }
        single { LanHostController(repository = get(), receiptImageStore = get()) }
        single<LanHubDiscovery> { UdpLanHubDiscovery(clock = get(), ioDispatcher = get()) }
        single<LanHubGateway> { JvmLanHubGateway(controller = get()) }
    }
