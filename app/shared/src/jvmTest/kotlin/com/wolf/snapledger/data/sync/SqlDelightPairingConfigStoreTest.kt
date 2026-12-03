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

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.wolf.snapledger.data.database.SnapLedgerDatabase
import com.wolf.snapledger.domain.model.PairingPayload
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SqlDelightPairingConfigStoreTest {
    private lateinit var driver: JdbcSqliteDriver
    private lateinit var database: SnapLedgerDatabase
    private lateinit var store: SqlDelightPairingConfigStore

    @BeforeTest
    fun setUp() {
        driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        SnapLedgerDatabase.Schema.create(driver)
        database = SnapLedgerDatabase(driver)
        store = SqlDelightPairingConfigStore(database, Dispatchers.Unconfined)
    }

    @AfterTest
    fun tearDown() {
        driver.close()
    }

    @Test
    fun when_saving_overwriting_and_clearing_payload_then_observes_expected_values() =
        runTest {
            assertNull(store.observePairingPayload().first())

            val first = PairingPayload("192.168.1.10", 8765, "AAAA-BBBB", "Desktop1")
            store.savePairingPayload(first).getOrThrow()
            assertEquals(first, store.observePairingPayload().first())

            val second = PairingPayload("192.168.1.20", 9000, "CCCC-DDDD", "Desktop2")
            store.savePairingPayload(second).getOrThrow()
            assertEquals(second, store.observePairingPayload().first())

            store.clearPairingPayload().getOrThrow()
            assertNull(store.observePairingPayload().first())
        }

    @Test
    fun when_stored_json_is_corrupt_then_observes_null_without_throwing() =
        runTest {
            database.snapLedgerQueries.upsertSetting("pairing.payload", "{not-valid-json")
            assertNull(store.observePairingPayload().first())
        }
}
