# Privacy Policy

Betterfin is a Fire TV / Android TV client that you point at a Jellyfin server you choose.

## What Betterfin does not do

- Betterfin does not include telemetry, analytics, advertising, or third-party tracking.
- Betterfin does not send your library, playback history, credentials, or device identifiers to the Betterfin developers.
- Betterfin does not operate a cloud account, proxy, or hosted Jellyfin server.

## What Betterfin does communicate

Betterfin communicates only with:

1. The Jellyfin server URL that you enter or select on your Fire TV, Fire Stick, Android TV, or Google TV device.
2. Standard Fire TV / Android TV platform services required to run an app (for example, the device itself). Betterfin does not add extra tracking on top of those platform services.

The server URL, login credentials, and session tokens are stored on the device so the app can reconnect to **your** server. That data is sent only to the Jellyfin server you configured.

Show-shuffle playlist membership (which TV series belong to a playlist) is stored on your Jellyfin server as user display preferences for the Betterfin client. That data stays between your device and your Jellyfin server.

If crash reporting is enabled in Settings, crash reports are sent only to the Jellyfin server you configured. Those reports are not sent to the Betterfin developers or to any third-party analytics service.

## Optional feedback and unlock verification

If you choose **Report a Problem / Suggest a Feature**, Betterfin sends only the message you type or dictate, the selected report type, and the platform name `firetv`. You may optionally attach non-personal diagnostics: app version, OS version, device model, and an error code. No personal information, server details, or watch history will ever be transmitted.

Betterfin may also send a one-way anonymous SHA-256 device hash to verify a 7-day free trial or redeem a single-use unlock code. The raw device identifier, Jellyfin server URL, and account name are never included in that hash payload.

## Your Jellyfin server

Your Jellyfin server administrator controls how that server stores accounts, library metadata, and playback activity. Review the privacy practices of the server you connect to.

## Contact

Privacy questions about Betterfin should be filed as GitHub Issues on this repository. Do not include server URLs, passwords, or other personal data in public issues.
