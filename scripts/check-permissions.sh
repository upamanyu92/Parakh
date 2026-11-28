#!/usr/bin/env bash
# Fails if the merged release manifest requests any permission outside the allowlist.
# Parakh's promise is "checked on your phone": a library quietly adding INTERNET (or SMS access)
# must be a deliberate decision, not a side effect of a dependency upgrade.
#
# Usage: scripts/check-permissions.sh [path/to/merged/AndroidManifest.xml]
#        (run after ./gradlew :app:assembleRelease; with no argument it finds the release manifest)
set -euo pipefail

ALLOWED=(
  "com.android.vending.BILLING"                           # Google Play Billing (IPC to the Play Store app)
  "app.parakh.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"   # AndroidX signature-level permission for receivers
)

manifest="${1:-$(find "$(dirname "$0")/../app/build/intermediates" -path '*merged_manifest*release*' -name AndroidManifest.xml | head -1)}"
if [ -z "$manifest" ]; then
  echo "No merged release manifest found. Run ./gradlew :app:assembleRelease first." >&2
  exit 2
fi

status=0
while IFS= read -r permission; do
  ok=0
  for allowed in "${ALLOWED[@]}"; do [ "$permission" = "$allowed" ] && ok=1; done
  if [ "$ok" -eq 0 ]; then
    echo "UNEXPECTED permission in merged manifest: $permission" >&2
    status=1
  fi
done < <(grep -oE '<uses-permission(-sdk-23)?[^>]*android:name="[^"]+"' "$manifest" | grep -oE 'android:name="[^"]+"' | sed -E 's/android:name="([^"]+)"/\1/' | sort -u)

if [ "$status" -eq 0 ]; then
  echo "Permissions OK: $(grep -oE '<uses-permission[^>]*android:name="[^"]+"' "$manifest" | grep -oE '"[^"]+"' | tr -d '"' | sort -u | tr '\n' ' ')"
fi
exit "$status"
