# Feishin Android Port — TODO

Full 1:1 port of tools/feishin-development to native Android (Kotlin + Jetpack Compose + Media3).

## Tech Stack Decisions
| Feishin (desktop) | Android |
|---|---|
| Zustand stores | ViewModel + StateFlow |
| React Query | Repository + Flow caching |
| React Router | Navigation Compose |
| Mantine UI | Material3 + custom Compose |
| MPV / Web Audio | Media3 ExoPlayer |
| electron-store / IndexedDB | DataStore Preferences + Room |
| Axios / ts-rest | Retrofit + OkHttp |
| Zustand immer | MutableStateFlow + copy() |
| Discord RPC | (skip — Android irrelevant) |
| MPRIS (Linux) | MediaSession + notification |

---

## PHASE 1 — Foundation [x]
- [x] Initial Android project (scaffold only)
- [x] **1.1** Update libs.versions.toml with all dependencies (AGP 9.1.1, KSP 2.3.8, Hilt 2.59.1, Media3, Retrofit 2.11, Coil3, DataStore, Navigation Compose)
- [x] **1.2** Update app/build.gradle.kts (correct AGP 9.x plugin setup — no kotlin.android, only kotlin.compose)
- [x] **1.3** Update root build.gradle.kts (Hilt plugin)
- [x] **1.4** Project package structure

---

## PHASE 2 — Domain Models [x]
Port src/shared/types/domain-types.ts to Kotlin data classes.
- [x] **2.1** Enums: ServerType, LibraryItem, SortOrder, ExplicitStatus, ImageType, PlayerStatus, ShuffleMode, RepeatMode
- [x] **2.2** Song, Album, Artist, AlbumArtist, Genre, Playlist, Folder, RadioStation
- [x] **2.3** QueueSong, QueueData, PlayerData
- [x] **2.4** ServerListItem, ServerListItemWithCredential, User, MusicFolder
- [x] **2.5** Query param types (AlbumListQuery, SongListQuery, ArtistListQuery, etc.)
- [x] **2.6** API response types (BasePaginatedResponse, etc.)

---

## PHASE 3 — API Layer [x]
Port src/renderer/api/ — three server implementations.

### 3.1 Subsonic/OpenSubsonic [x]
- [x] Retrofit interface for all Subsonic REST endpoints
- [x] Response POJOs (Kotlin data classes with kotlinx.serialization)
- [x] Subsonic JSON envelope fix (`SubsonicResponse<T>` wrapper, `.response` at all call sites)
- [x] Controller: normalize to domain types
  - getAlbumList, getAlbumDetail, getSongList, getSongDetail
  - getArtistList, getArtistDetail, getAlbumArtistList
  - getGenreList, getGenreDetail
  - getPlaylistList, getPlaylistDetail, getPlaylistSongList
  - createPlaylist, updatePlaylist, deletePlaylist, setPlaylistSongs, addToPlaylist
  - getInternetRadioStations, createRadio, updateRadio, deleteRadio
  - createFavorite, deleteFavorite
  - authenticate (MD5 token auth per-request)
  - getStreamUrl, getDownloadUrl, getImageUrl
  - getTopSongs, getSimilarSongs, getRandomSongList
  - getMusicFolderList, getFolder
  - getLyrics, getStructuredLyrics
  - getServerInfo
- [x] Cover art URL population fixed (`coverUrl()` helper in all DTO mappings)

### 3.2 Navidrome (extends Subsonic + ND-specific) [x]
- [x] NavidromeRepository extends open SubsonicRepository
- [x] Navidrome-specific overrides

### 3.3 Jellyfin [x]
- [x] Jellyfin REST Retrofit interface
- [x] Response POJOs
- [x] Controller: normalize to domain types
- [ ] **Untested on real Jellyfin backend** — JSON shapes may need fixes

