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
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import java.io.File

/**
 * Desktop JVM [DatabaseDriverFactory] backed by a file-based [JdbcSqliteDriver].
 *
 * @property databaseFile Target SQLite database file; defaults to `~/.snapledger/snapledger.db`.
 */
class JvmDatabaseDriverFactory(
    private val databaseFile: File = defaultDatabaseFile(),
) : DatabaseDriverFactory {
    override fun create(): SqlDriver {
        databaseFile.parentFile?.mkdirs()
        val driver = JdbcSqliteDriver(url = "jdbc:sqlite:${databaseFile.absolutePath}")
        initializeSchemaIfNeeded(driver)
        return driver
    }

    private fun initializeSchemaIfNeeded(driver: SqlDriver) {
        val currentVersion =
            driver
                .executeQuery(
                    identifier = null,
                    sql = "PRAGMA user_version",
                    mapper = { cursor ->
                        val value = if (cursor.next().value) cursor.getLong(0) ?: 0L else 0L
                        QueryResult.Value(value)
                    },
                    parameters = 0,
                ).value

        val targetVersion = SnapLedgerDatabase.Schema.version
        when {
            currentVersion == 0L -> {
                SnapLedgerDatabase.Schema.create(driver)
                driver.execute(null, "PRAGMA user_version = $targetVersion", 0)
            }

            currentVersion < targetVersion -> {
                SnapLedgerDatabase.Schema.migrate(driver, currentVersion, targetVersion)
                driver.execute(null, "PRAGMA user_version = $targetVersion", 0)
            }
        }
    }

    /** Defaults for the Desktop JVM database location. */
    companion object {
        private fun defaultDatabaseFile(): File = File(System.getProperty("user.home"), ".snapledger/snapledger.db")
    }
}
