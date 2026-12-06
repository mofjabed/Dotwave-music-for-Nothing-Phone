# Dotwave

A minimal music player made for the Nothing Phone. Play the songs on your
phone, stream free music online, save songs for offline listening, and open
Spotify when you want it.

© 2026 mofjabed. All rights reserved. See [LICENSE](LICENSE).

## Install on your phone

**[Download Dotwave.apk](https://github.com/mofjabed/Dotwave-music-for-Nothing-Phone/releases/latest/download/Dotwave.apk)**: open this link on your phone. It always gets the newest version.

1. Tap the link above. The APK downloads.
2. Open the downloaded file. If Android asks, tap **Settings** and turn on
   **Allow from this source** for your browser or Files app, then go back and
   tap **Install**.
3. Open Dotwave, pick your sources, and allow access to your music.

All versions: [Releases](https://github.com/mofjabed/Dotwave-music-for-Nothing-Phone/releases).

Every push to `main` builds a new APK automatically (GitHub → **Actions**).
New versions install over the old one and keep your downloads and settings,
because every build is signed with the same key.

To add the widget: long-press your home screen → **Widgets** → **Dotwave**.

## What it does

- **Home** — continue listening, your downloads with **See all**, and mixes.
  An Online / Offline switch at the top.
- **Explore** — trending free music by genre, with an infinite shuffle mix.
- **Search** — your phone's songs and online songs together.
- **Library** — songs, albums, artists, liked songs, and a *downloaded only*
  filter.
- **Offline** (Downloads) — every saved song, storage used, sort, remove.
- **Player** — dot-matrix seek bar, shuffle, repeat, lyrics, queue, sleep
  timer and equalizer.
- **Widget** — now playing card with shuffle / previous / play / next /
  repeat, a small Sleep pill, Glyph and Output buttons.

## Music sources

| Source | Needs | Downloads |
|---|---|---|
| Songs on this phone | Music permission | Already offline |
| Audius (free, independent artists) | Nothing | Only when the artist allows it |
| Jamendo (Creative Commons) | A free client ID from devportal.jamendo.com, pasted in **Settings → Sources** | Only when Jamendo allows it |
| Spotify | The Spotify app | No — Spotify songs play in Spotify |

Dotwave never offers pirated or modified Spotify downloads.

## Not done yet

- **Glyph lights**: the Glyph switch is saved, but the back lights do not
  react yet. That needs Nothing's Glyph Developer Kit and an API key from
  Nothing.
- **Spotify control inside Dotwave**: Dotwave opens the Spotify app. Showing
  and controlling Spotify playback inside Dotwave needs Spotify's App Remote
  SDK and a registered client ID.

## Build it yourself

Requirements: JDK 17+, Android SDK with platform 35.

```bash
./gradlew :app:assembleRelease
```

The APK is written to `app/build/outputs/apk/release/app-release.apk`.

### Signing

Builds are signed with the sideload key in `keystore/` so updates install
over each other. Before publishing on Google Play, create your own private
key and pass it through these environment variables (store them as GitHub
Actions secrets, never in the repository):

`DOTWAVE_KEYSTORE`, `DOTWAVE_KEYSTORE_PASSWORD`, `DOTWAVE_KEY_ALIAS`,
`DOTWAVE_KEY_PASSWORD`.

## Tech

Kotlin, Jetpack Compose, Material 3, Media3 ExoPlayer + MediaSession, Room,
DataStore, OkHttp, kotlinx.serialization, Coil. Min Android 8.0, target
Android 15.

Third-party licenses: [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
