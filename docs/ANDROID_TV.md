# Android TV and Google TV

Betterfin 0.9.17 includes a Google product flavor for Android TV and Google TV. This build is for testing. It does not include Play Billing, a purchase screen, or a trial lock.

## SHIELD TV

The Android TV build is tuned for SHIELD TV and SHIELD TV Pro. The launcher name stays Betterfin.

Direct play uses the device decoder list:

- 4K HEVC, H.264, and VP9, including Main10 when the hardware decoder reports it
- HDR10 and Dolby Vision profiles 5 and 8 when both the hardware decoder and the display report support
- AV1 is transcoded when the device has no AV1 decoder

Audio passthrough for AC3, EAC3 including Atmos, TrueHD including Atmos, and DTS, DTS-HD, and DTS:X follows the playback audio capabilities. The default max bitrate is 120 Mbps. Refresh-rate switching stays off until it is enabled in playback settings. When it is enabled, Betterfin selects a matching display mode and sets the playback surface frame rate.

The remote and a game controller use the D-pad, select, back, menu, play/pause, rewind, and fast-forward.

## App identity

- Application id: `org.betterfin.androidtv`
- Version: `0.9.17` (`versionCode` 10053)
- Release APK name: `betterfin-0.9.17-androidtv-10053-release-unsigned.apk`

## Later Play Console setup

When Play Billing is added, create the app in Play Console and add a one-time non-consumable product:

- Product id: `betterfin_lifetime`
- Price: set `$1.99` in Play Console, not in the app

Also provide the TV banner, privacy policy, and terms already used by the app:

- Privacy: `https://betterfin.pages.dev/privacy`
- Terms: `https://betterfin.pages.dev/terms`

The current Google APK does not request billing permission and does not include the Play Billing library.
