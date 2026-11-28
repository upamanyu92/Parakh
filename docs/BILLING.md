# Billing and the free tier

## What is built

| | Free | Plus |
|---|---|---|
| Checks (paste, share, screenshot) | 5 per day | Unlimited |
| Price | none | shown by Google Play, in the user's currency |

- **Only what exists is sold.** There is one paid plan, Plus, and it promises one thing: no daily limit. Add a plan (for example Family) only after the features it promises ship.
- **The limit** lives in one place: `QuotaPolicy.DEFAULT_FREE_CHECKS_PER_DAY`. It is a product decision, so tune it with real usage. The counter stores a date and a number on the device, never message content. Reading a screenshot is free; only the check counts.
- **Prices are never in the code.** The paywall shows whatever Google Play returns for the user's country. Starting hypotheses to test: ₹49 per month and ₹399 per year.
- **India:** UPI AutoPay and cards are handled inside Google Play's purchase sheet. There is nothing to build for it.
- **Entitlement** comes from Google Play's list of the user's subscriptions (`BillingRepository`). Pending and suspended (account hold) purchases grant nothing. A confirmed plan is trusted for 3 days if Play cannot be reached. A live answer from Play, including "no subscription", always wins immediately. Purchases are acknowledged straight away (Google refunds unacknowledged purchases after 3 days).
- The decision logic is plain Kotlin in `billing/Plan.kt` and `billing/Quota.kt` and is unit-tested. `BillingRepository` is a thin wrapper that only talks to Google Play.

## Play Console setup (required before anything can be bought)

Billing only works for a build installed from Google Play (internal testing track is fine). A sideloaded or debug-from-IDE build shows "Subscriptions are not available on this device", which is correct.

1. Create the app with package `app.parakh` and upload a signed bundle to the **internal testing** track.
2. **Monetize > Subscriptions**: create product id `parakh_plus`. Add two base plans, ids exactly `monthly` (billing period 1 month) and `annual` (1 year), auto-renewing. Set the prices for India in INR. Optionally add a free-trial offer and enable a grace period and account hold. Activate it.
3. Complete the merchant/payments profile and tax details.
4. **Settings > License testing**: add your tester accounts so purchases are free and cancellable.
5. Test every path: buy, cancel, let it renew, pending payment (use a slow test card), refund, reinstall and "Restore purchase".
6. Store listing: link a privacy policy, and declare data collection accurately in **Data safety** (see "Privacy" below).

Subscription policy: the sheet states that it renews automatically and can be cancelled in Google Play. Also add links to your Terms and Privacy Policy on the paywall before launch (no URLs exist yet).

## Not done yet (read this before charging real money)

- **No end-to-end test.** The purchase flow has never been run: it needs a Play Console app and a device. Only the decision logic is unit-tested. Run through step 5 above before launch.
- **No server-side verification.** The plan is decided on the phone, so a rooted device could fake it. Fine for an early, low-priced release; not fine to rely on. The next step:
  1. Add the `INTERNET` permission (see "Privacy" for the trade-off).
  2. Backend `POST /v1/entitlement/verify` takes the purchase token, calls the Google Play Developer API (`purchases.subscriptionsv2.get`) with a service account, and returns the real state.
  3. Subscribe to Real-time Developer Notifications (Pub/Sub) so renewals, cancellations and refunds update the server without the app open.
  4. Set `obfuscatedAccountId` when launching the purchase so purchases tie to an account.
- No Family plan, no intro-offer copy beyond what Google's sheet shows, and no in-app messaging for grace period or account hold.

## Privacy

- Google Play Billing talks to the Play Store app on the device; it does not need our app to have the `INTERNET` permission. The only permission it adds is `com.android.vending.BILLING`.
- **ML Kit (screenshot text recognition) pulls in Google's telemetry transport**, which declares `INTERNET` and `ACCESS_NETWORK_STATE`. Text recognition itself runs on the device and needs neither, so `AndroidManifest.xml` removes both. `scripts/check-permissions.sh` (also run in CI) fails if any permission outside an allowlist appears in the merged manifest.
- Removing the permissions means ML Kit's usage reporting cannot send anything. This needs a check on a real device: confirm screenshot reading works and nothing crashes with the permissions removed.
- **When `INTERNET` is added** (server verification, or the consented deep check), ML Kit's telemetry gains network access too. Decide then: accept it and describe it in Data safety, or replace on-device OCR with something that has no telemetry.
- Billing needs no personal data from the app. Do not send message text or screenshots anywhere as part of billing.
