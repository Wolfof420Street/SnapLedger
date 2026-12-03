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

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.wolf.snapledger.data.database.DatabaseDriverFactory
import com.wolf.snapledger.data.database.SnapLedgerDatabase
import com.wolf.snapledger.domain.parser.ReceiptTextParser
import com.wolf.snapledger.domain.repository.LedgerRepository
import com.wolf.snapledger.domain.util.IdGenerator
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class SharedModuleTest {
    @AfterTest
    fun tearDown() {
        stopKoin()
    }

    @Test
    fun when_starting_koin_with_in_memory_driver_override_then_resolves_repository_and_parser() {
        // Given
        val inMemoryOverride =
            module {
                single<DatabaseDriverFactory> {
                    DatabaseDriverFactory {
                        JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY).also { driver ->
                            SnapLedgerDatabase.Schema.create(driver)
                        }
                    }
                }
            }

        // When
        val koinApp =
            startKoin {
                allowOverride(true)
                modules(snapLedgerModules() + inMemoryOverride)
            }

        val repository = koinApp.koin.get<LedgerRepository>()
        val parser = koinApp.koin.get<ReceiptTextParser>()
        val idGenerator = koinApp.koin.get<IdGenerator>()

        // Then
        assertNotNull(repository)
        assertNotNull(parser)
        assertTrue(idGenerator.generate().isNotBlank())
    }
}
