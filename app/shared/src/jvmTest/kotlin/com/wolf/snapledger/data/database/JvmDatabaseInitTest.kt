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
package com.wolf.snapledger.data.database

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.wolf.snapledger.domain.model.ExpenseCategory
import com.wolf.snapledger.domain.model.SyncStatus
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class JvmDatabaseInitTest {
    @Test
    fun when_opening_temp_file_database_twice_then_persists_data_and_stores_schema_version() {
        // Given
        val tempDir = Files.createTempDirectory("snapledger-db-test").toFile()
        val dbFile = tempDir.resolve("nested/snapledger.db")

        try {
            // When: first open creates schema and inserts a row
            val firstDriver = JvmDatabaseDriverFactory(dbFile).create()
            val firstDb = SnapLedgerDatabase(firstDriver)
            firstDb.snapLedgerQueries.upsertEntry(
                id = "persisted-1",
                merchant = "Java House",
                amount_cents = 50_000L,
                currency = "KES",
                category = ExpenseCategory.MEALS.name,
                transaction_date_epoch_ms = 1_700_000_000_000L,
                notes = "",
                receipt_file_name = null,
                is_billable = 0L,
                is_deleted = 0L,
                sync_status = SyncStatus.LOCAL_ONLY.name,
                updated_at_epoch_ms = 1_700_000_000_000L,
            )
            firstDriver.close()

            // When: second open simulates app restart
            val secondDriver = JvmDatabaseDriverFactory(dbFile).create()
            val secondDb = SnapLedgerDatabase(secondDriver)
            val rows = secondDb.snapLedgerQueries.selectAll().executeAsList()
            val storedVersion =
                secondDriver
                    .executeQuery(
                        identifier = null,
                        sql = "PRAGMA user_version",
                        mapper = { cursor ->
                            val v = if (cursor.next().value) cursor.getLong(0) ?: 0L else 0L
                            QueryResult.Value(v)
                        },
                        parameters = 0,
                    ).value
            secondDriver.close()

            // Then
            assertEquals(1, rows.size)
            assertEquals("Java House", rows.single().merchant)
            assertEquals(SnapLedgerDatabase.Schema.version, storedVersion)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun when_opening_genuine_v1_database_then_migrates_to_v2_and_preserves_ledger_rows() {
        // Given: a genuine v1 database with only ledger_entry and PRAGMA user_version = 1
        val tempDir = Files.createTempDirectory("snapledger-v1-migration").toFile()
        val dbFile = tempDir.resolve("snapledger-v1.db")

        try {
            createGenuineV1Database(dbFile)

            // When: opening via JvmDatabaseDriverFactory triggers 1 -> 2 migration
            val migratedDriver = JvmDatabaseDriverFactory(dbFile).create()
            val db = SnapLedgerDatabase(migratedDriver)
            val rows = db.snapLedgerQueries.selectAll().executeAsList()
            val setting = db.snapLedgerQueries.selectSetting("pairing.payload").executeAsOneOrNull()
            val storedVersion = readUserVersion(migratedDriver)
            migratedDriver.close()

            // Then
            assertEquals(1, rows.size)
            assertEquals("Old Cafe", rows.single().merchant)
            assertNull(setting)
            assertEquals(2L, storedVersion)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    private fun createGenuineV1Database(dbFile: java.io.File) {
        val v1Driver = JdbcSqliteDriver(url = "jdbc:sqlite:${dbFile.absolutePath}")
        v1Driver.execute(
            null,
            """
            CREATE TABLE ledger_entry (
                id TEXT NOT NULL PRIMARY KEY,
                merchant TEXT NOT NULL,
                amount_cents INTEGER NOT NULL,
                currency TEXT NOT NULL,
                category TEXT NOT NULL,
                transaction_date_epoch_ms INTEGER NOT NULL,
                notes TEXT NOT NULL DEFAULT '',
                receipt_file_name TEXT,
                is_billable INTEGER NOT NULL DEFAULT 0,
                is_deleted INTEGER NOT NULL DEFAULT 0,
                sync_status TEXT NOT NULL DEFAULT 'LOCAL_ONLY',
                updated_at_epoch_ms INTEGER NOT NULL
            )
            """.trimIndent(),
            0,
        )
        v1Driver.execute(
            null,
            """
            INSERT INTO ledger_entry (
                id, merchant, amount_cents, currency, category,
                transaction_date_epoch_ms, updated_at_epoch_ms
            ) VALUES ('v1-row', 'Old Cafe', 750, 'USD', 'MEALS', 1000, 1000)
            """.trimIndent(),
            0,
        )
        v1Driver.execute(null, "PRAGMA user_version = 1", 0)
        v1Driver.close()
    }

    private fun readUserVersion(driver: app.cash.sqldelight.db.SqlDriver): Long =
        driver
            .executeQuery(
                identifier = null,
                sql = "PRAGMA user_version",
                mapper = { cursor ->
                    val v = if (cursor.next().value) cursor.getLong(0) ?: 0L else 0L
                    QueryResult.Value(v)
                },
                parameters = 0,
            ).value
}
