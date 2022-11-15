# Changelog

## v0.4.0 — 2022-11-15
- The deck answers to your thumb: drag cards around with tilt and LIKE/PASS
  stamps, fling to decide, or tap a card for the full profile — prompts,
  interests, and Pass/Like in a bottom sheet.
- "It's a match!" celebration when a like lands on someone who already
  liked you, with "liked you" tags on the deck so you know who to fling.
- Break-the-ice chips, a typing indicator, and warm first messages in chat;
  matches you spark appear in the list right away.
- Unread pip on the Matches tab that settles once you look; the deck keeps
  its place across tabs even fully offline.
- First-run welcome pages with a Get Started button before the login screen.

## v0.3.0 — 2022-11-14
- The WebView shell is retired: a native Kotlin (Views) client under
  `android/` with pinned self-signed TLS and a warm-up request, so launch
  to deck takes under a second.
- Full offline mode: a demo world of sample homebodies ships inside the
  APK and the whole GUI runs with no network at all.
- First start shows the login screen, with Google sign-in and guest login.
- Pastel glass design language: gradient canvas with a soft top glow,
  glass cards, bubbles, and navigation, gradient accents, dark mode.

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
