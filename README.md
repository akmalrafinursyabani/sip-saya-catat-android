# Sip Saya Catat — Android App (Kotlin + Jetpack Compose + Material 3)

[![Android CI](https://github.com/akmalrafinursyabani/sip-saya-catat-android/actions/workflows/ci.yml/badge.svg)](https://github.com/akmalrafinursyabani/sip-saya-catat-android/actions/workflows/ci.yml)
[![Download v0.1.0-mvp APK](https://img.shields.io/badge/Release-v0.1.0--mvp%20APK-2D6A4F?logo=android&logoColor=white)](https://github.com/akmalrafinursyabani/sip-saya-catat-android/releases/tag/v0.1.0-mvp)
[![Kotlin](https://img.shields.io/badge/Kotlin-Compose%20%2B%20M3-7F52FF?logo=kotlin&logoColor=white)](#tech-stack--architecture)

**Primary Portfolio Showcase** for **Sip Saya Catat** (`id.arafindev.sipsayacatat`) — an **offline-first (local-first)** Android note-taking app built with **Jetpack Compose**, **Material 3**, **Room + Moshi**, **Retrofit + OkHttp (JWT)**, **Clean Architecture**, and automated **GitHub Actions CI/CD**.

> **Part of the 4-repo Sip Saya Catat Case Study:** [Docs & QA Hub](https://github.com/akmalrafinursyabani/sip-saya-catat-docs) · [Node.js Backend API](https://github.com/akmalrafinursyabani/sip-saya-catat-api) · [React.js Web Dashboard](https://github.com/akmalrafinursyabani/sip-saya-catat-web) · [QA Test Plan](https://github.com/akmalrafinursyabani/sip-saya-catat-docs/blob/main/qa/test-plan.md) · [Kanban Board](https://github.com/users/akmalrafinursyabani/projects/1)

---

## Try It Right Now (Download APK)

Download the latest CI-built, sideload-ready APK directly from GitHub Releases — works offline immediately in **Local-First Guest Mode** with zero account required:

👉 **[Download `sip-saya-catat-v0.1.0-mvp.apk` + SHA-256 Checksum](https://github.com/akmalrafinursyabani/sip-saya-catat-android/releases/tag/v0.1.0-mvp)**

---

## Key Features & Engineering Highlights

- **Offline-First Guest Mode:** Launch and write right away with zero login wall. Notes save locally in **Room** using a **Moshi** `TypeConverter` for structured JSON blocks.
- **Pure-Kotlin Rich-Text Engine (Zero Raw HTML):**
  - Supports **`H1`**, **`H2`**, **`H3`**, **`Body`**, **`•` Bullet**, **`1.` Numbered**, and **`a.` Alphabetical** lists (with Google Docs-style `"- "`, `"1. "`, `"a. "` auto-list conversion) plus inline **Bold**, **Italic**, and **Underline**.
  - Built as a single seamless full-height Compose `BasicTextField` surface (`DocumentEditor.kt`, `SpanStyleEditor.kt`, `BlockSpanMapper.kt`) with IME composition preservation and isolated recomposition scopes for lag-free real-device typing.
- **Two-Way Last-Write-Wins (LWW) Cloud Sync:**
  - Optional **Sign in to Sync** (Email + Password JWT stored in **DataStore Preferences** with an in-memory `AtomicReference` cache for fast `OkHttp AuthInterceptor` header attachment).
  - First login automatically uploads Guest Mode notes and pulls remote changes via atomic `POST /api/v1/notes/sync` guarded by a Kotlin **`Mutex`**, millisecond UTC timestamps (`ChronoUnit.MILLIS`), and `MoshiConverterFactory.withNullSerialization()`.
  - **Foreground Delta Auto-Sync:** While signed in and active, `SyncViewModel` polls deltas in the foreground and shows a 5-second **`"See new note"`** Snackbar whenever a brand-new remote note arrives (without spamming on edits or first-login sync).
  - **Multi-Account Safe Sign-Out:** Outlined danger Sign Out always confirms; if unsynced notes exist, offers **`Sync & sign out`** / **`Sign out anyway`** / **`Cancel`**, clearing `SYNCED` Room cache on sign-out so previous users' notes never leak into another account.
- **Accessible Soft Green Material 3 Design System (WCAG 2.1 AA):**
  - Adaptive **System / Light / Dark** theme persisted in DataStore, **Plus Jakarta Sans** scalable `sp` typography, `48dp` minimum touch targets, and instant **English** (`December, 12 2026`) / **Bahasa Indonesia** (`12 Desember 2026`) switching.
  - Full-text search across titles and bodies with Soft Green highlighted contextual snippets (`… such as [fried] egg …`) and **Latest / Oldest** sort chips.
  - **2-Second Animated Delete Confirmation Dialog** on both Home (`NoteListScreen`) and Editor (`NoteEditorScreen`): danger-tinted Trash icons open a confirmation dialog whose Delete button smoothly sweeps active danger color from left to right over `2s` (dual-layer `clipRect` `Animatable`) before unlocking, while Back/Cancel safely cancel without deleting.

---

## Tech Stack & Clean Architecture

```text
app/src/main/java/id/arafindev/sipsayacatat/
├── domain/                       # Pure Kotlin (KMP-ready, zero Android framework deps)
│   ├── model/                    # Note, Block, BlockType, TextSpan, InlineStyle, SyncStatus, ApiFailure
│   ├── repository/               # NoteRepository, AuthRepository, NoteSyncRepository interfaces
│   ├── richtext/                 # DocumentEditor, SpanStyleEditor (pure block/span algorithms)
│   ├── search/                   # SearchHighlighter (snippet extraction & match ranges)
│   └── util/                     # NoteDateFormatter (EN / ID locale formatting)
├── data/
│   ├── local/                    # Room (AppDatabase, NoteDao, NoteEntity, BlocksTypeConverter) + DataStore
│   ├── remote/                   # Retrofit SipSayaCatatApi, OkHttp AuthInterceptor, Moshi DTOs, ApiErrorMapper
│   └── repository/               # NoteRepositoryImpl, AuthRepositoryImpl, NoteSyncRepositoryImpl (Mutex LWW)
└── ui/
    ├── theme/                    # Soft Green WCAG 2.1 AA Material 3 Color, Type, Theme
    ├── components/               # FriendlyStateBanner, ApiErrorCopy (zero technical jargon)
    ├── notes/                    # NoteListScreen, NoteListViewModel, NoteListUiState
    ├── editor/                   # NoteEditorScreen, NoteEditorViewModel, FormattingToolbar, DeleteNoteConfirmationDialog
    ├── auth/                     # SignInScreen, AuthViewModel
    ├── settings/                 # SettingsScreen (Theme, Language, Account & Sync)
    └── sync/                     # SyncViewModel (auto-sync on login/resume/edits + manual sync)
```

---

## Testing & CI/CD Quality Gate

| Check | Coverage | Command |
| :--- | :--- | :--- |
| **Code Formatting** | `ktlint 1.5.0` across all `app/src/**/*.kt` | `ktlint "app/src/**/*.kt"` |
| **JVM Unit & Regression Tests** | **63 tests** across 14 test suites (Rich-text engine, Moshi wire JSON, AuthInterceptor, Error mapping, LWW & foreground delta sync reconciliation, 2s Delete confirmation guard, Search highlighter, Date formatter, Theme WCAG contrast) | `./gradlew testDebugUnitTest` |
| **Compose UI Tests** | **7 instrumented `createComposeRule()` tests** (`NoteJourneyComposeTest`, `NoteEditorDeleteDialogTest`, `AppPackageInstrumentedTest`) | `./gradlew compileDebugAndroidTestKotlin` |
| **Static Analysis & Build** | Android Lint + Debug APK assembly | `./gradlew lintDebug assembleDebug` |
| **Continuous Delivery** | Tag push (`v*`) runs full quality gate → publishes versioned APK + `SHA256SUMS.txt` to GitHub Releases | [`.github/workflows/release.yml`](./.github/workflows/release.yml) |

---

## Local Development Setup

### Prerequisites
- Android Studio (Narwhal / Meerkat or newer) with JDK 25 (`gradle-daemon-jvm.properties`) & Android SDK 37 (`minSdk 30`)
- *(Optional for Cloud Sync)* Local [Backend API](https://github.com/akmalrafinursyabani/sip-saya-catat-api) running on port `1411`

### Connecting to Local Backend API
| Device Target | `local.properties` Setting | Extra Step |
| :--- | :--- | :--- |
| **Android Emulator** *(default)* | *(none required — defaults to `http://10.0.2.2:1411/api/v1/`)* | Start `sip-saya-catat-api` on port `1411` |
| **Physical Phone (USB Cable)** | `API_BASE_URL=http://127.0.0.1:1411/api/v1/` | Run `adb reverse tcp:1411 tcp:1411` |
| **Physical Phone (Same Wi-Fi)** | `API_BASE_URL=http://<YOUR_PC_IPV4>:1411/api/v1/` | Allow TCP port `1411` in Windows Firewall |

### Run Local Verification
```powershell
.\gradlew.bat testDebugUnitTest lintDebug compileDebugAndroidTestKotlin assembleDebug
```
