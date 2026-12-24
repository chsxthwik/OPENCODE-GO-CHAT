<p align="center"><img src="docs/banner.png" alt="GoChat: a native Android client for OpenCode Go" width="100%"></p>

[![CI](https://github.com/chsxthwik/OPENCODE-GO-CHAT/actions/workflows/android.yml/badge.svg)](https://github.com/chsxthwik/OPENCODE-GO-CHAT/actions/workflows/android.yml)

GoChat is a native Android chat app for [OpenCode Go](https://opencode.ai/docs/go/), written in Kotlin and Compose. Paste one API key, pick a model and chat. It runs on Android 8.0 and newer.

## What it does

Replies stream in as they are written, and you can stop one, resume it if the connection drops, or ask again with another model. Tables, code blocks, lists and links are drawn properly, and each code block has its own copy button.

Chats are stored on the phone. You can search all of them, rename them, give each its own instructions, and branch off from any message.

You can attach code, documents and, on models that can see, images. Large images are scaled down first.

Agent mode plans a task, asks for your approval, then works through the steps and checks the result. If it is interrupted, it picks up where it stopped.

Your API key is encrypted with AES-256-GCM, using a key held in the Android Keystore. Backups are off and there are no analytics. A custom gateway must use https, except on localhost and your own network.

## Install

Download the debug APK from the latest successful run of the [CI workflow](https://github.com/chsxthwik/OPENCODE-GO-CHAT/actions/workflows/android.yml) (Artifacts), or build it yourself:

```bash
./gradlew assembleDebug   # app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest
```

Requires JDK 17 and the Android SDK (platform 37.2).

## Usage

1. Subscribe to OpenCode Go at [opencode.ai/zen](https://opencode.ai/zen) and copy your API key.
2. Paste it in GoChat and tap Connect. The key is checked against `/models` and stored encrypted.
3. Pick a model and chat.

The app sends a stable `x-opencode-session` header per install so the gateway can route and cache requests.

## How it works

```mermaid
flowchart LR
  UI[Compose UI] --> VM[ChatViewModel]
  VM --> Repo[ChatRepository / Room]
  VM --> Agent[AgentEngine]
  VM --> Api[GoApi]
  Agent --> Api
  Api -->|SSE, protocol fallback| GW[(OpenCode Go gateway)]
  VM --> Vault[KeyVault / AndroidKeyStore]
```

Transient failures (network, 5xx, rate limit) get one backoff retry per endpoint. Bad keys, quota errors and other 4xx responses stop immediately.

## Limits

- Debug builds are what CI produces; there is no signed release or store listing.
- Vision support is detected from the model id, so some vision models may not be flagged.

## License

[MIT](LICENSE), by QUANTUM.