### 3.4 API Controller dispatcher [x]
- [x] ApiController: reads current ServerType, dispatches to correct impl
- [x] OkHttp client setup
- [x] kotlinx.serialization converter (Retrofit 2.11 built-in)

---

## PHASE 4 — Dependency Injection (Hilt) [x]
- [x] **4.1** FeishinApp with @HiltAndroidApp
- [x] **4.2** NetworkModule (OkHttp, Retrofit factory per server)
- [ ] **4.3** DatabaseModule (Room) — **NOT DONE**
- [x] **4.4** RepositoryModule (bind interfaces to impls)
- [x] **4.5** PlayerModule / PlaybackService wired

---

## PHASE 5 — Persistence [~]
- [ ] **5.1** Room database: ServerDao, QueueDao, CacheDao — **NOT DONE**
- [x] **5.2** DataStore: AuthPreferences (currentServer, serverList, credential)
- [x] **5.3** DataStore: SettingsPreferences (volume, repeat, shuffle, gapless, crossfade, transcoding, speed, etc.)
- [x] **5.4** DataStore: QueuePreferences — queue + index + position persisted; restored on launch (gated by `resumeOnStart`). Periodic (~5s) + event-driven save in PlayerController.

---

## PHASE 6 — Player Service (Media3) [~]
Port src/renderer/features/player/ — the core engine.
- [x] **6.1** PlaybackService (MediaSessionService + ExoPlayer) + AndroidManifest wiring
- [ ] **6.2** Gapless playback (ExoPlayer native, on by default; settings toggle not yet wired)
- [x] **6.3** Crossfade — position-derived volume envelope (fade-in/out over `crossfadeDuration`), applied in PlayerController ticker; self-correcting on seek/skip. Note: single-player fade (not overlapping playback).
- [x] **6.4** Queue management (setQueue, addToQueueNext, addToQueueLast, removeFromQueue, moveQueueItem)
- [x] **6.5** Shuffle / Repeat modes
- [x] **6.6** Speed / pitch control
- [x] **6.7** Stream URL builder (auth params resolved before setMediaItems — NPE fix)
- [x] **6.8** MediaSession + notification controls
- [x] **6.9** Sleep timer — presets dialog in full-screen player, countdown indicator, cancel
- [x] **6.10** PlayerController: StateFlows for queue, currentSong, isPlaying, currentPosition, duration (250ms ticker)
- [x] **6.11** PlayerViewModel: 8-flow combine → PlayerUiState

---

## PHASE 7 — State / Repositories [x]
All dispatched via ApiController → per-server Repository. No separate Repository layer needed beyond API layer.

---

## PHASE 8 — Navigation [x]
- [x] **8.1** Navigation Compose setup (AppNavigation.kt)
- [x] **8.2** Route definitions (typed sealed class / string routes)
- [x] **8.3** Bottom navigation bar (Home, Search, Playlists, Favorites, Settings)
- [ ] **8.4** Navigation rail (tablet) — **NOT DONE**

---

## PHASE 9 — Authentication & Server Management [x]
- [x] **9.1** Login screen
- [x] **9.2** Server type selector (Jellyfin / Navidrome / Subsonic)
- [x] **9.3** Server list screen
- [x] **9.4** Add/edit/delete server
- [x] **9.5** Music folder selector
- [x] **9.6** Server switch (multi-server support)

---

## PHASE 10 — Home Screen [x]
- [x] **10.1** HomeViewModel
- [x] **10.2** Recently played section
- [x] **10.3** Recently added section
- [x] **10.4** Random albums section
- [x] **10.5** Frequently played section

---

## PHASE 11 — Albums [x]
- [x] **11.1** AlbumListScreen (grid + list view)
- [x] **11.2** AlbumListViewModel (sort, filter, pagination)
- [x] **11.3** AlbumDetailScreen (header + song list)
- [x] **11.4** AlbumDetailViewModel
- [x] **11.5** Sort/filter bar
- [x] **11.6** Pagination (load-more on scroll)

---

