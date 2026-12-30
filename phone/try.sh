#!/bin/bash
# Installs Motu for phone on an emulator and uses it like a person would, at both of the Fold's sizes.
mkdir -p shots; trap 'zip -qr shots.zip shots' EXIT; A="adb shell"; P=com.prashant.motuphone; shot() { adb exec-out screencap -p > "shots/$1.png"; }
tap() { for k in 1 2 3; do $A uiautomator dump /sdcard/u.xml > /dev/null 2>&1; adb pull /sdcard/u.xml u.xml > /dev/null 2>&1; b=$(python3 -c "
import re,sys
s=open('u.xml').read()
for m in re.finditer(r'<node [^>]*>',s):
    n=m.group(0); t=re.search(r' text=\"([^\"]*)\"',n).group(1); d=re.search(r'content-desc=\"([^\"]*)\"',n).group(1); h=(re.search(r' hint=\"([^\"]*)\"',n) or [0,''])[1]
    if any(re.search(sys.argv[1],x,re.I) for x in (t,d,h)):
        x=list(map(int,re.findall(r'\d+',re.search(r'bounds=\"([^\"]*)\"',n).group(1))))
        if x[2]>x[0]: print((x[0]+x[2])//2,(x[1]+x[3])//2); break
" "$1"); [ -n "$b" ] && break; sleep 2; done; echo "tap $1 -> $b"; [ -n "$b" ] && $A input tap $b; }
adb install -r MotuPhone.apk || exit 1
$A settings put global hide_error_dialogs 1; $A settings put system screen_off_timeout 1800000; adb logcat -c
$A wm size 1080x2520; $A wm density 480; sleep 25
$A am start -W -n $P/.MainActivity; sleep 8; shot first
for p in RECORD_AUDIO READ_CALENDAR ACCESS_COARSE_LOCATION ACCESS_FINE_LOCATION POST_NOTIFICATIONS; do $A pm grant $P android.permission.$p; done
$A am start -W -n $P/.MainActivity; sleep 8; shot home; $A input swipe 540 1700 540 700 400; sleep 2; shot home_down
tap "^Day$"; sleep 2; $A input tap 350 440; sleep 3; $A input text "check%sthe%soven%sin%s1%sminute"; sleep 6; shot typing; $A input keyevent ENTER; sleep 3; shot day
$A input keyevent HOME; sleep 2; $A am kill $P; sleep 75; $A dumpsys notification --noredact | grep -i "check the oven" | head -3 | tee shots/reminder.txt; $A cmd statusbar expand-notifications; sleep 3; shot reminder; $A cmd statusbar collapse; sleep 1
$A am start -W -a android.intent.action.ASSIST -n $P/.MainActivity; sleep 5; shot talk; tap "Type instead"; sleep 2; $A input text "add%smilk%sand%srice%sand%sremind%sme%stomorrow%sat%s5%sto%scall%smom"; sleep 8; $A input keyevent ENTER; sleep 5; shot answer
$A input keyevent BACK; sleep 1; $A input keyevent BACK; sleep 2; tap "^Lists$"; sleep 3; shot lists; tap "^More$"; sleep 2; tap "^Links"; sleep 3; shot links; tap "^Edit$"; sleep 2; $A input tap 540 610; sleep 3; $A input text "Kids%sschool"; sleep 4; shot edit; $A input keyevent BACK; sleep 1
$A am start -W -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT "https://example.com/recipe" -n $P/.MainActivity; sleep 3; shot shared
$A wm size 2256x2504; sleep 6; $A am start -W -n $P/.MainActivity; sleep 3; tap "^Home$"; sleep 4; shot open_home; tap "^More$"; sleep 2; tap "^Settings"; sleep 3; shot open_settings
$A wm size 1080x2520; sleep 6; tap "^Home$"; sleep 3; shot home_again
$A pm query-activities --brief -a android.intent.action.ASSIST | tee shots/assist.txt
$A dumpsys meminfo $P | grep "TOTAL" | head -2 | tee shots/memory.txt
adb logcat -d | grep -E "AndroidRuntime.*(FATAL|$P)|chromium.*(Uncaught|ERROR:CONSOLE)" | head -30 | tee shots/crash.txt
BAD=; grep -q "$P" shots/crash.txt && { echo "The app crashed"; BAD=1; }; grep -q Uncaught shots/crash.txt && { echo "The page had an error"; BAD=1; }; grep -qi oven shots/reminder.txt || { echo "The reminder did not ring"; BAD=1; }
[ -z "$BAD" ]
