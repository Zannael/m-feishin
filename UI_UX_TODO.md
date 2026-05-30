# UI/UX Improvement Pass

Reasoning from a real user's perspective: where the app *feels* wrong, looks unfinished, or breaks expectations. Grouped by impact. `[x]` = done in this pass.

## Branding & identity
- [x] **App calls itself "Feishin"** on Home title and Login, but the product is **m-feishin** with a real icon now. A user installing "m-feishin" then seeing "Feishin" is jarring. → Single app-name string, used in Home + Login.
- [x] **Login shows a generic `MusicNote` glyph** instead of the app icon. First screen a user ever sees should show the brand. → Show launcher icon.

## Now Playing (the screen users stare at most)
- [x] **Flat plain background.** Every serious music player (Spotify, Feishin desktop) uses an ambient backdrop derived from the album art. A plain dark box feels unfinished. → Blurred album-art backdrop + scrim.
- [x] **Swipe-to-change-track has no visual feedback.** `dragOffset` was tracked but the art never moved — feels broken/unresponsive. → Animate art translation + settle.
- [x] **Album art hard-coded 300dp.** Overflows small phones, wastes space on big ones. → Size to available width with a sensible cap.
- [x] **Artist link is broken.** Tapping the artist name passed `albumArtistName` (a *name*) where a server *ID* is required → dead navigation. → Use `albumArtists.first().id`.
- [x] **Dead `dragOffset` state** at screen scope (separate from the working one inside the tab). → Remove.

## Mini player (persistent, seen on every screen)
- [x] **No progress indication.** Users can't tell how far into a track they are without opening Now Playing. → Thin determinate progress line.
- [x] **Only play/pause.** A skip-next is the single most-used control after play. → Add next button.

## Lists & navigation
- [x] **Deprecated `Icons.Default.ArrowBack`** in 7 screens — wrong arrow direction under RTL locales. → `Icons.AutoMirrored.Filled.ArrowBack`.
- [x] **Similar-artists rows aren't clickable.** A dead-end list invites a tap that does nothing. → Make rows navigate (where a handler exists) or visibly inert. (Wired click-through.)
- [x] **Bland empty state.** `EmptyScreen` is one line of grey text — reads like a bug. → Add icon + supportive layout.

## Cleanup (not user-visible, but reduces drift)
- [x] Unused purple template colors in `Color.kt`.
- [x] Duplicate `ListSectionHeader` overload in Search.

## Premium-look pass (round 2)
- [x] **Real type scale** — expressive bold/tight headings (display/headline/title) replacing near-default Material type. Lifts every screen.
- [x] **Now Playing ambient gradient** — extract album-art dominant color via Palette (Coil software bitmap) and fade it into the background. The Spotify signature; replaces flat blur+scrim.
- [x] **Bolder cards** — album/artist titles now `titleSmall` (was tiny `bodySmall`), 10dp art rounding, roomier spacing.
- [x] **Press-scale micro-interaction** — cards scale to 0.96 on press (`pressScaleClickable`).
- [x] **Home greeting** — time-aware "Good morning/afternoon/evening" header, big section titles (`titleLarge`).
- [x] **Screen transitions** — fade + subtle horizontal slide between destinations (was instant cut).

> Verification note: this device (HyperOS) blocks ADB synthetic input (tap/swipe), so Home was confirmed via screenshot; Now Playing gradient must be confirmed by tapping the mini-player on-device.

## Deferred (bigger / riskier — not done this pass)
- [ ] **Search loads 200+200+200 items eagerly** on tab open → slow first paint. Wants pagination or recent-searches landing.
- [ ] Search stacks 3 bars (app bar + search field + tabs) — heavy; collapse to one.
- [ ] Artist bio not shown on detail screen.
- [ ] Queue reorder via drag handles (currently only remove).
- [ ] Haptics on long-press context menus.
