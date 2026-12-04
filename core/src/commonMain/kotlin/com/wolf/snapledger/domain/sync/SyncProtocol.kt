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
 * Shared HTTP/WebSocket protocol constants for SnapLedger LAN synchronization.
 */
object SyncProtocol {
    /** HTTP header carrying the ephemeral pairing session token. */
    const val HEADER_TOKEN = "X-SnapLedger-Token"

    /** Health-check endpoint returning host metadata and protocol version. */
    const val ROUTE_HEALTH = "/health"

    /** Full-state Last-Write-Wins sync endpoint. */
    const val ROUTE_SYNC = "/api/v1/sync"

    /** Authenticated receipt binary upload/download endpoint prefix. */
    const val ROUTE_RECEIPTS = "/api/v1/receipts"

    /** WebSocket endpoint streaming [SyncEvent] notifications. */
    const val ROUTE_EVENTS = "/ws/events"

    /** Current wire protocol version enforced by [SyncClient.testConnection]. */
    const val PROTOCOL_VERSION = 1
}
