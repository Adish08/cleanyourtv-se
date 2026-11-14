# Rebuild and install the launcher on the Mi TV 4A Pro (MiTV-AXSO0, dangal).
#
# Usage: .\build_and_install_tv.ps1 -TvHost <tv ip>
#        $env:TV_HOST = '<tv ip>'; .\build_and_install_tv.ps1
#        or put the address (one line) in tv-host.txt, which is gitignored.
#
# InputKeyService is the helper that can filter keys, and app_keys only work through a helper that
# filters: home_key_service.xml does not request FLAG_REQUEST_FILTER_KEY_EVENTS (on purpose, HomeKeyService
# is for remotes whose Home button sends KEYCODE_ALL_APPS), so enabling only HomeKeyService leaves every
# app_keys entry dead -- the buttons then do nothing. This remote sends KEYCODE_HOMEPAGE for Home, which
# Android answers on its own, so -InputKeyService is the one this set needs.
# -RestoreKeyServices keeps WRITE_SECURE_SETTINGS, which puts the helper back after the install's force
# stop (and after any force stop of the launcher).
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

# build-and-install.ps1 finds a JDK itself (JAVA_HOME, then Android Studio's jbr), and keeps an
# ANDROID_HOME that is already set; do not pin machine-specific paths here.
powershell -ExecutionPolicy Bypass -File launcher\build-and-install.ps1 `
    -TvHost $TvHost -InputKeyService -RestoreKeyServices
