# Restore this Mi TV 4A Pro (MiTV-AXSO0, dangal) to its stock setup.
#
# Usage: .\restore_tv.ps1 -TvHost <tv ip>
#        $env:TV_HOST = '<tv ip>'; .\restore_tv.ps1
#        or put the address (one line) in tv-host.txt, which is gitignored.
#
# Undoes the 44 packages this fork disables, turns off the key helper (otherwise HomeKeyService
# would keep sending Home back to this launcher), and gives Home to the stock launcher again.
# The new launcher stays installed but is no longer Home, so it can be restored later.
param(
    [string]$TvHost = $env:TV_HOST
)

$hostFile = Join-Path $PSScriptRoot 'tv-host.txt'
if (-not $TvHost -and (Test-Path $hostFile)) {
    $TvHost = (Get-Content -LiteralPath $hostFile -TotalCount 1).Trim()
}
if (-not $TvHost) {
    throw 'pass -TvHost <tv ip>, set $env:TV_HOST, or put the address in tv-host.txt'
}

$serial = "$TvHost`:5555"
Write-Host "Connecting to TV at $serial..."
adb connect $serial

function Shell([string]$Command) {
    adb -s $serial shell $Command
}

# 1. Key helper off first: while it filters keys, a Home press would still open this launcher.
Write-Host 'Turning off the launcher key helper...'
Shell 'settings delete secure enabled_accessibility_services'
Shell 'settings put secure accessibility_enabled 0'

# 2. Every package this fork disabled (pm list packages -d on the TV, 44 in total).
#    Kept in the same order as FORK_CONFIGURATION.md.
$packages = @(
    # Stock launchers / setup
    'com.google.android.tvlauncher'
    'com.xiaomi.android.tvsetup.partnercustomizer'
    'com.google.android.tungsten.setupwraith'
    'com.google.android.onetimeinitializer'
    'com.google.android.partnersetup'
    # Xiaomi / PatchWall bloat and telemetry
    'com.miui.tv.analytics'
    'com.xiaomi.statistic'
    'com.google.android.feedback'
    'com.google.android.tv.bugreportsender'
    'com.mitv.tvhome.atv'
    'com.mitv.tvhome.mitvplus'
    'com.xm.webcontent'
    'com.xiaomi.floatingframe'
    'com.google.android.tvrecommendations'
    'com.google.android.leanbacklauncher.recommendations'
    'android.autoinstalls.config.xioami.dangal'
    'com.xiaomi.mitv.tvmanager'
    'com.xiaomi.mitv.handbook'
    'com.xiaomi.mitv.updateservice'
    'com.xiaomo.tv.milegal'
    'com.mitv.milinkservice'
    'com.xiaomi.mitv.smartshare'
    'com.xiaomi.wfdsinkhelperservice'
    # Preloaded / unused apps
    'com.xiaomi.mimusic2'
    'com.xiaomi.mitv.mediaexplorer'
    'com.mitv.videoplayer'
    'com.mitv.gallery'
    'com.android.gallery3d'
    'com.mitv.tvlock'
    'com.mitv.dream'
    'com.google.android.videos'
    'com.google.android.youtube.tv'
    'com.google.android.youtube.tvmusic'
    'com.google.android.play.games'
    'com.amazon.amazonvideo.livingroom'
    'com.netflix.ninja'
    'in.startv.hotstar'
    'com.sonyliv'
    'com.novel.supertv.indiatv'
    'com.android.camera2'
    'com.android.smspush'
    'com.android.printspooler'
    'com.google.android.marvin.talkback'
    'sk.mimac.slideshow'
)

Write-Host "Re-enabling $($packages.Count) packages..."
foreach ($pkg in $packages) {
    Write-Host "  $pkg"
    Shell "pm enable --user 0 $pkg"
}

# 3. Back to the stock launcher.
Write-Host 'Restoring the stock launcher as Home...'
Shell 'pm enable --user 0 com.google.android.tvlauncher'
Shell 'cmd package set-home-activity --user 0 com.google.android.tvlauncher/.MainActivity'

# 4. Globals this fork changed.
Shell 'settings put global set_auto_play 1'
Shell 'settings put global private_dns_mode opportunistic'
Shell 'settings delete global private_dns_specifier'

Write-Host 'Restore complete. Reboot the TV once to be sure the stock Home and remote buttons are back.'
