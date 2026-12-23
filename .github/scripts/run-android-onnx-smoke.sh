#!/usr/bin/env bash
set -uo pipefail

for attempt in 1 2 3; do
  echo "Android ONNX instrumentation attempt ${attempt}/3"
  if gradle --no-daemon --stacktrace :app:connectedDebugAndroidTest; then
    exit 0
  fi

  if [ "${attempt}" -lt 3 ]; then
    delay=$((attempt * 30))
    echo "Gradle test failed; retrying in ${delay}s."
    sleep "${delay}"
    adb devices
  fi
done

echo "Android ONNX instrumentation failed after 3 attempts."
exit 1
