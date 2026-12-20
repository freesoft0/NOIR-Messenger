# NOIR Messenger — Architecture & Integration Plan

## 1. Overview

**NOIR Messenger** is a modular Android client built on top of `OctoGramApp/OctoGram` (which itself builds on Telegram for Android).

- **Application name:** `NOIR Messenger`
- **Application ID:** `com.noir.messenger`
- **Default visual theme:** AMOLED Black (`#000000`) with Telegram iOS blue accent (`#007AFF` / dark-surface `#2990FF`)
- **Design direction:** iOS-inspired Telegram experience (bottom tab bar, translucent blur/glass panels, rounded grouped settings sections, iOS-style switches, centered titles, smooth transitions) while preserving Android compatibility and all existing Telegram & OctoGram functionality (including OctoGram's built-in AI features).
- **Target test device:** Motorola Edge 60 (`arm64-v8a`).

## 2. Strict Boundary: NOIR AI & Existing Telegram MCP Server

```
┌───────────────────────────┐      HTTP / JSON API       ┌───────────────────────────────┐
│      NOIR Messenger       │  ───────────────────────►  │       NOIR AI Backend         │
│   (Android, OctoGram)     │  ◄───────────────────────  │  (Separate Cloud Environment) │
│                           │                            │                               │
│  • NoirAiBottomSheet      │   (no MCP protocol here)   │  • Auth & secret storage      │
│  • TelegramContextBridge  │                            │  • AI Agent orchestration     │
│  • NoirAiService          │                            │  • Policy / permission checks │
│  • Http / Stub Client     │                            │  • Existing Telegram MCP      │
└───────────────────────────┘                            │    Server connection          │
                                                         └───────────────────────────────┘
```

### Non-negotiable constraints
1. **No MCP client on Android.** The existing Telegram MCP Server stays exclusively on the NOIR AI infrastructure side.
2. **No duplicate MCP server.** This repository does not include, recreate, or search for any MCP server.
3. **Server-side secrets only.** MCP credentials, Telegram session keys, and upstream LLM API keys must never be stored in the Android client or committed to GitHub.
4. **No invented server details.** No default production URL, proprietary protocol, or unverified server capability is assumed. The client ships with an empty `backendBaseUrl` and `stubModeEnabled = true` until the real NOIR AI Backend endpoint is supplied and mapped.

## 3. Modular Code Layout (`it.octogram.android.noir`)

All NOIR code lives in an isolated package so it can evolve independently and later be extracted into a dedicated Gradle library module (`:noir-ai-sdk`) with minimal refactoring:

```
TMessagesProj/src/main/java/it/octogram/android/noir/
├── config/
│   └── NoirConfig.java               # SharedPreferences-backed NOIR settings (no secrets)
├── api/                              # Pure contract layer (zero Telegram UI/TLRPC deps)
│   ├── NoirAiBackendApi.java         # Backend interface (health, sendMessage, submitActionDecision)
│   ├── NoirAiModels.java             # Request/Response/Context/Action DTOs + JSON serialization
│   └── NoirAiException.java          # Typed error codes (UNCONFIGURED, NETWORK, HTTP, etc.)
├── network/                          # Transport layer (swappable stub vs. HTTP client)
│   ├── HttpNoirAiBackendClient.java  # Standard HTTP/JSON client (HTTPS enforced by default)
│   ├── StubNoirAiBackendClient.java  # Local API stub clearly flagged as STUB MODE
│   └── NoirAiService.java            # Threading, cancellation, routing (stub vs. HTTP)
├── bridge/                           # Thin adapter connecting Telegram internals <-> noir.api
│   └── TelegramContextBridge.java    # Builds sanitized ChatContextSnapshot & executes approved client actions
├── theme/
│   └── NoirThemeDefaults.java        # AMOLED #000000 + iOS Blue palette & RenderEffect glass helpers
└── ui/
    ├── NoirAiBottomSheet.java        # Interactive AI modal (context toggle, responses, action approvals)
    ├── NoirAiSettingsUI.java         # OctoGram PreferencesEntry for NOIR AI & iOS UI options
    ├── NoirIosTabBar.java            # Frosted-glass bottom Tab Bar (Contacts, Calls, Chats, AI, Settings)
    └── NoirRoundedCardHelper.java    # iOS-style rounded grouped card decoration for settings lists
```

### Existing OctoGram files touched (minimal surface area)
- `gradle.properties` — `APP_PACKAGE=com.noir.messenger`
- `local.properties.sample` — document `TELEGRAM_APP_ID`, `TELEGRAM_APP_HASH`, `MAPS_API_KEY`, `sign.file`
- `TMessagesProj/build.gradle` — expose `TELEGRAM_APP_ID` / `TELEGRAM_APP_HASH` via `BuildConfig` (defaulting to `0` / `""`, no hardcoded third-party credentials)
- `TMessagesProj_App/build.gradle` — apply `google-services` conditionally only when `google-services.json` matches `APP_PACKAGE`; rename APK output prefix to `NOIR-Messenger`
- `TMessagesProj/src/main/java/org/telegram/messenger/BuildVars.java` — read `BuildConfig.TELEGRAM_APP_ID` / `BuildConfig.TELEGRAM_APP_HASH`; remove OctoGram's hardcoded credentials; recognize `com.noir.messenger`
- `TMessagesProj/src/main/res/values/strings.xml` — update `AppName` / `AppNameBeta` to `NOIR Messenger`
- `TMessagesProj/src/main/assets/amoled.attheme` & `Theme.java` — default to AMOLED `#000000` with Telegram iOS blue accent (`#007AFF` / `#2990FF`)
- `TMessagesProj/src/main/java/it/octogram/android/Enum.kt` & `OctoConfig.java` — add `InterfaceSwitchUI.IOS` and set iOS-aligned defaults (iOS switches, centered titles, rounded checkboxes, Solar icons, modern sliders, fluent navigation bar)
- `TMessagesProj/src/main/java/org/telegram/ui/Components/Switch.java` — render authentic iOS pill switch when `InterfaceSwitchUI.IOS` is active
- `TMessagesProj/src/main/java/it/octogram/android/app/fragment/PreferencesFragment.java` — apply iOS rounded grouped cards on AMOLED background
- `TMessagesProj/src/main/java/org/telegram/ui/DialogsActivity.java` — add NOIR AI ActionBar button and frosted-glass `NoirIosTabBar`
- `TMessagesProj/src/main/java/org/telegram/ui/ChatActivity.java` — add NOIR AI header button opening `NoirAiBottomSheet` with current chat context
- `TMessagesProj/src/main/java/it/octogram/android/app/ui/OctoMainSettingsUI.java` — add `NOIR AI & Design` entry

## 4. Proposed Client-Side HTTP API Contract (Draft)

> **Important:** The paths and JSON fields below are a **client-side proposal** used by `HttpNoirAiBackendClient` and `StubNoirAiBackendClient`. They do **not** describe the existing NOIR AI Backend's actual routes or protocol. Once the real endpoint specification is provided, only `HttpNoirAiBackendClient` (or a new `NoirAiBackendApi` implementation) needs to be adapted — UI and Telegram code remain unchanged.

### 4.1 Health check
- `GET {baseUrl}/v1/health` (proposed)
- Returns backend availability status and human-readable status message.

### 4.2 Send prompt with optional chat context
- `POST {baseUrl}/v1/agent/messages` (proposed)
- Request body:
  - `requestId` (string, UUID)
  - `conversationId` (string, optional session identifier)
  - `prompt` (string, user instruction)
  - `chatContext` (optional object): `chatId`, `chatType` (`private` | `group` | `supergroup` | `channel`), `title`, `messages[]` (`messageId`, `senderLabel`, `outgoing`, `text`, `timestampSec`)
  - `allowedClientActions` (string[], e.g., `["insert_draft", "send_message"]` — derived from user policy in `NoirConfig`)
  - `clientMeta` (`app`: `"NOIR Messenger"`, `appId`: `"com.noir.messenger"`, `version`: string, `platform`: `"android"`)
- Response body:
  - `requestId` (string)
  - `conversationId` (string)
  - `replyText` (string)
  - `proposedActions[]` (optional): `actionId`, `type` (`INSERT_DRAFT` | `SEND_MESSAGE` | `BACKEND_ACTION` | `UNKNOWN`), `title`, `description`, `requiresConfirmation` (bool), `targetChatId` (long, optional), `payload` (JSON object)
  - `stub` (bool — true only in local stub mode)
  - `statusMessage` (string, optional)

### 4.3 Submit user decision on a proposed action
- `POST {baseUrl}/v1/agent/actions/{actionId}/decision` (proposed)
- Request body: `requestId`, `conversationId`, `actionId`, `decision` (`APPROVE` | `REJECT`), `executedLocally` (bool, optional)
- Response body: `actionId`, `accepted` (bool), `status` (string), `message` (string)

### Action safety model
- Client-side Telegram actions (`INSERT_DRAFT`, `SEND_MESSAGE`) are **never** executed silently: the user sees an approval card in `NoirAiBottomSheet` and must explicitly tap **Approve**.
- Server-side actions (`BACKEND_ACTION`, which NOIR AI Backend may later route to its MCP connection) require explicit user approval when `requiresConfirmation` is `true` and are only sent to the backend after tapping **Approve**.

## 5. Secrets & Telegram API Credentials

Do **not** commit real credentials to GitHub:
- Copy `local.properties.sample` → `local.properties` (already in `.gitignore`).
- Set your own credentials from `https://my.telegram.org`:
  ```properties
  TELEGRAM_APP_ID=12345678
  TELEGRAM_APP_HASH=your_own_api_hash_here
  ```
- Optional: provide your own `google-services.json` matching `com.noir.messenger` for FCM push notifications. If absent or mismatched, the Gradle `google-services` plugin is automatically skipped so debug builds succeed cleanly without third-party Firebase configs.
- Optional: `sign.file=/path/to/signing.properties` for release signing (debug builds use the standard Android debug keystore).

## 6. Staged Implementation & Build Verification Plan

1. **Stage 1 — Architecture & Config:** Write this document, configure rebranding (`NOIR Messenger`, `com.noir.messenger`), remove third-party `api_id`/`api_hash`, make `google-services` conditional. *(Verify Gradle config/build.)*
2. **Stage 2 — Modular NOIR AI Core:** Create `noir/config`, `noir/api`, `noir/network`, `noir/bridge`, and `noir/theme`. *(Verify compilation.)*
3. **Stage 3 — NOIR AI UI:** Create `NoirAiBottomSheet`, `NoirAiSettingsUI`, wire buttons into `DialogsActivity`, `ChatActivity`, and `OctoMainSettingsUI`. *(Verify compilation.)*
4. **Stage 4 — AMOLED & iOS Design Layer:** Default `Amoled` theme with `#000000` + iOS blue accent, add `InterfaceSwitchUI.IOS`, iOS rounded grouped cards in `PreferencesFragment`, frosted-glass `NoirIosTabBar` in `DialogsActivity`. *(Verify compilation.)*
5. **Stage 5 — Full Gradle Debug APK (`arm64-v8a`):** Build installable debug APK for Motorola Edge 60 and report exact output path + verification status.
