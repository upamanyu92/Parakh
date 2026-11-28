# Roadmap

Market: India first (Hindi + English, then regional languages). Android first.

## Phase 0: validate (weeks 0-3)
- Landing page in Hindi and English with a rupee price test.
- Collect 200-500 real scam and genuine messages; this is the test corpus and the tuning set.
- Draft the Google Play SMS permissions declaration. Read the current policy first.
- Confirm DPDP obligations with counsel (the Rules were notified Nov 2025 and phase in over ~18 months).
- Check the name and package id for conflicts.

## Phase 1: Android MVP (weeks 3-11)  <- the skeleton is the start of this
- Done in the skeleton: paste, share target, "process text", on-device verdict, English + Hindi, report links (Chakshu, 1930, cybercrime.gov.in).
- Done (needs device testing): screenshot/photo check with on-device text recognition feeding the same engine.
- Add: first-run onboarding, accessibility pass, Hindi review by a native speaker.
- Done (not tested end to end): free daily limit + Plus subscription via Google Play Billing (UPI AutoPay is handled by Play). Remaining: Play Console setup and a real test purchase, Terms/Privacy links on the paywall, server-verified entitlements (see docs/BILLING.md).
- Add: crash reporting with message text scrubbed.
- Release signing with Play App Signing, internal testing track, staged rollout.

## Phase 2: the SMS decision (weeks 11-16)
Ship version N without the permission. Ship N+1 with `READ_SMS` behind a remote flag and a clear in-app disclosure, declared for spam detection.

- **Approved:** turn on automatic SMS scanning. Sender-header rules (`sender_mismatch`) light up.
- **Rejected:** appeal once with a narrower scope. If still refused, do not retry workarounds. Fall back to, in order:
  1. Share/paste/screenshot (already shipped, works for everything).
  2. Opt-in "Live Guard" via notification access, allowlisted messaging apps only, new messages only. Check Play policy fit with support first; Android 15+ hides OTP notification text from ordinary listeners, which does not hurt scam detection.
  3. WhatsApp "forward to check" bot (also covers iPhone users). Verify Meta's current pricing and bot policy first.
  4. Default SMS app: only if traction justifies a large build.
- **Never:** distribute the app as a sideloaded APK. Fake APKs are a common scam in India; a protection app asking people to install one destroys its own credibility.

## Phase 3: family plan (weeks 16-22)
Shared household, caregiver alerts (verdict + sender only), consent flows that satisfy DPDP (including verifiable parental consent for under-18s).

## Phase 4: more modules (weeks 22+)
Bill Watchdog (inputs that do not need SMS: bank statement upload, email forward), Paperwork Helper (India-specific complaint letters; clearly not legal advice), Family Organizer, then iOS.

## Backend work, when it earns its place
LLM-backed `Classifier` for `needsDeepCheck` only (small model, response cached by a hash of the redacted text, per-plan limits, cost dashboard), auth, rate limiting, abuse protection, India-region hosting, deployment pipeline.

## Quality gates before any public release
- Labeled corpus with measured precision/recall per language and a written false-positive budget.
- Shadow-mode run (score silently, show nothing) before showing warnings broadly.
- External penetration test; dependency and SBOM scanning in CI.
- Crash-free sessions above 99.5% in staged rollout.
