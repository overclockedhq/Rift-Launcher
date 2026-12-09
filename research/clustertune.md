# ClusterTune integration research for the Android gaming launcher

**Researched:** 2026-11-30
**Devices in scope:** AYN Odin 3 / Odin 3 Pro (Snapdragon 8 Elite / "Dragonwing Q8"), AYN Odin 3 Max 16GB (Chris's daily driver), Retroid Pocket 6 (Snapdragon 8 Gen 2). Android 13+.
**Bottom line up front:** This is much better news than expected. ClusterTune is **not** AYN's app — it is a third-party open-source app with a **fully documented public API** (version 1) designed exactly for this: other apps can list, apply, and read performance profiles, set CPU/GPU frequency limits, and assign per-game profiles, all through a ContentProvider. No root is required on AYN/Retroid hardware. Fan control, however, is **not** part of ClusterTune at all.

---

## 1. What ClusterTune actually is

**Important correction to the original premise:** ClusterTune is *not* AYN's performance-tuning app. It is an independent open-source app by Aurelio Bernal.

- **Repo:** https://github.com/AurelioB/ClusterTune (public, MIT license per the repo page, Kotlin, 436 stars, 201 commits, active — last update Nov 28, 2026; latest release v1.4.0, Oct 17, 2026)
- **Package name (verified):** `com.aure.clustertune` — confirmed in the project's own API docs (provider authority `com.aure.clustertune.api`, ADB script path `/sdcard/Android/data/com.aure.clustertune/files/clustertune`) and in APK listings.
- **What it does:** caps per-cluster CPU maximum/minimum frequencies and GPU maximum frequency, selects CPU/GPU governors, saves named profiles (bundled presets: Small / Medium / Large Underclock, plus Stock), supports per-app profiles, a Quick Settings tile, an edge-gesture overlay tuner, and an experimental Auto Tune (FPS-target closed loop) and Performance HUD.
- **How it gets privilege (no root needed on these devices):** it talks to **PServer** (a.k.a. `PServerBinder`), a privileged system service AYN and Retroid ship in their firmware for their own Game Assistant / performance app. PServer runs commands as uid=0, so ClusterTune can write the cpufreq sysfs nodes without root. Detection order: PServer first, then root (`su`) on any Android 12+ device. If neither works, tuning cannot be applied.
- **AYN's own built-in tuning is separate:** the Odin 3's stock firmware has its own performance profiles (Standard / Performance / High Performance) and fan modes (Smart / Quiet / etc.) in the Game Assistant / quick settings. Those are AYN's, not ClusterTune's, and **no public API for them was found** (see §2.5).

Sources:
- https://github.com/AurelioB/ClusterTune
- https://junubgames.com/ayn-odin-3-review/ (explains PServer, profiles, and the underclocking mechanism)
- https://junubgames.com/retroid-pocket-6-vs-ayn-odin-3/ ("Both devices ship AYN's and Retroid's own PServer service, and three pieces of free software exploit it")

---

## 2. Integration avenues — each with a verdict

### 2.1 ClusterTune external API v1 (ContentProvider) — ✅ WORKS (documented, official)

This is the intended integration path, documented in the project's own wiki. It is explicitly designed for "other apps, scripts and automations."

- **Entry point:** `ContentResolver.call()` on `content://com.aure.clustertune.api`, method names in `resource.verb` form.
- **Methods (all verified in the wiki reference):**

  | Method | What it does |
  |---|---|
  | `profile.list` | Lists all profiles (bundled, user-created, Stock) with IDs, names, CPU/GPU values |
  | `profile.apply` | Applies a profile by ID or name (e.g. `"medium"`, `"stock"`, `"bundled_cq8725s_medium"`) |
  | `tuning.get` / `tuning.set` | Reads / changes the saved CPU/GPU limits directly, e.g. `cpu6.max=2.4GHz gpu.max=600` |
  | `state.get` | Reads what is *actually* applied right now, who applied it, execution method (`pserver`/`root`) |
  | `device.get` | Reads the device's CPU policy IDs, supported frequency steps, governors, GPU limits |
  | `app.list` / `app.set` / `app.clear` | Per-app assignments: apply a profile, custom values, or `autotune=FPS` while a given package is visible |
  | `api.info` | API version, method list, notification URIs |

- **Contract library:** a single dependency-free Java file, `ClusterTuneApi.java`, in the repo's `api-contract` module — copy it into the launcher or depend on `com.aure.clustertune:api-contract:1.0.0` via Maven Local. It holds every authority, method name, extra, reply key, and error code as constants. There is also a `test-apps` API test client in the repo to copy patterns from.
- **Manifest requirement:** the launcher must declare package visibility:
  ```xml
  <queries>
      <provider android:authorities="com.aure.clustertune.api" />
  </queries>
  ```
- **Access model (important UX detail):** there is no Android permission to request. The first time the launcher calls the API, ClusterTune asks the user **"Allow *<launcher>* to control ClusterTune?"** — like a root manager prompt. The call waits up to 60 seconds for the answer; if the launcher is in the background the question arrives as a notification. The decision is remembered under ClusterTune **Settings → App access** and is checked on every call. Denied/pending calls fail with `access_denied` / `access_pending` — the launcher must handle both and direct the user to approve.
- **Change notifications:** the launcher can register a `ContentObserver` on `content://com.aure.clustertune.api` (with `notifyForDescendants=true`) and re-read `state`/`tuning`/`profile`/`app` on change — no polling needed, and observing requires no approval.
- **Safety features:** frequencies snap to supported steps (maxima snap down, minima snap up, so a ceiling is never exceeded); `tuning.set` is conditional on the saved tuning so concurrent changes can't be silently overwritten (`if_revision`); failed writes roll back; profile names are matched unambiguously or the call fails rather than guessing.
- **Prerequisites:** ClusterTune must be installed, and its own privileged setup (PServer or root) must already work. The API cannot grant root or bypass Android restrictions.

Sources:
- https://github.com/AurelioB/ClusterTune/wiki (overview + quick examples)
- https://github.com/AurelioB/ClusterTune/wiki/API (full overview: concepts, errors, settings syntax, access, raw ADB)
- https://github.com/AurelioB/ClusterTune/wiki/API-Methods (every method's arguments and replies, with Odin 3 examples)
- https://github.com/AurelioB/ClusterTune/wiki/Java-Library (contract file, helper code, access handling, ContentObserver)

### 2.2 ClusterTune command line over ADB — ✅ WORKS (documented, but not for on-device use)

- `adb shell sh /sdcard/Android/data/com.aure.clustertune/files/clustertune profile apply medium`
- `adb shell sh /sdcard/Android/data/com.aure.clustertune/files/clustertune tuning set cpu6.max=2.4GHz gpu.max=600`
- Raw forms also exist: `adb shell content call --uri content://com.aure.clustertune.api …` (note: the `content` command is **missing on AYN Odin 3 firmware**) and `adb shell am broadcast -n com.aure.clustertune/.api.ShellApiReceiver --es method state …`.
- **Verdict for the launcher:** useful for development/testing from a PC, not a runtime integration path — the launcher runs on-device, so use the ContentProvider (§2.1) instead. The broadcast receiver (`ShellApiReceiver`) is an ADB entry point; do not rely on sending it broadcasts from another app — that is undocumented for app-to-app use.

Source: https://github.com/AurelioB/ClusterTune/wiki/API

### 2.3 Tasker / MacroDroid / Automate plugin — ✅ EXISTS (not needed if we use the API directly)

ClusterTune ships a Locale/Tasker action plugin exposing the same methods. Relevant only if the launcher wanted to delegate to Tasker; direct ContentProvider calls are cleaner and have no Tasker dependency.

Source: https://github.com/AurelioB/ClusterTune/wiki

### 2.4 Launching ClusterTune's UI (plain Android launch intent) — ✅ WORKS (generic mechanism)

- Any app can open ClusterTune's main screen with the standard `PackageManager.getLaunchIntentForPackage("com.aure.clustertune")`. This works for any installed app and needs no special API.
- **Deep link to a specific profile/settings page: ❌ NOT FOUND.** No deep-link scheme, intent filter, or exported activity for a specific screen is documented anywhere in the wiki or README. The API is the documented external surface; the UI is only launchable as a whole. (I did not inspect the APK manifest directly — see open questions — so treat "no deep link" as "no evidence one exists," not as proven-absent.)
- ClusterTune's Quick Settings tile and edge-gesture overlay cannot be triggered programmatically by another app — no API for that was found.

### 2.5 AYN's own performance profiles & fan modes (Game Assistant) — ❌ NO PUBLIC API FOUND

- The stock AYN profiles (Standard / Performance / High Performance) and fan modes (Smart / Quiet / Sport) live in AYN's own Game Assistant / system quick-settings tile. I found **no documented intent, content provider, broadcast, or API** to read or switch them from a third-party app.
- Interaction note (unverified, reason with care): ClusterTune writes the same underlying cpufreq limits, so its caps and AYN's profile both feed the same hardware limits; in practice the lower ceiling should win, but the interaction between AYN's profile and ClusterTune's caps has not been verified in any source I found. The launcher should not assume; test on-device.

### 2.6 Fan control — ⚠️ NOT VIA CLUSTERTUNE; possible via other apps, no public API found

- **ClusterTune does not control the fan at all.** Its scope is CPU/GPU frequency limits and governors only. Do not promise fan control through ClusterTune.
- **PULSE** (https://github.com/keiretrogaming/pulse, a fork of ClusterTune, v1.19.6 / 2.0 in Nov 2026) adds a custom fan controller (PI controller holding a target temperature, or a manual fan curve), AutoTDP, a telemetry HUD, and joystick RGB. It officially supports Odin 3, Thor, and Retroid Pocket 6. **I found no documented external API for PULSE** — no wiki/API page equivalent to ClusterTune's surfaced in search. Verdict: fan control exists in the ecosystem, but no supported way for our launcher to drive it was found.
- **OdinHub** (https://github.com/dfdx047/OdinHub) also offers fan control (Stock / Quiet / Smart / Sport mapped to the device's real fan modes, plus a custom fan curve following CPU/GPU/hottest), TDP profiles, thermal limits, and a MangoHud-style overlay — all through `PServerBinder`, no root. Again, **no public API for third-party control was found**; it is a standalone app.
- **Calibrate SoC** (https://shizustore.com/apps/calibrate-soc, `mayusi/Calibrate-SoC`) is another open-source tuner with fan-curve control via the same vendor bridges. No external API found.

### 2.7 Talking to PServer directly from our own launcher — ⚠️ POSSIBLE IN PRINCIPLE, UNPROVEN & FRAGILE

- PServer/`PServerBinder` is an undocumented system binder service that runs commands as uid=0. Multiple open-source apps reimplemented it: ClusterTune, PULSE, OdinHub, Calibrate SoC, and GameNative 1.2's power control (see https://github.com/compute64bits/hypernative/blob/HEAD/app/src/main/java/app/gamenative/powercontrol/README.md — `PServerDriver` uses "Android Binder IPC via reflection to access ServiceManager").
- **Verdict:** do not build the launcher on direct PServer access. It is reverse-engineered, undocumented, firmware-specific, and could break with an AYN/Retroid firmware update. It is only a fallback research direction if ClusterTune ever disappears — and even then, forking or vendoring ClusterTune's own (MIT-licensed) PServer client code would be safer than reimplementing the binder protocol from scratch.

### 2.8 Root shell / sysfs writes — ⚠️ CONDITIONAL (root status unknown)

- On a rooted device, CPU limits are the standard Linux cpufreq sysfs nodes (e.g. `/sys/devices/system/cpu/cpu*/cpufreq/scaling_max_freq`, `scaling_min_freq`, `scaling_governor`) plus Adreno GPU nodes. This is generic Android/Linux knowledge, **not** something I verified specifically for the Odin 3 / RP6 firmware, and exact node paths vary by device — ClusterTune's `device.get` is the reliable way to discover them.
- **Chris's devices' root status is unknown** (nothing in memory says his Odin 3 Max / Pro / RP6 are rooted; ClusterTune works on them without root via PServer). Do not assume root. If a device were rooted, the launcher could in principle write sysfs directly or invoke ClusterTune's own CLI script via `su` — but both are unverified on-device routes, and the ContentProvider API already covers the need without root.
- The API's own ADB command line lives at `/sdcard/Android/data/com.aure.clustertune/files/clustertune` and is removed when the app is uninstalled — do not depend on that path from the launcher.

---

## 3. What the launcher can realistically do

### Can do (via the ClusterTune API v1)

| Feature | How |
|---|---|
| **Drive modes Chill / Balanced / Beast** | Map to ClusterTune profiles at runtime: Chill → Large Underclock, Balanced → Medium Underclock, Beast → Stock (full clocks). Never hardcode profile IDs — call `profile.list` and resolve by name/ID per device, since IDs are per-SoC (e.g. Odin 3's medium is `bundled_cq8725s_medium`; the RP6's Snapdragon 8 Gen 2 will have different IDs). Store IDs after first discovery, not names (users can rename profiles). |
| **Apply a mode when launching a game** | Call `profile.apply` at game launch, and restore the previous mode (or Stock) when returning to the launcher. Or better: use `app.set <game package> <profile>` so ClusterTune itself applies the profile whenever that game is visible and restores the normal tuning when it exits — no launcher bookkeeping needed. |
| **Per-game tuning** | `app.set` also accepts custom values (`cpu6.max=2.4GHz gpu.max=600`) or an Auto Tune FPS target (`autotune=30` — exactly Chris's DroidDeck 30 fps use case; requires Auto Tune enabled in ClusterTune settings). This is the strongest launcher feature: per-game profiles configured once from the launcher UI. |
| **Show current mode / live limits** | `state.get` returns the active profile, effective CPU min/max per policy, GPU max, governor, execution method, and what applied it. `tuning.get` returns the saved tuning + revision. |
| **Stay in sync without polling** | `ContentObserver` on `content://com.aure.clustertune.api` fires on state/tuning/profile/app changes. |
| **Fine-grained custom modes** | `tuning.set` with the short syntax (`cpu.max=… gpu.max=… cpu.gov=schedutil`) for a "custom" drive mode, with snap-to-step feedback in the reply (`adjusted` list tells you what was actually applied). |
| **Detect capability / absence** | `profile.list` / `api.info` report `available`, `unavailable_reason`, `execution_method`. `device.get` reports the real CPU policies, frequency steps, and governors — the launcher adapts per device instead of assuming Odin 3 values on the RP6. |
| **Open ClusterTune for advanced tuning** | Standard launch intent for `com.aure.clustertune` (§2.4). |

### Cannot do (or cannot verify)

| Feature | Status |
|---|---|
| **Fan control / fan curve / fan mode switching** | Not exposed by ClusterTune. No public API found for PULSE or OdinHub either. The launcher can only link out to those apps (or to AYN's own fan tile in quick settings, which the user toggles manually). |
| **Live CPU/GPU temperature, clocks, FPS, power draw** | ClusterTune's API returns frequency *limits*, not live readings. `state.get` has no temperature/clock/FPS fields. Live telemetry would need the launcher's own reads: battery %/temperature via standard `BatteryManager` (no special permission); SoC/CPU temperature via `/sys/class/thermal/thermal_zone*` sysfs (often world-readable, but **unverified** on Odin 3 / RP6 firmware); FPS via `SurfaceFlinger` stats (privileged, not available to a normal app). Do not promise a live temp/clock HUD from ClusterTune data. |
| **Switching AYN's own Standard/Performance/High Performance profiles** | No public API found (§2.5). |
| **Deep-linking into a specific ClusterTune screen** | No evidence of any deep link (§2.4). |
| **Controlling ClusterTune without the user approving once** | By design, first use requires the user's one-time "Allow … to control ClusterTune?" approval. This is a feature (user consent), not a bug — design the setup flow around it. |
| **Tuning if ClusterTune isn't installed or PServer/root is broken** | API calls fail with `unavailable` / `no_execution_method`. The launcher must degrade gracefully (see §4). |

### Device notes
- **Odin 3 / Odin 3 Pro / Odin 3 Max:** Snapdragon 8 Elite (Dragonwing Q8), CPU policies 0 and 6 per the API docs' Odin 3 examples; Adreno 830 GPU with tunable max frequency. PServer present. ClusterTune + PULSE + OdinHub all support it.
- **Retroid Pocket 6:** Snapdragon 8 Gen 2 (SM8550 `kalama`), Adreno 740. PServer present; ClusterTune and PULSE officially support it. CPU policy IDs and frequency steps differ from the Odin 3 — always discover via `device.get` / `profile.list`.
- **Chris's DroidDeck use case:** his large underclock for a locked 30 fps maps naturally to either a Large Underclock profile applied at DroidDeck launch, or an `app.set <droiddeck package> autotune=30` assignment (Auto Tune is experimental and must be enabled in ClusterTune settings first). Verify the DroidDeck package name on-device before shipping a preset.

---

## 4. Fallback options if the API is unavailable

In priority order:

1. **ClusterTune not installed → prompt to install it.** Link to the GitHub releases (https://github.com/AurelioB/ClusterTune/releases). The launcher's Performance module should show "Install ClusterTune to enable drive modes" with a direct install link, and re-check on return. This is the primary fallback — the API is free and the app is free.
2. **ClusterTune installed but access not yet granted → guided approval flow.** Trigger one harmless read call (e.g. `profile.list`), catch `access_pending`, and show the user a screen explaining that ClusterTune is asking for permission (notification if the launcher is backgrounded) and to tap Allow. Retry after approval. Never silently swallow `access_denied` — explain and link to ClusterTune Settings → App access.
3. **ClusterTune installed but PServer/root unavailable (`unavailable` / `no_execution_method`) → degraded mode.** Show performance controls as unavailable with the reason string from the API, and offer to open ClusterTune so the user can run its own detection/setup.
4. **No ClusterTune at all → open ClusterTune UI is impossible; offer AYN's own controls instead.** The launcher can still deep-link the user to Android Settings / quick settings for AYN's built-in performance profiles and fan tile (manual user action, not programmatic). Document this as manual-only.
5. **Root-only fallback (only if a device is rooted — currently unknown):** direct sysfs writes or invoking ClusterTune's CLI script via `su`. Treat as unimplemented/unverified; do not build it until root status is confirmed on a real device, and prefer the API even then.
6. **Fan control fallback:** none programmatic. Offer buttons that open PULSE or OdinHub (if installed) for fan settings, clearly labelled as leaving the launcher. Do not fake a fan slider that does nothing.

---

## 5. Recommended integration design

A clearly-bounded **Performance module** inside the launcher, with real integration where it exists and honest fallbacks elsewhere:

```
Launcher
└── Performance module ("Drive modes")
    ├── Detection (on launch / on demand)
    │   ├── Is com.aure.clustertune installed? (PackageManager; declare <queries> for the provider)
    │   ├── Call api.info + profile.list + device.get (off main thread)
    │   └── Record: available?, execution_method, profiles (id+name), CPU policies, GPU support
    ├── Drive modes (user-facing, three modes + Stock)
    │   ├── Chill  → Large Underclock profile (or lowest custom caps)
    │   ├── Balanced → Medium Underclock profile
    │   ├── Beast  → Stock profile (full clocks)
    │   └── Custom → tuning.set with user-picked CPU/GPU caps (sliders snapped to device.get steps)
    ├── Per-game profiles (the killer feature)
    │   ├── In each game's detail page: a drive-mode picker
    │   ├── Stored via app.set <package> <profile|custom|autotune=FPS>
    │   ├── Read back via app.list; clear via app.clear
    │   └── Launch-time behaviour: also call profile.apply when starting a game whose
    │       assignment may not have taken effect yet (e.g. app detection not connected),
    │       and restore the launcher's default mode on return to home
    ├── Live status (read-only)
    │   ├── state.get on resume + ContentObserver for changes → show active profile/mode
    │   ├── Battery % and battery temperature via BatteryManager (standard Android)
    │   └── Explicitly NO live SoC temp / clock / FPS display unless a verified source is
    │       added later (see open questions)
    ├── Fan (honest placeholder)
    │   ├── No slider. A card: "Fan is managed by AYN / PULSE / OdinHub"
    │   └── Buttons: open PULSE / OdinHub if installed; otherwise a note explaining
    │       that ClusterTune doesn't control the fan
    └── Fallbacks / setup flow
        ├── Not installed → install prompt (GitHub releases link)
        ├── access_pending → "Approve in ClusterTune" guidance + retry
        ├── access_denied → link to ClusterTune Settings → App access
        └── unavailable → show reason, offer to open ClusterTune setup
```

**Implementation notes for the build:**
- Copy `ClusterTuneApi.java` from the repo's `api-contract` module (or depend on `com.aure.clustertune:api-contract:1.0.0` via Maven Local) — do not hand-write the authority/method strings.
- All calls off the main thread (they are synchronous Binder calls; the first call can block up to 60 s waiting for user approval).
- Store **profile IDs**, not names (users can rename profiles); resolve names → IDs fresh via `profile.list` at setup and whenever a profile call fails with `profile_not_found` / `ambiguous_profile`.
- Always call `device.get` first on a new device; never hardcode Odin 3 policy IDs (0/6) or frequency steps for the RP6.
- Use `if_revision` conditional writes when applying custom tuning, so a concurrent change (user tweaking ClusterTune directly, an app profile firing) fails cleanly with `conflict` instead of clobbering.
- Handle every documented error code (`access_denied`, `access_pending`, `unavailable`, `profile_not_found`, `ambiguous_profile`, `unsupported`, `apply_failed`, `conflict`) with a user-facing message; never show a raw stack trace.
- Keep the module's scope to what the API proves: frequencies, governors, profiles, per-app assignments. Fan, live temps, and AYN's own profiles are explicitly out of scope until a verified route exists.
- License note: ClusterTune's repo page lists MIT; the `api-contract` file is meant to be copied by client developers. (Third-party listings variously say GPL-2.0 — check the LICENSE file in the repo at build time if redistributing anything beyond the contract file.)

---

## 6. Open questions / things to verify on a real device

1. **APK manifest check (not done):** confirm from the actual manifest whether any activity/intent-filter deep link exists, and whether `ShellApiReceiver` is exported. This needs an APK inspection (e.g. `aapt dump xmltree` on the downloaded APK) — not done here; no live device work was attempted.
2. **DroidDeck package name** for a built-in per-game preset (check on Chris's Odin 3 Max).
3. **Whether AYN's own performance profile + ClusterTune caps interact** (does switching AYN to High Performance override or stack with a ClusterTune underclock?).
4. **SoC temperature readability:** whether `/sys/class/thermal/thermal_zone*` is world-readable on Odin 3 / RP6 firmware, for a future live-temp display.
5. **PULSE 2.0** (announced Nov 2026, "built from the ground up") — check whether it adds any external API; the 1.x line had none that I could find.
6. **ClusterTune version drift:** the wiki documents API v1; re-check `api.info` at build time in case a v2 appears.

---

## 7. Sources

- ClusterTune repo: https://github.com/AurelioB/ClusterTune
- ClusterTune wiki home: https://github.com/AurelioB/ClusterTune/wiki
- API overview: https://github.com/AurelioB/ClusterTune/wiki/API
- API methods reference: https://github.com/AurelioB/ClusterTune/wiki/API-Methods
- Java library / contract: https://github.com/AurelioB/ClusterTune/wiki/Java-Library
- PULSE (fan control, AutoTDP; no public API found): https://github.com/keiretrogaming/pulse
- OdinHub (fan control, TDP, thermal limits via PServerBinder; no public API found): https://github.com/dfdx047/OdinHub
- Calibrate SoC (open-source tuner, fan curves): https://shizustore.com/apps/calibrate-soc
- GameNative power control / PServerDriver (how PServer is used via Binder reflection): https://github.com/compute64bits/hypernative/blob/HEAD/app/src/main/java/app/gamenative/powercontrol/README.md
- Odin 3 review — PServer, profiles, underclocking: https://junubgames.com/ayn-odin-3-review/
- Odin 3 vs Retroid Pocket 6 — tuning apps compared: https://junubgames.com/retroid-pocket-6-vs-ayn-odin-3/
- PULSE 2.0 announcement: https://retrohandhelds.gg/pulse-takes-things-up-a-notch-with-its-2-0-update/
