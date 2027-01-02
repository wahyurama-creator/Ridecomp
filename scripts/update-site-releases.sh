#!/usr/bin/env bash
# Tulis releases.js (tautan APK, ukuran, catatan versi) ke gh-pages dari rilis GitHub, lalu tunggu sampai tayang.
# Jalankan setelah setiap rilis. Hanya admin repo yang bisa: branch gh-pages dikunci (D-401).
set -euo pipefail
repo=wahyurama-creator/Ridecomp
site=https://ridecomp.ai.id
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
git clone --quiet --depth 1 --branch gh-pages "$(git -C "$(dirname "$0")" remote get-url origin)" "$work/site"
cd "$work/site"
# Hanya versi app dengan kedua APK; rilis data peta, tempat, dan tanjakan dilewati.
gh api "repos/$repo/releases?per_page=100" --jq '
  "window.RELEASES=" + ([.[]
    | select((.draft | not) and (.tag_name | test("^v[0-9]+[.][0-9]+[.][0-9]+$")))
    | {tag_name, published_at, body, assets: [.assets[] | select(.name | endswith(".apk")) | {name, size, download_count, browser_download_url}]}
    | select(.assets | length >= 2)] | tojson) + ";"' > releases.js.new
grep -q '"tag_name":"v' releases.js.new
mv releases.js.new releases.js
git diff --stat
[ "${1:-}" = --check ] && exit 0
git diff --quiet && { echo "Sudah yang terbaru"; exit 0; }
git commit --quiet -m "chore: update releases.js" releases.js
git push --quiet origin gh-pages
for _ in $(seq 60); do
  curl -fsS "$site/releases.js?$RANDOM" | cmp -s - releases.js && { echo "Tayang"; exit 0; }
  sleep 15
done
echo "$site belum menampilkan rilis baru"
exit 1