## PHASE 12 — Artists [x]
- [x] **12.1** ArtistListScreen + AlbumArtistListScreen
- [x] **12.2** ArtistDetailScreen (bio, albums, top songs, similar artists tabs)
- [x] **12.3** AlbumArtistDetailScreen
- [x] **12.4** ArtistViewModel / AlbumArtistViewModel

---

## PHASE 13 — Songs [x]
- [x] **13.1** SongListScreen (sortable, filterable)
- [x] **13.2** SongListViewModel
- [x] **13.3** SongRow component

---

## PHASE 14 — Genres [x]
- [x] **14.1** GenreListScreen
- [x] **14.2** GenreDetailScreen (songs in genre)

---

## PHASE 15 — Folders [x]
- [x] **15.1** FolderBrowserScreen (file browser root)
- [x] **15.2** FolderDetailScreen (subfolders + songs, recursive)

---

## PHASE 16 — Playlists [~]
- [x] **16.1** PlaylistListScreen
- [x] **16.2** PlaylistDetailScreen (songs in playlist)
- [x] **16.3** Create/edit/delete playlist UI
- [x] **16.4** Add song to playlist (bottom sheet picker)
- [x] **16.5** Smart playlist display (Navidrome rules)

---

## PHASE 17 — Radio [~]
- [x] **17.1** RadioListScreen
- [x] **17.2** Add/edit/delete radio station UI
- [x] **17.3** Play radio stream (via queue)

---

## PHASE 18 — Search [x]
- [x] **18.1** SearchScreen (unified search)
- [x] **18.2** SearchViewModel (debounce, multi-type results)
- [x] **18.3** Tabs: Albums, Artists, Songs

---

## PHASE 19 — Favorites [x]
- [x] **19.1** FavoritesScreen (songs + albums tabs)
- [x] **19.2** Toggle favorite on songs/albums

---

## PHASE 20 — Now Playing / Player UI [x]
- [x] **20.1** MiniPlayer bar (bottom persistent, hides on full-screen routes)
- [x] **20.2** Full-screen player
  - [x] Album art (swipe left/right to skip)
  - [x] Song info (title, artist, album)
  - [x] Progress bar with seek
  - [x] Play/pause, next, previous
  - [x] Shuffle, repeat, volume, speed
  - [x] Skip forward/backward (configurable seconds)
- [x] **20.3** Queue tab (remove songs, play at index)
- [x] **20.4** PlayerViewModel

---

## PHASE 21 — Lyrics [x]
- [x] **21.1** Plain text lyrics display
- [x] **21.2** Synchronized/timed lyrics (clickable timestamps → seekTo)
- [x] **21.3** Lyrics tab in full-screen player (fallback chain: synced → plain → song.lyrics)

---

## PHASE 22 — Visualizer [ ]
- [ ] **22.1** Audio spectrum visualizer — removed for now (unstable/usability issues)
- [ ] **22.2** Toggle in full-screen player — removed for now (unstable/usability issues)

---

## PHASE 23 — Settings [~]
- [x] **23.1** SettingsScreen
- [x] **23.2** General settings (resume, gapless, skip seconds)
- [x] **23.3** Playback settings (crossfade toggle, speed, transcoding, format, bitrate)
- [x] **23.4** Appearance (dynamic colors toggle)
- [x] **23.5** Advanced (path replacement, lyrics source)
- [x] **23.6** About / server info

---

## PHASE 24 — Context Menus [~]
- [x] **24.1** Song context menu (play now, next, last, favorite, view album, view artist)
- [x] **24.2** Album context menu
- [x] **24.3** Artist context menu
- [x] **24.4** Playlist context menu

---

## PHASE 25 — Theming [~]
- [x] **25.1** Dark theme (Material3 default)
- [x] **25.2** Light theme toggle
- [~] **25.3** Dynamic color from album art (Palette API) — Now Playing ambient gradient via `rememberDominantColor`. Not yet applied as a global accent.
- [x] **25.4** Dynamic colors (Material You) preference stored in settings

