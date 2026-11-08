# Restore script for Xiaomi Mi TV 4A (MiTV-AXSO0)
param(
    [string]$TvHost = $(if ($env:TV_HOST) { $env:TV_HOST } else { "192.168.10.240" })
)

$repo = $PSScriptRoot
$env:TV_HOST = $TvHost
Write-Host "Connecting to TV at $TvHost..."
adb connect $TvHost:5555

Write-Host "Re-enabling all debloated packages..."
$packages = @(
    "com.google.android.tvlauncher",
    "com.miui.tv.analytics",
    "com.xiaomi.statistic",
    "com.google.android.feedback",
    "com.google.android.tv.bugreportsender",
    "com.mitv.tvhome.atv",
    "com.xm.webcontent",
    "com.xiaomi.floatingframe",
    "com.google.android.tvrecommendations",
    "com.google.android.leanbacklauncher.recommendations",
    "android.autoinstalls.config.xioami.dangal",
    "com.mitv.tvhome.mitvplus",
    "com.xiaomi.mitv.tvmanager",
    "com.xiaomi.mitv.handbook",
    "com.xiaomi.mitv.updateservice",
    "com.xiaomo.tv.milegal",
    "com.mitv.milinkservice",
    "com.xiaomi.mitv.smartshare",
    "com.xiaomi.wfdsinkhelperservice",
    "com.xiaomi.mimusic2",
    "com.google.android.play.games",
    "com.google.android.videos",
    "com.mitv.gallery",
    "com.novel.supertv.indiatv",
    "in.startv.hotstar",
    "com.sonyliv"
)

foreach ($pkg in $packages) {
    Write-Host "Enabling $pkg..."
    adb -s $TvHost:5555 shell pm enable --user 0 $pkg
}

Write-Host "Restoring stock launcher as default home..."
adb -s $TvHost:5555 shell cmd package set-home-activity --user 0 com.google.android.tvlauncher/.MainActivity

Write-Host "Restoring global settings..."
adb -s $TvHost:5555 shell settings put global set_auto_play 1
adb -s $TvHost:5555 shell settings put global private_dns_mode opportunistic

Write-Host "Restore complete."
