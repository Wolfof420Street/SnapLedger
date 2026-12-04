# SnapLedger

**Offline-first expense capture & encrypted-token LAN ledger sync built with Kotlin Multiplatform.**

SnapLedger lets you capture receipts and mobile money SMS confirmations on your phone or desktop, inspect spend analytics offline, export formula-safe CSV and HTML client reports, and synchronize directly over local Wi-Fi with an embedded Desktop LAN Hub — with zero cloud dependency and **90.61% shared Kotlin client code**.

---

## Live Demo (Desktop Hub + Android Spoke)

Side-by-side demo showing live pairing, receipt capture & image sync, and real-time WebSocket connection status between Desktop (JVM) and Pixel Fold (Android):

<video src="./snapledger_demo_readme.webm" controls width="100%"></video>

> Fallback link: [Watch side-by-side Desktop + Pixel Fold demo (`snapledger_demo_readme.webm`)](./snapledger_demo_readme.webm)

---

## Key Features

- **100% Usable Offline (No API Key Required):** Deterministic `ReceiptTextParser` parses mobile money SMS and multi-currency receipts (`KES`, `USD`, `EUR`, `GBP`, etc.) locally on-device.
- **Optional AI & OCR Failover:** Optionally configure your own Gemini, OpenRouter, or local Ollama endpoint for receipt image scanning and low-confidence text fallback. Keys stay local on-device. See [docs/AI_PIPELINE.md](docs/AI_PIPELINE.md).
- **Direct LAN Sync (Desktop Hub + Mobile Spoke):** Embedded Ktor sync host (`:sync-host`) with `snapledger://pair?...` pairing codes, optional UDP nearby-hub discovery on Android/Desktop (iOS uses pairing code / manual host due to Apple's `com.apple.developer.networking.multicast` entitlement), constant-time token auth, rate limiting, Last-Write-Wins (LWW) conflict resolution, live WebSocket status, and 4-phase receipt image sync. See [docs/SYNC_PROTOCOL.md](docs/SYNC_PROTOCOL.md).
- **Spend Analytics & Receipt Previews:** Pure Compose `Canvas` donut chart breakdown, billable ratio bar, and off-main-thread bounded receipt thumbnail previews.
- **Bilingual UI:** Full English (`en`) and Swahili (`sw`) localization verified by automated parity tests.
- **CSV & HTML Client Reports:** Formula-injection-safe RFC-4180 CSV export and HTML-escaped print-ready client reports saved via FileKit or copied to clipboard.

---

## Architecture & Module Map

| Module | Purpose |
| :--- | :--- |
| `:core` | Pure KMP domain models, `SpendAnalytics`, `ReceiptTextParser`, `CsvExporter`, `HtmlReportExporter`, LWW sync math, AI guardrails (`commonMain`) |
| `:app:shared` | Compose Multiplatform UI, Material 3 `SnapTheme`, SQLDelight persistence, Ktor sync & AI clients, Koin DI |
| `:app:androidApp` | Thin Android application shell |
| `:app:desktopApp` | Thin Desktop JVM application shell + embedded LAN sync host |
| `:sync-host` | Engine-agnostic Ktor LAN sync server, auth rate limiter, hardened `FileReceiptImageStore`, and `LanHostController` |
| `:server` | Standalone Ktor backend server |

---

## Prerequisites

- **JDK 17+** (recommended JDK 21)
- **Android SDK** (for `:app:androidApp`; set `ANDROID_HOME` or `local.properties`)
- **Xcode on macOS** (required only for building iOS targets; iOS targets cannot be compiled on Linux/Windows)

---

## Running Each Target

### Desktop (JVM)
```bash
./gradlew :app:desktopApp:run
```

### Android
```bash
./gradlew :app:androidApp:installDebug
```
> **Android Emulator LAN Sync Tip:** Start the Desktop Hub on your host machine, then pair the Android emulator using host `10.0.2.2` and the port/token displayed on the Desktop Sync screen.

### Standalone Server
```bash
./gradlew :server:run
```

### iOS (macOS + Xcode required)
Open `iosApp/iosApp.xcodeproj` in Xcode, select a simulator or device, and run. Xcode invokes the Gradle KMP framework build automatically. *(iOS compilation and runtime are unverified on Linux.)*

---

## Optional AI / OCR Setup

SnapLedger works completely offline out of the box. If you want to scan receipt images or enhance low-confidence text parsing:
1. Open the **Capture** (**Rekodi**) tab and expand **AI & OCR Providers (Optional)**.
2. Choose **Gemini**, **OpenRouter**, or **Local Ollama**, enter your model/endpoint (and API key if required), and tap **Add Provider**.
3. API keys are stored locally on your device only (`app_setting` table) and are never synchronized to paired devices or logged.

---

## Verification & Quality Gates

- **CI:** Primary CI runs via GitHub Actions (`.github/workflows/quality-gate.yml`), alongside an optional Travis CI configuration (`.travis.yml`, unverified until first green build); see [docs/CI.md](docs/CI.md).

Run the full local quality gate:
```bash
./scripts/ci/verify.sh
```

Measure shared KMP code ratio:
```bash
./scripts/shared-code-ratio.sh
```

---

## License

MIT License — Copyright (c) 2026 Bill Odida. See [LICENSE](LICENSE).
