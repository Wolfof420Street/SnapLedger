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

import android.content.Context
import com.wolf.snapledger.domain.repository.ReceiptImageStore
import com.wolf.snapledger.domain.sync.ReceiptFileName
import com.wolf.snapledger.domain.util.suspendRunCatching
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

/**
 * Android [ReceiptImageStore] persisting validated receipt images under `context.filesDir/receipts/`
 * with canonical path containment, symlink rejection, and atomic writes.
 */
class AndroidReceiptImageStore(
    context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ReceiptImageStore {
    private val rootDir: Path = context.filesDir.toPath().resolve(RECEIPTS_DIR_NAME)
    private val mutex = Mutex()

    override suspend fun save(
        fileName: String,
        bytes: ByteArray,
    ): Result<Unit> =
        suspendRunCatching {
            ReceiptFileName.requireValid(fileName)
            mutex.withLock {
                withContext(ioDispatcher) {
                    val canonicalRoot = ensureSafeRoot()
                    val target = resolveSafeTarget(canonicalRoot, fileName)
                    require(!Files.isSymbolicLink(target)) { "Receipt target must not be a symbolic link" }
                    val tempFile = Files.createTempFile(canonicalRoot, ".receipt-", ".tmp")
                    try {
                        Files.write(tempFile, bytes)
                        moveAtomically(tempFile, target)
                    } finally {
                        Files.deleteIfExists(tempFile)
                    }
                    Unit
                }
            }
        }

    override suspend fun read(fileName: String): ByteArray? {
        if (!ReceiptFileName.isValid(fileName)) return null
        return mutex.withLock {
            withContext(ioDispatcher) {
                val canonicalRoot = ensureSafeRoot()
                val target = resolveSafeTarget(canonicalRoot, fileName)
                if (!Files.exists(target) || Files.isSymbolicLink(target)) {
                    null
                } else {
                    Files.readAllBytes(target).copyOf()
                }
            }
        }
    }

    override suspend fun exists(fileName: String): Boolean {
        if (!ReceiptFileName.isValid(fileName)) return false
        return mutex.withLock {
            withContext(ioDispatcher) {
                val canonicalRoot = ensureSafeRoot()
                val target = resolveSafeTarget(canonicalRoot, fileName)
                Files.exists(target) && !Files.isSymbolicLink(target)
            }
        }
    }

    override suspend fun delete(fileName: String): Result<Unit> =
        suspendRunCatching {
            ReceiptFileName.requireValid(fileName)
            mutex.withLock {
                withContext(ioDispatcher) {
                    val canonicalRoot = ensureSafeRoot()
                    val target = resolveSafeTarget(canonicalRoot, fileName)
                    Files.deleteIfExists(target)
                    Unit
                }
            }
        }

    private fun ensureSafeRoot(): Path {
        if (Files.isSymbolicLink(rootDir)) {
            error("Receipts root must not be a symbolic link")
        }
        Files.createDirectories(rootDir)
        return rootDir.toRealPath()
    }

    private fun resolveSafeTarget(
        canonicalRoot: Path,
        fileName: String,
    ): Path {
        val resolved = canonicalRoot.resolve(fileName).normalize()
        require(resolved.parent == canonicalRoot) { "Resolved path escapes receipts directory" }
        return resolved
    }

    private fun moveAtomically(
        tempFile: Path,
        target: Path,
    ) {
        try {
            Files.move(
                tempFile,
                target,
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE,
            )
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(tempFile, target, StandardCopyOption.REPLACE_EXISTING)
        }
    }

    private companion object {
        const val RECEIPTS_DIR_NAME = "receipts"
    }
}
