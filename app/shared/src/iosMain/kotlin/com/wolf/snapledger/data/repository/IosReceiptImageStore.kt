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

import com.wolf.snapledger.domain.repository.ReceiptImageStore
import com.wolf.snapledger.domain.sync.ReceiptFileName
import com.wolf.snapledger.domain.util.suspendRunCatching
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import platform.Foundation.NSData
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileType
import platform.Foundation.NSFileTypeSymbolicLink
import platform.Foundation.NSURL
import platform.Foundation.NSUserDomainMask
import platform.Foundation.dataWithBytes
import platform.Foundation.dataWithContentsOfURL
import platform.Foundation.writeToURL
import platform.posix.memcpy

/**
 * iOS [ReceiptImageStore] persisting validated receipt images under `NSDocumentDirectory/receipts/`
 * using `NSFileManager`, symlink rejection, and atomic `NSData.writeToURL`.
 */
@OptIn(ExperimentalForeignApi::class)
class IosReceiptImageStore(
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ReceiptImageStore {
    private val mutex = Mutex()

    override suspend fun save(
        fileName: String,
        bytes: ByteArray,
    ): Result<Unit> =
        suspendRunCatching {
            ReceiptFileName.requireValid(fileName)
            mutex.withLock {
                withContext(ioDispatcher) {
                    val fileUrl = resolveSafeUrl(fileName)
                    val data =
                        bytes.usePinned { pinned ->
                            val ptr = if (bytes.isEmpty()) null else pinned.addressOf(0)
                            NSData.dataWithBytes(ptr, bytes.size.toULong())
                        }
                    val written = data.writeToURL(fileUrl, atomically = true)
                    check(written) { "Failed to write receipt file $fileName" }
                }
            }
        }

    override suspend fun read(fileName: String): ByteArray? {
        if (!ReceiptFileName.isValid(fileName)) return null
        return mutex.withLock {
            withContext(ioDispatcher) {
                val fileUrl = resolveSafeUrl(fileName)
                val path = fileUrl.path ?: return@withContext null
                val manager = NSFileManager.defaultManager
                if (!manager.fileExistsAtPath(path) || isSymbolicLink(manager, path)) {
                    return@withContext null
                }
                val data = NSData.dataWithContentsOfURL(fileUrl) ?: return@withContext null
                val size = data.length.toInt()
                if (size == 0) return@withContext ByteArray(0)
                ByteArray(size).also { out ->
                    out.usePinned { pinned ->
                        memcpy(pinned.addressOf(0), data.bytes, data.length)
                    }
                }
            }
        }
    }

    override suspend fun exists(fileName: String): Boolean {
        if (!ReceiptFileName.isValid(fileName)) return false
        return mutex.withLock {
            withContext(ioDispatcher) {
                val fileUrl = resolveSafeUrl(fileName)
                val path = fileUrl.path ?: return@withContext false
                val manager = NSFileManager.defaultManager
                manager.fileExistsAtPath(path) && !isSymbolicLink(manager, path)
            }
        }
    }

    override suspend fun delete(fileName: String): Result<Unit> =
        suspendRunCatching {
            ReceiptFileName.requireValid(fileName)
            mutex.withLock {
                withContext(ioDispatcher) {
                    val fileUrl = resolveSafeUrl(fileName)
                    val path = fileUrl.path
                    val manager = NSFileManager.defaultManager
                    if (path != null && manager.fileExistsAtPath(path)) {
                        manager.removeItemAtURL(fileUrl, error = null)
                    }
                    Unit
                }
            }
        }

    private fun resolveSafeUrl(fileName: String): NSURL {
        val manager = NSFileManager.defaultManager
        val docsUrl =
            manager.URLForDirectory(
                directory = NSDocumentDirectory,
                inDomain = NSUserDomainMask,
                appropriateForURL = null,
                create = true,
                error = null,
            ) ?: error("Unable to locate iOS documents directory")
        val receiptsDir =
            docsUrl.URLByAppendingPathComponent(RECEIPTS_DIR_NAME, isDirectory = true)
                ?: error("Unable to resolve receipts directory")
        val dirPath = receiptsDir.path ?: error("Missing receipts directory path")
        if (!manager.fileExistsAtPath(dirPath)) {
            manager.createDirectoryAtURL(
                url = receiptsDir,
                withIntermediateDirectories = true,
                attributes = null,
                error = null,
            )
        }
        check(!isSymbolicLink(manager, dirPath)) { "Receipts root must not be a symbolic link" }
        val fileUrl =
            receiptsDir.URLByAppendingPathComponent(fileName, isDirectory = false)
                ?: error("Unable to resolve receipt file URL")
        val filePath = fileUrl.path
        if (filePath != null && manager.fileExistsAtPath(filePath)) {
            check(!isSymbolicLink(manager, filePath)) { "Receipt target must not be a symbolic link" }
        }
        return fileUrl
    }

    private fun isSymbolicLink(
        manager: NSFileManager,
        path: String,
    ): Boolean {
        val attrs = manager.attributesOfItemAtPath(path, error = null) ?: return false
        return attrs[NSFileType] == NSFileTypeSymbolicLink
    }

    private companion object {
        const val RECEIPTS_DIR_NAME = "receipts"
    }
}
