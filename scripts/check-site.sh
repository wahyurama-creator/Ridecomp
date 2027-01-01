#!/usr/bin/env bash
# check-site.sh events|cities : periksa site/NAMA dengan pembaca yang sama dengan app (T39.5). Exit 1 bila ada yang salah.
name="${1:?events atau cities}"
case "$name" in
  events) test=event.SiteEventsTest ;;
  cities) test=city.SiteCitiesTest ;;
  *) echo "Tidak ada pembaca untuk $name"; exit 2 ;;
esac
cd "$(dirname "$0")/.." || exit 2
[ -f "site/$name/$name.json" ] || { echo "site/$name/$name.json tidak ada"; exit 2; }
out=$(./gradlew :platform:testDebugUnitTest --tests "com.ridecomp.platform.$test" 2>&1) && { echo "$name OK"; exit 0; }
echo "$out" | grep -E "AssertionError|^e: |went wrong" | head -20
report="platform/build/test-results/testDebugUnitTest/TEST-com.ridecomp.platform.$test.xml"
[ -f "$report" ] && grep -oE '<failure message="[^"]*"' "$report"
exit 1
