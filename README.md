<p align="center"><img src="images/logo.png" alt="m-feishin" width="140" /></p>

<h1 align="center">m-feishin</h1>

A native Android client for self-hosted music servers — **Navidrome**, **Jellyfin** and any **Subsonic**-compatible backend. Runs on phones and on Android TV from the same APK.

It started as a port of [Feishin](https://github.com/jeffvli/feishin), the desktop player, and follows its behavior closely: same server support, same queue logic, same lyrics providers. The UI is rebuilt from scratch in Jetpack Compose, and playback runs on Media3.

Still in active development. [`TODO.md`](TODO.md) tracks what's done and what's next.

## Features

- Multiple saved servers (Navidrome, Jellyfin, Subsonic), switchable at any time
- Library browsing: home, albums, artists, songs, playlists, genres, folders, radio, favorites, search
- Background playback with notification and lock-screen controls (MediaSession)
- Gapless playback, optional transcoding, stream caching, and buffering tuned for mobile data
- Queue editing, shuffle/repeat, an "Up next" block for songs added with *Play next*, and track mixes that keep the queue going
- Favorites and ratings synced with the server
- Synced lyrics from LrcLib, Genius, NetEase and SimpMusic, picking the best match automatically
- Android TV interface built for the remote (D-pad navigation, dedicated now-playing and settings screens)

## Install

Download the APK from the [Releases](../../releases) page and install it on your phone or TV box (you'll need to allow installs from unknown sources). The same APK works on both: on Android TV the app shows up in the TV launcher with its own interface.

On first launch, pick the server type, enter the URL and your credentials.

## Building

You need Android Studio (or just JDK 17 + the Android SDK). Min API is 26.

```bash
git clone https://github.com/Zannael/m-feishin.git
cd m-feishin
./gradlew assembleDebug      # debug APK
./gradlew installDebug       # build and install on a connected device
./gradlew test               # unit tests
```

Release builds are signed only if a `keystore.properties` file exists at the repo root (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`); otherwise they come out unsigned.

## Under the hood

Kotlin, Jetpack Compose (Material 3, plus Compose for TV), Media3 ExoPlayer, Hilt, Retrofit + OkHttp + kotlinx.serialization, DataStore, Coil 3.

A single `ApiController` reads the active server and hands back the matching repository (Jellyfin, Navidrome or Subsonic), each of which maps the server's responses to shared domain models — the same structure as Feishin's `controller.ts`. Screens are ViewModel + StateFlow.

## Credits

All credit for the original app, its design and most of the logic goes to [Feishin](https://github.com/jeffvli/feishin) by [jeffvli](https://github.com/jeffvli) and its contributors.

## License

[GPL-3.0](LICENSE), same as Feishin.
