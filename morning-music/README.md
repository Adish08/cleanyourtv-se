# Morning Music

Lightweight Android TV boot helper (`com.local.morningmusic`) for the Xiaomi Mi TV 4A Pro (`MiTV-AXSO0` / `dangal`). On cold boot, it waits for validated Wi-Fi and a valid clock, launches one single-video YouTube link per day in SmartTube (`org.smarttube.stable`), and hands over to Live TV (`com.android.tv`) once audio starts while SmartTube keeps playing in the background.

## How It Works

1. `BootReceiver` triggers `StartActivity` on `BOOT_COMPLETED` (with the launcher's **Open on start** setting as a first-Home fallback; `Settings.Global.BOOT_COUNT` prevents duplicate runs in the same boot).
2. `Playlist` reads `/sdcard/Android/data/com.local.morningmusic/files/playlist.txt` (copying `res/raw/playlist.txt` on first run) and picks one video per calendar day using a deterministic daily rotation.
3. `Launcher` sets `STREAM_MUSIC` volume to the configured level and opens the video in SmartTube (`ACTION_VIEW`).
4. `WatchReceiver` schedules a 60-second one-shot check and retries the next link up to `retries` times if audio has not started.
5. Once `AudioManager.isMusicActive()` is true (or on timeout/failure), it opens `com.android.tv` and finishes.
6. Events are logged to `/sdcard/Android/data/com.local.morningmusic/files/morning.log` and pruned to the last 7 days.

## Playlist Format

Edit [`playlist.txt`](playlist.txt) using single-video URLs (`https://www.youtube.com/watch?v=...`; playlist/`list=` URLs are rejected):

```text
# window=00:00-00:00
# volume=12
# retries=3
# auto_live_tv=1
# auto_live_tv_wait=45
# auto_live_tv_delay=3

https://www.youtube.com/watch?v=VIDEO_ID
```

`window=00:00-00:00` runs on every boot all day; an omitted `window=` defaults to `05:00-11:00`.

## Build and Install

Requires JDK 17 and Android SDK platform 34 / build-tools 34.0.0.

```powershell
cd morning-music
.\gradlew.bat --no-daemon assembleRelease
```

Install and initialize over ADB (enable Network/ADB debugging on the TV first, then close it afterwards with `tools\adb-closed.py <tv ip>`):

```powershell
adb connect <tv ip>:5555
adb install -r morning-music\app\build\outputs\apk\release\app-release.apk
adb shell mkdir -p /sdcard/Android/data/com.local.morningmusic/files
adb push morning-music\playlist.txt /sdcard/Android/data/com.local.morningmusic/files/playlist.txt
adb shell am start -n com.local.morningmusic/.StartActivity --ez force true
```

> [!NOTE]
> Launching `StartActivity` once after install clears Android's stopped state so `BOOT_COMPLETED` fires on subsequent cold boots.

## Undo

1. In **Launcher settings → Open on start**, select **Off**.
2. Uninstall only the helper app: `adb uninstall com.local.morningmusic`.
3. Optionally set `"boot_to_live_tv": true` in [`themes/cinematic/config.json`](../themes/cinematic/config.json) and push it with `tools\theme.ps1`.