---

## PHASE 26 — Polish & Edge Cases [~]
- [x] **26.1** Offline / no-network state — `ConnectivityObserver` (default-network callback → `Flow<Boolean>`) + animated `OfflineBanner` shown app-wide in `MainScaffold` (all screens, incl. login).
- [x] **26.2** Error states per screen (ErrorScreen composable)
- [x] **26.3** Empty states per screen (EmptyScreen composable)
- [~] **26.4** Pull-to-refresh — done on Home + Albums; remaining list screens TODO
- [ ] **26.5** Deep links — **NOT DONE**
- [x] **26.6** Predictive back — `enableOnBackInvokedCallback` enabled (manifest)
- [ ] **26.7** Tablet layout (navigation rail + two-pane) — **NOT DONE**

---

## Runtime Bugs Fixed (this session)
- [x] Android cleartext HTTP blocked on LAN → `network_security_config.xml` global cleartext allow
- [x] Subsonic JSON envelope: all 25+ endpoints wrapped `SubsonicResponse<T>`, `.response` at all call sites
- [x] ExoPlayer NPE on play (`createMediaSource` null URI) → stream URL resolved from repo before `setMediaItems`, `MediaItem.Builder().setUri(url)`
- [x] Cover art images not loading → `coverUrl()` helper in `SubsonicRepository`, all DTO mappers populate `imageUrl`

## Runtime Enhancements
- [x] Added "Start track mix" song action: seed song plays immediately and queue auto-refills (similar/top/random fallback with artist+genre scoring) for near-infinite continuation
- [x] Added song context "Track info" flow (fetches `getSongDetail` and displays metadata dialog)
- [x] Track mix ranking tuned to prioritize `genre -> mood -> artist` with source-tier weighting and low-similarity penalties

---

