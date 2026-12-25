#!/usr/bin/env bash
# Starts an Android emulator on a computer without KVM, such as a Claude Code container, so the app is
# tried there before GitHub spends minutes on it. Slow but free: the first start takes about six minutes.
#
#   tools/emulator.sh          start and wait until it can be used
#   tools/emulator.sh stop     close it
#
# Then: PATH="$HOME/.wawasan-emulator/sdk/platform-tools:$PATH" python3 tools/emulator_smoke.py <the daily APK>
# (as a guest only: the app talks to the real server). Set EMULATOR_HOME to keep it somewhere else.
set -euo pipefail

home="${EMULATOR_HOME:-$HOME/.wawasan-emulator}"
image="system-images/android-30/aosp_atd/x86_64"
adb="$home/sdk/platform-tools/adb"

if [ "${1:-}" = stop ]; then
  "$adb" emu kill
  exit
fi

if [ ! -d "$home/sdk/$image" ] || [ ! -x "$home/sdk/emulator/emulator" ] || [ ! -x "$adb" ]; then
  mkdir -p "$home/sdk"
  # `yes` is cut off when the installer is done, which is no failure.
  (yes || true) | "${ANDROID_HOME:-/opt/android}/cmdline-tools/latest/bin/sdkmanager" --sdk_root="$home/sdk" \
    emulator platform-tools "${image//\//;}" > "$home/install.log" 2>&1 || { tail -20 "$home/install.log"; exit 1; }
fi

mkdir -p "$home/avd/wawasan.avd"
printf 'path=%s\ntarget=android-30\n' "$home/avd/wawasan.avd" > "$home/avd/wawasan.ini"
# The screen of a Pixel 7, which emulator_smoke.py expects.
cat > "$home/avd/wawasan.avd/config.ini" <<CONFIG
abi.type = x86_64
hw.cpu.arch = x86_64
hw.cpu.ncore = $(nproc)
hw.ramSize = 3072
hw.lcd.width = 1080
hw.lcd.height = 2400
hw.lcd.density = 420
hw.gpu.enabled = yes
hw.gpu.mode = swangle_indirect
hw.keyboard = yes
disk.dataPartition.size = 6442450944
image.sysdir.1 = $image/
tag.id = aosp_atd
CONFIG

# The emulator's own switch for a computer without KVM.
export ANDROID_SDK_ROOT="$home/sdk" ANDROID_HOME="$home/sdk" ANDROID_AVD_HOME="$home/avd" ANDROID_I_WANT_MY_TCG=yes
setsid nohup "$home/sdk/emulator/emulator" -avd wawasan -accel off -no-window -gpu swangle_indirect -noaudio \
  -no-boot-anim -no-metrics -no-snapshot -camera-back none -camera-front none > "$home/emulator.log" 2>&1 < /dev/null &
emulator=$!

start=$(date +%s)
until [ "$(timeout 20 "$adb" shell getprop sys.boot_completed 2> /dev/null | tr -d '\r')" = 1 ]; do
  kill -0 "$emulator" 2> /dev/null || { tail -20 "$home/emulator.log"; exit 1; }
  [ $(($(date +%s) - start)) -lt 1200 ] || { echo "Not ready after 20 minutes"; exit 1; }
  sleep 5
done
# This image draws nothing until asked to; every picture would be black.
"$adb" shell setprop debug.hwui.drawing_enabled 1
"$adb" shell input keyevent KEYCODE_WAKEUP
# The container reaches the internet through its own proxy. Only this emulator trusts it, and only until it closes.
proxy_ca=/root/.ccr/agent-proxy-ca.crt
if [ -n "${HTTPS_PROXY:-}" ] && [ -f "$proxy_ca" ]; then
  name="$(openssl x509 -in "$proxy_ca" -subject_hash_old -noout).0"
  "$adb" root > /dev/null && sleep 5 && "$adb" wait-for-device
  "$adb" push "$proxy_ca" "/data/local/tmp/$name" > /dev/null
  "$adb" shell "store=/system/etc/security/cacerts; copy=/data/local/tmp/ca; mkdir -p \$copy && cp \$store/* \$copy/ \
    && mount -t tmpfs tmpfs \$store && cp \$copy/* /data/local/tmp/$name \$store/ \
    && chmod 644 \$store/* && chcon u:object_r:system_file:s0 \$store/*"
  "$adb" shell settings put global http_proxy "10.0.2.2:${HTTPS_PROXY##*:}"
fi
echo "Ready after $(($(date +%s) - start)) s"
