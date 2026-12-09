#!/usr/bin/env bash
# Builds the app and runs the unit tests on the newest available iPhone simulator. No signing needed.
# Exits non-zero whenever xcodebuild does, so a failed build or test can never show as green.
set -euo pipefail
cd "$(dirname "$0")/.."

xcodegen generate --quiet
xcodebuild -version

UDID=$(xcrun simctl list devices available --json | python3 -c '
import json, sys
devices = json.load(sys.stdin)["devices"]
for runtime in sorted((r for r in devices if "iOS" in r), reverse=True):
    for d in devices[runtime]:
        if d["name"].startswith("iPhone"):
            print(d["udid"]); sys.exit(0)
sys.exit("No iPhone simulator found")')
echo "Simulator: $UDID"

set +e
xcodebuild test \
  -project SiteSpend.xcodeproj \
  -scheme SiteSpend \
  -destination "id=$UDID,arch=arm64" \
  -resultBundlePath build/TestResults.xcresult \
  CODE_SIGNING_ALLOWED=NO > build.log 2>&1
status=$?
set -e

grep -E "error:|Test Case .*(passed|failed)|Executed [0-9]+ test|\*\* (BUILD|TEST) (SUCCEEDED|FAILED)" build.log | sed 's#.*/ios/##' | head -300 || true
echo "xcodebuild exit status: $status"
exit "$status"
