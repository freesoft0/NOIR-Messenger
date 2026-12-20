<div align="center">

<img src="images/noir/noir_logo.png" width="140" alt="NOIR Messenger Logo" />

# NOIR Messenger

**Кастомный Android-клиент Telegram на базе [OctoGram](https://github.com/OctoGramApp/OctoGram) (GPL-2.0)**  
Абсолютно чёрная тема **AMOLED `#000000`** • стиль **Telegram iOS** • модульная интеграция с **NOIR AI Backend**

![Platform](https://img.shields.io/badge/Platform-Android-34C759?style=flat-square&logo=android&logoColor=white)
![Application ID](https://img.shields.io/badge/Package-com.noir.messenger-007AFF?style=flat-square)
![Base](https://img.shields.io/badge/Base-OctoGram%203.4.3%20%7C%20Telegram%2012.2.6-2990FF?style=flat-square)
![Theme](https://img.shields.io/badge/Theme-AMOLED%20%23000000-000000?style=flat-square)
![AI Mode](https://img.shields.io/badge/NOIR%20AI-Stub%20Mode%20Ready-FF9F0A?style=flat-square)
![License](https://img.shields.io/badge/License-GPL--2.0-8E8E93?style=flat-square)

</div>

---

## О проекте

**NOIR Messenger** — неофициальный Telegram-клиент для Android (`com.noir.messenger`), созданный на базе открытого репозитория [OctoGramApp/OctoGram](https://github.com/OctoGramApp/OctoGram).

Ключевые задачи проекта:
- **AMOLED Black (`#000000`) по умолчанию** с акцентом Telegram iOS Blue (`#007AFF` / `#2990FF`).
- **Визуальный стиль Telegram iOS**: плавающий полупрозрачный нижний Tab Bar, скруглённые группированные секции настроек (`#1C1C1E`), аутентичные iOS-переключатели (`InterfaceSwitchUI.IOS`), иконки `SOLAR`, размытие и плавная навигация.
- **Модульная архитектура NOIR AI**: изолированный пакет `it.octogram.android.noir` с отдельным HTTP/JSON-контрактом между Android-клиентом и внешним **NOIR AI Backend** — без дублирования MCP-сервера и без секретов на стороне клиента.
- **Полная совместимость с OctoGram и Telegram**: все возможности оригинального клиента, включая встроенные AI-функции OctoGram, сохранены.

---

## Интерфейс

> **Примечание:** изображения ниже — визуальные концепт-иллюстрации реализованных UI-компонентов (не живые скриншоты с физического устройства Motorola Edge 60). После установки APK со своими Telegram API credentials их можно заменить реальными скриншотами.

<table>
  <tr>
    <td align="center" width="25%">
      <img src="images/noir/preview_chats.jpg" width="220" alt="Список чатов и iOS Tab Bar" /><br/>
      <sub><b>Список чатов &amp; iOS Tab Bar</b><br/><code>DialogsActivity</code> • <code>NoirIosTabBar</code></sub>
    </td>
    <td align="center" width="25%">
      <img src="images/noir/preview_chat_view.jpg" width="220" alt="Экран диалога" /><br/>
      <sub><b>Экран диалога</b><br/><code>ChatActivity</code> • градиент <code>#0057D9 → #007AFF</code></sub>
    </td>
    <td align="center" width="25%">
      <img src="images/noir/preview_ai_sheet.jpg" width="220" alt="Окно NOIR AI" /><br/>
      <sub><b>Окно NOIR AI (Stub Mode)</b><br/><code>NoirAiBottomSheet</code> • подтверждение действий</sub>
    </td>
    <td align="center" width="25%">
      <img src="images/noir/preview_settings.jpg" width="220" alt="Настройки NOIR AI & Design" /><br/>
      <sub><b>NOIR AI &amp; Design</b><br/><code>NoirAiSettingsUI</code> • <code>InterfaceSwitchUI.IOS</code></sub>
    </td>
  </tr>
</table>

---

## Архитектура NOIR AI

Существующий **Telegram MCP Server** остаётся строго на стороне серверной инфраструктуры **NOIR AI**. Android-клиент не говорит по протоколу MCP, не хранит ключи LLM или MCP-токены и работает только через HTTP/JSON API.

```mermaid
flowchart LR
    subgraph Android["NOIR Messenger (Android • com.noir.messenger)"]
        UI["NoirAiBottomSheet / NoirAiSettingsUI"]
        Bridge["TelegramContextBridge"]
        Service["NoirAiService & Pure API DTO"]
        Stub["StubNoirAiBackendClient (активен)"]
        Http["HttpNoirAiBackendClient (готов)"]
        UI --> Bridge
        UI --> Service
        Service --> Stub
        Service --> Http
    end

    subgraph Cloud["NOIR AI Backend (отдельная облачная среда)"]
        Auth["Auth & Secrets Storage"]
        Agent["NOIR AI Agent & Policy Checks"]
        MCP["Existing Telegram MCP Server"]
        Auth --> Agent
        Agent --> MCP
    end

    Http -- "HTTP / JSON API (endpoint задаётся позже)" --> Auth
```

- Сейчас включён **Stub Mode** (`backendBaseUrl = ""`) для безопасного тестирования UI, передачи контекста чата и карточек подтверждения действий.
- Все действия (`INSERT_DRAFT`, `SEND_MESSAGE`, `BACKEND_ACTION`) требуют явного нажатия **«Подтвердить»**.
- Подробное описание слоёв и чернового HTTP-контракта: [`docs/NOIR_ARCHITECTURE.md`](docs/NOIR_ARCHITECTURE.md).

---

## Структура модуля `it.octogram.android.noir`

```text
TMessagesProj/src/main/java/it/octogram/android/noir/
├── config/
│   └── NoirConfig.java               # Изолированные настройки NOIR (без секретов)
├── api/
│   ├── NoirAiBackendApi.java         # Чистый интерфейс backend (без TLRPC/UI)
│   ├── NoirAiModels.java             # DTO и JSON-сериализация
│   └── NoirAiException.java          # Типизированные ошибки сети/API
├── network/
│   ├── HttpNoirAiBackendClient.java  # HTTP/JSON-клиент (HTTPS по умолчанию)
│   ├── StubNoirAiBackendClient.java  # Локальная заглушка (STUB MODE)
│   └── NoirAiService.java            # Фоновое выполнение, отмена и переключение клиентов
├── bridge/
│   └── TelegramContextBridge.java    # Адаптер к MessageObject / SendMessagesHelper
├── theme/
│   └── NoirThemeDefaults.java        # Токены AMOLED #000000 + iOS Blue + glass
└── ui/
    ├── NoirAiBottomSheet.java        # Интерактивная шторка NOIR AI
    ├── NoirAiSettingsUI.java         # Экран настроек NOIR AI & Design
    ├── NoirIosTabBar.java            # Плавающий стеклянный нижний Tab Bar
    └── NoirRoundedCardHelper.java    # Скруглённые группированные карточки настроек
```

---

## Сборка из исходников

### 1. Требования
- JDK 21
- Android SDK (`compileSdk 36`, `build-tools 36.0.0`), NDK `27.2.12479018`, CMake `3.22.1+` / `4.0+`
- `ccache` (в системе или из папки `Tools/ccache/`)

### 2. Настройка своих ключей (`local.properties`)
**Не публикуйте секреты в GitHub.** Файл `local.properties` уже добавлен в `.gitignore`.

Скопируйте шаблон `local.properties.sample` в `local.properties` и укажите собственные ключи с [my.telegram.org](https://my.telegram.org):

```properties
sdk.dir=/path/to/Android/sdk
TELEGRAM_APP_ID=12345678
TELEGRAM_APP_HASH=your_own_api_hash_here

# Опционально:
MAPS_API_KEY=
# sign.file=/path/to/signing.properties
```

- Плагин `google-services` применяется автоматически **только** если в `TMessagesProj_App/google-services.json` есть пакет `com.noir.messenger`. Без него debug-сборка всё равно проходит успешно.
- Чужие `api_id` / `api_hash` из [`BuildVars.java`](TMessagesProj/src/main/java/org/telegram/messenger/BuildVars.java) удалены.

### 3. Сборка Debug APK (Motorola Edge 60 / `arm64-v8a`)

```bash
./gradlew :TMessagesProj_App:assembleDebug -PnoirArm64Only=true --no-daemon
```

Готовый APK появится в `TMessagesProj_App/build/outputs/apk/debug/NOIR-Messenger-3.4.3-3783-universal.apk`.

---

## Статус и дорожная карта

- [x] Ребрендинг (`NOIR Messenger`, `com.noir.messenger`), удаление чужих `api_id`/`api_hash`
- [x] Модульный слой `it.octogram.android.noir` + локальная заглушка `Stub Mode`
- [x] Кнопки NOIR AI в списке чатов и внутри чата, `NoirAiBottomSheet`, `NoirAiSettingsUI`
- [x] Тема `Amoled` (`#000000`) + Telegram iOS Blue по умолчанию
- [x] `InterfaceSwitchUI.IOS`, скруглённые карточки настроек, плавающий `NoirIosTabBar`
- [x] Проверенный Debug APK для `arm64-v8a` (`libocto.49.so`)
- [ ] Подключение реального endpoint **NOIR AI Backend** и отключение `Stub Mode`
- [ ] Сквозной `NoirIosTabBar` на вкладках Контакты / Звонки / Настройки и счётчик непрочитанных
- [ ] Замена иконки приложения на логотип NOIR и публикация реальных скриншотов с устройства

---

## Благодарности и лицензия

Проект распространяется под лицензией **[GNU General Public License v2.0](LICENSE)** (в соответствии с требованиями upstream-проектов).

- [OctoGram](https://github.com/OctoGramApp/OctoGram) — базовая кодовая база и AI/UI-фреймворк
- [Telegram for Android](https://github.com/DrKLO/Telegram) — основа мессенджера
