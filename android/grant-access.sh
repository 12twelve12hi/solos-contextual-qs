#!/usr/bin/env bash
set -euo pipefail

# Zero-tap ADB permission & service provisioning for Daylight DC-1 (Sol:OS)
# Respects multi-device concurrency rules (rooted 3: JMBR00380, rooted 4: JMBR00405).
# Usage: ./android/grant-access.sh [adb-serial]

PKG="com.daylight.solos.contextual"
A11Y_LONG="$PKG/$PKG.core.ForegroundAppObserverService"
A11Y_SHORT="$PKG/.core.ForegroundAppObserverService"
ADB="${ANDROID_HOME:-$HOME/Library/Android/sdk}/platform-tools/adb"

ADB_ARGS=()
if [[ $# -ge 1 ]]; then
    ADB_ARGS=(-s "$1")
else
    CONNECTED=()
    while IFS= read -r serial; do
        [[ -n "$serial" ]] && CONNECTED+=("$serial")
    done < <("$ADB" devices | awk 'NR>1 && $2=="device" {print $1}')

    if [[ ${#CONNECTED[@]} -eq 0 ]]; then
        echo "ERROR: No ADB devices connected." >&2
        exit 1
    elif [[ ${#CONNECTED[@]} -gt 1 ]]; then
        echo "ERROR: Multiple DC-1 devices connected (${CONNECTED[*]})." >&2
        echo "Specify a target serial explicitly to respect multi-thread device leases:" >&2
        echo "  ./android/grant-access.sh JMBR00380   # rooted 3" >&2
        echo "  ./android/grant-access.sh JMBR00405   # rooted 4" >&2
        exit 1
    fi
fi

run_adb() {
    "$ADB" "${ADB_ARGS[@]}" "$@"
}

echo "==> Granting permissions for $PKG..."
run_adb shell appops set "$PKG" SYSTEM_ALERT_WINDOW allow
run_adb shell appops set "$PKG" WRITE_SETTINGS allow
run_adb shell appops set "$PKG" GET_USAGE_STATS allow
run_adb shell cmd notification allow_dnd "$PKG" || true
run_adb shell pm grant "$PKG" android.permission.POST_NOTIFICATIONS || true
run_adb shell pm grant "$PKG" android.permission.WRITE_SECURE_SETTINGS || true

echo "==> Merging Display-0 zero-PII AccessibilityService (deduping short & long component names)..."
EXISTING="$(run_adb shell settings get secure enabled_accessibility_services | tr -d '\r')"
if [[ -z "$EXISTING" || "$EXISTING" == "null" ]]; then
    NEW_VAL="$A11Y_LONG"
elif [[ ":$EXISTING:" == *":$A11Y_LONG:"* || ":$EXISTING:" == *":$A11Y_SHORT:"* ]]; then
    NEW_VAL="$EXISTING"
else
    NEW_VAL="$EXISTING:$A11Y_LONG"
fi
run_adb shell settings put secure enabled_accessibility_services "$NEW_VAL"
run_adb shell settings put secure accessibility_enabled 1

echo "==> Launching Sol:OS Contextual Quick Settings..."
run_adb shell am start -n "$PKG/.shade.MainActivity"
echo "DONE: Permissions granted and Contextual QS launched."
