<h1 align="center">Betterfin for Fire TV</h1>
<p align="center">A polished, independent Amazon Fire TV, Fire Stick, Android TV, and Google TV streaming app for self-hosted media servers compatible with Jellyfin.</p>
<p align="center">Current version: <strong>v0.9.17</strong></p>

Betterfin for Fire TV is a living-room client for libraries you already host. Connect the app to your own media server, browse movies and TV, and play them with Betterfin’s watch-state, playlist, and home-screen tools.

The application id is `org.betterfin.androidtv`, so Betterfin installs alongside other clients on the same device.

## Features

- **Show-Shuffle playlists:** add TV series without expanding every episode, then shuffle-play with equal odds per show. Playback skips Season 0, applies a 30-day recently-played cooldown, and keeps its own watch state so regular Continue Watching stays untouched. Show membership syncs across Betterfin clients, including Roku.
- **Unified Continue Watching:** Resume and Next Up share one Home row, ordered by last played. The Fire TV Menu key opens Mark as Watched / Mark as Unwatched, and Remove from Continue Watching asks once without marking the item watched.
- **Series Rewatch Reset:** mark a series unwatched and clear resume progress from series Options.
- **Who's watching?:** a per-device profile switcher with optional 4-digit PINs, plus customizable Home rows for each signed-in user.
- **Recommended For You:** a per-user Home row built from stock server recommendation and similar-item endpoints. No custom server plugin is required.
- **Forgiving Movies and TV search:** typo- and punctuation-tolerant matching, including multi-word mixed-case titles. Search waits for two characters and a short pause, shows on-device title matches immediately, then merges server results. Fire TV Select opens the on-screen keyboard.
- **Separate Anime and Animation genre filters:** Anime is its own filter. Animation excludes Anime titles unless Anime is also selected.
- **Skip Intro and Credits:** playback uses the server Media Segments API to offer Skip Intro, Skip Recap, and Next Episode.
- **Session-only Auto Quality:** steps the current playback session down the bandwidth ladder when the connection stalls, and can be toggled without changing the saved bitrate.
- **Player audio and options:** the audio button shows a speaker icon with a language or track-number badge, and a 3-dot menu opens quality, subtitles, audio, speed, and playback info.
- **Faster Home:** Continue Watching and Recommended For You render from on-device snapshots, then refresh in the background. Recommended falls back to unwatched titles from recently watched genres.
- **Fin screensaver:** the idle and system screensavers show the Betterfin fin circling movie and series titles from the on-device title cache.
- **Low Bandwidth Mode** is off by default. Sanitized automatic error reports are on by default during beta and can be turned off anytime.
- **Movie and TV details:** Trailer playback, Parents Guide, Rotten Tomatoes critic scores, and CAM/low-quality warnings with **Remind When Full Quality** upgrade reminders in Recommended For You.
- **In-app Feedback:** send a problem report or feature idea. No personal information, server details, or watch history is transmitted.
- **14-day free trial:** After the trial, Fire TV unlocks with a one-time Amazon purchase. The price shown in the app comes from the Amazon catalog.

## Privacy and Terms

Betterfin ships with no personal server URL, credentials, or library data. Automatic sanitized error reports are on by default during beta and can be turned off in Betterfin Settings. Those reports omit server addresses, usernames, passwords or tokens, IPs, and watch history, and they are sent to the Betterfin API at `https://betterfin.pages.dev`. Betterfin never collects or sends passwords. Otherwise Betterfin talks only to the Jellyfin server you configure. An on-device Movies and TV title cache stays in app private storage for faster search and is cleared on sign-out. Optional feedback and anonymous trial or purchase checks are described in [PRIVACY.md](PRIVACY.md) and at https://betterfin.pages.dev/privacy. Usage terms are in [TERMS.md](TERMS.md) and at https://betterfin.pages.dev/terms.

## Building

Install JDK 21 and the Android SDK, then:

```shell
./gradlew test assembleAmazonRelease assembleGoogleRelease
```

The Fire TV release APK is written to `app/build/outputs/apk/amazon/release/`.
The Android TV release APK is written to `app/build/outputs/apk/google/release/`.

## Amazon App Tester

Fire TV purchases can be tested with Amazon App Tester and a local `amazon.sdktester.json`. The debug-only hooks are listed in [docs/AMAZON_APPSTORE.md](docs/AMAZON_APPSTORE.md). Release builds ignore those hooks.

## Sideloading

1. Enable developer options and ADB on the Fire TV, Fire Stick, Android TV, or Google TV device.
2. Install the matching APK with `adb install -r`. Fire TV uses `betterfin-0.9.17-firetv-10053-release-unsigned.apk`. Android TV and Google TV use `betterfin-0.9.17-androidtv-10053-release-unsigned.apk`.
3. Launch **Betterfin** and connect to your own media server.

## Attribution and disclaimer

Betterfin is a GPL-2.0 fork of [jellyfin/jellyfin-androidtv](https://github.com/jellyfin/jellyfin-androidtv). Upstream copyright remains with that project and its contributors. See [NOTICE.md](NOTICE.md) and [LICENSE](LICENSE).

Betterfin is an independent, unofficial third-party app. It is not affiliated with, endorsed by, or sponsored by the Jellyfin project. Jellyfin is used only to describe server compatibility. Each user connects to a media server they configure at runtime. This repository does not ship a server URL, credentials, or personal library data.
