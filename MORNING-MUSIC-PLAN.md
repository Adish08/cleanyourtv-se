# Morning music on boot — implementation plan and record

**Status:** implemented and tested on the TV on 2026-12-17. Helper source is in the gitignored
`work/morning-music/` (release APK 17,908 B). The deployed real playlist has the owner's 40 single-video
YouTube links with `window=00:00-00:00` (all day), `volume=12`, `retries=3`, `auto_live_tv=1`,
`auto_live_tv_wait=45`, `auto_live_tv_delay=3`.
**Written:** 2026-11-15. **Updated:** 2026-12-17.
**Owner's TV:** Xiaomi Mi TV 4A Pro, `MiTV-AXSO0`, `dangal`, Android TV 9 (SDK 28), Amlogic, 1 GB RAM.

---

## 1. Goal

Every morning the TV is switched on at the wall, it cold boots, and instead of staying in the DVR app
it plays one long Bollywood instrumental video in SmartTube. SmartTube's background audio is already
configured; after audio starts the helper hands over to the Live TV/DVR app (`com.android.tv`) while
the music keeps playing. SmartTube autoplay picks the next video when the first ends. The video changes
every day. The DVR, the Mi button, Home, the debloat list and the remote mappings must not change.

---

## 2. Decisions

| # | Decision | Value |
|---|---|---|
| 1 | Power-off habit | **Full power off / wall switch**, so every morning is a cold boot |
| 2 | Live TV app | `com.android.tv`, also opened by the Mi button (`189`); it lands on the owner's DVR |
| 3 | Handover to Live TV | **Automatic after audio starts** with `auto_live_tv=1`: wait for `AudioManager.isMusicActive()` up to 45 s, then wait 3 s, then open `com.android.tv`. `auto_live_tv=0` keeps the older manual Mi-button handover |
| 4 | Background audio | Already set in SmartTube (audio only). Nothing to configure |
| 5 | End of the video | YouTube/SmartTube **autoplay** chooses the next video |
| 6 | Route | Small sideloaded helper app, source kept in `work/morning-music/` |
| 7 | Playlist content | **Single videos only**, `watch?v=ID`. No playlist, Mix or radio links |
| 8 | Log | `files/morning.log`, entries older than **7 days** pruned on every run |

The owner originally said "no timer" for the DVR handover; on 2026-12-17 the requested routine became
"boot -> SmartTube -> instrumental music -> then open Live TV", so auto-handover is now the default
(`auto_live_tv=1`) and the manual path remains available.

---

## 3. The TV and repo as they stand

| Item | Value |
|---|---|
| Launcher | `com.gathin.tvhome`, Home app, Open on start picker in Launcher settings |
| SmartTube | `org.smarttube.stable` 32.71; handles external `ACTION_VIEW` for `youtube.com`, `www.youtube.com`, `m.youtube.com`, `youtu.be` |
| DVR app | `com.android.tv` (AOSP Live Channels); `com.droidlogic.droidlivetv` is also installed but is not the one the Mi button opens |
| Theme | `themes/cinematic/config.json`: `"boot_to_live_tv": false`, `"open_on_start_choice": true`, `"power_long_press_menu": true`, `"live_tv_package": "com.android.tv"` |
| Launcher defaults | `boot_to_live_tv=false`, `open_on_start_choice=true`, `open_on_start_on_wake=false`, `open_on_start_network_wait=0`, `live_tv_package=com.android.tv` |
| Boot behavior on this TV | The TV boots straight into `com.android.tv/.TvActivity`; Home does not appear until the owner presses Home |
| Open on start | Opens the picked app once per boot on the first Home; the picker still lists Morning Music as a fallback |
| Debloat | `work/debloat.txt` + `work/debloat_additional.txt`; `backup/packages_disabled.txt` is the applied record; 45 packages disabled, unchanged |
| ADB | Used for setup/testing; close it at the end of the session |
| TV address | `tv-host.txt` (gitignored) — never write the address into a tracked file, use `<tv ip>` |
| Build | JDK 17, SDK platform 34, build-tools 34.0.0; AGP 8.5.2, Gradle 8.9 wrapper copied from `launcher/`; adb at `C:\adb\adb.exe` |
| Host | Windows, PowerShell. PowerShell scripts need `powershell -ExecutionPolicy Bypass -File ...` |

