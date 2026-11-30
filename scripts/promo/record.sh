#!/usr/bin/env bash
# Records the emulator clips the promo videos are cut from. Usage: scripts/promo/record.sh CLIPS_DIR
# Expects the emulator from CLAUDE.md with a debug build seeded by scripts/seed-screens.sh. Taps are
# for its 1080x2400 screen. Each step is a function, so one clip can be retaken: record.sh DIR habits
set -u
OUT="$1"; shift || true
mkdir -p "$OUT"
ADB="${ANDROID_HOME:-$HOME/Android/Sdk}/platform-tools/adb"
APP=org.organiza.app
RECEIVER="$APP/org.organiza.android.DebugSessionReceiver"
bc() { "$ADB" shell "am broadcast -n $RECEIVER --es command $(printf '%q ' "$@")" >/dev/null; sleep 0.4; }
tap() { "$ADB" shell input tap "$1" "$2"; sleep "${3:-1}"; }
swipe() { "$ADB" shell input swipe "$1" "$2" "$3" "$4" "${5:-400}"; sleep "${6:-1}"; }
# Clears any pause left on screen, then brings Organiza to the front.
open() { bc stay; "$ADB" shell input keyevent KEYCODE_HOME; sleep 0.5; "$ADB" shell am start -W -n "$APP/org.organiza.android.MainActivity" >/dev/null; sleep 1.5; }
demo() {
  "$ADB" shell settings put global sysui_demo_allowed 1
  for c in "enter" "clock -e hhmm 0941" "network -e wifi show -e level 4" "battery -e level 100 -e plugged false" "notifications -e visible false"; do
    "$ADB" shell am broadcast -a com.android.systemui.demo -e command $c >/dev/null
  done
}
# Records while the given function runs, then pulls the clip as CLIPS_DIR/NAME.mp4.
rec() {
  local name="$1"; shift
  "$ADB" shell rm -f /sdcard/clip.mp4
  "$ADB" shell screenrecord --bit-rate 12000000 /sdcard/clip.mp4 &
  local pid=$!
  sleep 1
  "$@"
  sleep 0.5
  "$ADB" shell pkill -INT screenrecord; wait "$pid"; sleep 1
  "$ADB" pull /sdcard/clip.mp4 "$OUT/$name.mp4" >/dev/null && echo "$OUT/$name.mp4"
}

# Bottom tabs and buttons on the seeded phone.
tab() { case "$1" in habits) tap 123 2235 1.2 ;; notes) tap 333 2235 1.2 ;; home) tap 537 2235 1.2 ;; metrics) tap 747 2235 1.2 ;; profile) tap 951 2235 1.2 ;; esac; }
reddit() { "$ADB" shell am start -a android.intent.action.VIEW -d https://www.reddit.com com.android.chrome >/dev/null; sleep 4; }

onboard_steps() { sleep 1.2; tap 958 2090 1.8; tap 928 2088 1.8; tap 928 2088 1.8; tap 928 2088 1.8; }
onboard() {
  bc onboarded --ez done false; open; tap 93 2088 1
  rec onboard onboard_steps
  bc onboarded --ez done true
}

home_steps() { sleep 1.5; swipe 540 1900 540 1000 1200 1.2; swipe 540 1900 540 1100 1200 1.5; }
home() { open; tab home; swipe 540 800 540 2000 300 0.5; rec home home_steps; }

block() { open; "$ADB" shell input keyevent KEYCODE_HOME; sleep 1; rec block reddit; }

breathe_steps() { tap 180 720 7; }
breathe() { rec breathe breathe_steps; bc stay; "$ADB" shell input keyevent KEYCODE_HOME; sleep 1; }

habits_steps() { sleep 0.8; tab habits; sleep 1.5; tap 123 1701 1.5; swipe 540 1900 540 900 1400 1.5; swipe 540 1900 540 900 1400 1.5; }
habits() { open; tab home; rec habits habits_steps; }

# The habit pause comes up over Home; both open habits are ticked off and it closes.
nudge_steps() { sleep 1; bc remindnow --es name Stretch; bc nudges --ez on true; sleep 2.5; tap 933 1392 1.5; tap 933 1167 2; }
nudge() {
  open; tab home
  for habit in Stretch "Evening run"; do bc habitday --es name "$habit" --el ago 0 --ez done false; done
  rec nudge nudge_steps
  bc nudges --ez on false; sleep 6
}

typed() { "$ADB" shell input text "${1// /%s}"; sleep "${2:-0.6}"; }
# A note with a reminder, typed and saved.
notes_steps() {
  sleep 0.8; tab notes; sleep 1.2
  tap 540 537 0.5; typed "Call mum"; "$ADB" shell input keyevent KEYCODE_BACK; sleep 0.5
  tap 540 830 0.5; typed "Ask about Sunday lunch"; "$ADB" shell input keyevent KEYCODE_BACK; sleep 0.6
  tap 837 1290 0.8; tap 204 1735 2.5
}
# A fresh start, so no half-typed note is left from a retake.
notes() { "$ADB" shell am force-stop "$APP"; sleep 1; open; sleep 2; tab home; rec notes notes_steps; }

calendar_steps() { sleep 0.8; tap 420 357 2.5; swipe 540 1800 540 1100 1200 1.5; }
calendar() { open; tab habits; rec calendar calendar_steps; "$ADB" shell input keyevent KEYCODE_BACK; }

metrics_steps() { sleep 0.8; tab metrics; sleep 1.5; swipe 540 1900 540 1000 1400 1.5; }
metrics() { open; tab home; rec metrics metrics_steps; }

coach_steps() { sleep 0.8; tap 963 2040 3.5; swipe 540 1700 540 1100 1000 1.5; }
coach() { open; tab home; rec coach coach_steps; "$ADB" shell input keyevent KEYCODE_BACK; }

devices_steps() { sleep 0.8; tab profile; sleep 1.2; swipe 540 1900 540 700 1500 1; swipe 540 1900 540 700 1500 1.5; }
devices() { open; tab home; rec devices devices_steps; }

demo
steps=("$@")
[[ ${#steps[@]} -eq 0 ]] && steps=(onboard home block breathe habits notes calendar metrics coach devices nudge)
for step in "${steps[@]}"; do "$step"; done