## Upstream sync — Feishin post-v1.17.0 (2026-10)
- [x] Up Next queue (upstream #2505): "Play next" appends to an Up Next block after the current song, in the order added; songs leave it when they start playing; playing a song past the block moves the block after it; carries over on Play now; stays next in shuffle (custom ExoPlayer `ShuffleOrder`). Ordering rules ported as pure fns in `player/UpNext.kt` (tested). Toggle: Settings → "Up next queue" (default on). Persisted via `QueuePreferences.upNext`. Queue tab labels "Up next" / "Queue" sections.
- [x] `Album.originalYear` nullable (upstream #2509)
- [x] Already matched: LRC timestamps without fractional seconds (#2546), new playlists private by default (#2540)
- [ ] Audiobook support (upstream #2462): Jellyfin `AudioBook` item types + `books` collections behind a per-server `enableAudiobooks` flag, `Song.resumePositionMs` from `UserData.PlaybackPositionTicks`, seek-on-start, 10s progress reports. **Blocked on scrobbling/playback reporting, which the port doesn't have yet.**
- n/a: desktop-only table/drag-drop/fullscreen/visualizer/Spotify-link/sidebar fixes

---

## Upstream sync — Feishin 2026-11 (taglib bump)
- [x] Subsonic normalization: fall back to flat `artist` when `artists` is present but empty (#2705)
- [x] Skip forward never seeks past the end of the track (#2659)
- [x] Genre-name for random songs (#2663) — already correct on Android (Subsonic genre id = name)

## Android TV (2026-11)
Same APK; `ui/tv/TvActivity` is the LEANBACK_LAUNCHER entry, sharing player, repositories and
ViewModels with the phone UI. Built with Compose for TV (`androidx.tv:tv-material`).
Tested on a Miramage Android TV box (Android 14, armv7, 1.5 GB RAM, 1080p).
- [x] Manifest: leanback launcher, banner, touchscreen not required; session activity opens TV UI on TV
- [x] Side menu (modal drawer) + Back handling: content → menu → Home → exit
- [x] Home (hero + rows), Albums grid with sort chips + paging, Artists, Playlists, Genres, Favorites
- [x] Album / Artist / Playlist / Genre detail (two-pane), Search (on-screen keyboard)
- [x] Full-screen Now Playing: focusable seek bar (◀ ▶), synced lyrics, queue panel, keep screen on
- [x] Song menu on long-press OK (play next, add to queue, track mix, favorite, go to album/artist)
- [x] D-pad focus restore when coming back to a screen / closing a dialog
- [x] Login with D-pad-friendly text fields; dedicated TV Settings (toggles / cycling values, no text fields)
- [x] Soak-tested: 300-album library, rapid skips, 10 min playback (memory flat ~76 MB), server-down + Retry, logout/login
- [ ] Voice search / Assistant integration
- [ ] "Continue listening" row on the Google TV home screen (WatchNext / Engage)
- [ ] Ambient/screensaver mode showing the current track

## Audio Streaming & Playback UX (2026-06)
- [x] Explicit playback states (`PlaybackStatus`: idle/loading/buffering/playing/paused/error) surfaced via `PlayerController.playbackStatus` + `playbackError`, exposed through `PlayerUiState.isBuffering`
- [x] Buffering UI: spinner over Now Playing play/pause FAB and in mini player; status text ("Connecting…/Buffering…/Playback error")
- [x] On-disk media cache (`MediaCacheModule` → `SimpleCache` 512 MB LRU + `CacheDataSource`) so replays and backward seeks reuse downloaded audio instead of re-fetching
- [x] Tuned `LoadControl`: 30s/120s buffer targets + 60s retained back-buffer → small backward seeks are instant, fewer rebuffers on flaky links
- [x] Navidrome/Subsonic transcoding wired: `PlayerController.streamUrlFor` applies `transcodeEnabled/Format/BitRate` settings to `maxBitRate`/`format` stream params (settings UI already existed)
- [x] Network-aware resilience: auto re-`prepare()` on connectivity restore after a stream error (`ConnectivityObserver`)
- [x] Adaptive buffering + prefetch (`AdaptiveLoadControl`): runtime-mutable buffer target caps lookahead — small on cellular/metered & low battery, aggressive on Wi-Fi; recent rebuffering and low bandwidth estimates add headroom to ride out unstable links. Same target governs how much of the next track prefetches.
- [x] Signals feeding the policy: `ConnectivityObserver.networkStatus` (metered/cellular), `BatteryObserver` (low-power), shared `DefaultBandwidthMeter` estimate, and rebuffer recency tracked inside the LoadControl

### Trade-offs / platform limitations
- Transcoding is server-side only (Navidrome/Subsonic `stream` params); no client-side adaptive bitrate ladder (single stream, not HLS/DASH), so the bitrate can't change mid-track without a new request
- Buffer adaptation works by capping lookahead at runtime; the underlying `DefaultLoadControl` min/max (30s/120s) and allocator are still fixed at build, so 120s is the hard ceiling
- `SimpleCache` is a process singleton (locks its dir); not released explicitly — relies on process death for cleanup
- Bandwidth estimate is only meaningful after some transfer has occurred; the first track on a cold start uses the network-class default target

## Known Remaining Issues / Next Steps
- Jellyfin backend untested — JSON shapes may differ
- Gapless toggle not wired to ExoPlayer (native gapless on by default; toggle is a no-op)
- Crossfade is a single-player fade envelope, not overlapping playback (true crossfade needs 2 players / AudioProcessor mixing)
- Pull-to-refresh missing only on Folders + Radio (present on Home/Albums/Artists/Songs/Genres/Playlists/Tracks/Favorites)
- Deep links
- Tablet layout (navigation rail + two-pane)
- Dynamic accent from album art applied globally (currently only Now Playing backdrop)
- Room DB optional — queue now persists via DataStore, so not blocking

---

## Status Legend
- `[ ]` not started
- `[~]` in progress / partial
- `[x]` complete
