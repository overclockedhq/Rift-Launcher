# Overclocked Launcher

A gaming-themed Android launcher for handhelds (AYN Odin 3, Retroid Pocket 6
— Android 13+). Landscape-first, in the Overclocked house look: dark
background `#121116`, cards `#1C1B21`, pink accent `#C258A0` (user-changeable
in Settings), monospace uppercase kickers.

## Status (2026-11-30)

- Toolchain installed on the Linux VM; see [TOOLCHAIN.md](TOOLCHAIN.md).
- Project scaffolded (Kotlin + Jetpack Compose, minSdk 33 / targetSdk 34,
  package `com.overclocked.launcher`).
- Build: `./build.sh` (runs `./gradlew assembleDebug` with the VM's network
  workarounds wired up). APK:
  `app/build/outputs/apk/debug/app-debug.apk`.
- **v0.1.1 (2026-11-30)** — fix round from Chris's first on-device test of
  v0.1.0 on his Odin 3 Max: home-navigation fix (state-based screens, no
  NavController), ROM folder linking + real game scanning, shared
  drive-mode card on all three home styles (four-tier ladder with Sport),
  fan slider removed entirely, slim floating dock with center Apps button
  + size/position settings, drawer as a full-screen overlay (X-only
  dismissal), global UI scale, accent colors, Showroom device in Settings,
  personalized greeting.
- **v0.1.2 (2026-11-30)** — fix + feature round from Chris's test of
  v0.1.1 on his Odin 3 Max: physical Home key always returns to the
  launcher home page (HOME intent re-delivery); dock is now a true
  floating pill overlaid on full-bleed content (Standard size / Left
  position are the new defaults); "Up Next" removed, replaced by
  home-screen widgets (clock, photo, pinned game/app, playtime) added
  in Edit Home; Games tab is a grid of compact square console tiles
  (3–8 across, default 7) showing only systems with a linked ROM
  folder; one big parent ROM folder can be linked and its subfolders
  auto-matched to systems; drawer slides up with animation, search on
  the right, real app icons, manual category override (long-press),
  and long-press options menus for games and apps; "Profile name"
  replaces "Your name"; UI scale defaults to 90% (shown as the 100%
  standard); home background picker (built-in colors or a custom
  image); playtime tracking per game/app with totals in the Games tab,
  launch sheet, and a playtime widget. Not installed on any device yet
  beyond Chris's v0.1.1 test. No publishing, no Play release.
- **v0.1.3 (2026-11-30)** — feedback round from Chris's test of v0.1.2
  on his Odin 3 Max (16 items, all from one call):
  1. Stats strip (battery / storage / games) is now a standard element
     on ALL three home styles, front and center under the greeting.
  2. Long-press any home item to edit it right on the home screen.
  3. Add-widgets picker (long-press → edit bar / "+" card, or the
     controller's top button) offers Clock, Photo, pinned Game, pinned
     App, Playtime, Stats strip, and Drive modes.
  4. The custom background applies to the home screen and the Games tab
     only — every other screen keeps the default dark background.
  5. Full-screen setting hides the status bar on the home screen.
  6. On-home editing, no separate Edit mode needed: long-press picks a
     tile up (drag to move), a minus badge in the top corner removes it
     after a confirmation dialog, and every item resizes — including
     each stat individually (battery / storage / games) and the
     drive-mode card, which shrinks to just the four mode options.
  7. Drawer is a tab overlay now: smoother slide-up, rounded top
     corners, slightly see-through, screen behind peeking through.
  8. The category filter row collapses away while scrolling the drawer.
  9. Drawer layout switcher: List / Grid (square tiles) / Compact.
  10. Drawer matches the launcher-mockups drawer: pill search bar,
      "All Apps · N installed · Sorted A–Z" header, mockup pills and
      footer, #141318 surface, 6-column icon grid.
  11. Dock icons are the mockup's SVGs (nine-circles Apps icon, house,
      four-square Library, gear, pencil) with a hairline pill border.
  12. Parent ROM folder is one tap: "Link your ROM folder" auto-detects
      every console subfolder (ES-DE layout: ps2, psp, switch, gc, wii,
      psx, n64, gba, nds, 3ds, dreamcast, saturn, plus separator
      normalization and a nested `roms/` folder), reports what it found,
      and shows detected systems with game counts; per-console linking
      stays as a collapsed fallback.
  13. Tab switches slide horizontally with a fade (never the drawer's
      roll-up), direction-aware, on tabs and home-style changes.
  14. Press/ripple feedback follows the accent color.
  15. RB / LB cycle tabs (Home → Games → Settings → Home).
  16. Controller setting (Xbox 360 / PlayStation / Nintendo) renames
      every button prompt (Y / Triangle / X to add widgets, RB–LB /
      R1–L1 / R–L to switch tabs).
  Gamepad items (Y, RB/LB, controller prompts) are implemented but
  UNTESTED on hardware — Chris to confirm on his Odin 3 Max. Not
  installed on any device yet beyond Chris's v0.1.2 test. No publishing,
  no Play release.
