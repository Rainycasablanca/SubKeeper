#!/bin/bash
# Installs the APK on the running emulator, walks through the app by touch and saves screenshots.
# Fails if the app is no longer running at the end.   usage: smoke.sh app.apk outdir
set -eu
APK=$1; OUT=$2; PKG=com.subkeeper.app
mkdir -p "$OUT"
shot() { adb exec-out screencap -p > "$OUT/$1.png"; }
# Taps the centre of the first element whose text or description matches.
tap() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  xy=$(adb shell cat /sdcard/ui.xml | python3 -c '
import re,sys
for n in re.findall(r"<node[^>]*>", sys.stdin.read()):
    if re.search(r"(?:text|content-desc)=\"(?:%s)\"" % sys.argv[1], n):
        a,b,c,d = map(int, re.search(r"bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"", n).groups()); print((a+c)//2, (b+d)//2); break' "$1")
  [ -n "$xy" ] || { echo "not found: $1"; return 1; }
  adb shell input tap $xy; sleep 2
}

adb install -r "$APK"
adb shell am start -W -n $PKG/.MainActivity
sleep 8
shot 1-empty
tap "Load sample data|载入示例数据看看效果"
shot 2-overview

read -r W H <<< "$(adb shell wm size | grep -oE '[0-9]+x[0-9]+' | tail -1 | tr x ' ')"
adb shell input swipe $((W/2)) $((H*7/10)) $((W/2)) $((H*4/10)) 500; sleep 2
shot 3-scrolled

# Hold the tab bar and drag, photographing the droplet mid-drag.
adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
Y=$(adb shell cat /sdcard/ui.xml | python3 -c '
import re,sys
b=[list(map(int,m)) for m in re.findall(r"text=\"(?:Settings|设置)\"[^>]*bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"", sys.stdin.read())]
print((b[-1][1]+b[-1][3])//2 - 40)')
adb shell input motionevent DOWN $((W*2/10)) "$Y"
adb shell input motionevent MOVE $((W*35/100)) "$Y"
adb shell input motionevent MOVE $((W/2)) "$Y"
sleep 1
shot 4-droplet
adb shell input motionevent UP $((W/2)) "$Y"
sleep 2
shot 5-calendar

tap "Subscriptions|订阅"
tap "Sort|排序"
shot 6-menu
adb shell input keyevent BACK; sleep 1
tap "Add subscription|添加订阅"
shot 7-add
adb shell input keyevent BACK; sleep 1
adb shell cmd uimode night yes; sleep 3
shot 8-dark

adb shell pidof $PKG || { adb logcat -d | grep -E "AndroidRuntime|FATAL" | tail -40; exit 1; }
