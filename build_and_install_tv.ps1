# Rebuild and install the launcher on the Mi TV 4A Pro (MiTV-AXSO0, dangal).
#
# Usage: .\build_and_install_tv.ps1 -TvHost <tv ip>
#        $env:TV_HOST = '<tv ip>'; .\build_and_install_tv.ps1
#        or put the address (one line) in tv-host.txt, which is gitignored.
#
# HomeKeyService starts LogKeyReader, which maps the configured app/settings buttons from WindowManager logs
# without filtering keys. That leaves physical volume keys on Android's native path, including held repeat.
# Do not enable InputKeyService here: its filter suppresses native volume repeat on this Mi TV 4A Pro.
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
$env:TV_HOST = $TvHost

# build-and-install.ps1 finds a JDK itself (JAVA_HOME, then Android Studio's jbr), and keeps an
# ANDROID_HOME that is already set; do not pin machine-specific paths here.
powershell -ExecutionPolicy Bypass -File launcher\build-and-install.ps1 `
    -TvHost $TvHost -HomeKeyService -RestoreKeyServices
if ($LASTEXITCODE -ne 0) { throw 'launcher install failed' }

# Apply the fork theme's per-TV settings too: key_filter=false keeps Android's native held-volume repeat.
powershell -ExecutionPolicy Bypass -File tools\theme.ps1 -TvHost $TvHost themes\cinematic
if ($LASTEXITCODE -ne 0) { throw 'launcher installed, but the cinematic theme could not be applied' }

# Older runs enabled InputKeyService, whose key filter breaks native held-volume repeat on this TV.
# Remove only that component; keep HomeKeyService and any accessibility services owned by other apps.
$py = Join-Path $PSScriptRoot 'tools\venv\Scripts\python.exe'
$currentOutput = & $py tools\tv.py 'settings get secure enabled_accessibility_services'
if ($LASTEXITCODE -ne 0) { throw 'launcher installed, but could not read the accessibility-service list' }
$current = @($currentOutput | Where-Object { $_ -match '^[A-Za-z0-9_.]+/[A-Za-z0-9_.$]+(?::[A-Za-z0-9_.]+/[A-Za-z0-9_.$]+)*$' } | Select-Object -Last 1)
if ($current.Count -eq 0) { throw 'launcher installed, but could not parse the accessibility-service list' }
$services = @($current[0].Split(':') | Where-Object { $_ -notmatch '^com\.gathin\.tvhome/(?:com\.gathin\.tvhome\.)?InputKeyService$' })
$remaining = $services -join ':'
$out = & $py tools\tv.py "settings put secure enabled_accessibility_services $remaining"
if ($LASTEXITCODE -ne 0) { throw 'launcher installed, but could not remove the old InputKeyService binding' }
$verify = & $py tools\tv.py 'settings get secure enabled_accessibility_services'
if ($LASTEXITCODE -ne 0 -or (($verify -join "`n") -match 'com\.gathin\.tvhome/(?:com\.gathin\.tvhome\.)?InputKeyService')) {
    throw 'launcher installed, but InputKeyService is still bound; held volume may still be affected'
}
Write-Host 'Old InputKeyService binding removed; other accessibility services preserved.'
