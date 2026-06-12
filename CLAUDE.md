# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Repo Overview

This repo is a **1:1 port of the Feishin desktop music player to native Android**.

- **`app/`** — the Android port being built (Kotlin + Jetpack Compose + Media3). **This is the active product.**
- **`tools/feishin/`** — Feishin: the upstream self-hosted music player (Electron + React + TypeScript). Kept as the **reference implementation** to port from, not a build target.

When porting a feature, find its Feishin counterpart under `tools/feishin/src/` and mirror the behavior. `TODO.md` (repo root) tracks port progress phase by phase. The two projects are independent builds with no shared code. `tools/feishin/` is **gitignored and never pushed** — don't stage or commit anything under it.

> Note: prose in this file and `AGENTS.md` can drift — trust executable config (`build.gradle.kts`, `package.json`, `libs.versions.toml`) when it disagrees.

---

## Android Port (`app/`) — the main project

### Commands (from repo root)

```bash
./gradlew assembleDebug            # Build debug APK
./gradlew installDebug             # Build + install to device/emulator
./gradlew test                     # Unit tests (JVM)
./gradlew connectedAndroidTest     # Instrumented tests (needs device/emulator)
./gradlew lint                     # Android lint
```

- minSdk 26, targetSdk/compileSdk 36, Java 17, Kotlin 2.2.10, AGP 9.1.1
- Package/namespace: `com.devop.m_feishin`
- DI: Hilt + KSP. Persistence: Room + DataStore Preferences. Player: Media3 ExoPlayer + MediaSession. HTTP: Retrofit + OkHttp + kotlinx.serialization. Images: Coil3.

### Architecture (mirrors Feishin)

Source under `app/src/main/java/com/devop/m_feishin/`:

- `data/api/controller/ApiController.kt` — single dispatch point, the analog of Feishin's `controller.ts`. Reads the active server from `AuthPreferences`, builds a Retrofit instance, and returns the matching `MusicRepository` by server type:
  - `data/api/jellyfin/` (`JellyfinApi` + `JellyfinRepository`)
  - `data/api/navidrome/` (`NavidromeRepository`)
  - `data/api/subsonic/` (`SubsonicApi` + `SubsonicRepository`)
  Each repository normalizes raw responses to shared domain types. To add/change an endpoint, touch the API + repository for **every** relevant server type.
- `domain/model/DomainTypes.kt` — Kotlin port of Feishin's `src/shared/types/domain-types.ts`. `domain/repository/MusicRepository.kt` is the server-agnostic interface.
- `player/` — `PlayerController`, `PlayerViewModel`, `PlaybackService` (Media3 foreground service + MediaSession).
- `data/datastore/` — `AuthPreferences`, `SettingsPreferences`, `QueuePreferences` (DataStore-backed; analog of Feishin's Zustand stores).
- `data/lyrics/` — pluggable remote lyric providers (LrcLib, Genius, NetEase, SimpMusic) wired via Hilt multibinding (`di/LyricProviderKey.kt`), scored by `LyricsScoring.kt`.
- `ui/screens/` — Compose screens per library view (albums, artists, songs, playlists, home, search, login, servers, nowplaying, settings, …), each typically with a ViewModel exposing `StateFlow`. `ui/navigation/` holds `Routes.kt` + `AppNavigation.kt`.

### Port mapping (desktop → Android)

| Feishin (desktop) | Android |
|---|---|
| Zustand stores | ViewModel + StateFlow |
| React Query | Repository + Flow caching |
| React Router | Navigation Compose |
| Mantine UI | Material3 + custom Compose |
| MPV / Web Audio | Media3 ExoPlayer |
| electron-store / IndexedDB | DataStore Preferences + Room |
| Axios / ts-rest | Retrofit + OkHttp |
| MPRIS / media keys | MediaSession + notification |

---

## Feishin reference (`tools/feishin/`)

Read-only reference. Build/run only when verifying upstream behavior. Requires Node v23.11.0 and pnpm; run commands from `tools/feishin/`.

```bash
pnpm install            # postinstall runs electron-builder install-app-deps
pnpm run dev            # Electron dev server
pnpm run dev:watch      # dev server with main/preload HMR
pnpm run dev:remote     # remote web control UI
pnpm run typecheck      # tsconfig.node.json + tsconfig.web.json
pnpm run lint           # typecheck + eslint + stylelint (--max-warnings=0)
pnpm run i18next        # regenerate translation files from source
```

Focused (faster than full `lint`): `typecheck:node`, `typecheck:web`, `lint-code`, `lint-styles`.

No unit tests; QA is manual, typecheck is the correctness gate.

### Process split

| Layer | Path | Role |
|---|---|---|
| Main | `src/main/` | Electron main; MPV integration, IPC, OS integrations (per-platform under `features/{core,darwin,linux,win32}/`) |
| Preload | `src/preload/` | Safe IPC bridge to renderer |
| Renderer | `src/renderer/` | React UI (majority of code) |
| Remote | `src/remote/` | Separate Vite app — web remote control UI |
| Shared | `src/shared/` | Types/utils/constants across processes |

Path aliases (`electron.vite.config.ts` + `tsconfig*.json`): `/@/renderer`, `/@/main`, `/@/preload`, `/@/remote`, `/@/shared`, `/@/i18n`.

### Key directories

- `src/renderer/api/controller.ts` — dispatch by active server type to `jellyfin/`, `navidrome/`, `subsonic/`, each a paired `*-api.ts` (raw `@ts-rest` HTTP) + `*-controller.ts` (normalize to domain types).
- `src/renderer/store/` — Zustand stores (`player`, `auth`, `settings`, `app`, …), persisted via electron-store (desktop) or idb-keyval (web).
- `src/renderer/features/` — per-feature `components/` (+ optional `hooks/`, `api/`): `player/`, `albums/`, `artists/`, `songs/`, `playlists/`, `settings/`, `sidebar/`, `shared/`.

### Styling & tooling

- React 19 built with `babel-plugin-react-compiler` (`vite.react-plugin.ts`) — do **not** add defensive `useMemo`/`useCallback`.
- ESLint: tabs, single quotes, semicolons, curly braces; lint fails on any warning.
- CSS Modules (`.module.css`) scoped as `fs-[name]-[local]`; Mantine v9 + PostCSS (`postcss-preset-mantine`).
