# Third-party notices

Dotwave includes or depends on the following open-source software. Each
component stays under its own license; Dotwave's own license (see `LICENSE`)
does not apply to them.

## Libraries — Apache License 2.0

Full text: https://www.apache.org/licenses/LICENSE-2.0

| Component | Copyright |
|---|---|
| AndroidX (Core, Activity, Lifecycle, Navigation, Room, DataStore) | The Android Open Source Project |
| Jetpack Compose and Material 3 | The Android Open Source Project |
| AndroidX Media3 (ExoPlayer, Session, OkHttp data source) | The Android Open Source Project |
| Kotlin standard library, kotlinx.coroutines, kotlinx.serialization | JetBrains s.r.o. and Kotlin contributors |
| OkHttp | Square, Inc. |
| Coil | Coil Contributors |
| Guava (via kotlinx-coroutines-guava / Media3) | The Guava Authors |

## Fonts — SIL Open Font License 1.1

| Font | Copyright | License file |
|---|---|---|
| Doto | The Doto Project Authors | `licenses/OFL-Doto.txt` |
| Inter Tight | The Inter Project Authors | `licenses/OFL-InterTight.txt` |
| Space Mono | The Space Mono Project Authors | `licenses/OFL-SpaceMono.txt` |

## Online services

Dotwave does not bundle any music. It reads public catalogues at run time:

- **Audius** (`api.audius.co`) — tracks shared by their artists for free
  streaming. Downloads are offered only for tracks the artist marked as
  downloadable. Subject to the Audius API terms.
- **Jamendo** (`api.jamendo.com`) — Creative Commons music. Needs your own
  free client ID. Downloads are offered only where Jamendo allows them.
  Each track keeps its own Creative Commons license.
- **LRCLIB** (`lrclib.net`) — community lyrics database.
- **Spotify** — Dotwave only opens the official Spotify app. It does not
  stream, download or change Spotify content.
