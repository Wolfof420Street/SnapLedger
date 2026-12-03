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

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.wolf.snapledger.data.database.SnapLedgerDatabase
import com.wolf.snapledger.domain.ai.AiProviderConfig
import com.wolf.snapledger.domain.ai.AiProviderType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SqlDelightAiConfigStoreTest {
    private lateinit var driver: JdbcSqliteDriver
    private lateinit var database: SnapLedgerDatabase
    private lateinit var store: SqlDelightAiConfigStore

    @BeforeTest
    fun setUp() {
        driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        SnapLedgerDatabase.Schema.create(driver)
        database = SnapLedgerDatabase(driver)
        store = SqlDelightAiConfigStore(database, Dispatchers.IO)
    }

    @AfterTest
    fun tearDown() {
        driver.close()
    }

    @Test
    fun when_saving_and_observing_providers_then_round_trips_and_handles_corrupt_json() =
        runTest {
            assertTrue(store.observeProviders().first().isEmpty())

            val providers =
                listOf(
                    AiProviderConfig(
                        id = "gem-1",
                        displayName = "Gemini",
                        providerType = AiProviderType.GEMINI,
                        endpointUrl = "https://generativelanguage.googleapis.com",
                        modelName = "gemini-2.5-flash",
                        apiKey = "secret-key",
                        supportsImages = true,
                        isEnabled = true,
                    ),
                )
            assertTrue(store.saveProviders(providers).isSuccess)
            assertEquals(providers, store.observeProviders().first())

            database.snapLedgerQueries.upsertSetting(SqlDelightAiConfigStore.KEY_AI_PROVIDERS, "{corrupt-json")
            assertTrue(store.observeProviders().first().isEmpty())
        }
}
