# TranslatorDIY

Translate chat messages straight from the **message long-press menu**.

## What it does

- Long-press any message → tap **"Translate message"**
- The translation opens in a dialog with **Copy** and **Retranslate** buttons
  (a toast is shown if the dialog can't be displayed)
- Results are **cached per message id** — tapping again is instant
- Optional **auto-translate**: when enabled in settings, incoming messages
  are translated in place automatically (marked ` (translated)`)

## Translation backends

| Order | Backend | Notes |
|-------|---------|-------|
| 1 (primary) | Google gtx (`translate.googleapis.com`) | auto-detect source; one retry + delay on rate limit (HTTP 429) |
| 2 (fallback) | LibreTranslate `POST /translate` | used only if a URL is configured in settings |

No paid APIs, no bot tokens, no extra runtime libraries — just Aliucord's
built-in HTTP layer and Android's `org.json`.

## Settings

| Setting | Default | Meaning |
|---------|---------|---------|
| Target language | `en` | language code to translate into (`en`, `ms`, `ja`, `zh-CN`…) |
| LibreTranslate URL | *(blank)* | fallback endpoint, e.g. `https://libretranslate.com`; blank disables it |
| Auto-translate incoming | `off` | translate every incoming message in place |
| Clear translation cache | — | drops all cached translations |

## Robustness

- Empty / attachment-only / null `message.content` → friendly toast, no crash
- Network errors → error toast (never a crash)
- gtx rate limit → single retry after1.5 s, then fallback, then error toast
- Every patch is installed defensively: if a future Discord build renames a
  hook, the plugin logs the error and keeps running (menu item just won't appear)

## Install

1. Build (see below) or grab the `TranslatorDIY-plugin` CI artifact
2. Copy `TranslatorDIY.zip` to `/sdcard/Aliucord/plugins/` on the phone
3. Aliucord → Settings → Plugins → enable **TranslatorDIY**
4. Reopen a chat, long-press a message → **Translate message**

## Build

```sh
./gradlew make                       # all plugins
./gradlew :plugins:TranslatorDIY:make  # just this one
```

Output: `plugins/TranslatorDIY/build/outputs/**/TranslatorDIY.zip`
(CI uploads it as the `TranslatorDIY-plugin` artifact.)

## Requirements

- **Discord version `126021`** (the only version the Aliucord Gradle plugin
  builds against; all hook names in this plugin were verified against that
  exact build's dex)
- Aliucord installed on the device
- JDK 21+ to build from source