Because the TV boots directly into Live TV, the helper has a `BOOT_COMPLETED` receiver. The launcher's
Open on start picker is kept as a first-Home fallback; the helper records the handled boot count and
ignores a second normal start in the same boot.

---

## 4. The routine

```
wall switch on
  -> cold boot -> Live TV app appears briefly
  -> BOOT_COMPLETED receiver opens Morning Music (Open on start fallback if Home is pressed first)
  -> helper card: "Waiting for Wi-Fi..."          (normally < 1 s on this TV)
  -> SmartTube opens today's video
  -> audio starts (observed ~8-38 s after launch, slower on cold boot)
  -> 3 s later helper opens com.android.tv (DVR); SmartTube keeps playing in the background
  -> owner presses Home or Mi whenever they want; music continues
  -> video ends -> SmartTube autoplay picks the next one
  -> owner switches the TV off
```

With a restricted `window=` (the parser default is **05:00-11:00**) the helper logs `outside window`, opens
`com.android.tv` and finishes. The deployed playlist uses `window=00:00-00:00` (equal start and end mean
all day), so every boot runs the routine.

---

## 5. The helper app

### 5.1 Shape

| Item | Value |
|---|---|
| Source | `work/morning-music/` (gitignored, own Gradle project) |
| Package | `com.local.morningmusic` |
| Label | `Morning Music` |
| Language | Java, plain `android.app.Activity`, no AndroidX, no dependencies |
| SDK | `minSdk 26`, `targetSdk 28`, `compileSdk 34` |
| Size | 17,908 B release APK with the debug signing key |
| Trigger | `BOOT_COMPLETED` receiver, plus optional first-Home Open on start fallback; same-boot duplicate is ignored |
| Permissions | `ACCESS_NETWORK_STATE` and `RECEIVE_BOOT_COMPLETED` |
| No | `INTERNET`, foreground service, wake locks, network access of its own |
| Watchdog | One one-shot exact alarm 60 s after a video launch, no extra alarm permission on API 28 |

Why a boot receiver: on this set the boot screen goes straight to the Live TV app, so `MainActivity`
and Open on start do not run until Home is pressed. `BOOT_COMPLETED` starts the morning routine without
a remote press. The activity still waits for a validated network and a sane clock before playing.

After a fresh APK install, launch the app once (Android leaves newly installed apps in the stopped
state, which blocks `BOOT_COMPLETED` until the first launch).

### 5.2 Manifest

```xml
<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
<uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED" />
<queries>
    <package android:name="org.smarttube.stable" />
    <package android:name="com.android.tv" />
</queries>
<application android:label="@string/app_name"
             android:theme="@android:style/Theme.Material.NoActionBar">
    <activity android:name=".StartActivity"
              android:exported="true"
              android:launchMode="singleTask"
              android:excludeFromRecents="true">
        <intent-filter>
            <action android:name="android.intent.action.MAIN" />
            <category android:name="android.intent.category.LEANBACK_LAUNCHER" />
        </intent-filter>
    </activity>
    <receiver android:name=".WatchReceiver" android:exported="false" />
    <receiver android:name=".BootReceiver" android:exported="true">
        <intent-filter>
            <action android:name="android.intent.action.BOOT_COMPLETED" />
        </intent-filter>
    </receiver>
</application>
```

`LEANBACK_LAUNCHER` is required or the launcher's Open on start picker never lists it. The activity
uses the dark `#0E0E10` card with white text, no action bar and `overridePendingTransition(0, 0)`.

### 5.3 `playlist.txt`

Location: `getExternalFilesDir(null)/playlist.txt`
= `/sdcard/Android/data/com.local.morningmusic/files/playlist.txt`, so it can be pushed and pulled over
ADB without a permission. If the file is missing, the app copies its bundled `res/raw/playlist.txt`
there and reads that.

Format:

