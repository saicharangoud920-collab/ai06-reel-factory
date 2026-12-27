#!/bin/bash
# Drives the real app on a virtual phone the size of a Galaxy A55 and photographs every screen.
P=app.obsidian.home; O=out; mkdir -p $O
sh_() { adb shell "$@"; }
shot() { sleep "${2:-1.5}"; adb exec-out screencap -p > $O/$1.png; echo "shot $1"; }
tap() { sh_ input tap $1 $2; }
hold() { sh_ input swipe $1 $2 $1 $2 ${3:-800}; }
home() { sh_ input keyevent KEYCODE_HOME; sleep 1.5; }
adb root; sleep 4; adb wait-for-device
sh_ wm size 1080x2340; sh_ wm density 450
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
sh_ input swipe 540 1900 540 600 300; shot 03-settings-more
sh_ input swipe 540 1900 540 300 200; shot 04-settings-end
home; shot 05-home 2
hold 250 480 900; shot 06-wall 1.6; sleep 9
sh_ input swipe 540 1700 540 700 200; shot 07-apps
tap 400 330; sleep 1; sh_ input text ca; shot 08-search
sh_ input keyevent KEYCODE_BACK; sleep 1; sh_ input keyevent KEYCODE_BACK; sleep 1; sh_ input keyevent KEYCODE_BACK; sleep 1
sh_ input swipe 540 900 540 1900 200; shot 09-controls
sh_ input swipe 540 1500 540 500 200; sleep 1
hold 160 900 900; shot 10-menu
sh_ input keyevent KEYCODE_BACK; sleep 1
sh_ input draganddrop 160 900 660 1660 1800; shot 11-dragged
sh_ input swipe 900 1300 150 1300 150; shot 12-page-two
home; home
# lock without a PIN
sh_ input keyevent KEYCODE_SLEEP; sleep 2; sh_ input keyevent KEYCODE_WAKEUP; shot 13-vault 2
sh_ dumpsys battery set ac 1; shot 14-vault-charging 5
hold 540 1813 900; shot 15-unlocked 3
sh_ dumpsys battery set ac 0; sleep 1; sh_ dumpsys battery set ac 1; shot 16-wall-charging 2; sh_ dumpsys battery set ac 0; sleep 8
# lock with a PIN
sh_ locksettings set-pin 1234; sh_ input keyevent KEYCODE_SLEEP; sleep 2; sh_ input keyevent KEYCODE_WAKEUP; shot 17-vault-pin 2
hold 540 1813 900; shot 18-pin-asked 2.5
sh_ input text 1234; sh_ input keyevent KEYCODE_ENTER; shot 19-pin-open 3
# calls
adb emu gsm call 9876543210; shot 20-incoming 4
sh_ input swipe 540 772 950 772 500; shot 21-answered 3
adb emu gsm call 9812345678; shot 22-second-call 4
adb emu gsm cancel 9812345678; sleep 2
tap 855 1900; shot 23-in-call 1
adb emu gsm cancel 9876543210; shot 24-ended .6; shot 25-after-call 3
sh_ am start -a android.intent.action.CALL -d tel:9812345678; shot 26-outgoing 3
adb emu gsm accept 9812345678; shot 27-outgoing-live 3
adb emu gsm cancel 9812345678; sleep 3
# a call while locked, then missed
sh_ input keyevent KEYCODE_SLEEP; sleep 2; adb emu gsm call 9900112233; shot 28-incoming-locked 5
adb emu gsm cancel 9900112233; shot 29-after-missed 4
sh_ input keyevent KEYCODE_WAKEUP; hold 540 1813 900; sleep 2; sh_ input text 1234; sh_ input keyevent KEYCODE_ENTER; sleep 2; home; shot 30-missed-wall 2
sleep 8
sh_ am start -a android.intent.action.DIAL; shot 31-phone 3
tap 200 2210; shot 32-recents; tap 540 2210; shot 33-contacts; tap 880 2210; shot 34-keypad
sh_ dumpsys telecom | head -80 > $O/telecom.txt
sh_ cmd role get-role-holders android.app.role.DIALER > $O/role.txt; sh_ cmd role get-role-holders android.app.role.HOME >> $O/role.txt
adb logcat -d > $O/log.txt
grep -A25 -E "FATAL EXCEPTION" $O/log.txt > $O/crashes.txt; echo "crashes: $(grep -c 'FATAL EXCEPTION' $O/crashes.txt)"
exit 0
