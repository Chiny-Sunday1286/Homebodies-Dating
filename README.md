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
