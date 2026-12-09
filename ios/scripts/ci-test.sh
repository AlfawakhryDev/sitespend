#!/usr/bin/env bash
# Builds the app and runs the unit tests on the newest available iPhone simulator. No signing needed.
set -euo pipefail
cd "$(dirname "$0")/.."

xcodegen generate --quiet
xcodebuild -version

UDID=$(xcrun simctl list devices available --json | python3 -c '
import json, sys
devices = json.load(sys.stdin)["devices"]
runtimes = sorted((r for r in devices if "iOS" in r), reverse=True)
for r in runtimes:
    for d in devices[r]:
        if d["name"].startswith("iPhone"):
            print(d["udid"]); sys.exit(0)
sys.exit("No iPhone simulator found")')
echo "Simulator: $UDID"

xcodebuild test \
  -project SiteSpend.xcodeproj \
  -scheme SiteSpend \
  -destination "id=$UDID" \
  -resultBundlePath build/TestResults.xcresult \
  CODE_SIGNING_ALLOWED=NO \
  | tee build.log | grep -E "error:|warning: .*SiteSpend/|Test Case .* (passed|failed)|Executed|\*\* (BUILD|TEST)" || true
test "${PIPESTATUS[0]}" -eq 0
