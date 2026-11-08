#!/bin/sh
# Restore script for Xiaomi Mi TV 4A (MiTV-AXSO0)
TV_HOST="${1:-${TV_HOST:-192.168.10.240}}"

echo "Connecting to TV at $TV_HOST..."
adb connect "$TV_HOST:5555"

echo "Re-enabling all debloated packages..."
for pkg in \
    com.google.android.tvlauncher \
    com.miui.tv.analytics \
    com.xiaomi.statistic \
    com.google.android.feedback \
    com.google.android.tv.bugreportsender \
    com.mitv.tvhome.atv \
    com.xm.webcontent \
    com.xiaomi.floatingframe \
    com.google.android.tvrecommendations \
    com.google.android.leanbacklauncher.recommendations \
    android.autoinstalls.config.xioami.dangal \
    com.mitv.tvhome.mitvplus \
    com.xiaomi.mitv.tvmanager \
    com.xiaomi.mitv.handbook \
    com.xiaomi.mitv.updateservice \
    com.xiaomo.tv.milegal \
    com.mitv.milinkservice \
    com.xiaomi.mitv.smartshare \
    com.xiaomi.wfdsinkhelperservice \
    com.xiaomi.mimusic2 \
    com.google.android.play.games \
    com.google.android.videos \
    com.mitv.gallery \
    com.novel.supertv.indiatv \
    in.startv.hotstar \
    com.sonyliv; do
    echo "Enabling $pkg..."
    adb -s "$TV_HOST:5555" shell pm enable --user 0 "$pkg"
done

echo "Restoring stock launcher as default home..."
adb -s "$TV_HOST:5555" shell cmd package set-home-activity --user 0 com.google.android.tvlauncher/.MainActivity

echo "Restoring global settings..."
adb -s "$TV_HOST:5555" shell settings put global set_auto_play 1
adb -s "$TV_HOST:5555" shell settings put global private_dns_mode opportunistic

echo "Restore complete."
