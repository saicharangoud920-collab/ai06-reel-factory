#!/bin/bash
# Drives the real app on a virtual phone the size of a Galaxy A55 and photographs every screen.
P=app.obsidian.home; O=out; mkdir -p $O
sh_() { adb shell "$@"; }
shot() { sleep "${2:-1.5}"; timeout 45 adb exec-out screencap -p > $O/$1.png; [ -s $O/$1.png ] || { echo "the virtual phone is gone at $1"; adb devices; exit 7; }; echo "shot $1"; }
tap() { sh_ input tap $1 $2; }
hold() { sh_ input swipe $1 $2 $1 $2 ${3:-800}; }
home() { sh_ input keyevent KEYCODE_HOME; sleep 1.5; }
adb root; sleep 4; adb wait-for-device
sh_ wm size 720x1560; sh_ wm density 300
sh_ settings put global window_animation_scale 1; sh_ settings put system screen_off_timeout 600000
sh_ dumpsys battery set ac 0; sh_ dumpsys battery set usb 0; sh_ dumpsys battery set level 71
adb install -r -g Obsidian.apk || exit 1
for r in HOME DIALER; do sh_ cmd role add-role-holder android.app.role.$r $P; done
sh_ appops set $P SYSTEM_ALERT_WINDOW allow; sh_ appops set $P WRITE_SETTINGS allow
person() { sh_ content insert --uri content://com.android.contacts/raw_contacts --bind account_type:n: --bind account_name:n:
  id=$(sh_ content query --uri content://com.android.contacts/raw_contacts --projection _id | tail -1 | sed 's/.*_id=//' | tr -d '\r')
  sh_ content insert --uri content://com.android.contacts/data --bind raw_contact_id:i:$id --bind mimetype:s:vnd.android.cursor.item/name --bind "data1:s:'$1'"
  sh_ content insert --uri content://com.android.contacts/data --bind raw_contact_id:i:$id --bind mimetype:s:vnd.android.cursor.item/phone_v2 --bind data1:s:$2 --bind data2:i:2; }
person "Arjun Rao" 9876543210; person "Meera Iyer" 9812345678; person "Kabir Shah" 9900112233
adb logcat -c
home; shot 01-first-home 6
sh_ am start -n $P/.SettingsActivity; shot 02-settings 2
sh_ input swipe 360 1267 360 400 300; shot 03-settings-more
sh_ input swipe 360 1267 360 200 200; shot 04-settings-end
home; shot 05-home 2
hold 167 320 900; shot 06-wall 1.6; sleep 9
sh_ input swipe 360 1133 360 467 200; shot 07-apps
tap 267 283; sleep 1.5; sh_ input text ca; shot 08-search
sh_ input keyevent KEYCODE_BACK; sleep 1; sh_ input keyevent KEYCODE_BACK; sleep 1; sh_ input keyevent KEYCODE_BACK; sleep 1
sh_ input swipe 360 600 360 1267 200; shot 09-controls
sh_ input swipe 360 1000 360 333 200; sleep 1
hold 107 600 900; shot 10-menu
sh_ input keyevent KEYCODE_BACK; sleep 1
sh_ "input motionevent DOWN 107 600; sleep 1; input motionevent MOVE 133 667; input motionevent MOVE 333 1000; input motionevent MOVE 440 1107"; shot 11a-dragging .5; sh_ input motionevent UP 440 1107; shot 11b-dropped
sh_ input swipe 600 867 100 867 150; shot 12-page-two
home; home
# lock without a PIN
sh_ input keyevent KEYCODE_SLEEP; sleep 2; sh_ input keyevent KEYCODE_WAKEUP; shot 13-vault 2
sh_ dumpsys battery set ac 1; shot 14-vault-charging 5
tap 360 1209; shot 15-unlocked 3
sh_ dumpsys battery set ac 0; sleep 1; sh_ dumpsys battery set ac 1; shot 16-wall-charging 2; sh_ dumpsys battery set ac 0; sleep 8
# lock with a PIN
sh_ locksettings set-pin 1234; sh_ input keyevent KEYCODE_SLEEP; sleep 2; sh_ input keyevent KEYCODE_WAKEUP; shot 17-vault-pin 2
tap 360 1209; shot 18-pin-asked 2.5
sh_ input text 1234; sh_ input keyevent KEYCODE_ENTER; shot 19-pin-open 3
# calls
adb emu gsm call 9876543210; shot 20-incoming 4
sh_ input swipe 360 515 633 515 500; shot 21-answered 3
adb emu gsm call 9812345678; shot 22-second-call 7
adb emu gsm cancel 9812345678; sleep 3
tap 640 1160; shot 23-keypad 1.5; sh_ input keyevent KEYCODE_BACK; sleep 1; home; shot 23b-return-pill; tap 360 1447; shot 23c-back-in-call 2
adb emu gsm cancel 9876543210; shot 24-ended .6; shot 25-after-call 3
sh_ am start -a android.intent.action.CALL -d tel:9812345678; shot 26-outgoing 3
adb emu gsm accept 9812345678; shot 27-outgoing-live 3
adb emu gsm call 9900112233; shot 27a-second 6; tap 360 140; shot 27aa-choose; sh_ input keyevent KEYCODE_BACK; sleep 1; adb emu gsm cancel 9900112233; sleep 3; sh_ input keyevent KEYCODE_ENDCALL; tap 360 1407; shot 27b-ended .7; sleep 4
# a call while locked, then missed
sh_ input keyevent KEYCODE_SLEEP; sleep 2; adb emu gsm call 9900112233; shot 28-incoming-locked 5
adb emu gsm cancel 9900112233; shot 29-after-missed 5
sh_ input keyevent KEYCODE_WAKEUP; tap 360 1209; sleep 2; sh_ input text 1234; sh_ input keyevent KEYCODE_ENTER; sleep 2; home; shot 30-missed-wall 2
sleep 8; sh_ locksettings clear --old 1234; sh_ input keyevent KEYCODE_WAKEUP; sh_ wm dismiss-keyguard; sleep 1
sh_ am start -a android.intent.action.DIAL; shot 31-phone 3
tap 133 1473; shot 32-recents; tap 360 1473; shot 33-contacts; tap 587 1473; shot 34-keypad
home
# one-touch fingerprint mode: the phone's lock first, then the doors
F=/data/data/$P/shared_prefs/home.xml; sh_ am start -n $P/.SettingsActivity; sleep 3; home; sh_ am force-stop $P; sh_ "sed -i 's#</map>#<boolean name=\"fast\" value=\"true\" /></map>#' $F"; home; sleep 2
sh_ settings put global animator_duration_scale 4
sh_ cat $F > $O/prefs.txt; sh_ locksettings set-pin 1234
sh_ input keyevent KEYCODE_SLEEP; sleep 3; sh_ input keyevent KEYCODE_WAKEUP; shot 40-fast-own-lock 2; sh_ input swipe 360 1200 360 300 300; sleep 5; sh_ input text 1234; sh_ input keyevent KEYCODE_ENTER
shot 41-fast-doors 1; shot 41b-fast-doors .2; shot 41c-fast-doors .2; shot 42-fast-open 6
sh_ locksettings clear --old 1234; sh_ input keyevent KEYCODE_SLEEP; sleep 1; sh_ input keyevent KEYCODE_WAKEUP; sh_ wm dismiss-keyguard
sh_ settings put global animator_duration_scale 1; sh_ am force-stop $P; sh_ "sed -i 's#<boolean name=\"fast\" value=\"true\" />##' $F"; home
sh_ dumpsys telecom | head -80 > $O/telecom.txt
sh_ cmd role get-role-holders android.app.role.DIALER > $O/role.txt; sh_ cmd role get-role-holders android.app.role.HOME >> $O/role.txt
sh_ am start -n $P/.CallActivity --es demo in; shot 35-demo-in 3; sh_ input swipe 360 515 640 515 500 & sleep .25; shot 36-sliding 0; wait
sleep 2; shot 37-demo-live; tap 360 1407; sleep 3
sh_ am start -n $P/.CallActivity --es demo out; shot 38-demo-out 2.5; sh_ input keyevent KEYCODE_HOME
adb logcat -d > $O/log.txt
grep -A25 -E "FATAL EXCEPTION" $O/log.txt > $O/crashes.txt; echo "crashes: $(grep -c 'FATAL EXCEPTION' $O/crashes.txt)"
exit 0
