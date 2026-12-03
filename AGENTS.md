# SnapLedger Coding Standards & Governance

This repository follows the `openMF/kmp-project-template` governance model, official Kotlin Coding Conventions, and CodeScene Pro health standards (target **Code Health >= 9.5**).

## 0. Contest Context & Module Map

- **Contest:** KotlinConf Student Coding Competition (deadline Dec 7, 2026, 23:59 CET). Judging weights: **40% creativity**, **40% KMP usage & shared Kotlin code percentage**, **20% alignment with `kotlinlang.org` coding conventions**.
- **Code Sharing Priority:** Put everything possible in `commonMain`; keep platform source sets (`androidMain`, `jvmMain`, `iosMain`, `:app:androidApp`, `:app:desktopApp`) thin. Never use JVM/Android-only APIs in `commonMain`.
- **Module Map:**
  - `:app:shared` — KMP shared UI and presentation (`android`, `jvm`, `ios`). Compose Multiplatform resources live in `app/shared/src/commonMain/composeResources/`. Design system lives in `app/shared/src/commonMain/kotlin/com/wolf/snapledger/designsystem/`. Features follow `feature/<name>/` (ViewModels and state) + `feature/<name>/ui/` (pure composables, excluded from Kover). App-scoped `SyncCoordinator` in `data/sync/` manages single-flight coalesced syncs and WebSocket event listening independently of any screen.
  - `:app:androidApp` — Thin Android application shell.
  - `:app:desktopApp` — Thin Desktop JVM application shell.
  - `:core` — Shared domain models, utilities, and multiplatform business logic.
  - `:sync-host` — Engine-agnostic Ktor LAN sync host, auth limiter, and `LanHostController`.
  - `:server` — Standalone Ktor backend server.

## 1. Architecture & Dependency Rules

- **Clean Architecture Boundaries:**
  - `domain` must **never** depend on `data` or `ui` (presentation).
  - `data` must **never** depend on `ui`.
  - `ui` depends on `domain` (use cases and domain models), never directly on `data` implementations.
- **Dependency Injection:** Use constructor injection with **Koin**. Avoid service locators or global singletons.
- **Design Principles:** Strictly apply **DRY** and **SOLID**. Extract shared logic into cohesive helpers or domain services rather than duplicating code across platforms or features.

## 2. Naming Conventions

- **Packages:** Always use **singular** nouns (`model`, `util`, `repository`, `usecase`), never plurals (`models`, `utils`).
- **Types:** Use `PascalCase` for classes, interfaces, objects, and enums. Never use an `I` prefix on interfaces (use `LedgerRepository`, not `ILedgerRepository`; name implementations descriptively, e.g., `OfflineFirstLedgerRepository`).
- **Booleans:** Prefix boolean properties and functions with `is`, `has`, `can`, or `should` (e.g., `isSynced`, `hasReceipt`, `canExport`).
- **Constants:** Use `SCREAMING_SNAKE_CASE` for compile-time constants (`const val`) and top-level/companion immutable constants.

## 3. Class Member Ordering

Follow the official Kotlin Coding Conventions order inside every class, interface, and object:

1. Property declarations and initializer blocks
2. Secondary constructors
3. Public functions
4. Internal functions
5. Private functions
6. Nested classes / inner classes / interfaces
7. `companion object`

## 4. Kotlin Multiplatform (KMP) & Coroutines

- **`expect` / `actual`:** Keep platform-specific `expect` declarations minimal, focused, and documented with KDoc explaining the behavioral contract on every target.
- **Structured Concurrency:** Never use `GlobalScope`. Inject `CoroutineDispatcher` instances via constructors so coroutines remain testable and deterministic.
- **Null Safety:** Never use the `!!` operator (`UnsafeCallOnNullableType` is enforced by Detekt). Use safe calls (`?.`), Elvis (`?:`), `requireNotNull`, or explicit pattern matching.
- **Error Handling:** Use `Result<T>` (or typed sealed error hierarchies) for recoverable domain and data-layer errors instead of throwing unchecked exceptions for control flow.

## 5. CodeScene Pro Health Targets (>= 9.5)

- **File Size:** Keep every Kotlin file under **300 lines**.
- **Function Size & Complexity:** Keep functions small, single-responsibility, and shallowly nested:
  - Cyclomatic complexity <= 10
  - Function length <= 45 lines (decompose `@Composable` functions into small, reusable components)
  - Nested block depth <= 3
  - Parameter count <= 6 (constructors <= 7)
  - Return count <= 3 (prefer early-return guard clauses)
- **Zero Duplication:** Extract shared logic rather than copying blocks across files or modules.
- **Documentation:** Provide concise **KDoc** on all public classes, interfaces, functions, and `expect` declarations.

## 6. Testing Standards

- **Structure:** Follow **Given-When-Then** in every test.
- **Naming:** Use descriptive backticked or snake-case names matching `when_<condition>_then_<outcome>` (e.g., `` `when_amount_is_negative_then_returns_failure` ``).
- **Test Doubles:** Prefer lightweight **fakes** in `commonTest` over heavy mocking frameworks.
- **Coverage:** Test both success and failure/edge paths. Coverage is tracked with **Kover** (`:app:shared`, `:core`, `:server`).

## 7. UI, Design System & Material 3 Standards

- Use **Material 3** (`MaterialTheme.colorScheme`, `MaterialTheme.typography`, `MaterialTheme.shapes`) and `SnapTheme` (`SnapTheme.spacing`, `SnapTheme.statusColors`, `SnapTheme.shapes`) tokens exclusively — never hardcode raw hex colors or ad-hoc font sizes.
- Use **Material vector icons** (`Icons.Rounded.*` preferred) — never use raw Unicode emojis in UI text, strings, comments, or buttons.
- Avoid purple gradients or unstyled decorative backgrounds; keep surfaces clean, accessible, and consistent with the Material 3 theme.
- **Component API Rules:**
  - Every composable takes `modifier: Modifier = Modifier` as its first optional parameter. State is hoisted; no business logic inside UI components.
  - Interactive targets must be at least `48.dp`. Loading buttons must be non-clickable while loading and expose loading state to accessibility semantics.
  - Status badges must never rely on color alone: always pair an icon with a text label.
  - Zero hardcoded user-facing strings in Kotlin UI code: use `stringResource(...)` / `pluralStringResource(...)` from Compose resources, and pass already-formatted currency/value strings into components.
  - Icon-only elements must provide a `cd_*` content description from resources, or `null` only when purely decorative.

## 8. Quality Gates & Git Workflow

- **Formatting:** Spotless + ktlint (`1.8.0`) with `.editorconfig` (4-space indent, max 120 chars, no wildcard imports, trailing commas enabled, MIT license header required).
- **Static Analysis:** Detekt with `config/detekt/detekt.yml`.
- **Hooks:** Run `./gradlew installGitHooks` after cloning. Commits must follow **Conventional Commits** (`feat`, `fix`, `refactor`, `test`, `docs`, `chore`, `ci`, `perf`, `style`, `build`).
- **Local Verification:**
  ```bash
  ./gradlew spotlessApply spotlessCheck detekt :app:shared:jvmTest :server:test
  ```
