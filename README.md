<div align="center">

<img src="images/spotifeishin.png" alt="m-feishin" width="640" />

# m-feishin

### A modern, native Android music player for your self-hosted server.

Stream your library from **Jellyfin**, **Navidrome**, or any **Subsonic**-compatible server — built from the ground up with Jetpack Compose and Media3.

[![Platform](https://img.shields.io/badge/platform-Android-3DDC84?style=flat-square&logo=android&logoColor=white)](#)
[![minSdk](https://img.shields.io/badge/minSdk-26-blue?style=flat-square&logo=android&logoColor=white)](#)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.2.10-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](#)
[![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material3-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)](#)
[![License](https://img.shields.io/badge/license-GPL--3.0-brightgreen?style=flat-square)](#license)

</div>

---

## ✨ Features

- 🎵 **Multi-server** — connect to Jellyfin, Navidrome, or Subsonic backends; switch between saved servers on the fly
- ▶️ **Gapless-ready playback** powered by Media3 ExoPlayer, with a full background `MediaSession` (notification + lock-screen controls, Android Auto-ready)
- 📚 **Full library browsing** — Home, Albums, Artists, Playlists, Genres, Folders, Radio, and global Search
- 🔀 **Queue control** — reorder, add next/last, shuffle, repeat, and playback speed/pitch
- ❤️ **Favorites & ratings** synced with your server
- 🎤 **Synced lyrics** from multiple providers (LrcLib, Genius, NetEase, SimpMusic) with automatic best-match scoring
- 🎨 **Material 3** UI with dynamic, palette-aware theming

> Active development — see [`TODO.md`](TODO.md) for the live feature roadmap.

## 📱 Screenshots

> _Coming soon._

## 🏗️ Tech Stack

| Concern | Choice |
|---|---|
| UI | Jetpack Compose + Material 3 |
| Playback | Media3 ExoPlayer + MediaSession |
| Networking | Retrofit + OkHttp + kotlinx.serialization |
| DI | Hilt (KSP) |
| Persistence | DataStore Preferences + Room |
| Images | Coil 3 |
| Navigation | Navigation Compose |
| Async | Kotlin Coroutines + Flow |

**Architecture:** a single `ApiController` reads the active server and dispatches to a per-backend `MusicRepository` (Jellyfin / Navidrome / Subsonic), each normalizing responses into shared domain models. Screens follow MVVM — `ViewModel` + `StateFlow` driving Compose UI.

## 🚀 Getting Started

**Requirements:** Android Studio (latest stable), JDK 17, an Android device or emulator running API 26+.

```bash
git clone <repo-url>
cd m-feishin

# Build a debug APK
./gradlew assembleDebug

# Build and install on a connected device/emulator
./gradlew installDebug
```

Open the project in Android Studio and hit **Run**, or use the Gradle commands above.

On first launch, add your server: pick the type (Jellyfin / Navidrome / Subsonic), enter the URL and credentials, then start streaming.

## 🧪 Development

```bash
./gradlew test                  # JVM unit tests
./gradlew connectedAndroidTest  # Instrumented tests (needs a device/emulator)
./gradlew lint                  # Android lint
```

| Setting | Value |
|---|---|
| `minSdk` | 26 |
| `compileSdk` / `targetSdk` | 36 |
| Language | Kotlin 2.2.10 (Java 17) |
| Build | AGP 9.1.1 |
| Namespace | `com.devop.m_feishin` |

## 🙏 Credits

m-feishin is a native Android reimagining of [**Feishin**](https://github.com/jeffvli/feishin) by [jeffvli](https://github.com/jeffvli) — a modern self-hosted music player. All credit for the original design and concept goes to the Feishin project and its contributors.

## License

Released under the [GPL-3.0](https://www.gnu.org/licenses/gpl-3.0.en.html) license, following the upstream Feishin project.
