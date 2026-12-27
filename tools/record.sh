#!/bin/bash
# Records the real app. Animations run four times slower here and the film is sped up again, so it looks smooth.
P=app.obsidian.home; O=out
sh_() { adb shell "$@"; }
rec() { sh_ "screenrecord --size 720x1560 --bit-rate 14000000 --time-limit $2 /sdcard/$1.mp4" & R=$!; sleep 1.2; }
end() { wait $R; adb pull -q /sdcard/$1.mp4 $O/$1.mp4; echo "film $1"; }
home() { sh_ input keyevent KEYCODE_HOME; sleep 2; }
sh_ locksettings clear --old 1234; sh_ input keyevent KEYCODE_WAKEUP; sh_ wm dismiss-keyguard
sh_ settings put secure show_ime_with_hard_keyboard 0
sh_ settings put global animator_duration_scale 4; sh_ settings put global window_animation_scale 4; sh_ settings put global transition_animation_scale 4
sh_ wm size 720x1560; sh_ wm density 300; sleep 3
sh_ dumpsys battery set ac 0; sh_ dumpsys battery set level 71
sh_ am force-stop $P; home; sleep 6
rec home 22; sh_ "input swipe 100 600 620 733 2400"; home; sleep 1; sh_ input swipe 633 1000 100 1000 900; sleep 3; sh_ input swipe 100 1000 633 1000 900; end home
home; rec wall 26; sh_ dumpsys battery set ac 1; end wall; sh_ dumpsys battery set ac 0; sleep 4
home; rec apps 24; sh_ input swipe 360 1200 360 600 900; sleep 5; sh_ input swipe 360 1133 360 600 1500; sleep 2; sh_ input swipe 360 600 360 1267 600; sleep 1; sh_ input swipe 360 600 360 1267 900; end apps
home; rec dial 26; sh_ input swipe 360 600 360 1200 900; sleep 4
sh_ "input motionevent DOWN 220 553; input motionevent MOVE 253 520; input motionevent MOVE 300 497; input motionevent MOVE 360 487; input motionevent MOVE 420 497; input motionevent MOVE 467 520; input motionevent MOVE 507 567; input motionevent MOVE 527 620; input motionevent UP 527 620"; sleep 1; sh_ input swipe 360 1267 360 600 900; end dial
home; rec move 20; sh_ "input motionevent DOWN 107 600; sleep 1.2; input motionevent MOVE 147 640; input motionevent MOVE 200 700; input motionevent MOVE 267 767; input motionevent MOVE 333 820; input motionevent MOVE 400 853; input motionevent MOVE 440 867; sleep .6; input motionevent UP 440 867"; end move
sh_ input keyevent KEYCODE_SLEEP; sleep 3; sh_ input keyevent KEYCODE_WAKEUP; sleep 2; rec vault 40; sleep 5; sh_ dumpsys battery set ac 1; sleep 16; sh_ input swipe 360 1209 360 1209 2700; end vault; sh_ dumpsys battery set ac 0
home; sleep 8; home; rec incoming 34; adb emu gsm call 9876543210; sleep 11; sh_ input swipe 360 515 640 515 2200; sleep 9; adb emu gsm cancel 9876543210; end incoming
home; rec outgoing 40; sh_ am start -n $P/.CallActivity --es demo out; sleep 21; sh_ input tap 360 1407; end outgoing
home; rec keypad 14; sh_ am start -a android.intent.action.DIAL; sleep 4; sh_ input tap 587 1475; end keypad
home; rec settings 20; sh_ am start -n $P/.SettingsActivity; sleep 5; sh_ input swipe 360 1200 360 467 2200; sleep 2; sh_ input swipe 360 1200 360 467 2200; end settings
adb logcat -d | grep -A25 "FATAL EXCEPTION" >> $O/crashes.txt
ls -la $O/*.mp4; exit 0
