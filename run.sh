#!/usr/bin/env bash
# Start the Homebodies dev server on this machine only (http://127.0.0.1:8123).
cd "$(dirname "$0")"
if [ ! -f .env ]; then
  umask 077
  printf 'SECRET_KEY=%s
DB_PATH=./homebodies.db
' "$(openssl rand -hex 32)" > .env
fi
set -a
. ./.env
set +a
exec .venv/bin/uvicorn app.main:app --host 127.0.0.1 --port 8123