```text
# window=00:00-00:00
# volume=12
# retries=3
# auto_live_tv=1
# auto_live_tv_wait=45
# auto_live_tv_delay=3

https://www.youtube.com/watch?v=VIDEO_ID_1
https://www.youtube.com/watch?v=VIDEO_ID_2
```

Rules:

- One URL per line. `#` starts a comment, blank lines are ignored.
- **Single videos only:** `https://www.youtube.com/watch?v=ID`, nothing after the ID.
- **Rejected:** `/playlist?list=...`, any `list=` parameter, `youtube.com/watch?...&list=...`,
  `youtu.be/...` and other non-`watch?v=` links. The parser drops them and logs `rejected=N`.
- A video whose title says "mix" is fine; it is still one video. What is excluded is a playlist link.
- Volume is clamped 0-100, retries 0-10, `auto_live_tv_wait` 5-120 s, `auto_live_tv_delay` 0-60 s.
- Aim to grow the list to 12-16 videos, each 60 minutes or longer, verified before adding.

Verified candidates (oEmbed HTTP 200, `lengthSeconds` checked 2026-12-17):

| Video ID | Length | Title |
|---|---:|---|
| `nClRnh9BLEc` | 10630 s | BOLLYWOOD & POP PIANO INSTRUMENTALS \| 3 HOURS |
| `PQLV5ujUm9E` | 3626 s | 1 Hour of Bollywood Instrumental |
| `czYSuwHvf_I` | 4520 s | Calm & Cozy Lofi Instrumental \| Best Bollywood |
| `-V3D5hUw4N0` | 4314 s | Lounge Music Instrumental \| Hindi Songs |
| `KN9U0nR6wKw` | 985 s | Bollywood Trance DJ Mix (one video, shorter than 1 h) |
| `JaBw_5tx1QM` | 3616 s | Nonstop Hindi instrumental |

### 5.4 Flow of `StartActivity.onCreate`

1. Read and parse `playlist.txt` (create from `res/raw` if absent). Show the card.
2. Unless `EXTRA_FORCE` (`--ez force true`) or a retry (`attempt > 1`), check
   `Settings.Global.BOOT_COUNT`: if this boot was already handled, log `already ran this boot` and
   finish without restarting music. Otherwise record the boot count.
3. If `EXTRA_FORCE`, skip the window check. Otherwise check the wall clock against `window=`. Outside:
   log `outside window`, `openDvr()` and finish.
4. Wait for a **validated** network (`NET_CAPABILITY_INTERNET` + `NET_CAPABILITY_VALIDATED`), timeout
   60 s. Show "Waiting for Wi-Fi..." then "Starting...". Timeout: `net timeout`, `openDvr()`.
5. Clock sanity: wait up to 15 s for `System.currentTimeMillis() > 1577836800000L` (2020-01-01).
   Still implausible: log `clock invalid`, `openDvr()`.
6. Re-check the window now that the clock is trustworthy. Outside: `outside window after clock`,
   `openDvr()`.
7. Pick today's link (5.5), set `STREAM_MUSIC` volume (12 by default), launch it in SmartTube, log
   `play`, arm the watchdog (5.6).
8. If `auto_live_tv=1`, keep the card up and wait for `AudioManager.isMusicActive()` (up to
   `auto_live_tv_wait`, default 45 s). On audio: log `audio=yes`, wait `auto_live_tv_delay` (3 s), log
   `handover live_tv`, open `com.android.tv`, finish. Timeout: log `audio wait timeout`, open
   `com.android.tv`, finish. If `auto_live_tv=0`, finish immediately after launching SmartTube.

Launch:

```java
Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url))
        .setPackage("org.smarttube.stable")
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
```

`openDvr()` uses `getLeanbackLaunchIntentForPackage("com.android.tv")`, falls back to
`getLaunchIntentForPackage`, and adds `FLAG_ACTIVITY_NEW_TASK`; if null it only finishes so Home stays.

### 5.5 Daily rotation

Deterministic, no stored state: one fixed shuffle of the links, advanced by one slot per calendar day
(`LocalDate.toEpochDay() % urls.size()`). With 40 links every 40 consecutive days play all 40 once, so
no link repeats within any month; the 40-day cycle then repeats. The day is the same all day.

