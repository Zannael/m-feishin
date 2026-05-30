# AGENTS.md

## Repo Shape

- This repo is a **native Android port of the Feishin desktop music player**. The product is the Android app in `app/`.
- `tools/feishin/` is the upstream Feishin source (Electron + React + TS), kept as a **read-only reference** to port from. It is **gitignored** (`.gitignore` excludes `tools/feishin/`) and never pushed.
- Port progress is tracked in `TODO.md` (repo root), phase by phase.
- `CLAUDE.md` has the longer architecture summary. Trust executable config (`build.gradle.kts`, `libs.versions.toml`) when prose disagrees.

## Android App (`app/`) — the product

- Run Gradle from repo root: `./gradlew assembleDebug`, `./gradlew installDebug`, `./gradlew test`, `./gradlew connectedAndroidTest`, `./gradlew lint`.
- `connectedAndroidTest` requires a device/emulator.
- Config: package/namespace `com.devop.m_feishin`, `compileSdk`/`targetSdk` 36, `minSdk` 26, Java 17, Kotlin 2.2.10, AGP 9.1.1, Hilt + KSP.
- Stack: Jetpack Compose (Material3), Media3 ExoPlayer + MediaSession, Room + DataStore Preferences, Retrofit + OkHttp + kotlinx.serialization, Coil3.
- Architecture mirrors Feishin: `data/api/controller/ApiController.kt` dispatches by active server type to Jellyfin/Navidrome/Subsonic repositories (each normalizes to `domain/model/DomainTypes.kt`). Touch the API + repository for every relevant server type when changing an endpoint.
- State: ViewModel + `StateFlow` per `ui/screens/*`. Persistence via `data/datastore/*`. Lyrics: pluggable providers in `data/lyrics/` wired with Hilt multibinding.

## Feishin Reference (`tools/feishin/`)

- Read-only. Build/run only to verify upstream behavior. Requires Node `v23.11.0` and pnpm; run from `tools/feishin/`.
- Install: `pnpm install` (`postinstall` runs `electron-builder install-app-deps`).
- Dev: `pnpm run dev` (Electron), `pnpm run dev:watch` (main/preload HMR), `pnpm run dev:remote` (remote web UI).
- Verify: `pnpm run typecheck` (node + web TS configs); `pnpm run lint` (typecheck + ESLint + Stylelint, zero warnings). Focused: `typecheck:node`, `typecheck:web`, `lint-code`, `lint-styles`.
- i18n extraction is manual: `pnpm run i18next` after changing translatable strings. No unit tests.
- Process split: `src/main/` (Electron main, MPV/IPC, per-platform under `features/{core,darwin,linux,win32}/`), `src/preload/` (IPC bridge), `src/renderer/` (React app), `src/remote/` (separate Vite remote app), `src/shared/` (shared types/utils).
- API dispatch starts at `src/renderer/api/controller.ts`; servers in `jellyfin/`, `navidrome/`, `subsonic/` as paired `*-api.ts` (raw `@ts-rest`) + `*-controller.ts` (normalizers). Persisted state in Zustand stores under `src/renderer/store/`.
- React 19 + `babel-plugin-react-compiler`: do not add defensive `useMemo`/`useCallback`. ESLint enforces tabs, single quotes, semicolons, curly braces; lint fails on warnings. CSS Modules scoped `fs-[name]-[local]`; Mantine v9.
