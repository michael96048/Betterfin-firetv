# Android TV and Google TV

Betterfin 0.9.14 includes a Google product flavor for Android TV and Google TV. This build is for testing. It does not include Play Billing, a purchase screen, or a trial lock.

## App identity

- Application id: `org.betterfin.androidtv`
- Version: `0.9.14` (`versionCode` 10050)
- Release APK name: `betterfin-0.9.14-androidtv-10050-release-unsigned.apk`

## Later Play Console setup

When Play Billing is added, create the app in Play Console and add a one-time non-consumable product:

- Product id: `betterfin_lifetime`
- Price: set `$1.99` in Play Console, not in the app

Also provide the TV banner, privacy policy, and terms already used by the app:

- Privacy: `https://betterfin.pages.dev/privacy`
- Terms: `https://betterfin.pages.dev/terms`

The current Google APK does not request billing permission and does not include the Play Billing library.
