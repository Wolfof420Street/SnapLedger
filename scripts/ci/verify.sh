#!/usr/bin/env bash
set -euo pipefail

./gradlew --no-daemon --console=plain --stacktrace \
  spotlessCheck \
  detekt \
  checkFileLength \
  :core:jvmTest \
  :sync-host:test \
  :app:shared:jvmTest \
  :server:test \
  :core:koverVerify \
  :sync-host:koverVerify \
  :app:shared:koverVerify \
  :app:desktopApp:compileKotlin \
  :app:androidApp:assembleDebug