```java
LocalDate today = LocalDate.now();
List<String> order = new ArrayList<>(urls);
Collections.shuffle(order, new Random(20261217L));
int slot = (int) (today.toEpochDay() % order.size());
String url = order.get(slot);
```

### 5.6 Watchdog

One-shot exact alarm 60 s after a video launch, no extra permission on API 28:

- `AlarmManager.setExact(ELAPSED_REALTIME_WAKEUP, ...)` to `WatchReceiver`, carrying `attempt` and
  the `index` used.
- Receiver: if `AudioManager.isMusicActive()` is true -> log `watchdog audio=yes`, stop.
- Otherwise, if `attempt < retries` -> launch the next link from the same daily order with
  `attempt + 1`, log `watchdog no audio, retry attempt=N`.
- Otherwise -> log `gave up`, `openDvr()`.

Caveat: `isMusicActive()` is true for any audio, including the DVR app, but the check runs 60 s after
boot when the owner is not playing anything else yet. The auto-Live-TV wait timeout is 45 s, before the
watchdog, so a slow video times out to the DVR first; if audio starts later, the watchdog sees it.

### 5.7 Log, pruned after 7 days

`getExternalFilesDir(null)/morning.log`, one line per event. Actual cold-boot test:

```text
2026-12-17 14:55:18 start window=00:00-23:59 volume=25 links=6 auto_live_tv=1 attempt=1
2026-12-17 14:55:18 net ok 172ms
2026-12-17 14:55:19 play 3/6 https://www.youtube.com/watch?v=KN9U0nR6wKw attempt=1
2026-12-17 14:55:56 audio=yes
2026-12-17 14:55:59 handover live_tv
2026-12-17 14:56:19 watchdog audio=yes
```

On **every** run, before appending, rewrite the file keeping only lines whose leading `yyyy-MM-dd` is
within the last 7 days (today + 6). Unparsable lines are dropped. Cap at 400 lines as a backstop.

```java
LocalDate cutoff = LocalDate.now().minusDays(6);
```

### 5.8 Fallbacks

| Failure | Result |
|---|---|
| Already handled this boot (second start) | Finish only; Home/app in front stays |
| Outside the window | DVR app |
| No validated network after 60 s | DVR app, logged `net timeout` |
| Clock implausible after the wait | DVR app, logged `clock invalid` |
| `playlist.txt` empty or all lines rejected | DVR app, logged `playlist empty` |
| SmartTube missing or disabled | DVR app, logged `smarttube unavailable` |
| Audio not active within 45 s | DVR app, logged `audio wait timeout` |
| Video dead / blocked / silent | Watchdog retries next link, up to `retries`, then DVR app |
| Boot receiver cannot start activity | `boot start failed` in log; Home/Open on start still works |

The DVR app is the fallback because that is what the TV opens at boot today, so a failure looks normal
rather than broken.

### 5.9 Edge cases

- The helper runs once per **boot**; switching the TV off and on replays the same day's video from the
  start. Expected.
- Two days in a row are never the same link; a 40-day cycle covers every link once, so a month never
  repeats one.
- The activity is exported so `am start` can test it; it does nothing dangerous with an intent.
- No state is written except `playlist.txt` (first run), `morning.log`, and the internal handled-boot
  preference.
- `am force-stop com.local.morningmusic` marks it stopped on Android and blocks `BOOT_COMPLETED` until
  it is launched once again; don't force-stop the helper after setup.

---

## 6. Changes to the repo

| File | Change |
|---|---|
| `work/morning-music/` | Helper Gradle project (gitignored, never committed) |
| `themes/cinematic/config.json` | `"boot_to_live_tv": false`, `"open_on_start_choice": true` |
| `launcher/app/src/main/res/values/config.xml` | the same two defaults, so a future rebuild keeps the behaviour |
| `FORK_CONFIGURATION.md` | Morning Music routine, playlist format and undo |
| `MORNING-MUSIC-PLAN.md` | this file |

**No** changes to `PROMPT.md`, `tools/disable.sh`, `tools/check.py`, `launcher/build-and-install.*`,
`.github/`, the debloat lists, the remote mappings, the dock, or any launcher Java.

