# Parakh (परख)

**Check before you trust.** An Android app that tells ordinary people, in their own language, whether a message, link or call script is a scam, and gives them one-tap ways to report it in India.

Status: early build. On-device checking works for pasted or shared text and for screenshots (read on the phone with ML Kit), with a free daily limit and a Plus subscription through Google Play Billing. The purchase flow has not been tested end to end yet: see [docs/BILLING.md](docs/BILLING.md). Next steps are in [docs/ROADMAP.md](docs/ROADMAP.md) and the design is in [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

## Layout

```
core/detection   Pure Kotlin/JVM, zero dependencies. Scam rules, scoring, redaction.
                 Shared by the app and the backend, so both behave identically.
app              Android app (Kotlin, Jetpack Compose). Share target, paste, result, report links.
backend          Ktor service. POST /v1/classify for the optional "deep check". Rules-only today.
docs             Architecture, roadmap, billing.
scripts          check-permissions.sh: fails if the merged manifest requests anything unexpected.
```

## Build and test

Needs JDK 17+ (built and tested on 21). The wrapper downloads Gradle 9.9.3.

```bash
./gradlew :core:detection:test :backend:test      # JVM modules: no Android SDK needed
./gradlew :app:testDebugUnitTest :app:assembleDebug :app:lintDebug   # needs the Android SDK
./gradlew :app:assembleRelease && ./scripts/check-permissions.sh      # release build + permission guard
./gradlew :backend:run                             # http://localhost:8080/health
```

The Android app needs the Android SDK with platform **37.2** installed. Point to it with `sdk.dir=/path/to/sdk` in `local.properties` (git-ignored) or `ANDROID_HOME`. Without an SDK, `settings.gradle.kts` skips `:app` so the JVM modules still build.

Try the backend:

```bash
curl -s localhost:8080/v1/classify -H 'content-type: application/json' \
  -d '{"text":"Update your KYC immediately: http://sbi-kyc-update.xyz/login"}'
```

## Ground rules

1. **No SMS permission in the skeleton, on purpose.** `READ_SMS` is restricted on Google Play and may be refused. Everything works without it; it is added later as an optional upgrade (see roadmap).
2. **On-device first.** A message or screenshot is checked on the phone. It is never stored or logged, and it leaves the device only with explicit consent and only after redaction. Screenshot text is read on the phone and shown in the text box so you can see and correct it.
3. **A verdict, not a guarantee.** The UI says "No red flags found", never "Safe".
4. **Least privilege.** No `INTERNET` permission until the first feature needs it. ML Kit adds it by itself, so the manifest removes it, and `scripts/check-permissions.sh` enforces the allowlist.

## Before you publish

- `applicationId` is `app.parakh` and is permanent on Google Play. Confirm it (and that you control a matching domain) before the first upload.
- Run the Play Console steps in [docs/BILLING.md](docs/BILLING.md) and test a real purchase before charging anyone.
- Replace the placeholder launcher icon (`app/src/main/res/drawable/ic_launcher_foreground.xml`).
- Have a native speaker review `values-hi/strings.xml`.
- Check the name "Parakh" for conflicts (Play Store, trademark registry, domains) before investing in branding.
- Set up release signing (use Play App Signing). Never commit keystores; `.gitignore` already blocks them. The *Release bundle (Google Play)* workflow builds and signs the bundle once the four secrets are set; see [docs/RELEASE.md](docs/RELEASE.md).