- **v0.1.4 (2026-11-30)** — feedback round from Chris's test of v0.1.3
  on his Odin 3 Max (11 items):
  1. Fluid corner-drag resizing for EVERY home tile/widget on all three
     styles: press-hold to enter edit mode, then grab the visible corner
     handle and drag freely (no more S/M/L stepping). Per-type minimums
     (a stat tile shrinks to one small square), max full grid width,
     sizes persist in DataStore. Handle drag = resize, body drag = move.
  2. Games tab: tapping a console tile opens a floating pop-up overlay
     (drawer-style) with that console's games — no more inline
     scroll-down section. Tap outside or X closes back to the grid.
  3. Parent ROM folder scan goes one level deeper: linking just the
     parent folder now enumerates the game files inside each matched
     console subfolder (ES-DE layout), so games appear with no
     per-console linking. Explicit per-console links still win.
  4. Edit Home is gone from the dock and as a screen (editing is
     long-press on home now). The dock slot is a user-chosen pinned-app
     shortcut (picked in Settings; "+" when unset, opens the app
     picker). Dock: Home / Apps / Games / pinned-app / Settings.
  5. Drive-mode tile is compact by default — ends right after the four
     options (~64dp), no extra empty space; that compact height is its
     resize floor. All three styles.
  6. Drawer is taller at the top and dismisses by swiping down: drag
     the handle bar down, or scroll to the top of the list and keep
     swiping down (overscroll-to-dismiss, 140dp threshold). X stays.
  7. Grid is the default drawer layout (fresh installs / unset values);
     a saved layout choice still wins. List / Compact switch stays.
  8. Tapping a stat tile opens a detail popup (same overlay style):
     battery — low-power shortcut to the Battery Saver page, drain
     graph from recorded samples, open Battery settings; storage —
     used/free/total + usage bar, open Storage settings; games — ALL
     games in one flat A–Z list, tap to launch. (Android does not let
     a third-party launcher flip Battery Saver directly, so the toggle
     is a shortcut to the system page, not a fake switch; per-category
     storage breakdown lives in Storage settings.)
  9. One-tap launch: tapping a game launches it immediately in its
     console's default emulator (settable per console in Settings).
     Per-game override stays in the long-press menu ("Change
     emulator") and beats the console default for that game. No
     default set → the console's built-in default. The old tap →
     picker sheet → Launch flow is gone from the main path.
  10. Long-press a console tile in the Games tab opens per-console
      settings: default emulator, ClusterTune drive mode for that
      console's games, ROM folder — same stored values as Settings
      (single source of truth in DataStore).
  11. Press highlights hug the tile's own shape everywhere: bounded
      ripple clipped to each element's rounded corners — no oversized
      sharp-cornered square overlay on tiles, console tiles, drawer
      rows, or dock buttons.
  Untested on hardware: resize-handle feel, drawer swipe-down feel,
  overlay behavior, parent-folder deep scan against Chris's real
  ES-DE folder, battery graph (needs hours of samples), Settings
  intents landing on the right Odin 3 screens, one-tap launch in
  practice, press-highlight shape visually.
- **v0.1.6 (2026-11-30)** — hotfix round from Chris's test of v0.1.5
  on his Odin 3 Max (versionCode 7):
  1. R2 panel crash fixed (root cause: the panel registered its own
     Bluetooth permission launcher inside the conditionally-composed
     panel and fired it immediately on first composition, before the
     registration effect had run — `ActivityResultLauncherHolder`
     throws "Launcher has not been initialized". The launcher is now
     registered once at the app root and the permission is requested
     only when the Bluetooth toggle is tapped; every toggle read in
     the panel is guarded and degrades instead of crashing, and R2
     first closes any other open overlay).
  2. First-run permissions/setup flow: a guided checklist (default
     home app, notification access, modify system settings, Do Not
     Disturb access, Bluetooth) with a deep-link button per item,
     live status that refreshes on return, re-openable from Settings
     as "Permissions & setup"; skipping never blocks the launcher.
     The R2 panel's notifications section also says plainly when
     notification access is missing, with a button to the grant page.
  3. Battery tile removed from the default home layout — battery %
     and a Wi-Fi symbol now sit in the top bar next to the clock.
     Battery stays addable from the widget picker (shows "Charging"
     or estimated hours left from the drain history; tap opens the
     battery sheet). Existing installs that already had the tile keep
     it (one-time migration).
  4. SteamGridDB diagnostics: per-failure-class results (key
     rejected / no match / no artwork / network error / HTTP code),
     a "Test key" button next to the API key field, a persisted
     verified checkmark ("✓ Verified" / "Set — key rejected" /
     "Set — not tested") that re-validates when the key changes, and
     a key-first validation in Scrape All so a rejected key aborts
     before looping. Root cause found for the 0/71 with a fresh key:
     the autocomplete term was URL-encoded with `+` for spaces,
     which is only valid in a query string — the term goes in a URL
     path segment, so multi-word titles matched nothing. Now encoded
     as `%20`. The key field is plain visible text now (no masking).
  5. Artwork gets its own full screen: per-game rows with artwork,
     progress, view / pick / re-scrape per game and per console,
     platform selection (all or individual platforms with games),
     region/language preference (US / EU / JP / ROK — prefers grids
     in the region's languages, falls back to the first grid),
     clear-downloaded-media with a confirm step, and richer metadata
     on the game detail sheet (description, HowLongToBeat main /
     main+extras / completionist times and review score, genre, year,
     developer/publisher, players). Fields stay blank when a source
     has nothing — nothing is invented; a standalone critic rating
     needs its own keyed source and is left blank, said so in the UI.
  6. Platforms screen in Settings: all supported platforms (ES-DE
     set + Steam/PC), per-platform ROM folders — add, change, or
     remove folders anywhere the picker can reach (internal, SD,
     external SSD), multiple folders per platform, parent-folder
     matches kept in sync. Removing/changing a folder updates the
     Games tab (a platform with no games stops showing).
  7. Fully immersive: the gesture navigation bar and its pill are
     hidden as well as the status bar, so the dock is never cut off.
     Escape: swipe from an edge reveals the system bars transiently;
     the physical Home key returns to the launcher home. Re-applied
     on every resume.
  8. Focus navigation skips the greeting top bar entirely (long-press
     is a pointer gesture now, no focus node) on all three home
     styles — stick navigation only moves between clickable tiles
     and controls.
  9. GIF live wallpapers actually work: the file is validated at
     pick time (undecodable files are refused with a toast instead
     of saving silently), and the animation is started in the
     AndroidView update right after the drawable is attached, so it
     can no longer start before attach and freeze on the first frame.
     Offered in wallpaper settings as "Live wallpaper (animated GIF)".
  10. Dock auto-hide is Cocoon-style now: when the timer fires the
      dock slides down and disappears, leaving just a thin strip at
      the very bottom (launcher-drawn, not the system gesture bar);
      tap, hover, or stick-down focus onto the strip pops the dock
      back up with a smooth slide, and while hidden the home content
      expands slightly into the freed space. Plus a dock
      transparency slider in Settings (25–100% opacity, applies to
      the dock and its strip).
  Untested on hardware: the actual R2 crash repro (only Chris can
  confirm it is gone), each permission grant round-trip, the setup
  flow on a fresh install, Test-key against his key, scrape-all
  result counts, dock strip reveal by stick-down, GIF animation on
  device, focus skipping the greeting bar.
- **v0.1.7 (2026-11-30)** — hotfix round from Chris's test of v0.1.6
  on his Odin 3 Max (versionCode 8):
  1. SteamGridDB connectivity fixed — root cause was the manifest:
     `AndroidManifest.xml` had no `android.permission.INTERNET`,
     so Android blocked every network request and Test key reported
     "unable to reach SteamGridDB" while scraping found 0/71, even
     with a valid key. The client code itself was correct (HTTPS
     base URL, Bearer auth, %20 path encoding from v0.1.6). The
     permission is now declared; no other network permission was
     missing (ACCESS_NETWORK_STATE was already there) and there is
     no network-security-config / cleartext restriction in the way.
  2. Permissions & setup screen now paints its own opaque
     background (`OverclockedColors.Background`). It is a bare
     overlay on the home content and its root Column had no
     background modifier, so the home screen showed straight
     through it. The dock transparency slider is untouched — it
     only tints the dock's own Surface. Content on the screen is
     unchanged.
  3. Drawer swipe-down now tracks the finger 1:1. The 0.1.6 drawer
     had a `LaunchedEffect` + 180ms delay + `animateTo(0f)` that
     snapped the sheet back mid-drag, dismiss fired during the
     drag, and the threshold was 15% of the (short) screen height
     in landscape. It now copies the working console pop-up
     (`OverlaySheet`): drag only `snapTo`s, the release decision
     dismisses only past 15% of the drawer's own height or on a
     downward flick over 800 px/s, otherwise it springs back.
     Tile sheets already use `OverlaySheet` and were correct.
  4. "Modify system settings" can now be granted — the manifest
     was missing `WRITE_SETTINGS` (the code was already correct:
     `Settings.System.canWrite` + `ACTION_MANAGE_WRITE_SETTINGS`).
     Audit added `ACCESS_NOTIFICATION_POLICY` (DND toggle needs
     it to be grantable) and `ACCESS_WIFI_STATE` (the Wi-Fi toggle
     read throws without it, so it always showed off). Every other
     permission the setup flow asks for was already declared or
     needs no manifest entry (ROLE_HOME, notification-listener
     service, `BLUETOOTH_CONNECT`, `QUERY_ALL_PACKAGES`,
     `ACCESS_NETWORK_STATE`).
  5. Dock order is now Home, Games, Settings, Apps (Apps last).
     RB/LB cycling already only covers Home / Games / Settings,
     so it now runs clean with no skip; Apps still opens the
     drawer, only its position changed. Auto-hide and dock
     transparency unchanged.
  6. Hidden dock reachable by analog stick + content expands.
     Root cause of the stuck focus: all three home styles had an
     invisible 48dp `Spacer` with `combinedClickable` at the
     bottom of home content — an empty tile slot that created a
     focus node, so stick-down landed on blank space and never
     reached the dock strip. It now uses the greeting-header
     pattern (`.focusable(false)` + `detectTapGestures` for the
     long-press), so touch long-press still works but no focus
     node exists. The minimized strip is now the last focus stop:
     a DPAD_DOWN key interceptor (when the dock is hidden and no
     overlay is open) tries `moveFocus(Down)` and, if nothing is
     below, focuses the strip, which restores the full dock; on
     restore, focus moves to the Home dock item so stick-up
     returns to content. While hidden, each home style spreads
     its sections 8dp further apart into the freed space and
     shrinks back when the dock returns.
  7. Every tile is draggable anywhere, in any direction, on all
     three home styles — including the top-bar stats tiles
     (battery / storage / games), which were confined to a
     horizontal-only strip. Stats can now be dragged down out of
     the strip into the widgets flow (as a STAT widget) and back
     up; pinned apps can drop out of their row into the widgets
     flow (as an APP widget) and back; widgets can escape upward
     into the strip / pinned row. Dragged tiles follow the finger
     freely in 2D (not cell-by-cell), snap to the grid on drop,
     and tiles in the way shift aside. Fixed furniture stays put
     (device visual, hero card, Essential clock, jump-back-in
     card, drive-mode card).
  8. R2 quick-settings panel redesigned (Cocoon style): no longer
     a full-screen sheet — a compact floating panel anchored
     top-right under the status area (max 420dp wide, 85% of
     screen height, scrollable) that slides in from the right and
     unfolds downward out of the status bar (280ms
     FastOutSlowInEasing). Toggles are 56dp circular icons in a
     4-across grid (hand-drawn glyphs: Wi-Fi, Bluetooth, airplane,
     DND, Battery Saver, keep-screen-on) instead of full-width
     rows. Long-press a toggle opens a small in-panel quick menu
     for that setting (Wi-Fi's system action is the compact Wi-Fi
     panel, never the full Wi-Fi settings screen); DND's menu has
     All sounds / Priority only chips when policy access is
     granted. Notifications sit underneath the toggles in the
     same panel. All toggle behavior and honest limits from
     0.1.5/0.1.6 are unchanged; the R2 button itself is untouched.
  9. New Tile transparency setting in Settings (slider 0–100%,
     "Reset to solid"), separate from the existing Dock
     transparency slider. It tints only tile backgrounds
     (home-screen tiles, Games tab tiles, stat cards, widget
     cards) via a tile-only alpha (`LocalTileAlpha`) that is
     provided around the Home and Games branches only — screens,
     sheets, dialogs and the Permissions & Setup screen never see
     it, so their backgrounds stay solid opaque regardless.
  Untested on hardware: Test key / Scrape All against Chris's key
  (the real verification — should now show ✓ Verified), setup
  screen background visually opaque on device, drawer swipe-down
  1:1 tracking on device, "Modify system settings" grant
  round-trip, stick-down dock restore from the bottom of the
  focus chain, stat/pinned/widget cross-section drags, R2 panel
  entrance + long-press menus + notifications layout, tile
  transparency slider range.

## Screens

| Route | What it is |
|---|---|
| Home — Showroom | Personalized greeting, stats strip (battery / storage / games) front and center, device visual placeholder (device picked in Settings — Odin 3 / Retroid Pocket 6, name never shown on the home screen), jump-back-in card from the scanned library, pinned-apps row, home widgets, drive-mode card. Long-press any item to move / resize / remove it right here. |
| Home — Now Playing | Greeting, stats strip, big hero game card, home widgets, drive-mode card. No "Up Next" list (removed v0.1.2) and no fan slider. Long-press any item to move / resize / remove it right here. |
| Home — Essential | Greeting, stats strip, big live-ticking clock, date, four big tiles (first four pinned apps, or shortcuts to Apps/Games/Drawer/Settings), home widgets, drive-mode card. Long-press any item to move / resize / remove it right here. |
| Apps (drawer) | Tab overlay over the screen you're on (rounded top corners, slightly see-through, screen behind peeking through; X, handle swipe-down, or overscroll at the top dismiss it). Smoother slide-up. "All Apps · N installed · Sorted A–Z" header with a pill search bar, layout switcher (List / Grid / Compact — Grid is the default), category filters (All / Emulators / Game Apps / Media / Tools) that collapse away while scrolling, and a footer strip. Every launchable app A–Z via PackageManager, with its real icon, search field on the right, PIN button adds an app to the home screen. Long-press an app for options (open, pin, set category, app info, uninstall); the manual category override persists and beats auto-categorization. |
| Games (library) | One-tap parent ROM folder ("Link your ROM folder"): pick one folder and every console subfolder is auto-detected (ES-DE layout) with a toast reporting what was found; detected systems show with game counts, and games are scanned one level inside each matched subfolder — no per-console linking needed (explicit per-console links still win). Real ROM scanning: link one parent ROM folder (subfolders auto-matched to systems by name) or a folder per console via the Storage Access Framework (fallback for unusual layouts, in Settings); the library is built from the scan, titles from filenames, placeholder tiles (no box-art lookup yet). PC is not shown (PC games launch through DroidDeck, not ROM folders). Compact square console tiles (3–8 across, Settings, default 7); only systems with a linked folder appear. Tapping a tile opens a pop-up overlay with that console's games; tapping a game launches it immediately in its console's default emulator (per-game override in the long-press menu, "Change emulator"). Long-press a console tile for per-console settings (default emulator, ClusterTune drive mode, ROM folder); long-press a game for options (play, change emulator, pin to home, emulator info, open file, hide); hidden games live in their own section with Unhide. Empty state explains how to link a folder when none are linked. |
| Settings | Home-style picker, Showroom device dropdown (only when Showroom is active), profile name ("Hello, [profile name]" greeting), global UI scale slider (90% is the standard, shown as 100%; range 80–120%), accent colors (8 presets + custom RGB picker), dock size (Compact/Standard/Large, default Standard) and position (Left/Center/Right, default Left), dock shortcut (pick the app for the dock's pinned-app slot, or remove it), per-console settings (default emulator + ClusterTune drive mode per ROM system), games-grid columns (3–8), home background (built-in colors or a custom image; home screen and Games tab only), full-screen home toggle (hides the status bar on the home screen), controller style (Xbox 360 / PlayStation / Nintendo — renames button prompts), ROM folder linking ("Link your ROM folder" one-tap parent + detected systems, per-console fallback) + rescan, about card. |

Home styles are user-switchable (Settings) with a persisted default
(Showroom). Pinned items, home widgets, home style, per-game emulator choices, per-console
default emulators and drive modes, dock pinned app, battery samples, UI scale,
accent color, profile name, Showroom device, dock size/position, games-grid columns,
home background, linked ROM folders (parent + per-console), scan results, hidden games,
per-game drive modes, playtime totals, and manual app-category overrides persist in DataStore
(`overclocked_launcher` preferences).

## ClusterTune

`com.overclocked.launcher.clustertune` is a **real API v1 integration** now
(implemented 2026-11-30), built on the documented public API in
`research/clustertune.md`. The contract constants are a faithful Kotlin port
of `ClusterTuneApi.java` from the repo's `api-contract` module
(`com.aure.clustertune.api.contract.ClusterTuneApi`); the client
(`ClusterTuneClient`) calls `content://com.aure.clustertune.api` via
`ContentResolver.call()`, always off the main thread. Nothing here is
invented — every method name, URI, extra, reply key, and error code comes
from that contract and the wiki's API-Methods reference.

What is real:

- **Detection** — `ClusterTune.detect()` reports NotInstalled /
  AccessPending / AccessDenied / Unavailable (with the API's reason) /
  Ready (execution method + profiles), via one `profile.list` call.
- **Drive modes** — the shared drive-mode card (on all three home styles)
  applies Chill → Large Underclock, Balanced → Medium Underclock,
  Sport → Small Underclock ("Sport" is the working label for the third tier,
  easy to rename), Beast → Stock, resolving profile IDs at runtime via
  `profile.list` per device (never hardcoded Odin 3 IDs). Resolution is
  staged — exact name, then keyword/short-name, then frequency ordering
  only when max-CPU data exists — and returns null rather than guessing,
  so a mode with no matching profile reports "not supported" instead of
  silently applying the wrong one (the v0.1.0 Chill→Medium bug).
  Resolved IDs are cached in memory and re-resolved on
  `profile_not_found`. Detection re-runs on every resume, and the card
  always renders with an honest status (Ready / waiting for approval /
  denied / not installed / unavailable) — it can never silently vanish.
- **Per-game drive modes** — the game launch sheet lets each game carry
  its own drive mode (or Default = follow the global mode), persisted in
  DataStore and applied when that game launches. Note: this uses
  `profile.apply` at launch time, not ClusterTune's per-app `app.set`
  (which is per *emulator package*, so it would leak across games in the
  same emulator). `setGameDriveMode` / `setGameAutoTune` / `clearGameProfile`
  (`app.set` / `app.clear` wrappers) exist in the client but are not wired
  into the UI.
- **Live state** — the toggle reads the applied mode back via `state.get`
  and stays in sync through a `ContentObserver` on the API provider (no
  polling); if another app (or ClusterTune itself) changes the profile, the
  toggle follows.
- **One-time approval** — the first API call triggers ClusterTune's
  "Allow <launcher> to control ClusterTune?" prompt (up to 60 s wait, handled
  off the main thread). Pending/denied states show guidance text in the UI:
  answer the notification/dialog, or re-allow in ClusterTune Settings →
  App access. Not installed → an "Install ClusterTune" button opens the
  GitHub releases page.
Still placeholder / out of scope:

- **Fan control is not part of ClusterTune**, and no public API was found
  for PULSE or OdinHub either — so the launcher shows NO fan slider at
  all (removed entirely in v0.1.1), not even a disabled one.
- Live temperature / clock / FPS telemetry is not in the API (`state.get`
  returns frequency *limits*, not live readings) — not implemented.
- AYN's own Standard/Performance/High Performance profiles have no public
  API — not implemented.
- Custom drive modes (user-picked CPU/GPU caps via `tuning.set`) are not
  built yet; the client pieces exist.

## Design tokens

- Background `#121116`, card `#1C1B21`, elevated card `#24232B`, pink `#C258A0`
  (dim `#8A3E72`), text `#F2F0F5`, muted `#9A98A6`.
- Kickers/labels: monospace, bold, uppercase, letter-spaced.
- Launcher icon is a placeholder gauge mark (`res/drawable/ic_launcher_foreground.xml`);
  swap in the real Overclocked gauge logo later.

## Known placeholders / next steps

- Device visual in Showroom is a placeholder silhouette; real device renders later.
- Game library uses placeholder tiles (no box-art lookup yet).
- Drag-and-drop home editing is up/down buttons for now.
- No on-device testing of v0.1.1 done yet: install the debug APK on an Odin 3 / RP6,
  set it as the default launcher, and verify the drawer overlay, ROM folder
  linking + scanning, game launching, dock size/position, UI scale, accent
  colors, and ClusterTune detection on real hardware. The ClusterTune
  integration is untested against a real ClusterTune install — first
  on-device check should be the one-time approval flow and the drive-mode
  card on all three home styles.
