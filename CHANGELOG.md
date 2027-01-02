# Changelog

## v0.9.20
- The library setup banner appears only for a first build, a rebuild, a large refresh, or Clear and rebuild search cache. A normal launch keeps the saved title list.
- On Who's watching, Down from the automatic sign-in checkbox moves to the first user.
- About and What's New show version 0.9.20.

## v0.9.19
- The first library setup, a rebuild, and a large library refresh show a short banner: Setting up your library. This may take a minute the first time. The banner hides on its own and does not take remote focus.
- Sign-in and Who's watching can remember one user per server with Sign in automatically as this user every time. Later launches go straight to Home. Settings, Login can turn this off. Switching users or signing out clears it.
- About and What's New show version 0.9.19.

## v0.9.18
- Stopping Show-Shuffle partway through an episode offers Resume episode or Start a new episode the next time that shuffle starts. Resume episode is focused.
- The unfinished shuffle episode is kept even when the next shuffle would otherwise skip a recently played episode.
- When the Amazon price is unavailable, Buy shows the $2.99 one-time price.
- About and What's New show version 0.9.18.

## v0.9.17
- Fire TV includes a 14-day free trial, then a one-time Amazon lifetime unlock. The app shows the localized Amazon price.
- The lock screen and About screen offer Buy and Restore my purchase. Unlock codes are not offered to new users. A previous unlock stays in place.
- A backend outage does not reopen an expired trial, and reinstalling does not reset a trial the service already recorded.
- Re-entering a Show-Shuffle with an unfinished episode offers Resume episode or Start a new episode.
- About and What's New show version 0.9.17.

## v0.9.16
- Home keeps every row title visible, including the focused row, while the focused row and its cards stay on screen.
- The About disclaimer uses the normal light body text color.
- Focused card titles and subtitles fade at both edges while they scroll.
- The server screen shows that no servers were found only after discovery finishes.
- About and What's New show version 0.9.16.

## v0.9.15
- Flavor manifests declare the leanback launcher and TV features so Android Lint can check them.
- The Android TV build defaults to a 120 Mbps max bitrate and uses runtime decoder, display, and audio checks.
- AV1 is transcoded when the device has no AV1 decoder. Dolby Vision profiles 5 and 8 are used when the hardware decoder and display report support.
- Refresh-rate switching, when enabled, also sets the playback surface frame rate.
- Shield remote and game-controller buttons map to select, back, menu, play/pause, rewind, and fast-forward.
- Settings About uses a normal row with a small icon, and the About screen shows the unofficial-client sentence as one line.
- Home rows stay fully visible, and focused card titles scroll inside the card.
- User initials use the same rule on the picker and on Home.
- Server discovery keeps running until the UDP search finishes, and manual address entry stays available.
- About and What's New show version 0.9.15.

## v0.9.14
- Amazon and Google product flavors share the same app code.
- The Fire TV build keeps Amazon In-App Purchasing and the in-app screensaver.
- The Android TV build uses a no-op store, with no purchase screen and no trial lock.
- The Android TV build declares the leanback launcher, a 320x180 banner, and TV feature flags.
- About and What's New show version 0.9.14.

## v0.9.13
- Remove from Watch Later uses the playlist entry id and reports an error when that id is missing.
- The details Watch Later button shows Save or Remove for the current state.
- Emulator and software decoder names are not treated as hardware for direct play.
- About and What's New show version 0.9.13.

## v0.9.12
- Cold launch shows Who's watching when that setting is on. The last user is focused, and nothing signs in until center or OK.
- The Home avatar and Switch user open Who's watching. Choosing a server goes to username and password sign-in.
- The Home avatar updates as soon as a profile picture is chosen or removed.
- Item options include Save to Watch Later or Remove from Watch Later, and Add To Playlist.
- Direct play requires a hardware video decoder. Software-only decode, including the emulator, falls back to transcoding.
- About and What's New show version 0.9.12.

## v0.9.11
- Both profile picture pickers can remove the device-local picture and restore the server image or initials.
- Who's watching asks before removing a user. Cancel is focused, and Back cancels.
- Add User opens manual server, username, and password sign-in so hidden users can sign in.
- Who's watching signs in only on D-pad center or OK. Focus changes, timers, and a saved session do not sign in while the picker is showing.
- Profile picture lists load off the main thread.
- About and What's New show version 0.9.11.

## v0.9.10
- Watch Later replaces the My List display name. The server playlist stays |My List|.
- Change User replaces the old user picker. Profile pictures can be chosen on the device.
- Seekable direct-play files stay on direct play. Unseekable files still remux for resume and seeks.
- About and What's New show version 0.9.10.

## v0.9.9
- Direct-play MKV resume and manual seeks switch to a server HLS remux so playback does not restart at 0.
- Playback requests ask for an uncompressed response so Matroska cue reads can use byte ranges.
- About and What's New show version 0.9.9.

## v0.9.8
- Direct-play resume and Next Episode start at the saved position again.
- The 10 second early server start applies only to remux and transcode streams.
- A manual seek on a direct-play file reopens that file at the seek target instead of restarting at 0.
- About and What's New show version 0.9.8.

## v0.9.7
- A permanent audio-focus pause now marks playback paused and clears keep-screen-on.
- Next Episode and queued episodes start at the saved position. Show-Shuffle still starts at 0.
- Resume on remux and transcode requests the stream 10 seconds early, then seeks to the saved point.
- Continue Watching hides a shuffled episode only while its server position still matches the shuffle snapshot.
- Details artwork reloads when returning from playback or opening a different item.
- About and What's New show version 0.9.7.

