# Google Play — upload requirements & our status

Play uploads an **Android app (AAB)**, not a website. The plan is a WebView wrapper
(Capacitor) around this exact front end, pointed at the deployed HTTPS backend.

## One-time / account
- [ ] Developer account: **$25 one-time (personal)** or **$200/yr (organization)**.
      An organization account (e.g. Fitnick LLC) skips the tester rule below;
      a personal account created after 2023-11-13 must run a **closed test with
      12+ testers opted in for 14 continuous days**, then apply for production.
- [ ] Google **developer verification** (new 2026 requirement): verify identity;
      org accounts need org docs (EIN/LLC) for advanced verification.

## Technical
- [x] Backend already offers **in-app account deletion** (DELETE /account, Account
      screen) — Google policy requires this for any app with sign-in.
- [ ] App must be an **AAB**, signed via **Play App Signing** — the upload
      artifact now builds from `wrapper/` (Capacitor 8, `com.homebodies.app`,
      `./gradlew bundleRelease`); upload key in `wrapper/keystore/` (not in git).
- [ ] **targetSdk = 36 (Android 16)** — mandatory for new apps since 2026-08-31.
      A Capacitor build today meets this.
- [ ] Backend behind **public HTTPS** with a real domain (TLS); session cookie
      gets `Secure` once on HTTPS.

## Store listing (text already in this folder)
- [x] title.txt (10/30), short_description.txt (53/80), full_description.txt (894/4000)
- [ ] Category: Dating (or Social). Content rating: IARC questionnaire — dating
      apps rate 17+ by default.
- [ ] **Privacy policy URL** → `/legal-privacy.html` (served by the app; must be
      publicly reachable). Terms page at `/legal-terms.html`.
- [ ] **Data safety form**: we collect email, name, gender, age, bio, preferences,
      likes, messages; not shared or sold with anyone.
- [ ] Assets: 512x512 icon, feature graphic (1024x500), >=2 phone screenshots
      (the dark/light set already shot works), contact email + phone.

## Not needed for Play (unlike F-Droid)
- No source disclosure required, no reproducible build — but Apache-2.0 +
  clean deps are already in place, so F-Droid stays possible later.
