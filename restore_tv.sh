# Restore this Mi TV 4A Pro (MiTV-AXSO0, dangal) to its stock setup.
#
# Usage: sh restore_tv.sh [tv ip]      (or TV_HOST=<tv ip> sh restore_tv.sh)
#        Put the address (one line) in tv-host.txt, which is gitignored, to use it by default.
#
# Undoes the 44 packages this fork disables, turns off the key helper (otherwise HomeKeyService
# would keep sending Home back to this launcher), and gives Home to the stock launcher again.
# The new launcher stays installed but is no longer Home, so it can be restored later.
set -eu

host_file="$(dirname "$0")/tv-host.txt"
TV_HOST="${1:-${TV_HOST:-$( [ -f "$host_file" ] && head -n 1 "$host_file" | tr -d '[:space:]' )}}"
if [ -z "${TV_HOST:-}" ]; then
    echo 'pass <tv ip>, set TV_HOST, or put the address in tv-host.txt' >&2
    exit 1
fi
SERIAL="$TV_HOST:5555"

echo "Connecting to TV at $SERIAL..."
adb connect "$SERIAL" >/dev/null

shell() { adb -s "$SERIAL" shell "$@"; }

# 1. Key helper off first: while it filters keys, a Home press would still open this launcher.
echo 'Turning off the launcher key helper...'
shell settings delete secure enabled_accessibility_services >/dev/null
shell settings put secure accessibility_enabled 0 >/dev/null

# 2. Every package this fork disabled (pm list packages -d on the TV, 44 in total).
packages='
com.google.android.tvlauncher
com.xiaomi.android.tvsetup.partnercustomizer
com.google.android.tungsten.setupwraith
com.google.android.onetimeinitializer
com.google.android.partnersetup
com.miui.tv.analytics
com.xiaomi.statistic
com.google.android.feedback
com.google.android.tv.bugreportsender
com.mitv.tvhome.atv
com.mitv.tvhome.mitvplus
com.xm.webcontent
com.xiaomi.floatingframe
com.google.android.tvrecommendations
com.google.android.leanbacklauncher.recommendations
android.autoinstalls.config.xioami.dangal
com.xiaomi.mitv.tvmanager
com.xiaomi.mitv.handbook
com.xiaomi.mitv.updateservice
com.xiaomo.tv.milegal
com.mitv.milinkservice
com.xiaomi.mitv.smartshare
com.xiaomi.wfdsinkhelperservice
com.xiaomi.mimusic2
com.xiaomi.mitv.mediaexplorer
com.mitv.videoplayer
com.mitv.gallery
com.android.gallery3d
com.mitv.tvlock
com.mitv.dream
com.google.android.videos
com.google.android.youtube.tv
com.google.android.youtube.tvmusic
com.google.android.play.games
com.amazon.amazonvideo.livingroom
com.netflix.ninja
in.startv.hotstar
com.sonyliv
com.novel.supertv.indiatv
com.android.camera2
com.android.smspush
com.android.printspooler
com.google.android.marvin.talkback
sk.mimac.slideshow
'

echo "$packages" | while read -r pkg; do
    [ -z "$pkg" ] && continue
    echo "  $pkg"
    shell pm enable --user 0 "$pkg" >/dev/null
done

# 3. Back to the stock launcher.
echo 'Restoring the stock launcher as Home...'
shell pm enable --user 0 com.google.android.tvlauncher >/dev/null
shell cmd package set-home-activity --user 0 com.google.android.tvlauncher/.MainActivity >/dev/null

# 4. Globals this fork changed.
shell settings put global set_auto_play 1 >/dev/null
shell settings put global private_dns_mode opportunistic >/dev/null
shell settings delete global private_dns_specifier >/dev/null

echo 'Restore complete. Reboot the TV once to be sure the stock Home and remote buttons are back.'
