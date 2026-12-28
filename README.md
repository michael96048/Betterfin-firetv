<h1 align="center">Betterfin for Fire TV</h1>
<h3 align="center">Unofficial Jellyfin client for Amazon Fire TV, Fire Stick, Android TV, and Google TV</h3>

Betterfin `0.1.0-beta.7` is a sideloadable Fire OS / Android TV client. It installs
alongside official Jellyfin because it uses the application id `org.betterfin.androidtv`.

This repository is a GPL-2.0 fork of [jellyfin/jellyfin-androidtv](https://github.com/jellyfin/jellyfin-androidtv).
The upstream `LICENSE` is unchanged. See `NOTICE.md` for attribution.

## Features in 0.1.0-beta.7

- Betterfin branding, launcher icon, and Fire TV banner
- Show-shuffle playlists with equal odds per show, Season 0 skipped, and a 30-day recently-played cooldown
- Shared show-playlist metadata with Betterfin Roku (`DisplayPreferences` id `betterfinshowplaylists`, client `Betterfin`)
- Movies and TV show search that ignores punctuation and small typos, including multi-word mixed-case titles
- Remove a movie or TV show from a playlist with the item Options action
- Remove from Continue Watching / Next Up, episode-jump prompts, and series rewatch reset
- Session-only Auto Quality with a Settings toggle
- Per-user Recommended For You home row
- Playlist row Options focus, Show-Shuffle watch-state isolation, skip intro/credits, Who's watching, customizable Home rows, feedback, and a 7-day trial with unlock codes
- Compose Search and Feedback text fields that open the Fire TV keyboard on Select
- Separate Anime and Animation genre filters
- Low-quality CAM movie warning, upgrade reminders, and Recommended For You pinning
- Movie details Trailer button for local Jellyfin trailers and remote trailer links
- Parents Guide on Movie and TV Show details, using Jellyfin ratings, genres, tags, and an IMDb parental guide link
- Rotten Tomatoes critic scores on Movie and TV Show details, with Fresh or Rotten icons beside the community rating

## Building

Install JDK 21 and the Android SDK, then:

```shell
./gradlew test assembleDebug assembleRelease
```

The debug APK is written to `app/build/outputs/apk/debug/`.
The release APK is written to `app/build/outputs/apk/release/`.

## Sideloading

1. Enable developer options and ADB on the Fire TV or Android TV device.
2. Install the APK with `adb install -r app/build/outputs/apk/debug/betterfin-firetv-v0.1.0-beta.7-debug.apk`.
3. Launch **Betterfin** and connect to your own Jellyfin server.

Betterfin is not affiliated with or endorsed by the Jellyfin project.
