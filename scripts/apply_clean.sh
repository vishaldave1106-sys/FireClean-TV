#!/usr/bin/env bash
TV_IP="${1:-192.168.31.41}"
adb connect "$TV_IP:5555"
adb -s "$TV_IP:5555" shell pm grant com.vishal.fireclean android.permission.CHANGE_COMPONENT_ENABLED_STATE 2>/dev/null || true
for pkg in com.amazon.device.sale.service com.amazon.advertisingidsettings com.amazon.hedwig com.amazon.aria com.amazon.recess com.amazon.ags.app com.amazon.bueller.photos com.amazon.imdb.tv.android.app; do
  adb -s "$TV_IP:5555" shell pm disable-user --user 0 "$pkg" 2>/dev/null || true
done
echo "Safe Fire TV debloat applied! Inputs, Appstore & Stock Launcher core remain active."
