#!/usr/bin/env bash
# Regenerate the pinned TLS certificate (res/raw/hb_tls.crt).
#
# The pin is deliberately NOT in the repo: its subjectAltName list encodes
# the real server address, which we keep out of public history. The app
# ships this exact file and trusts nothing else, so regenerate it against
# whatever address your server actually answers on, then build.
#
#   scripts/gen-tls-pin.sh <host-or-onion> [more-sans...]
#   scripts/gen-tls-pin.sh homebodies.invalid          # offline placeholder
set -euo pipefail
[ $# -ge 1 ] || { echo "usage: $0 <san-host> [san-host...]" >&2; exit 2; }

here="$(cd "$(dirname "$0")/.." && pwd)"
out="$here/android/app/src/main/res/raw/hb_tls.crt"
key="$here/android/app/src/main/res/raw/hb_tls.key"

sans=(DNS:localhost "IP:127.0.0.1")
for h in "$@"; do
  case "$h" in
    *[0-9]*.*[0-9]*) sans+=("IP:$h") ;;
    *) sans+=("DNS:$h") ;;
  esac
done

mkdir -p "$(dirname "$out")"
openssl req -x509 -newkey rsa:2048 -nodes -days 3650 \
  -keyout "$key" -out "$out" \
  -subj /CN=Homebodies \
  -addext "subjectAltName=$(IFS=,; echo "${sans[*]}")"
chmod 600 "$key"
echo "wrote ${out}"; openssl x509 -in "$out" -noout -ext subjectAltName