No launcher rebuild is required for the morning routine itself: the theme's `config.json` is overlaid
at runtime and supplies both keys. `config.xml` is edited only so a rebuild does not undo the setup.
The helper is a separate app under `work/`, not part of `launcher/`.

---

## 7. Build and install

### 7.1 On the PC

```powershell
# project at work/morning-music: settings.gradle, build.gradle (AGP 8.5.2),
# app/build.gradle (minSdk 26, targetSdk 28, compileSdk 34, debug signing,
# lint { disable 'ExpiredTargetSdkVersion' }),
# Gradle wrapper and gradlew.bat copied from launcher/, local.properties with sdk.dir.
cd work\morning-music
.\gradlew.bat --no-daemon assembleRelease
# app\build\outputs\apk\release\app-release.apk  (17,908 bytes)
```

Keep `minifyEnabled false` so a stack trace is readable if something fails.

### 7.2 On the TV (ADB on)

```powershell
# enable Network/ADB debugging on the TV first, then:
& C:\adb\adb.exe connect <tv ip>:5555

# install
& C:\adb\adb.exe install -r work\morning-music\app\build\outputs\apk\release\app-release.apk

# create the playlist folder and push the list
& C:\adb\adb.exe shell mkdir -p /sdcard/Android/data/com.local.morningmusic/files
& C:\adb\adb.exe push work\morning-music\playlist.txt /sdcard/Android/data/com.local.morningmusic/files/playlist.txt

# launch the helper once so Android clears the stopped state and BOOT_COMPLETED works
& C:\adb\adb.exe shell am start -n com.local.morningmusic/.StartActivity --ez force true

# theme: boot_to_live_tv off, open_on_start_choice on
powershell -ExecutionPolicy Bypass -File tools\theme.ps1 -TvHost <tv ip> themes\cinematic
```

Then, optionally with the remote: **Launcher settings -> Open on start -> Morning Music** (fallback
only; boot works through `BOOT_COMPLETED` without it). Pushing the theme clears on-TV choices, so pick
Open on start after pushing the theme.

`tools/tv.py --push` / `--pull` work too; the ADB binary is only used for `install -r`.

---

## 8. Test on the real TV

Screenshots: `tools/tv.py --screenshot shots/NN-name.png` (needs `TV_HOST=<tv ip>`).

| # | Test | Result on 2026-12-17 |
|---|---|---|
| 1 | Release build | **Pass**: 17,908 B APK with the updated 40-link playlist and `volume=12` bundled |
| 2 | `am start -n com.local.morningmusic/.StartActivity --ez force true` | **Pass**: logged `start window=05:00-11:00 volume=12 links=40 auto_live_tv=1 attempt=1` -> `net ok` -> `play 5/40` -> `audio=yes` -> `handover live_tv`; AudioService logged `setStreamVolume(STREAM_MUSIC index:12)` from the helper; resumed `com.android.tv`, SmartTube still playing |
| 3 | Cold boot with deployed all-day playlist (afternoon, `window=00:00-00:00`) | **Pass**: `BOOT_COMPLETED` started helper; `start window=00:00-00:00 volume=12 links=40`; `net ok 215ms`; `play 5/40`; `audio=yes` after ~34 s; `handover live_tv` 3 s later; resumed `com.android.tv`; AudioService logged `setStreamVolume(STREAM_MUSIC index:12)`; SmartTube audio still active |
| 4 | Press Home after boot | **Pass**: Open on start called helper, logged `already ran this boot`, Home stayed, SmartTube audio continued |
| 5 | Earlier real playlist outside window (`window=05:00-11:00`, afternoon boot, six-link test) | **Pass**: logged `start window=05:00-11:00 volume=25 links=6 auto_live_tv=1 attempt=1` then `outside window`; resumed `com.android.tv`; SmartTube state=1 not playing |
| 6 | Disabled package count after setup | **Pass**: still 45 disabled packages |
| 7 | Wi-Fi off, cold boot | Not tested in this run; code logs `net timeout` and opens DVR |
| 8 | Dead video ID first | Not tested in this run; code retries next link via watchdog |
| 9 | `morning.log` 7-day pruning | Not tested with old entries; cutoff code reviewed |
| 10 | Mi button, DVR recordings and scheduled recording | Not re-tested this run; remote mappings and `com.android.tv` unchanged |
| 11 | Different video on a second day | Expected from deterministic daily rotation; only one day tested |
| 12 | Physical long-press Power menu | Not tested with the real remote (deployment/reboot verified service only) |

