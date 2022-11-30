# Homebodies

Native Android dating app that runs **fully offline**: profiles, deck,
matches, chat — the whole product works on a bundled demo dataset.
No backend, no network permission, guest mode from first launch.

| Deck | Profile | Matches |
|---|---|---|
| ![deck](images/screens/deck.jpg) | ![profile](images/screens/profile.jpg) | ![matches](images/screens/matches.jpg) |

## Product rules ([docs/SPEC.md](docs/SPEC.md))

- Matches never expire — no 24-hour countdown pressure
- Suggested people appear only when you ask for them
- Location is always coarse, never precise
- No coins, boosts, or subscription tiers — the premium badge is decorative

## Stack

- Kotlin, Android Views + XML (no Compose), minSdk 24
- No network libraries, no image-loading libraries, no WebView
- Sample people are drawn offline by `android/tools/portraits.py`
  (deterministic PIL generator — bundled JPEGs, no stock photos)
- Your own photos: picked via the system photo picker, re-encoded to 1080 JPEG
  (EXIF stripped) into app-private storage; first photo leads, sign-out deletes
- Local-only state: sessions, swipe decisions, settings
- Night theme by default, light theme behind a toggle

## Build

    cd android
    JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./gradlew :app:assembleRelease
    # signed APK: app/build/outputs/apk/release/app-release.apk

## Layout

- `android/` — the app (Kotlin sources, layouts, bundled demo data)
- `docs/SPEC.md` — product spec the build is verified against
- `fdroid/` — F-Droid packaging metadata
- `CHANGELOG.md` — release notes, one entry per tagged version

Every release is tagged (`vX.Y.Z`) with an ascending `versionCode`;
release APKs are built from a clean tree at the tagged commit and
signed with the release key (see `fdroid/com.homebodies.app.yml`).
