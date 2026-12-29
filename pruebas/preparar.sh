#!/bin/bash
# Deja el teléfono simulado en español de México, con hora fija y un calendario de prueba, y corre todas las pruebas.
APP=com.edwardgmx.orbita
mkdir -p capturas
adb root; sleep 3; adb wait-for-device
adb shell settings put global auto_time 0
adb shell settings put global auto_time_zone 0
adb shell setprop persist.sys.timezone America/Mexico_City
if [ "$(adb shell getprop persist.sys.locale | tr -d '\r')" != es-MX ]; then
  adb shell setprop persist.sys.locale es-MX
  adb shell setprop sys.boot_completed 0
  adb shell stop; sleep 3; adb shell start
  timeout 240 bash -c 'until [ "$(adb shell getprop sys.boot_completed | tr -d "\r")" = 1 ]; do sleep 3; done'
  sleep 8
fi
adb shell "date $(date +%m%d)1434$(date +%Y).00"
echo "idioma $(adb shell getprop persist.sys.locale), hora $(adb shell date)"
adb shell settings put system time_12_24 12
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
adb shell settings put global animator_duration_scale 0

# Un calendario local con eventos de hoy y mañana.
adb shell "content insert --uri 'content://com.android.calendar/calendars?caller_is_syncadapter=true&account_name=prueba&account_type=LOCAL' --bind name:s:Prueba --bind calendar_displayName:s:Personal --bind account_name:s:prueba --bind account_type:s:LOCAL --bind calendar_color:i:-16540699 --bind calendar_access_level:i:700 --bind ownerAccount:s:prueba --bind visible:i:1 --bind sync_events:i:1"
CAL=$(adb shell "content query --uri content://com.android.calendar/calendars --projection _id" | sed -n 's/.*_id=\([0-9]*\).*/\1/p' | tail -1)
evento() { # título, día relativo, inicio HH:MM, fin HH:MM, color
  A=$(date -d "$(date +%F) $3 $2 day" +%s)000; B=$(date -d "$(date +%F) $4 $2 day" +%s)000
  adb shell "content insert --uri content://com.android.calendar/events --bind calendar_id:i:$CAL --bind title:s:'$1' --bind dtstart:l:$A --bind dtend:l:$B --bind eventTimezone:s:America/Mexico_City --bind eventColor:i:$5"
}
evento "Dormir" 0 "00:00" "08:00" -9079071
evento "Dormir" 1 "00:00" "08:00" -9079071
evento "Junta de equipo" 0 "09:00" "10:00" -12627531
evento "Café con Luis" 0 "16:00" "17:30" -16540699
evento "Cena familiar" 0 "20:30" "22:00" -765666
evento "Dentista" 1 "11:00" "12:00" -13730510
adb shell "content query --uri content://com.android.calendar/events --projection title:dtstart" | head

echo "== Pruebas dentro del teléfono =="
adb install -r -t "$(ls salida/*debug.apk | head -1)"
adb install -r -t "$(ls salida/*androidTest.apk | head -1)"
adb shell am instrument -w $APP.test/androidx.test.runner.AndroidJUnitRunner | tee capturas/pruebas_widgets.txt
adb pull /sdcard/Android/data/$APP/files/previas capturas/previas
adb uninstall $APP.test; adb uninstall $APP

echo "== Recorrido con el APK final =="
mkdir -p app/build && cp salida/orbita-ejemplo.json app/build/
adb install "$(ls salida/*release.apk | head -1)"
adb logcat -c; adb logcat -b crash -c
adb logcat -v time > capturas/logcat.txt 2>&1 &
(while sleep 4; do echo "HOST $(date +%T) $(free -m | sed -n 2p) $(ps -eo rss,pcpu,comm --sort=-rss | sed -n 2p)"; done > capturas/host.txt) &
python3 pruebas/emulador.py capturas "$PASOS" 2>&1 | tee capturas/recorrido.txt
R=${PIPESTATUS[0]}
adb logcat -d -b crash > capturas/caidas.txt
grep -q "^OK (" capturas/pruebas_widgets.txt || R=1
kill $(jobs -p) 2>/dev/null; exit $R