## v0.9.6
- Stopping an unfinished Show-Shuffle episode restores the previous server PlaybackPositionTicks, Played, PlayCount, and LastPlayedDate.
- About and What's New show version 0.9.6.

## v0.9.5
- Play and Resume start video without pausing for a second audio-focus request. ExoPlayer is the only audio-focus owner.
- About and What's New show version 0.9.5.

## v0.9.4
- Betterfin does not request the microphone. Feedback no longer shows an in-app voice input button.
- About and What's New show version 0.9.4.

## v0.9.3
- The lifetime unlock uses Amazon In-App Purchasing. Unlock codes are no longer entered in the app. Existing unlock-code users stay unlocked.
- The screen stays on only while video is playing. Playback pauses when HDMI audio disconnects.
- Settings, Betterfin, About/Privacy shows the privacy policy and terms with a QR code.
- About and What's New show version 0.9.3.

## v0.9.2
- The launcher icon, adaptive icon layers, and TV banner use the Betterfin chrome fin artwork. The banner is full-bleed 16:9.
- About and What's New show version 0.9.2.

## v0.9.1
- Search keeps a compact keyboard on the left and shows suggestions and poster results in the rest of the screen.
- Settings, Betterfin, Screensaver sets the idle delay to Off, 1, 2, 5, 10, 15, or 30 minutes. The default is 5 minutes.
- About and What's New show version 0.9.1.

## v0.9.0
- Removing a title from Continue Watching, or marking it watched, removes that card from the Home row immediately.
- The in-app screensaver waits for five minutes of idle time, resets on every remote key, and stays hidden during loading, playback, dialogs, and the search keyboard.
- A key that dismisses the screensaver does not also act on the screen below.
- The screensaver fin faces the direction it is swimming.
- About and What's New show version 0.9.0.

## v0.1.0-beta.17
- Preferences opens without crashing. Settings icons use a raster copy of the launcher icon.
- Details keep the title, logo, status badges, and rating badges inside the top of the screen. The series logo shows when the library has one.
- Series, season, and episode details show the real title logo and never a BlurHash placeholder. The title text stays visible until the logo loads.
- Search uses an on-screen keyboard and title suggestions, and voice search is removed.
- The Fire TV launcher icon and banner use the Betterfin chrome fin artwork.
- Series and episode details keep the title and overview inside the screen margins, and a missing title logo no longer draws a colored block.
- The idle screensaver and the system screensaver show the Betterfin fin circling movie and series titles on a starry ocean.
- Screensaver titles stay unique, do not overlap, and wrap instead of being shortened.
- The screensaver fin stays in the water area and inside the screen edges.
- The screensaver water lines are continuous, and a highlighted title stays clear of the fin.
- The screensaver fin swims forward, turns smoothly, and routes around other titles.
- The screensaver follows the shared timed routes, lights a title only during its visit, and fades between layouts.
- The screensaver draws one fin through a turn, and the wake tapers away behind it.
- The screensaver wake trails behind the fin, and a highlighted title is drawn once while it grows.
- About and What's New show the beta.17 version, build number, and build time.

## v0.1.0-beta.16
- Search waits for two characters and a 300 ms pause, cancels the previous request, and ignores stale results.
- An on-device Movies and Series title cache shows local matches immediately, then merges server results.
- The title cache syncs added, changed, and removed items, and can be cleared and rebuilt from Settings.
- Resume sync fetches only titles changed since the last sync, and removal checks run at most once a day.
- The first title-cache sync requests fewer fields and larger pages, and search can show partial local matches while that sync is still running.
- Show-Shuffle playback stays out of Continue Watching. The shuffle session stays open for the whole queue, unfinished progress stays on the device, and a finished episode is marked played.
- Stopping an unfinished Show-Shuffle episode keeps the episode's previous watched state, play count, and last played date. Only a finished episode is marked played.
- The Fire TV launcher uses a full-bleed 16:9 Betterfin banner.
- About and What's New show the version, build number, and build time in the device time zone.

## v0.1.0-beta.15
- Unified Continue Watching merges Resume and Next Up, deduplicated per series and ordered by last played.
- Fire TV Menu on a focused card opens Mark as Watched / Mark as Unwatched, plus Remove from Continue Watching on that row. Removal asks once and does not mark the item watched.
- Home loads Continue Watching and Recommended from on-device snapshots, then refreshes in the background. Row failures stay isolated, and Recommended times out after 20 seconds.
- Recommended For You falls back to unwatched titles from recently watched genres.
- Profile avatars without an image show two-letter initials.
- Player audio language labels sit on the speaker glyph baseline.
- Sanitized automatic error reports are on by default during beta and can be turned off anytime.
- Low Bandwidth Mode manual toggle, default off.
- Larger Coil image cache for Fire TV browsing.
- Report a Problem uses side-by-side type buttons, Send, and Cancel.
- Search returns Movies and TV Series only.
- Low Bandwidth Mode caps playback at 3 Mbps.
- Library cards open Betterfin options from the Menu key.
- Player options open from the Menu key or a labeled Options button.
- Launcher icons use the full Option 4 Chrome blue horizon fin artwork.
- Text fields let the remote move focus up and down to the next control.

## v0.1.0-beta.8
- Matched the Roku Chrome blue horizon fin launcher and banner artwork.
- Next Up cards use series or movie cover art.
- Continue Watching removal from details and Home card Options.
- Player audio badge and 3-dot playback options menu.
