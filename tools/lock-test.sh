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
home; shot 01-first-home 4
# lock with a PIN
sh_ locksettings set-pin 1234; sh_ input keyevent KEYCODE_SLEEP; sleep 2; sh_ input keyevent KEYCODE_WAKEUP; shot 17-vault-pin 2
tap 360 1209; shot 18-pin-asked 2.5
sh_ input text 1234; sh_ input keyevent KEYCODE_ENTER; shot 19-pin-open 3
# a call while locked, then missed
sh_ input keyevent KEYCODE_SLEEP; sleep 2; adb emu gsm call 9900112233; shot 28-incoming-locked 5
adb emu gsm cancel 9900112233; shot 29-after-missed 5
sh_ input keyevent KEYCODE_WAKEUP; tap 360 1209; sleep 2; sh_ input text 1234; sh_ input keyevent KEYCODE_ENTER; sleep 2; home; shot 30-missed-wall 2
sleep 8; sh_ locksettings clear --old 1234; sh_ input keyevent KEYCODE_WAKEUP; sh_ wm dismiss-keyguard; sleep 1
home
# one-touch fingerprint mode: the phone's lock first, then the doors
F=/data/data/$P/shared_prefs/home.xml; sh_ am start -n $P/.SettingsActivity; sleep 3; home; sh_ am force-stop $P; sh_ "sed -i 's#</map>#<boolean name=\"fast\" value=\"true\" /></map>#' $F"; home; sleep 2
sh_ settings put global animator_duration_scale 4
sh_ cat $F > $O/prefs.txt; sh_ ls -lZ $F >> $O/prefs.txt; sh_ appops get $P >> $O/prefs.txt; sh_ locksettings set-pin 1234
sh_ input keyevent KEYCODE_SLEEP; sleep 3; sh_ input keyevent KEYCODE_WAKEUP; shot 40-fast-own-lock 2; sh_ input swipe 360 1200 360 300 300; sleep 5; sh_ input text 1234; sh_ input keyevent KEYCODE_ENTER
shot 41-fast-doors 1; shot 41b-fast-doors .2; shot 41c-fast-doors .2; shot 42-fast-open 6
sh_ locksettings clear --old 1234; sh_ input keyevent KEYCODE_SLEEP; sleep 1; sh_ input keyevent KEYCODE_WAKEUP; sh_ wm dismiss-keyguard
sh_ settings put global animator_duration_scale 1; sh_ am force-stop $P; sh_ "sed -i 's#<boolean name=\"fast\" value=\"true\" />##' $F"; home
adb logcat -d > $O/log.txt
grep -A25 -E "FATAL EXCEPTION" $O/log.txt > $O/crashes.txt; echo done > $O/finished.txt; exit 0
