# Xiaomi Mi TV 4A (AXSO0 / dangal) — Fork Configuration & Differences

This repository is a customized fork of [CleanYourTV](https://github.com/Gathin23/cleanyourtv), pre-configured for the **Xiaomi Mi TV 4A Pro / 4C Pro** (`MiTV-AXSO0`, board codename `dangal`, Android TV 9 / SDK 28).

All customizations, debloat rules, hardware remote keybindings, add-ons, and theme settings are consolidated here so that the exact TV setup can be preserved, tracked in Git, and restored anytime.

---

## 1. Summary of Differences from Upstream CleanYourTV

| Category | Upstream CleanYourTV (`main`) | This Fork (`Mi TV 4A Pro`) |
| :--- | :--- | :--- |
| **Target Device** | Generic multi-brand reference | Fully tuned for Xiaomi Mi TV 4A Pro (`dangal`, Android 9) |
| **Documentation** | Multi-language READMEs (`README.<lang>.md`) | Cleaned to English-only; device-specific guides added |
| **Remote Keybindings** | Empty `app_keys` list by default | Fully mapped physical remote (Mi, Circle, Netflix, Prime, Menu) |
| **"Mi" Button** | Did nothing or opened PatchWall | Remapped to **Live TV App** (`com.android.tv`) |
| **"Circle" Button** | Opened stock Android TV home | CleanYourTV Home (`com.gathin.tvhome`) |
| **"Netflix" Button** | Default Netflix | Remapped to **YouTube** (`io.gh.reisxd.tizentube.cobalt`) |
| **"Prime Video" Button** | Default Prime Video | Remapped to **OpenTV** (`app.opentv`) |
| **"Menu" Button** | Stock Android TV menu | Opens CleanYourTV **Quick Settings Panel** (Keycodes 82 & 83) |
| **Volume Button** | Single step per press when key-filtering | Continuous smooth volume ramping via non-filtering `LogKeyReader` |
| **Theme & Dock** | Default minimal theme (2 columns) | Customized **Cinematic Theme** (4 columns, glass dock, 4 apps) |
| **Dock Apps** | Generic preloads | (1) YouTube, (2) Live TV, (3) Sources, (4) X-plore |
| **Boot Behavior** | Standard boot | Direct automated startup into **HDMI 3** (`set_auto_play = 1`, `boot_to_live_tv = true`) |
| **Add-ons Built & Installed** | None by default | `Sources`, `Open on wake`, `Capacity Stats` |
| **Ad-blocking** | Optional manual step | System-wide **AdGuard Private DNS** (`dns.adguard-dns.com`) |
| **PatchWall Autoplay** | `set_auto_play = 1` (stock noise) | `set_auto_play = 0` (stops antenna auto-tuning) |
| **Debloat State** | Example text files | 44 vendor & telemetry packages safely disabled via script |

---

## 2. Hardware Remote Keybindings (`app_keys`)

Inspected from the TV's Bluetooth keylayout (`/vendor/usr/keylayout/Vendor_2717_Product_32b9.kl`). Configured in both [`themes/cinematic/config.json`](themes/cinematic/config.json) and [`launcher/app/src/main/res/values/config.xml`](launcher/app/src/main/res/values/config.xml), handled in real-time by `HomeKeyService`:

```json
"app_keys": [
  "3:home",
  "scan:102:home",
  "189:com.android.tv",
  "192:com.android.tv",
  "scan:150:com.android.tv",
  "scan:400:com.android.tv",
  "scan:580:com.android.tv",
  "190:org.smarttube.stable",
  "scan:416:org.smarttube.stable",
  "scan:393:org.smarttube.stable",
  "191:app.opentv/app.opentv.MainActivity",
  "195:app.opentv/app.opentv.MainActivity",
  "scan:207:app.opentv/app.opentv.MainActivity",
  "scan:399:app.opentv/app.opentv.MainActivity"
]
```

### Button Action Breakdown:
- **Circle Button** *(3rd button next to Back)*: Physical Home key (`KEYCODE_HOME`), natively opens CleanYourTV Home launcher (`com.gathin.tvhome`).
- **Mi (PatchWall) Button**: Launches Live TV / DVR (`com.android.tv`).
- **Netflix Button**: Launches TizenTube Cobalt / SmartTube (`io.gh.reisxd.tizentube.cobalt`).
- **Prime Video Button**: Launches OpenTV (`app.opentv`).
- **Back Button**: Navigates back.
- **Menu Button**: Opens the quick settings panel (`settings_key_panel: true`, keycodes `82`, `83`).

---

## 3. Launcher & Theme Configuration

File: [`themes/cinematic/config.json`](themes/cinematic/config.json)

```json
{
  "dock_apps": [
    "io.gh.reisxd.tizentube.cobalt",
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
  "wallpaper_rotation_minutes": 1,
  "wallpaper_order": "sequential",
  "wallpaper_dim": 0,
  "wallpaper_captions": false,
  "wallpaper_true_color": true,
  "home_idle_clock_minutes": 2,
  "cinematic_home": false,
  "dock_title": false,
  "dock_glass": true,
  "dock_opacity": 65,
  "icon_only_buttons": true,
  "ambient_glow": false,
  "app_glow": false,
  "glow_style": "off",
  "focus_overshoot": false,
  "advanced_effects": true,
  "settings_key_panel": true,
  "settings_key_keycodes": [82, 83],
  "consume_volume_keys": true,
  "live_tv_package": "com.android.tv"
}
```

---

## 4. Installed Add-ons & Streaming Apps

1. **Kodi 21.2 (Omega)** (`org.xbmc.kodi`):
   - Pre-configured with unknown sources enabled and JioTV add-on repository staged for full 800+ channel live TV streaming.
2. **Sources Switcher** (`io.github.maxhayim.sources`):
   - Fast switcher between HDMI 1, HDMI 2, HDMI 3, and AV inputs.
3. **Open on Wake** (`io.github.luyzfernando08.wakeapp`):
   - Set to auto-launch HDMI 3 on TV boot / wake:
     - Target: `com.android.tv`
     - Channel URI: `content://android.media.tv/passthrough/com.droidlogic.tvinput/.services.Hdmi3InputService/HW7`
4. **Capacity Stats** (`com.lionlev.tv.capacity`):
   - Real-time RAM and internal storage utilization dashboard.
5. **SmartTube** (`org.smarttube.stable`):
   - Ad-free YouTube & YouTube Music client for Android TV with customizable background playback and "ignore audio focus loss" capability.
6. **Prism YouTube Music** (`com.prism.music`):
   - Open-source, ad-free YouTube Music client with Android TV Leanback UI.
7. **Cafe & Hotel Lounge IPTV Playlist** (`/sdcard/cafe_lounge.m3u`):
   - Curated commercial-free M3U playlist of 24/7 instrumental, piano, violin, flute, and hotel lounge streams for background playback in OpenTV.

---

## 5. Debloat Profile (44 Packages Disabled)

All packages were disabled safely using `pm disable-user --user 0` (never uninstalled). No core Android framework or TV tuner packages were touched.

### Packages Disabled:
```text
# Xiaomi / PatchWall Bloat & Telemetry
com.miui.tv.analytics
com.xiaomi.statistic
com.google.android.feedback
com.google.android.tv.bugreportsender
com.mitv.tvhome.atv
com.xm.webcontent
com.xiaomi.floatingframe
com.google.android.tvrecommendations
com.google.android.leanbacklauncher.recommendations
android.autoinstalls.config.xioami.dangal
com.glance.tv
com.mitv.tvhome.mitvplus
co.sensara.tv.mitv
com.xiaomi.mitv.tvmanager
com.xiaomi.mitv.handbook
com.xiaomi.mitv.updateservice
com.xiaomo.tv.milegal
com.mitv.milinkservice
com.xiaomi.wfdsinkhelperservice

# Preloaded Streaming & Unused Partner Apps
com.google.android.videos
com.google.android.play.games
com.google.android.youtube.tvmusic
com.amazon.amazonvideo.livingroom
com.netflix.ninja
in.startv.hotstar
com.sonyliv
com.jio.media.ondemand
org.altbalaji.tv
com.hungama.myplay.activity
com.graymatrix.did
com.spocky.projengmenu

# Stock Launcher (Disabled after CleanYourTV verified)
com.google.android.tvlauncher
```

---

## 6. How to Replicate or Restore This Setup

### Prerequisites
- Host PC with **Python 3.11+**, **JDK 17**, and Android SDK Command-line Tools (`adb`).
- TV on the same Wi-Fi / Ethernet network with ADB enabled (`<tv-ip>:5555`).

### Step 1: Clone This Fork
```bash
git clone <your-fork-url> cleanyourtv-fork
cd cleanyourtv-fork
```

### Step 2: Set TV IP
- **PowerShell**:
  ```powershell
  $env:TV_HOST = "<tv-ip>"
  ```
- **Bash**:
  ```bash
  export TV_HOST="<tv-ip>"
  ```

### Step 3: Run Setup & Launcher Build
```powershell
.\build_and_install_tv.ps1
```
This builds `com.gathin.tvhome`, installs it on the TV, grants necessary permissions (`WRITE_SECURE_SETTINGS`), and enables `HomeKeyService`.

### Step 4: Apply the Theme & Keybindings
```powershell
powershell -ExecutionPolicy Bypass -File tools\theme.ps1 -TvHost $env:TV_HOST themes\cinematic
```

### Step 5: Complete Undo / Restore (If Needed)
To undo all changes and return to the factory stock setup:
- **Windows**:
  ```powershell
  .\restore_tv.ps1
  ```
- **Linux / macOS**:
  ```bash
  sh restore_tv.sh
  ```

---

## 7. Security: Closing the ADB Port

When setup is finished, turn off debugging:
1. Open TV **Settings → Device Preferences → Developer options**.
2. Turn **USB debugging** and **Network debugging** to **OFF**.
3. Verify port 5555 is closed:
   ```powershell
   python tools\adb-closed.py <tv-ip>
   ```
