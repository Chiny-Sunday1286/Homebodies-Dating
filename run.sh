#!/usr/bin/env bash
# Start the Homebodies dev server on this machine only (http://127.0.0.1:8123).
cd "$(dirname "$0")"
export SECRET_KEY="${SECRET_KEY:*** rand -hex 32)}"
exec .venv/bin/uvicorn app.main:app --host 127.0.0.1 --port 8123
