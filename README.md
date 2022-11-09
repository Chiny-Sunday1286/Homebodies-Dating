# Homebodies

Account shell for the Homebodies dating app: email+password register,
cookie sessions, password reset, per-user settings. SQLite, FastAPI.

## Run

    python3 -m venv .venv && .venv/bin/pip install -r requirements.txt
    SECRET_KEY=$(openssl rand -hex 32) .venv/bin/uvicorn app.main:app --host 127.0.0.1 --port 8123

## API

| Method | Path | Purpose |
|---|---|---|
| POST | /register | create account, starts session |
| POST | /login | start session |
| POST | /logout | end session |
| GET | /me | current user |
| POST | /password/forgot | issue reset token (email hook) |
| POST | /password/reset | consume reset token |
| GET/PUT | /settings | user preferences |
| GET | /healthz | liveness |

## Packaging (F-Droid)

- The Android client is the Capacitor WebView wrapper in `wrapper/`
  (`capacitor.config.json` points it at the deployed HTTPS backend).
- Package id: `com.homebodies.app` (final, before first MR)
- Every release is tagged (`vX.Y.Z`) and gets a unique ascending
  `versionCode` — see `fdroid/com.homebodies.app.yml`.
- Fastlane metadata lives in `fastlane/metadata/android/en-US/`;
  icon + screenshots must be added there before an F-Droid merge
  request (see `images/PLACE_IMAGES_HERE.txt`).
- Release APKs must be built from a clean tree at the tagged commit
  and signed with the release key (never rotate that key).
