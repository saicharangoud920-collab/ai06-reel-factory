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
sh_ dumpsys battery set ac 0; sh_ dumpsys battery set level 71
sh_ am force-stop $P; home; sleep 6
rec home 22; sh_ "input swipe 150 900 930 1100 2400"; home; sleep 1; sh_ input swipe 950 1500 150 1500 900; sleep 3; sh_ input swipe 150 1500 950 1500 900; end home
home; rec wall 26; sh_ dumpsys battery set ac 1; end wall; sh_ dumpsys battery set ac 0; sleep 4
home; rec apps 24; sh_ input swipe 540 1800 540 900 900; sleep 5; sh_ input swipe 540 1700 540 900 1500; sleep 2; sh_ input swipe 540 900 540 1900 600; sleep 1; sh_ input swipe 540 900 540 1900 900; end apps
home; rec dial 26; sh_ input swipe 540 900 540 1800 900; sleep 4
sh_ "input motionevent DOWN 330 830; for p in '300 900' '290 980' '310 1070' ; do :; done; input motionevent MOVE 380 780; input motionevent MOVE 450 745; input motionevent MOVE 540 730; input motionevent MOVE 630 745; input motionevent MOVE 700 780; input motionevent MOVE 760 850; input motionevent MOVE 790 930; input motionevent UP 790 930"; sleep 1; sh_ input swipe 540 1900 540 900 900; end dial
home; rec move 20; sh_ "input motionevent DOWN 160 900; sleep 1.2; input motionevent MOVE 220 960; input motionevent MOVE 300 1050; input motionevent MOVE 400 1150; input motionevent MOVE 500 1230; input motionevent MOVE 600 1280; input motionevent MOVE 660 1300; sleep .6; input motionevent UP 660 1300"; end move
sh_ input keyevent KEYCODE_SLEEP; sleep 3; sh_ input keyevent KEYCODE_WAKEUP; sleep 2; rec vault 40; sleep 5; sh_ dumpsys battery set ac 1; sleep 16; sh_ input swipe 540 1813 540 1813 2700; end vault; sh_ dumpsys battery set ac 0
home; sleep 8; home; rec incoming 34; adb emu gsm call 9876543210; sleep 11; sh_ input swipe 540 772 960 772 2200; sleep 9; adb emu gsm cancel 9876543210; end incoming
home; rec outgoing 40; sh_ am start -n $P/.CallActivity --es demo out; sleep 21; sh_ input tap 540 2110; end outgoing
home; rec settings 20; sh_ am start -n $P/.SettingsActivity; sleep 5; sh_ input swipe 540 1800 540 700 2200; sleep 2; sh_ input swipe 540 1800 540 700 2200; end settings
adb logcat -d | grep -A25 "FATAL EXCEPTION" >> $O/crashes.txt
ls -la $O/*.mp4; exit 0
