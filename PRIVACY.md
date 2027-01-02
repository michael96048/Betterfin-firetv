# Privacy Policy

Betterfin is a Fire TV / Android TV client that you point at a Jellyfin server you choose.

## What Betterfin does not do

- Betterfin does not include advertising or third-party analytics tracking.
- Betterfin does not send your library, playback history, credentials, or Jellyfin server URL to the Betterfin developers except for the sanitized automatic error reports described below, and only while that setting is on.
- Betterfin does not operate a cloud account, proxy, or hosted Jellyfin server.

## What Betterfin does communicate

Betterfin communicates with:

1. The Jellyfin server URL that you enter or select on your Fire TV, Fire Stick, Android TV, or Google TV device.
2. Standard Fire TV / Android TV platform services required to run an app (for example, the device itself). Betterfin does not add extra tracking on top of those platform services.
3. The Betterfin API at `https://betterfin.pages.dev`, for automatic sanitized error reports, optional feedback, anonymous trial checks, and Amazon purchase verification.

Otherwise Betterfin talks only to the Jellyfin server you configure.

The server URL, login credentials, and session tokens are stored on the device so the app can reconnect to **your** server. That data is sent only to the Jellyfin server you configured.

Show-shuffle playlist membership (which TV series belong to a playlist) is stored on your Jellyfin server as user display preferences for the Betterfin client. That data stays between your device and your Jellyfin server.

Betterfin keeps an on-device title cache of Movies and TV Series names, years, and image tags so search can show local matches quickly. That cache stays in app private storage for the signed-in server and user. It is not sent to the Betterfin developers. You can clear and rebuild it in Betterfin Settings, and Betterfin clears it when you sign out.

Search and feedback use the on-screen keyboard. Betterfin does not request the microphone. Dictation, if used, comes from the Fire TV system keyboard.

## Automatic error reports

Automatic sanitized error reports are on by default during beta and can be turned off in Betterfin Settings. When enabled, Betterfin sends a sanitized error summary and stack trace to the Betterfin API. Reports omit server addresses, usernames, passwords or tokens, IPs, and watch history. Betterfin never collects or sends passwords.

## Optional feedback and unlock verification

If you choose **Report a Problem / Suggest a Feature**, Betterfin sends only the message you type or dictate, the selected report type, and the platform name `firetv` on Fire TV or `androidtv` on Android TV. You may optionally attach non-personal diagnostics: app version, OS version, device model, and an error code. These reports do not include server addresses, usernames, passwords or tokens, IP addresses, or watch history. Betterfin never collects or sends passwords.

Betterfin may also send a one-way anonymous SHA-256 device hash to check a 14-day free trial. The earliest recorded start date is kept, and reinstalling the app does not start the trial again. A lifetime purchase is completed through Amazon In-App Purchasing. Betterfin sends the Amazon receipt id to `https://betterfin.pages.dev/v1/amazon/verify` so the purchase can be checked. If that check is unavailable, the Amazon entitlement on the device is used. The raw device identifier, Jellyfin server URL, and account name are never included in that hash payload. The privacy policy is also at https://betterfin.pages.dev/privacy.

## Your Jellyfin server

Your Jellyfin server administrator controls how that server stores accounts, library metadata, and playback activity. Review the privacy practices of the server you connect to.

## Contact

Privacy questions about Betterfin should be filed as GitHub Issues on this repository. Do not include server URLs, passwords, or other personal data in public issues.
