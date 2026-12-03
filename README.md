# SnapLedger

**Offline-first expense capture & encrypted-token LAN ledger sync built with Kotlin Multiplatform.**

SnapLedger lets you capture receipts and mobile money SMS confirmations on your phone or desktop, edit and categorize entries offline, export RFC-4180 CSV reports, and synchronize directly over your local Wi-Fi network with a Desktop LAN Hub — with zero cloud dependency.

---

## Key Features

- **100% Usable Offline (No API Key Required):** Deterministic `ReceiptTextParser` parses mobile money SMS and multi-currency receipts (`KES`, `USD`, `EUR`, `GBP`, etc.) locally on-device.
- **Optional AI & OCR Failover:** Optionally configure your own Gemini, OpenRouter, or local Ollama endpoint for receipt image scanning and low-confidence text fallback. See [docs/AI_PIPELINE.md](docs/AI_PIPELINE.md).
- **Direct LAN Sync (Desktop Hub + Mobile Spoke):** Desktop runs an embedded Ktor sync host (`:sync-host`) with `snapledger://pair?...` pairing codes, Bearer token authentication, rate limiting, Last-Write-Wins (LWW) conflict resolution, and live WebSocket updates.
- **Bilingual UI:** Full English (`en`) and Swahili (`sw`) localization verified by automated parity tests.
- **CSV Export:** Formula-injection-safe RFC-4180 CSV export with clipboard copy.

---

## Architecture & Module Map

| Module | Purpose |
| :--- | :--- |
| `:core` | Pure KMP domain models, `ReceiptTextParser`, `CsvExporter`, LWW sync math, AI guardrails (`commonMain`) |
| `:app:shared` | Compose Multiplatform UI, Material 3 `SnapTheme`, SQLDelight persistence, Ktor sync & AI clients, Koin DI |
| `:app:androidApp` | Thin Android application shell |
| `:app:desktopApp` | Thin Desktop JVM application shell + embedded LAN sync host |
| `:sync-host` | Engine-agnostic Ktor LAN sync server, auth rate limiter, and `LanHostController` |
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
Open `iosApp/iosApp.xcodeproj` in Xcode, select a simulator or device, and run. Xcode invokes the Gradle KMP framework build automatically.

---

## Optional AI / OCR Setup

SnapLedger works completely offline out of the box. If you want to scan receipt images or enhance low-confidence text parsing:
1. Open the **Capture** (**Rekodi**) tab and expand **AI & OCR Providers (Optional)**.
2. Choose **Gemini**, **OpenRouter**, or **Local Ollama**, enter your model/endpoint (and API key if required), and tap **Add Provider**.
3. API keys are stored locally on your device only (`app_setting` table) and are never synchronized to paired devices or logged.

---

## Verification & Quality Gates

```bash
./gradlew spotlessApply spotlessCheck detekt checkFileLength \
  :core:jvmTest :sync-host:test :app:shared:jvmTest :server:test \
  :core:koverVerify :sync-host:koverVerify :app:shared:koverVerify \
  :app:desktopApp:compileKotlin :app:androidApp:assembleDebug
```

Measure shared KMP code ratio:
```bash
./scripts/shared-code-ratio.sh
```

---

## License

MIT License — Copyright (c) 2026 Bill Odida. See [LICENSE](LICENSE).
