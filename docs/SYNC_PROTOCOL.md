# SnapLedger LAN Sync Protocol

## Endpoints (`SyncProtocol.PROTOCOL_VERSION = 1`)
- `GET /health` -> `HealthResponse(desktopName, entryCount, protocolVersion)`
- `POST /api/v1/sync` (`SyncEnvelope(entries)`) -> `SyncResponse(acceptedCount, serverEntries)`
- `WS /ws/events` -> streams `SyncEvent(type, timestampEpochMs)` frames (15s ping interval)

## Authentication & Lockout
- Every endpoint (including WebSocket handshake) requires `X-SnapLedger-Token: <token>`.
- Token is 8 characters from an unambiguous alphabet (`XXXX-XXXX`), compared constant-time without dashes.
- Missing/invalid token returns `401 Unauthorized`.
- 5 failed attempts from a host within 60s trigger a 60s `429 Too Many Requests` with `Retry-After`.

## Hub Semantics, Last-Write-Wins & Tombstones
- **Hub-and-spoke:** Desktop is the hub; accepted and hub-originated entries are stored as `SYNCED`.
- **Last-Write-Wins:** Incoming row applies only if `incoming.updatedAtEpochMs > existing.updatedAtEpochMs` (ties keep local).
- **Tombstones:** Deletes set `isDeleted = true`, `syncStatus = PENDING_SYNC`, `updatedAtEpochMs = now`. Observe queries hide deleted rows; sync payloads include them.

## Known Limitations
- Wall-clock Last-Write-Wins is sensitive to clock skew between devices.
- Full-state sync (`serverEntries`) is `O(n)` per sync cycle.
- LAN HTTP/WebSocket traffic is cleartext (trusted local-network threat model).

## Platform Permissions
- **Android (`AndroidManifest.xml`):** `android.permission.INTERNET` and `android:usesCleartextTraffic="true"`.
- **iOS (`Info.plist`, unverified on Linux):** `NSLocalNetworkUsageDescription` and `NSAppTransportSecurity` with `NSAllowsLocalNetworking = true`.
