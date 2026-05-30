---
name: project-mfeishin
description: m-feishin Android port of Feishin desktop music player — status, architecture, screens completed
metadata:
  type: project
---

## Project: m-feishin (Android port of Feishin)

Full 1:1 port of Feishin (Electron/React music player) to native Android (Kotlin + Jetpack Compose).

**Status**: APK builds successfully (24MB debug). All screens implemented.

## Tech Stack
- AGP 9.1.1, Kotlin 2.2.10, Compose Material3
- Hilt 2.59.1 (DI), KSP 2.3.8
- Media3/ExoPlayer (playback + MediaSession)
- Retrofit 2.11.0 + kotlinx.serialization
- Coil3 (image loading), DataStore (preferences)
- Navigation Compose 2.9.0

## Screens Implemented
Login, ServerList, Home, Albums (list+detail), Artists (list+detail+albumartist variants), Songs, Genres (list+detail), Playlists (list+detail), Radio, Search, Favorites, NowPlaying (tabs: player/queue/lyrics), FolderBrowser, Settings

## API Support
- Subsonic (MD5 token auth per-request)
- Navidrome (extends Subsonic/OpenSubsonic)
- Jellyfin (Bearer token)

## Key Architecture
- `ApiController` dispatches to correct repository by `ServerType`
- `PlayerController` (@Singleton) — holds ExoPlayer, StateFlows for queue/position/duration
- `PlayerViewModel` — 8-flow combine for full `PlayerUiState`
- `AuthPreferences` + `SettingsPreferences` — DataStore
- `QueueSong` = `Song + UUID uniqueId` (mirrors Feishin `_uniqueId`)

**Why:** See [[build-config-agp9]] for critical build setup discoveries.
