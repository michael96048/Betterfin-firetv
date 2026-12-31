# Amazon Appstore setup

Betterfin 0.9.13 uses Amazon In-App Purchasing for the one-time lifetime unlock.

## Console

1. Create the app in the Amazon Developer Console.
2. Add an entitlement in-app item:
   - SKU: `betterfin_lifetime`
   - Title: `Betterfin Lifetime Unlock`
   - Price: `$1.99`
3. Download `AppstoreAuthenticationKey.pem` from the app's public key page.
4. Place that file at `app/src/main/assets/AppstoreAuthenticationKey.pem` for the store build.
   The repository only contains `AppstoreAuthenticationKey.pem.placeholder`.
5. Submit the 512x512 transparent store icon and the store background from `store-assets/`.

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

The Betterfin API must verify the receipt with Amazon Receipt Verification Service and return:

```json
{ "ok": true, "unlocked": true }
```

The app grants the entitlement and calls `notifyFulfillment` only after that response.

## Sideload and missing SKU

If the Appstore is missing or the SKU is not configured, Betterfin does not block the user behind a purchase they cannot complete. Existing unlock-code users stay unlocked through a local legacy flag that Amazon purchase checks never clear.

## Privacy and terms

- https://betterfin.pages.dev/privacy
- https://betterfin.pages.dev/terms
