#!/usr/bin/env bash
set -euo pipefail
sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/usr/local/lib/android/sdk}}"
# The Ubuntu runner exposes ANDROID_HOME but does not put sdkmanager on PATH.
if [[ ! -f "$sdk/platforms/android-35/android.jar" ||
      ! -x "$sdk/build-tools/35.0.0/apksigner" ||
      ! -x "$sdk/build-tools/35.0.0/zipalign" ]]; then
  manager="$sdk/cmdline-tools/latest/bin/sdkmanager"
  if [[ ! -x "$manager" ]]; then
    manager=$(command -v sdkmanager || find "$sdk/cmdline-tools" -name sdkmanager -type f -print -quit)
  fi
  [[ -x "$manager" ]] || { echo "No Android SDK command-line tools available" >&2; exit 1; }
  "$manager" "--sdk_root=$sdk" "platforms;android-35" "build-tools;35.0.0"
fi
test -f "$sdk/platforms/android-35/android.jar"
test -x "$sdk/build-tools/35.0.0/apksigner"
test -x "$sdk/build-tools/35.0.0/zipalign"
echo "ANDROID_HOME=$sdk" >> "$GITHUB_ENV"
