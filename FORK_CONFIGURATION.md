# Xiaomi Mi TV 4A Pro (MiTV-AXSO0 / dangal) — Fork Configuration

This repository is a customized fork of [CleanYourTV](https://github.com/Gathin23/cleanyourtv) for the
**Xiaomi Mi TV 4A Pro** (`MiTV-AXSO0`, board codename `dangal`, Android TV 9 / SDK 28, 1 GB RAM).

It keeps the stock debloat + launcher approach, adds this set's remote buttons, theme and add-ons, and
documents the exact state so it can be rebuilt or undone. Everything is **disabled**, never uninstalled.

---

## 1. Summary of Differences from Upstream CleanYourTV

| Category | Upstream CleanYourTV (`main`) | This Fork (`Mi TV 4A Pro`) |
| :--- | :--- | :--- |
| **Target Device** | Generic multi-brand reference | Tuned for Xiaomi Mi TV 4A Pro (`dangal`, Android 9, 1 GB) |
| **Remote Keybindings** | Empty `app_keys` by default | Mi, Circle/Home, Netflix, Prime and Menu mapped |
| **"Mi" Button** | Did nothing once PatchWall was disabled | **Live TV** (`com.android.tv`) |
| **"Circle" Button** | Stock Android TV home | CleanYourTV Home (`com.gathin.tvhome`) |
| **"Netflix" Button** | Stock Netflix (disabled here) | **SmartTube** (`org.smarttube.stable`) |
| **"Prime Video" Button** | Stock Prime Video (disabled here) | **OpenTV** (`app.opentv`) |
| **"Menu" Button** | Stock menu / notifications | Tile menu on Home (Quick Settings needs a small code change; see section 2) |
| **Volume hold** | Android native repeat | `HomeKeyService` plus `LogKeyReader`; no key-filter service, preserving the TV's native held-volume behavior |
| **Key helper** | Optional per set | `HomeKeyService` starts `LogKeyReader` for custom keycode mappings without filtering physical keys |
| **Theme & Dock** | Default minimal theme (4 columns, solid band) | **Cinematic** (5 columns, glass dock, 5 apps, glow off) |
| **Dock Apps** | Generic preloads | SmartTube, OpenTV, Live TV, Sources, Xplore |
| **Boot Behavior** | Standard boot | `BOOT_COMPLETED` opens **Morning Music**: daily instrumental in SmartTube, then Live TV (`com.android.tv`) with music in background; Open on start is a first-Home fallback |
| **Add-ons Installed** | None by default | `Sources` (`io.github.maxhayim.sources`), `Capacity Stats` (`com.lionlev.tv.capacity`) |
| **Ad-blocking** | Control D Free DNS **Ads & Tracking** (`p2.freedns.controld.com`) via Android Private DNS | Same; restore leaves Private DNS unchanged |
| **PatchWall Autoplay** | `set_auto_play = 1` | `set_auto_play = 0` |
| **Debloat State** | Example text files | TV reports **45** disabled packages; the checked-in restore profile includes the additional Assistant package seen disabled on this set |
| **Display cost** | Basic motion | Advanced effects, glow, wallpaper rotation and 32-bit wallpaper decode are **off** for 1 GB |

---

## 2. Hardware Remote Keybindings (`app_keys`)

Read from the TV's Bluetooth keylayout (`/vendor/usr/keylayout/Vendor_2717_Product_32b9.kl`) and the
disabled app's global-key routing. Configured in both
[`themes/cinematic/config.json`](themes/cinematic/config.json) (live, pushed with `tools/theme.ps1`) and
[`launcher/app/src/main/res/values/config.xml`](launcher/app/src/main/res/values/config.xml) (baked into a
fresh install).

```json
"app_keys": [
  "3:home",
  "189:com.android.tv",
  "190:org.smarttube.stable",
  "191:app.opentv/app.opentv.MainActivity",
  "scan:150:com.android.tv",
  "scan:580:com.android.tv",
  "scan:416:org.smarttube.stable",
  "scan:393:org.smarttube.stable",
  "scan:207:app.opentv/app.opentv.MainActivity",
  "scan:399:app.opentv/app.opentv.MainActivity"
]
```

| Button | Keycode / scancode | Opens |
| :--- | :--- | :--- |
| **Circle (Home)** | `KEYCODE_HOMEPAGE` (172) — Android answers it, nothing else needed | CleanYourTV Home (`com.gathin.tvhome`) |
| **Mi (PatchWall)** | `KEYCODE_BUTTON_2` (189), `scan:150/580` | Live TV (`com.android.tv`), which reopens its last input |
| **Netflix** | `KEYCODE_BUTTON_3` (190), `scan:416/393` | SmartTube (`org.smarttube.stable`) |
| **Prime Video** | `KEYCODE_BUTTON_4` (191), `scan:207/399` | OpenTV (`app.opentv`) |
| **Menu** | `KEYCODE_MENU` (82) | Tile menu on Home (see the caveat below) |
| **Back / D-pad / OK / Volume** | framework keys | untouched, except held Volume |

The app targets were verified on the set: `ActivityManager: START ... from uid 10076` (the launcher) shows
`com.android.tv/.TvActivity`, `org.smarttube.stable/...SplashActivity` and `app.opentv/.MainActivity`. The
keycode mappings still need a physical-remote check after switching back to `LogKeyReader`.

### Why a helper is needed, and which one

The stock firmware routes the Mi/Netflix/Prime buttons as **global keys** to
`com.xiaomi.android.tvsetup.partnercustomizer`, whose `GlobalKeyReceiver` hard-codes
`com.mitv.tvhome.atv` (PatchWall), `com.netflix.ninja`, `com.amazon.amazonvideo.livingroom` and
`in.startv.hotstar`. That package is disabled here, so it cannot be used to reach SmartTube or OpenTV.

`InputKeyService` can receive key events because its metadata (`res/xml/input_key_service.xml`) requests
`flagRequestFilterKeyEvents` and `canRequestFilterKeyEvents`, but enabling that filter on this TV also disrupts
native held-volume repeat.

`HomeKeyService` does not request key filtering (`capabilities=0`), so its `onKeyEvent` is not called for ordinary
remote keys. Instead, it starts `LogKeyReader`, which watches WindowManager's keycode log and launches configured
keycode mappings. This is the selected compromise for this Android 9 set: custom app buttons without changing the
volume keys' native route. The reader does not handle scancode-only entries.

- **Working volume configuration:** `key_filter` is `false` and `consume_volume_keys` is `false`; only `HomeKeyService` is enabled. On this Android 9 set, any accessibility key-filter service suppressed native held-volume repeat, and simulating volume through `VolumeKeys` was not reliable. Keep the volume keys on Android's native path.
- `HomeKeyService` starts `LogKeyReader`, which reads WindowManager's key-down log without requesting key filtering. It restores the custom keycode/settings handling while preserving native volume repeat. `InputKeyService` must stay disabled on this set: it requests filtering and breaks held volume. The log reader's mappings are keycode based; it does not interpret scancode-only entries.
- `consume_volume_keys` remains available for other firmware where a filtered tap is doubled, but is off for this Mi TV 4A Pro. Do not opt this set into the custom repeat path without a successful physical-remote test.

**Caveat — `settings_key_panel`.** The Menu → Quick Settings panel is applied by `HomeKeyService`, which
receives no keys, so on this set Menu only opens the per-tile menu while Home is in front. Making it open
Quick Settings from any app means adding the same `isSettingsKey` branch to `InputKeyService`, at the cost
of the per-tile menu (an input filter consumes the key before the launcher sees it).

### First-time / after reinstalling the launcher

```powershell
.\build_and_install_tv.ps1 -TvHost <tv ip>     # or put the address in tv-host.txt
```

The wrapper runs `launcher\build-and-install.ps1` with `-HomeKeyService -RestoreKeyServices`, so the log reader
runs without filtering and the helper is restored after a force stop. An install **without**
`-RestoreKeyServices` revokes the secure-settings grant. To enable it by hand:

```text
settings put secure enabled_accessibility_services com.gathin.tvhome/.HomeKeyService
settings put secure accessibility_enabled 1
pm grant com.gathin.tvhome android.permission.WRITE_SECURE_SETTINGS
```

A key injected over ADB **never** reaches the helper. Check the buttons with the real remote; the app in
front is `dumpsys activity activities | grep mResumedActivity`. If a button still does nothing, the
firmware may be consuming it before accessibility; `dumpsys window policy | grep -i 'global key'` shows
where it is routed, and `logcat -v time -s WindowManager:D` shows the keycode while the button is pressed.

---

## 3. Launcher & Theme Configuration

File: [`themes/cinematic/config.json`](themes/cinematic/config.json). Push it with:

```powershell
powershell -ExecutionPolicy Bypass -File tools\theme.ps1 -TvHost <tv ip> themes\cinematic
```

```json
{
  "dock_apps": [
    "org.smarttube.stable",
    "app.opentv",
    "com.android.tv",
    "io.github.maxhayim.sources",
    "com.lonelycatgames.Xplore"
  ],
  "columns": 5,
  "fill_dock": false,
  "app_library": false,
  "tile_menu": true,
  "background_color": "#090C14",
  "wallpaper": true,
  "wallpaper_rotation_minutes": 0,
  "wallpaper_order": "sequential",
  "wallpaper_dim": 0,
  "wallpaper_captions": false,
  "wallpaper_true_color": false,
  "home_idle_clock_minutes": 10,
  "cinematic_home": false,
  "dock_title": false,
  "dock_glass": true,
  "dock_opacity": 65,
  "icon_only_buttons": true,
  "ambient_glow": false,
  "app_glow": false,
  "glow_style": "radial",
  "focus_overshoot": false,
  "advanced_effects": false,
  "settings_key_panel": true,
  "settings_key_keycodes": [82, 83],
  "key_filter": false,
  "consume_volume_keys": false,
  "power_long_press_menu": true,
  "boot_to_live_tv": false,
  "open_on_start_choice": true,
  "app_keys": ["…see section 2…"],
  "live_tv_package": "com.android.tv"
}
```

### Deliberately cheap settings (1 GB set)

| Key | Value | Why |
| :--- | :--- | :--- |
| `advanced_effects` | `false` | Extra motion passes; the basic animation is enough |
| `wallpaper_true_color` | `false` | RGB_565 instead of 32-bit: ~4 MB instead of ~8 MB per bitmap |
| `wallpaper_rotation_minutes` | `0` | The theme ships one wallpaper; no periodic decode |
| `ambient_glow` / `app_glow` | `false` | No full-screen repaint per focus move |
| `focus_overshoot` | `false` | Fewer animation frames |
| `glow_style` | `"radial"` | `"off"` is not a valid value; the launcher silently falls back to radial |
| `home_idle_clock_minutes` | `10` | The clock screensaver is another activity; 2 minutes was too eager |
| `cinematic_home` | `false` | The shelf costs banner work per focus move |

Live TV, HDMI and SmartTube/OpenTV are not made heavier by the launcher. Measured on this set:
`MemTotal ≈ 990 MB`; SmartTube ~141 MB, OpenTV ~69 MB, Google Assistant (`katniss`) ~125 MB. The launcher
itself is ~12 MB PSS. If Assistant is not used, disabling `com.google.android.katniss` is the single
biggest remaining saving; ask before doing it, because it is a family feature.

---

## 4. Installed Add-ons & Streaming Apps

1. **Sources Switcher** (`io.github.maxhayim.sources`): HDMI 1/2/3 and AV in the dock.
2. **Capacity Stats** (`com.lionlev.tv.capacity`): RAM/storage dashboard; not on Home, started on demand.
3. **SmartTube** (`org.smarttube.stable`): ad-free YouTube, docked and on the Netflix button.
4. **OpenTV** (`app.opentv`): live TV / playlists, docked and on the Prime button.
5. **TizenTube Cobalt** (`io.gh.reisxd.tizentube.cobalt`): still installed and labelled "YouTube"
   (`app_labels`/`app_banners`); not docked. Remove the two config entries if it is uninstalled.
6. **X-plore** (`com.lonelycatgames.Xplore`): file manager, docked.
7. **Cafe & Lounge IPTV playlist** (`cafe_lounge.m3u`): curated instrumental / lounge streams for OpenTV,
   uploaded from `work/` with `tools/upload_playlist.py`.
8. **Morning Music** (`com.local.morningmusic`): small sideloaded helper built from the gitignored
   `work/morning-music/`; not part of `launcher/`. It starts on `BOOT_COMPLETED`, runs once per cold
   boot, and is also picked in **Launcher settings → Open on start** as a first-Home fallback.

Kodi, Prism and the "Open on wake" add-on are **not** installed on this set.
`boot_to_live_tv` is off; the helper does the Live TV handover itself instead.

### Morning Music helper

`com.android.tv` is both the DVR app on the Mi button and the target of the helper's Live TV handover.
The helper has `ACCESS_NETWORK_STATE` and `RECEIVE_BOOT_COMPLETED`; SmartTube does the streaming.

Routine on every boot (deployed playlist uses `window=00:00-00:00`, all day; an omitted `window=`
defaults to 05:00–11:00):

1. `BOOT_COMPLETED` launches **Morning Music** directly (this TV boots straight into Live TV, not Home);
   Open on start is a first-Home fallback, and a second normal start in the same boot just finishes.
2. Waits for validated Wi-Fi and a sane clock; if either fails, opens `com.android.tv` instead.
3. Picks today's single long video from
   `/sdcard/Android/data/com.local.morningmusic/files/playlist.txt`, sets music volume to 12, and opens
   the URL in SmartTube with `ACTION_VIEW`.
4. With `auto_live_tv=1`, waits for `AudioManager.isMusicActive()` (up to 45 s), waits 3 s, then opens
   `com.android.tv`; SmartTube keeps playing in the background. With `auto_live_tv=0`, the owner presses
   the Mi button instead.
5. A one-shot 60 s watchdog checks audio and retries the next playlist link up to `retries` times if the
   video never started; after the last failure it opens `com.android.tv`.
6. Everything is logged to `files/morning.log`, keeping entries from the last 7 days.

This TV boots straight into Live TV (`com.android.tv`), so the `BOOT_COMPLETED` receiver starts the
routine by itself; the launcher's Open on start picker stays as a first-Home fallback, and the helper
ignores a second normal start in the same boot.

Playlist header options: `window=00:00-00:00` (equal start and end mean all day),
`volume=12`, `retries=3`, `auto_live_tv=1`,
`auto_live_tv_wait=45`, `auto_live_tv_delay=3`. One `https://www.youtube.com/watch?v=ID` per line;
playlist/Mix links and lines with `list=` are rejected.

Undo: Launcher settings → Open on start → **Off**, `adb uninstall com.local.morningmusic` (only the
helper we installed; this removes the boot receiver), then restore the theme's `boot_to_live_tv: true`.

---

## 5. Debloat Profile (45 Packages Currently Disabled)

A live `pm list packages -d --user 0` check reported 45 disabled packages on this TV. The local applied
lists in `work/` account for 39 unique entries; the restore scripts also cover the stock launcher and
preloads, while `com.google.android.katniss` was disabled on the TV but was not present in the saved applied
lists. Its original state is not recoverable from the current checkout. All changes here use
`pm disable-user --user 0`; nothing was uninstalled and no core Android package was touched. The restore
scripts re-enable their documented set and preserve other accessibility services.

```text
# Stock launchers / setup
com.google.android.tvlauncher
com.xiaomi.android.tvsetup.partnercustomizer
com.google.android.tungsten.setupwraith
com.google.android.onetimeinitializer
com.google.android.partnersetup

# Xiaomi / PatchWall bloat and telemetry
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

# Preloaded / unused apps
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
```

Notes:

- `com.google.android.tvlauncher` is disabled only after CleanYourTV is installed and confirmed as Home.
- `com.xiaomi.android.tvsetup.partnercustomizer` also holds the stock global-key receiver; with it off the
  remote's Mi/Netflix/Prime keycodes are mapped by `LogKeyReader` (section 2); scancode-only mappings require separate physical verification.
- On Google TV firmware, check `dumpsys wifi | grep -o 'cname=[^ ]*'` **before** disabling
  `setupwraith`: if it owns the saved Wi-Fi network, disabling it drops the TV off Wi-Fi and ADB. This set
  is Android TV 9 and stayed online.
- The firmware updater (`com.xiaomi.mitv.updateservice`) is disabled; re-enable it before checking for an
  update.

---

## 6. How to Rebuild, Update or Restore

### Prerequisites
- Windows with **Python 3.11+** and **JDK 17** (`JAVA_HOME` set, or Android Studio's bundled `jbr`).
- Android SDK with platform 34 / build-tools 34.0.0, and `adb` on `PATH` (or `tools/venv`).
- TV on the same network with ADB debugging on (`<tv ip>:5555`).

### Address
Play this fork without committing the TV's address:

```powershell
$env:TV_HOST = '<tv ip>'          # per session
# or write the address to tv-host.txt (gitignored) once, and every script picks it up
```

### Rebuild and install the launcher
```powershell
.\build_and_install_tv.ps1                     # uses $env:TV_HOST or tv-host.txt
.\build_and_install_tv.ps1 -TvHost <tv ip>     # explicit
```
This builds `com.gathin.tvhome`, installs it, confirms it owns Home, enables `HomeKeyService` (which starts
`LogKeyReader` without filtering keys), pushes the Cinematic theme and removes any old `InputKeyService` binding.
That keeps volume on Android's native path. It never disables the stock launcher until the new Home is verified.

### Push the theme / keybindings
```powershell
powershell -ExecutionPolicy Bypass -File tools\theme.ps1 -TvHost <tv ip> themes\cinematic
```

### Complete undo
```powershell
.\restore_tv.ps1            # or: sh restore_tv.sh
```
Re-enables the 45 packages in the restore script, removes this launcher's `HomeKeyService` entry
from the accessibility-service list, gives Home back to `com.google.android.tvlauncher`, and sets
`set_auto_play = 1`. Private DNS is left unchanged. The script cannot recover the original state of
`com.google.android.katniss`, which was disabled but absent from the saved applied lists. Reboot once and
confirm the Home handoff.

### If a firmware update undoes the cleanup
Use the upstream drift checker with a list, then `--fix`, or re-apply the lists in `work/` and run
`.\build_and_install_tv.ps1` again.

---

## 7. Security: Closing the ADB Port

1. On the TV: **Settings → Device Preferences → Developer options**.
2. Turn **USB debugging** and **Network debugging** off.
3. Check the port from the PC:
   ```powershell
   tools\venv\Scripts\python.exe tools\adb-closed.py <tv ip>
   ```
4. Reboot and check again. Wireless debugging uses a new port on every start; `adb mdns services` lists it
   as `_adb-tls-connect._tcp`, and `tools/adb-closed.py <tv ip> <port>` checks that one too.
