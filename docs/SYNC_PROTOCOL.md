# SnapLedger LAN Sync Protocol

## Endpoints (`SyncProtocol.PROTOCOL_VERSION = 1`)
- `GET /health` -> `HealthResponse(desktopName, entryCount, protocolVersion)`
- `POST /api/v1/sync` (`SyncEnvelope(entries)`) -> `SyncResponse(acceptedCount, serverEntries)`
- `WS /ws/events` -> streams `SyncEvent(type, timestampEpochMs)` frames (15s ping interval)
- `PUT /api/v1/receipts/{fileName}` -> streams up to 10 MiB (`10,485,760` bytes), validates allowlisted filename + magic bytes (`413`/`400`), saves atomically (`204 No Content`)
- `GET /api/v1/receipts/{fileName}` -> returns validated receipt image (`200 OK` or `404 Not Found`)

## Authentication, Ownership & Lockout
- Every endpoint (including WebSocket handshake and receipt binary routes) requires `X-SnapLedger-Token: <token>`.
- **Shared Hub Ownership:** All devices authenticated with the hub's `XXXX-XXXX` token share the hub's ledger and receipt image store.
- Token is 8 characters from an unambiguous alphabet (`XXXX-XXXX`), compared constant-time without dashes.
- Missing/invalid token returns `401 Unauthorized`; 5 failed attempts within 60s trigger a 60s `429 Too Many Requests` with `Retry-After`.

## Four-Phase Receipt Sync
1. **Ledger Sync:** `POST /api/v1/sync` + `markEntriesSynced` + LWW merge.
2. **Best-Effort Upload:** Uploads locally available images for non-deleted entries via idempotent `PUT`.
3. **Best-Effort Download:** Downloads missing images for pulled non-deleted entries via `GET` (tombstones skipped).
4. **Isolation:** Receipt transfer errors never invalidate a successful ledger sync and are retried on the next sync.

## Unauthenticated UDP Hub Auto-Discovery (`8766`)
- Running Desktop Hubs broadcast `LanBeaconPayload(desktopName, port, protocolVersion)` (max 512 bytes; **never** includes `sessionToken`).
- Receivers derive `hostIp` strictly from the UDP packet sender address, reject incompatible versions/ports, sanitize `desktopName`, and expire stale hubs after `10s`.
- Discovery only pre-fills host/port/name; the out-of-band `XXXX-XXXX` token remains mandatory.
- **iOS Constraint:** Apple requires the restricted `com.apple.developer.networking.multicast` entitlement for UDP broadcast listeners, so `IosLanHubDiscovery` returns `emptyFlow()` and iOS users pair via QR/pairing code or manual host entry.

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