Restore the real playlist (`window=00:00-00:00`) after any temporary test window, and delete the
temporary test playlist.

### Close ADB (required at the end of the session)

1. Wireless debugging off, Network/ADB debugging off, USB debugging off unless asked otherwise.
2. `tools\adb-closed.py <tv ip> <port>` — must report the port closed.
3. Reboot.
4. `tools\adb-closed.py <tv ip>` — must report 5555 closed.
5. Revoke the authorisations.

Only the tool's "closed" counts, not a `connect` that merely failed once.

---

## 9. Undo

1. Launcher settings -> Open on start -> **Off**.
2. `adb uninstall com.local.morningmusic` (this is the helper we installed, not a TV package; it removes
   the `BOOT_COMPLETED` receiver too).
3. Push the theme with `"boot_to_live_tv": true` (`tools\theme.ps1 themes\cinematic` after editing).
4. Nothing to restore in the debloat list, the tuner, the remote keys or the launcher code.

If the helper is disabled or removed while Open on start still points at it, the launcher leaves Home
on screen — no boot loop, no black screen.

---

## 10. Risks and edges

- **Live TV appears briefly at boot** before the helper brings SmartTube forward; the cold boot is
  slower than a warm launch (~37 s from `play` to audio on this 1 GB TV).
- **External intents bypass the SmartTube session.** Public videos play; an age- or region-locked one
  does not, and the watchdog skips it.
- **YouTube changes**: a video can be removed at any time. The watchdog plus a healthy list covers it.
  A silent fallback to the DVR app is the worst case.
- **`isMusicActive()` is a heuristic**, not a check of SmartTube's state. Only used around boot.
- **Android 9 background activity start** from `BOOT_COMPLETED` worked in testing; if a future Android
  update restricts it, the Open on start fallback remains.
- **A wall-switch cut while the watchdog is armed** cancels the alarm; next boot starts clean.
- **1 GB RAM**: the app is one short activity, no service, no resident process.

---

## 11. Rules that still apply

- No APKs in git (`*.apk` is ignored; keep builds in `work/`).
- Disable, never uninstall, TV packages. `adb uninstall` here is only for the helper we installed.
- Don't touch `PROMPT.md`, the safety checks in `tools/disable.sh` / `tools/check.py` /
  `launcher/build-and-install.*`, the workflows, or the APK size gate.
- No version of this in `launcher/`: it is a separate app in `work/`.
- No secrets or identifiers in tracked files: no IP, Wi-Fi name, serial, Android ID or account email.
  Use `<tv ip>`.
- Screenshots in `shots/` (ignored), not committed.
- Close ADB at the end, following section 8.

---

## 12. Definition of done

- [x] `work/morning-music/` builds a release APK under 100 KB (17,908 B).
- [x] Cold boot inside the window plays the daily video and auto-hands over to `com.android.tv`
      while SmartTube audio continues, verified with `morning.log` and `dumpsys`.
- [x] Boot outside the window opens `com.android.tv`, no music.
- [x] Home after boot does not restart the routine; `already ran this boot` is logged.
- [x] `themes/cinematic/config.json` and `config.xml` carry the two new values; `FORK_CONFIGURATION.md`
      has the section; the real playlist is restored on the TV.
- [ ] Dead first link advances to the next one (not tested this run).
- [ ] No-network boot logs `net timeout` and opens DVR (not tested this run).
- [ ] `morning.log` pruning verified with >7-day old lines (not tested this run).
- [ ] Mi button / DVR recordings re-tested after helper install (not re-tested this run).
- [x] Disabled package count unchanged (45).
- [ ] ADB closed and `tools\adb-closed.py` reports 5555 closed after a reboot.
