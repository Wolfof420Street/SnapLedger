# SnapLedger AI & OCR Extraction Pipeline

SnapLedger uses an **offline-first, deterministic-first** extraction pipeline. All features work with zero AI configuration.

## Routing Flow

1. **Input Guard (`ReceiptInputGuard`):**
   - Text: rejects blank input or text exceeding `20,000` characters.
   - Image: enforces `10 MiB` max size and verifies JPEG/PNG/WebP magic bytes match the claimed MIME type.
2. **Offline Text First (`ReceiptTextParser`):**
   - For text inputs, `ReceiptTextParser` runs locally first.
   - If both merchant and amount are extracted with confidence `>= 0.7`, SnapLedger returns immediately (`sourceLabel = "Offline Parser"`) with zero network calls.
3. **Optional Failover (`FailoverReceiptExtractor`):**
   - Only enabled providers passing `EndpointPolicy` (`https://` or local/LAN `http://` only) and not in cooldown (`ProviderCooldownTracker`) are tried in order within a `45s` overall deadline (`withTimeoutOrNull`).
   - Images are routed only to providers with `supportsImages = true`.
   - HTTP `429` / `503` / network failures place the provider in cooldown (respecting `Retry-After`, capped at `300s`) and fail over to the next provider.
   - HTTP `401` / `403` (`InvalidApiKey`) and `isReceipt = false` (`NotAReceipt`) terminate immediately.
4. **Output Validation (`ReceiptOutputValidator`):**
   - Enforces `amountCents in 1..10_000_000_000`, 3-letter ISO-4217 currency, sanitized merchant (`<= 120` chars, control chars and CSV formula prefixes stripped), and clamped confidence `[0, 1]`.
   - Sets `needsAmountReview = true` for all image extractions and whenever a text extraction's amount disagrees with `ReceiptTextParser`.

## Privacy & Key Storage

- Provider configs and API keys are stored locally in SQLDelight (`app_setting` key `ai.providers`) and are **never** included in LAN sync payloads.
- `AiProviderConfig.toString()` redacts `apiKey`, and SnapLedger's `HttpClient` installs no HTTP logging plugin.
