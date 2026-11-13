# Rebuild and install the launcher to Xiaomi Mi TV 4A
param(
    [string]$TvHost = $(if ($env:TV_HOST) { $env:TV_HOST } else { "192.168.10.209" })
)

$env:JAVA_HOME = "C:\Program Files\Eclipse Adoptium\jdk-17.0.21.9-hotspot"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
$env:TV_HOST = $TvHost

powershell -ExecutionPolicy Bypass -File launcher\build-and-install.ps1 -TvHost $TvHost
