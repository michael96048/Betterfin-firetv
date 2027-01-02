# Amazon Appstore setup

Betterfin 0.9.20 is free to install on Fire TV. It includes a 14-day free trial, then a one-time lifetime unlock through Amazon In-App Purchasing.

## Console

1. Create the app in the Amazon Developer Console.
2. Add an entitlement in-app item:
   - SKU: `betterfin_lifetime`
   - Type: Entitlement
   - Title: `Betterfin Lifetime Unlock`
   - Description: `One-time unlock for Betterfin after the free trial.`
   - Price: `$2.99` USD tier. The app shows the localized price from Amazon and does not hard-code the charge.
3. If server-side receipt checks are used, store the Amazon Receipt Verification Service shared secret as a Cloudflare secret on the Betterfin worker. Do not put that secret in the app.
4. Download `AppstoreAuthenticationKey.pem` from the app's public key page.
5. Place that file at `app/src/main/assets/AppstoreAuthenticationKey.pem` for the store build.
   The repository only contains `AppstoreAuthenticationKey.pem.placeholder`.
6. Submit the opaque 512x512 store icon and the store background from `store-assets/`.

## Receipt verification

The APK does not contain the Amazon shared secret. After Amazon returns a receipt, the app calls:

`POST https://betterfin.pages.dev/v1/amazon/verify`

JSON body:

```json
{
  "receiptId": "receipt id from Amazon",
  "amazonUserId": "Amazon user id",
  "sku": "betterfin_lifetime",
  "deviceHash": "anonymous device hash",
  "platform": "firetv"
}
```

When the worker can verify the receipt with Amazon Receipt Verification Service, it returns:

```json
{ "ok": true, "unlocked": true }
```

If that check is not configured or cannot be reached, the app keeps the Amazon entitlement from the device and still calls `notifyFulfillment`.

## Trial

The trial check is `POST https://betterfin.pages.dev/v1/trial/status` with the hashed device id, platform `firetv`, and app version. The earliest start date wins. The app also stores the trial start locally. A backend outage does not reopen an expired trial, and reinstalling does not reset a trial the service already recorded.

## App Tester

1. Install Amazon App Tester on the Fire TV.
2. Copy `amazon.sdktester.json` to `/sdcard/amazon.sdktester.json` or to the app's external files directory, following Amazon's App Tester instructions.
3. In App Tester, set the `betterfin_lifetime` entitlement response.
4. Launch a debug build of Betterfin. Release builds ignore the debug hooks.

Debug-only launch extras, inert in release:

```shell
adb shell am start -n org.betterfin.androidtv/.ui.startup.StartupActivity --ez betterfinFakeCatalog true
adb shell am start -n org.betterfin.androidtv/.ui.startup.StartupActivity --ez betterfinFakePurchase true
adb shell am start -n org.betterfin.androidtv/.ui.startup.StartupActivity --ez betterfinClearPurchase true
adb shell am start -n org.betterfin.androidtv/.ui.startup.StartupActivity --ei betterfinTrialDaysAgo 15
```

`betterfinFakeCatalog` shows a local catalog price. `betterfinFakePurchase` marks the local Amazon entitlement. `betterfinClearPurchase` clears that local entitlement. `betterfinTrialDaysAgo` sets the local trial start.

## Privacy and terms

- https://betterfin.pages.dev/privacy
- https://betterfin.pages.dev/terms
