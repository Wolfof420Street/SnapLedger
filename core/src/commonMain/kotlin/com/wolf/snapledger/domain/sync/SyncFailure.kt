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
package com.wolf.snapledger.domain.sync

/**
 * Typed domain failures produced by [SyncClient] operations so the UI can map each case
 * to a localized message.
 */
sealed class SyncFailure(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause) {
    /** Token was missing, expired, or rejected by the hub (HTTP 401). */
    class Unauthorized(
        message: String = "Sync token rejected by host",
    ) : SyncFailure(message)

    /**
     * Too many failed authentication attempts triggered a temporary lockout (HTTP 429).
     *
     * @property retryAfterSeconds Optional server-provided retry delay in seconds.
     */
    class LockedOut(
        val retryAfterSeconds: Long? = null,
        message: String = "Too many failed sync attempts",
    ) : SyncFailure(message)

    /** Host could not be reached on the network or timed out. */
    class Unreachable(
        message: String = "Sync host unreachable",
        cause: Throwable? = null,
    ) : SyncFailure(message, cause)

    /**
     * Host reported a protocol version incompatible with this client.
     *
     * @property serverVersion Protocol version reported by the sync host.
     * @property expectedVersion Protocol version required by this client.
     */
    class IncompatibleProtocol(
        val serverVersion: Int,
        val expectedVersion: Int = SyncProtocol.PROTOCOL_VERSION,
    ) : SyncFailure("Incompatible sync protocol: server=$serverVersion, expected=$expectedVersion")

    /**
     * Host returned an unexpected HTTP error status.
     *
     * @property statusCode HTTP status code returned by the host.
     * @property details Optional response body details.
     */
    class ServerError(
        val statusCode: Int,
        val details: String? = null,
    ) : SyncFailure("Sync server error ($statusCode)${details?.let { ": $it" }.orEmpty()}")
}
