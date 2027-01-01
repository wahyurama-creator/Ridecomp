#!/usr/bin/env bash
# Tanda tangani site/events/events.json (D-400), lalu periksa hasilnya dengan pembaca app.
# Yang diunggah ke situs: events.signed dan gambarnya. App menolak daftar tanpa tanda tangan ini.
set -euo pipefail
cd "$(dirname "$0")/../site/events" || exit 2
key="${RIDECOMP_SITE_KEY:-$HOME/.ridecomp/ridecomp-site.pem}"
[ -f "$key" ] || { echo "Kunci $key tidak ada. Jangan membuat kunci baru: app hanya menerima kunci yang lama."; exit 2; }
serial=$(date +%s)
signature=$({ printf 'events/events.signed\n%s\n' "$serial"; cat events.json; } | openssl dgst -sha256 -sign "$key" | openssl base64 -A)
{ printf '%s %s\n' "$serial" "$signature"; cat events.json; } > events.signed
../../scripts/check-events.sh || { rm -f events.signed; exit 1; }
