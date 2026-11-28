# Architecture

## Principle

Do almost everything on the phone with cheap, deterministic rules. Use AI only for the inconclusive middle, only with consent, only on redacted text. This keeps the product private, fast, offline-capable and cheap to run.

## Modules

| Module | Role |
|---|---|
| `core:detection` | `DetectionEngine` runs `Rule`s over normalized text and returns a `Verdict` (risk, score, signals, `needsDeepCheck`). `Redactor` strips personal data. No dependencies, so it runs identically on Android and on the server. |
| `app` | UI and Android glue. Takes text from paste / share / "process text", or an image (share or photo picker) whose text is read on-device by ML Kit (`ocr/`). Calls the engine, shows the verdict, offers report links, enforces the free daily limit and runs the Plus subscription via Google Play Billing (`billing/`). Holds no message history. |
| `backend` | `POST /v1/classify` behind a `Classifier` interface. Re-redacts everything it receives. Today it only runs the rules; the LLM step slots in behind the same interface. |

## Data flow

```
paste / share / selected text          screenshot / photo
        |                                    |
        |                     ML Kit OCR on device (Latin + Devanagari)
        |                     text shown in the box; the user can correct it
        |<-----------------------------------|
        |
   DetectionEngine (on device) ---> Verdict
        |                              |
        | needsDeepCheck && user consents
        v
   Redactor (on device) ---> POST /v1/classify ---> Redactor (server) ---> Classifier
```

## Billing and the free tier

`billing/Plan.kt` and `billing/Quota.kt` are pure Kotlin (entitlement rules, offer choice, daily limit) and unit-tested. `BillingRepository` only talks to Google Play. The free tier counts checks per day on the device (a date and a number). Entitlement is currently client-side; see [BILLING.md](BILLING.md) for what is not done yet.

## Signals, not strings

The engine returns stable signal ids (`kyc_update`, `lookalike_domain`, ...), never prose. The app maps each id to a localized reason (`SignalText.kt`, `values/`, `values-hi/`). A unit test fails if an id has no string. The server can log ids freely because they contain no message text.

## Privacy rules (enforced by tests where possible)

- Message text is never persisted, logged or placed in crash reports.
- The client redacts before upload; the server redacts again and never echoes the input.
- Caregiver/family features (later) share a verdict and sender only, never message content, and only with the protected person's opt-in.
- Everything the engine emits must be a declared `SignalId`.
- The merged manifest may only request allowlisted permissions. ML Kit's telemetry transport adds `INTERNET`; the manifest removes it and `scripts/check-permissions.sh` (run in CI) enforces the list. Revisit when the first server feature needs `INTERNET`.
- Images are decoded in memory, read, and dropped. Only `content://` Uris are accepted, and large images are downsampled.

## Adding a scam pattern

1. Add phrases or a rule in `Rules.kt` (Latin script for English/Hinglish, Devanagari for Hindi).
2. Add the `SignalId`, its weight, and a test for a scam example **and** a genuine look-alike that must not trigger it.
3. Add the explanation string in `values/` and `values-hi/` and map it in `SignalText.kt`.

Weights: 25+ is "be careful", 55+ is "likely a scam". Tune against a labeled corpus, not by feel. The false-positive budget matters more than catch rate: wrongly calling a real bank message a scam destroys trust.

## Known limits of the skeleton

- Rules are a hand-written starter set; the brand list in `Links.kt` is a seed and should become server-updatable data.
- Registrable-domain detection is an approximation (no Public Suffix List).
- Redaction cannot find names or free-text addresses; the consented upload flow must show the redacted preview first.
- The backend has no auth, rate limiting or abuse protection yet.
- OCR does not correct photo rotation (EXIF), reads Hindi+English mixed screenshots with one reader at a time, and is unverified on a real device.
