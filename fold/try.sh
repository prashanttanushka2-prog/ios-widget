#!/bin/bash
# Installs the app on an emulator, sets the wallpaper, then checks it at the Fold's two screen sizes.
mkdir -p shots; A="adb shell"; shot() { adb exec-out screencap -p > "shots/$1.png"; }
tap() { $A uiautomator dump /sdcard/u.xml > /dev/null 2>&1; adb pull /sdcard/u.xml u.xml > /dev/null 2>&1; b=$(python3 -c "
import re,sys
s=open('u.xml').read()
for m in re.finditer(r'<node [^>]*>',s):
    n=m.group(0); t=re.search(r' text=\"([^\"]*)\"',n).group(1); d=re.search(r'content-desc=\"([^\"]*)\"',n).group(1)
    if re.search(sys.argv[1],t,re.I) or re.search(sys.argv[1],d,re.I):
        x=list(map(int,re.findall(r'\d+',re.search(r'bounds=\"([^\"]*)\"',n).group(1)))); print((x[0]+x[2])//2,(x[1]+x[3])//2); break
" "$1"); echo "tap $1 -> $b"; [ -n "$b" ] && $A input tap $b; }
adb install -r LoneSamurai.apk || exit 1
$A settings put global hide_error_dialogs 1; $A settings put secure show_first_crash_dialog 0; adb logcat -c; $A settings put system screen_off_timeout 1800000
$A wm size 1080x2520; $A wm density 420; sleep 25
$A am start -W -n com.prashant.samurai/.MainActivity; sleep 5; shot app_cover
$A input swipe 540 2000 540 300 300; sleep 2; shot app_cover2; $A input swipe 540 300 540 2300 300; sleep 1
tap "^Evening$"; $A input swipe 540 1700 540 200 200; sleep 1; $A input swipe 540 2200 540 200 200; sleep 3; shot app_cover3; $A input swipe 540 300 540 2300 100; $A input swipe 540 300 540 2300 100; $A input swipe 540 300 540 2300 100; sleep 2; shot app_evening
tap "^Set as wallpaper$"; sleep 6; shot picker
tap "^Set wallpaper$"; sleep 3; shot picker2; tap "home screen and lock|home and lock|^home screen$"; sleep 4
$A input keyevent HOME; sleep 4; shot home_cover; $A dumpsys wallpaper | grep -i "mWallpaperComponent\|samurai" | head -5 | tee shots/wallpaper.txt
$A wm size 2256x2504; sleep 7; shot home_inner; sleep 1; shot home_inner2
$A am start -W -n com.prashant.samurai/.MainActivity; sleep 4; shot app_inner
$A input swipe 1100 2100 1100 1300 300; sleep 1
for n in Night Morning; do tap "^$n$"; sleep 4; shot "app_$n"; done
$A input keyevent HOME; sleep 4; shot home_morning
$A wm size 1080x2520; sleep 6; shot home_back
$A dumpsys gfxinfo com.prashant.samurai | grep -i "Total frames\|Janky\|percentile" | head -8 | tee shots/speed.txt
$A dumpsys meminfo com.prashant.samurai | grep -i "TOTAL" | head -3 | tee shots/memory.txt
$A cmd package query-activities --brief -a org.adw.launcher.THEMES | tee shots/iconpack.txt
adb logcat -d -s AndroidRuntime:E | tee shots/crash.txt | head -40
if ! grep -q "samurai" shots/wallpaper.txt; then echo "Wallpaper was not set"; BAD=1; fi
zip -qr shots.zip shots
if grep -q "com.prashant.samurai" shots/crash.txt; then echo "The app crashed"; exit 1; fi
[ -z "$BAD" ]
