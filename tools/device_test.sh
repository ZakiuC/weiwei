#!/usr/bin/env bash
# Install the adapted module and verify that WeCom loads it.
# Usage: tools/device_test.sh [serial]
set -euo pipefail
SERIAL="${1:-${DEVICE_SERIAL:-127.0.0.1:5555}}"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
APK="$ROOT/output/weiwei-api102-test1.apk"

echo "== install =="
adb -s "$SERIAL" install -r -d "$APK"
adb -s "$SERIAL" shell pm list packages | grep -q com.fuck.android.rimet && echo "installed"

echo "== open module UI once (registers the framework service) =="
adb -s "$SERIAL" shell monkey -p com.fuck.android.rimet -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1 || true
sleep 2

echo "== restart WeCom =="
adb -s "$SERIAL" shell am force-stop com.tencent.wework
adb -s "$SERIAL" shell monkey -p com.tencent.wework -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1 || true
sleep 4

echo "== module log =="
adb -s "$SERIAL" logcat -d -s WeWorkLoc | tail -40

echo "== expected hooks =="
adb -s "$SERIAL" logcat -d -s WeWorkLoc | grep -c "Hook installed" || true