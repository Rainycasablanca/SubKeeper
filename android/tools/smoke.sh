#!/bin/bash
# Installs the APK on the running emulator, walks through the app by touch and saves screenshots and films.
# Fails if the app crashed or is no longer running at the end.   usage: smoke.sh app.apk outdir
set -u
APK=$1; OUT=$2; PKG=com.subkeeper.app
mkdir -p "$OUT"
read -r W H <<< "$(adb shell wm size | grep -oE '[0-9]+x[0-9]+' | tail -1 | tr x ' ')"
missed=0

shot() { adb exec-out screencap -p > "$OUT/$1.png"; }
# Prints "x y left top right bottom" of the n-th element whose text or description matches.
find() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true
  adb shell cat /sdcard/ui.xml 2>/dev/null | python3 -c '
import re, sys
hits = []
for n in re.findall(r"<node[^>]*>", sys.stdin.read()):
    if re.search(r"(?:text|content-desc)=\"(?:%s)\"" % sys.argv[1], n):
        a, b, c, d = map(int, re.search(r"bounds=\"\[(-?\d+),(-?\d+)\]\[(\d+),(\d+)\]\"", n).groups())
        if c > a and d > b: hits.append(((a + c) // 2, (b + d) // 2, a, b, c, d))
if len(hits) > int(sys.argv[2]): print(*hits[int(sys.argv[2])])' "$1" "${2:-0}"
}
tap() {
  # The machine draws without a graphics card, so a page may take seconds to come.
  for try in 1 2 3 4; do
    read -r x y rest <<< "$(find "$1" "${2:-0}")"
    [ -n "${x:-}" ] && break
    sleep 1
  done
  if [ -z "${x:-}" ]; then echo "NOT FOUND: $1"; missed=$((missed + 1)); return 0; fi
  adb shell input tap "$x" "$y"; sleep "${3:-2}"
}
# film <name> <seconds>: records while the commands that follow run; call cut to wait for the end.
film() { adb shell screenrecord --bit-rate 16000000 --time-limit "$2" "/sdcard/$1.mp4" & FILM=$1; FILMING=$!; sleep 1; }
cut() { wait $FILMING 2>/dev/null; sleep 1; adb pull "/sdcard/$FILM.mp4" "$OUT/$FILM.mp4" >/dev/null 2>&1; }

adb install -r "$APK" || exit 1
adb logcat -c
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS
# Opening an app is animated by the launcher. When that hangs, the app's window stays where it was just then.
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
# Android 14 only tells apps how far a swipe back has come when this is on. From Android 15 on it always does.
adb shell settings put global enable_back_animation 1
adb shell cmd locale set-app-locales $PKG --locales zh-CN 2>/dev/null
# The emulator's own launcher tends to hang on these machines. Its "isn't responding" box would swallow every touch.
adb shell settings put global hide_error_dialogs 1
adb shell settings put secure show_first_crash_dialog 0
# Swiping from the edge goes back, as on most phones.
adb shell cmd overlay enable com.android.internal.systemui.navbar.gestural 2>/dev/null; sleep 20
adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS >/dev/null 2>&1

film 0-first-launch 16; adb shell am start -W -n $PKG/.MainActivity; cut
shot 01-empty
tap "设置"; shot 02-settings
tap "载入示例数据" 0 1
adb shell input swipe $((W/2)) $((H*8/10)) $((W/2)) $((H*3/10)) 400; sleep 1
tap "完成" 0 3
shot 03-overview

adb shell am force-stop $PKG; sleep 1
film 1-opening 20; adb shell am start -W -n $PKG/.MainActivity; cut

film 2-pages 14
tap "日历" 0 1; tap "下个月" 0 1; tap "订阅" 0 1
cut
shot 04-subscriptions
film 3-card 16
tap "招商银行经典版白金卡.*" 0 2
adb shell input swipe $((W*3/10)) $((H*27/100)) $((W*7/10)) $((H*30/100)) 700; sleep 1
adb shell input tap $((W/2)) $((H*27/100)); sleep 2
tap "返回" 0 2
cut
tap "招商银行经典版白金卡.*" 0 3; shot 05-card
# Lean the phone: the card has to follow.
adb emu sensor set acceleration 3:8:5 >/dev/null; sleep 0.4; shot 06-card-leaning
adb emu sensor set acceleration 0:9.8:0 >/dev/null; sleep 1
# Half a swipe from the edge, held: everything lets go but the card.
Y=$((H/2))
adb shell input motionevent DOWN 2 $Y; for x in 8 16 25 35 45; do adb shell input motionevent MOVE $((W*x/100)) $Y; done; sleep 0.5; shot 07-going-back
adb shell input motionevent MOVE $((W*55/100)) $Y; adb shell input motionevent UP $((W*55/100)) $Y; sleep 2; shot 08-back-home

tap "总览" 0 2
tap "iCloud\\+ 200GB.*" 0 3; shot 09-detail
tap "编辑" 0 3; shot 10-edit
tap "首次扣费日" 0 2; shot 11-date
tap "完成" 0 2
tap "保存" 0 3; shot 12-saved
adb shell input keyevent BACK; sleep 2

film 4-adding 22
tap "添加订阅" 0 2
tap "Disney.*" 0 2
tap "添加" 0 5
cut
shot 13-added
tap "添加订阅" 0 2; shot 14-catalog
tap "搜索服务.*" 0 1; adb shell input text "platinum"; sleep 2; shot 15-search
adb shell input keyevent BACK; sleep 1
tap "American Express Platinum.*" 0 3
shot 16-new-card
film 5-new-card 16; tap "添加" 0 8; cut
shot 17-in-the-wallet

tap "订阅" 0 2
read -r x y rest <<< "$(find "健身房月卡.*")"
[ -n "${x:-}" ] && { adb shell input swipe "$x" "$y" "$x" "$y" 900; sleep 1; shot 18-lifted; }
tap "删除" 0 2; shot 19-question
tap "删除" 0 3; shot 20-deleted
tap "排序" 0 1; tap "名称" 0 2; shot 21-by-name
adb shell cmd uimode night yes; sleep 2; shot 22-dark
tap "总览" 0 3; shot 23-dark-overview
adb shell cmd uimode night no; sleep 2

# A button becomes its menu, and the menu goes back into it.
film 6-menu 8; tap "统计币种.*" 0 1; shot 25-menu; tap "USD.*" 0 2; cut
shot 26-menu-gone
tap "统计币种.*" 0 1; tap "CNY.*" 0 2

# Hold the tab bar and drag, photographing the lens on its way.
read -r x y rest <<< "$(find "总览")"; read -r x2 y2 rest <<< "$(find "日历")"
[ -n "${x:-}" ] && { adb shell input motionevent DOWN "$x" "$y"; sleep 0.3; adb shell input motionevent MOVE $(((x + x2) / 2)) "$y"; sleep 0.5; shot 24-lens-between; adb shell input motionevent MOVE "$x2" "$y"; sleep 0.6; shot 24-lens; adb shell input motionevent UP "$x2" "$y"; sleep 2; }

# How long the app itself needs for one frame while scrolling. The drawing is done by the processor here, so only the
# first figure says something about a real phone.
tap "订阅" 0 2
adb shell dumpsys gfxinfo $PKG reset >/dev/null
for i in 1 2 3 4; do adb shell input swipe $((W/2)) $((H*7/10)) $((W/2)) $((H*3/10)) 350; done
for i in 1 2 3 4; do adb shell input swipe $((W/2)) $((H*3/10)) $((W/2)) $((H*7/10)) 350; done
adb shell dumpsys gfxinfo $PKG framestats > "$OUT/framestats.txt"
python3 - "$OUT/framestats.txt" <<'PY' | tee "$OUT/frames.txt"
import sys
rows, head = [], None
for line in open(sys.argv[1]):
    c = line.strip().split(',')
    if c[0] == 'Flags': head = c
    elif head and len(c) == len(head) and c[0].isdigit():
        r = dict(zip(head, map(int, filter(None, c))))
        if r['Flags'] == 0: rows.append(((r['SyncQueued'] - r['HandleInputStart']) / 1e6, (r['FrameCompleted'] - r['SyncStart']) / 1e6))
for name, k in (('app', 0), ('drawing', 1)):
    v = sorted(r[k] for r in rows)
    if v: print(name, 'ms per frame: half below %.1f, nine of ten below %.1f, worst %.1f, frames %d' % (v[len(v) // 2], v[len(v) * 9 // 10], v[-1], len(v)))
PY
adb logcat -d > "$OUT/logcat.txt"
grep -A40 "FATAL EXCEPTION" "$OUT/logcat.txt" | head -80 | tee "$OUT/crash.txt"
echo "steps not found: $missed"
[ "$missed" -gt 0 ] && echo "::warning::The walk through the app missed $missed steps, so it checked only part of it."
[ -s "$OUT/crash.txt" ] && { echo "The app crashed"; exit 1; }
adb shell pidof $PKG >/dev/null || { echo "The app is not running any more"; exit 1; }
