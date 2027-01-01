#!/usr/bin/env bash
# sign-site.sh events|cities : tanda tangani site/NAMA/NAMA.json (D-400), lalu periksa hasilnya dengan pembaca app.
# Yang diunggah ke situs: NAMA.signed dan gambarnya. App menolak daftar tanpa tanda tangan ini.
set -euo pipefail
name="${1:?events atau cities}"
cd "$(dirname "$0")/../site/$name" || exit 2
key="${RIDECOMP_SITE_KEY:-$HOME/.ridecomp/ridecomp-site.pem}"
[ -f "$key" ] || { echo "Kunci $key tidak ada. Jangan membuat kunci baru: app hanya menerima kunci yang lama."; exit 2; }
serial=$(date +%s)
signature=$({ printf '%s/%s.signed\n%s\n' "$name" "$name" "$serial"; cat "$name.json"; } | openssl dgst -sha256 -sign "$key" | openssl base64 -A)
{ printf '%s %s\n' "$serial" "$signature"; cat "$name.json"; } > "$name.signed"
../../scripts/check-site.sh "$name" || { rm -f "$name.signed"; exit 1; }
