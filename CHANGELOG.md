# Changelog

## v0.2.1 — 2022-11-11
- The Android app is now self-contained: the whole UI ships inside the APK
  and opens with no network at all; only data calls reach the server
  (`wrapper/build-www.sh` generates the bundled `www/` with the API base).
- Mobile sign-in keeps a session token (Bearer) instead of relying on
  cookies; the API now answers cross-origin requests from the app webview.
- Friendlier "check your connection" errors when offline.

## v0.1.0 — 2022-10-26
- Account shell: register, login/logout (session cookie), password
  reset flow, per-user settings, health check.
- Apache-2.0 license, fastlane metadata, fdroiddata recipe template.

## v0.2.0 — 2022-11-03
- Cozy single-page front end: card deck, matches list with first-move
  countdown, women-first chat, onboarding, settings.
- One purple-on-cold-ice theme across the app, light and dark modes.
