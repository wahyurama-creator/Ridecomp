#!/usr/bin/env bash
# Periksa site/events (events.json dan gambarnya) dengan pembaca yang sama dengan app (T39.5). Exit 1 bila ada yang salah.
cd "$(dirname "$0")/.." || exit 2
[ -f site/events/events.json ] || { echo "site/events/events.json tidak ada"; exit 2; }
out=$(./gradlew :platform:testDebugUnitTest --tests '*SiteEventsTest*' 2>&1) && { echo "events OK"; exit 0; }
echo "$out" | grep -E "AssertionError|^e: |went wrong" | head -20
report=platform/build/test-results/testDebugUnitTest/TEST-com.ridecomp.platform.event.SiteEventsTest.xml
[ -f "$report" ] && grep -oE '<failure message="[^"]*"' "$report"
exit 1
