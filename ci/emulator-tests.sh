#!/usr/bin/env bash
# Runs JIM's tap-through test on the CI emulator, then smoke-tests the real release APK
# (shrunk by R8, signed with the release key), and collects screenshots and logs.
set -uo pipefail
mkdir -p ci-out/screens
status=0

./gradlew :app:connectedDebugAndroidTest --no-daemon --stacktrace 2>&1 | tee ci-out/emulator-log.txt
[ "${PIPESTATUS[0]}" -eq 0 ] || status=1
find app/build/outputs/connected_android_test_additional_output -name '*.png' -exec cp {} ci-out/screens/ \; 2>/dev/null || true
find app/build/outputs/androidTest-results -name '*.xml' -exec cp {} ci-out/ \; 2>/dev/null || true

# Release APK: install, launch, open each tab, and make sure it never crashes.
echo "=== release smoke test" | tee ci-out/release-smoke.txt
./gradlew :app:assembleRelease --no-daemon 2>&1 | tail -3 | tee -a ci-out/release-smoke.txt
adb logcat -c || true
# The CI emulator's own launcher sometimes shows "isn't responding"; hide such system dialogs.
adb shell settings put global hide_error_dialogs 1 || true
adb shell input keyevent KEYCODE_HOME || true
sleep 2
adb install -r app/build/outputs/apk/release/app-release.apk 2>&1 | tee -a ci-out/release-smoke.txt
adb shell pm grant com.shreyas.jim android.permission.POST_NOTIFICATIONS 2>/dev/null || true
adb shell am start -W -n com.shreyas.jim/.MainActivity 2>&1 | tee -a ci-out/release-smoke.txt
sleep 6
adb exec-out screencap -p > ci-out/screens/release-1-launch.png
# Bottom navigation: five tabs spread across the width, about 75 px above the bottom on a Pixel 6.
size=$(adb shell wm size | grep -oE '[0-9]+x[0-9]+' | tail -1)
W=${size%x*}; H=${size#*x}
y=$((H - 190))
i=2
for col in 3 5 7 9 1; do
  adb shell input tap $((W * col / 10)) $y
  sleep 3
  adb exec-out screencap -p > ci-out/screens/release-$i-tab.png
  i=$((i + 1))
done
if adb shell pidof com.shreyas.jim >/dev/null; then
  echo "release app still running: OK" | tee -a ci-out/release-smoke.txt
else
  echo "release app is NOT running" | tee -a ci-out/release-smoke.txt
  status=1
fi
if adb logcat -d -b crash | grep -i -A30 "com.shreyas.jim" > ci-out/release-crash.txt; then
  echo "release crash found" | tee -a ci-out/release-smoke.txt
  status=1
fi

adb logcat -d | grep -E "JimTest|AndroidRuntime|FATAL|com.shreyas.jim|JimHealth|JimService|JimStore" | tail -300 > ci-out/logcat.txt || true
exit $status
