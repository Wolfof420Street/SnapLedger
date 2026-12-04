#!/usr/bin/env bash
set -euo pipefail

ANDROID_SDK_ROOT="${ANDROID_HOME:-$HOME/android-sdk}"
CMDLINE_TOOLS_DIR="$ANDROID_SDK_ROOT/cmdline-tools"
LATEST_DIR="$CMDLINE_TOOLS_DIR/latest"
SDKMANAGER="$LATEST_DIR/bin/sdkmanager"
TOOLS_URL="https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip"

mkdir -p "$CMDLINE_TOOLS_DIR"

if [ ! -x "$SDKMANAGER" ]; then
  TMP_ZIP="$(mktemp --suffix=.zip)"
  TMP_EXTRACT="$(mktemp -d)"
  trap 'rm -rf "$TMP_ZIP" "$TMP_EXTRACT"' EXIT

  curl -fsSL "$TOOLS_URL" -o "$TMP_ZIP"
  unzip -q "$TMP_ZIP" -d "$TMP_EXTRACT"
  rm -rf "$LATEST_DIR"
  mv "$TMP_EXTRACT/cmdline-tools" "$LATEST_DIR"
fi

set +o pipefail
yes | "$SDKMANAGER" --sdk_root="$ANDROID_SDK_ROOT" --licenses >/dev/null
set -o pipefail

"$SDKMANAGER" --sdk_root="$ANDROID_SDK_ROOT" "platform-tools" >/dev/null
