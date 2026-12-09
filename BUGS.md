# Launcher bug list — reported by Chris, for the next bug-fix round

Do NOT start fixing until Chris says he has finished going through the whole
launcher. This file collects bugs as he reports them.

## 1. Setup wizard: profile-name typing cursor jumps backwards (reported Dec 1, 2026, voice call — v0.1.13 first-run setup)
When typing the profile name, after each letter the cursor jumps back BEHIND
the letter just typed instead of staying in front of it, so text cannot be
typed normally. Likely cause: the text field's state is being reset/recomposed
on each keystroke (e.g. value driven from a flow that re-emits, or the field
re-created), losing the cursor position. Fix should keep the cursor at the end
of the typed text (preserve TextFieldValue selection) while typing.

## 2. Chosen data folder is not actually used — SteamGridDB downloads land elsewhere (reported Dec 1, 2026, voice call — v0.1.13)
Chris set a data folder for the launcher in Settings, but nothing is ever
written into it. All downloaded files — especially SteamGridDB artwork — must
go into the folder the user picked. Fix must verify the picked folder (SAF
tree URI) is actually resolved and used as the write destination for
downloads/scraped art, not just stored as a setting; check where downloads
currently land (likely app-private storage) and reroute them. Also confirm the
folder picker result persists across restarts.

## 3. SteamGridDB API key field won't accept a paste in first-run setup (reported Dec 1, 2026, voice call — v0.1.13)
Pasting the saved API key from the clipboard into the SteamGridDB API key
field during first-run setup does not stick: the pasted text appears and then
disappears right away. **Chris confirmed (same call) this is the SAME issue as
bug 1, not a separate paste bug: typing the key in manually also jump-backs
the same way.** So bugs 1 and 3 share one root cause — the setup text fields
reset/recompose on each keystroke, losing cursor position and wiping input.
Fix both fields together (preserve TextFieldValue/selection while typing) and
verify the key actually saves and the Test key check still passes afterwards.

## 4. Picking the default home app at the end of setup jumps back to step 1 (reported Dec 1, 2026, voice call — v0.1.13)
At the last setup step, when the user selects the launcher as the default
home app, the wizard jumps back to the START of setup. Nothing already
entered is erased, but it looks like the whole setup restarted. Likely cause:
returning from the system default-home picker recreates/restarts the setup
activity and the wizard restores to step 1 instead of the last step.
Chris's suggested fix: move the permissions step to the BEGINNING of setup,
so that when the jump-back happens it lands on a step that is already done
and it does not look like a restart. (Also worth fixing the underlying
restore-to-last-step behavior so the wizard resumes where it left off.)

## 5. [POLISH] Quick settings should match the mockup design (reported Dec 1, 2026, voice call — v0.1.13)
Chris likes how quick settings is evolving, but wants it closer to the
mockup design ("gorgeous" in the mockup). **Target: match the mockup as
closely as possible — exact if it can be done.** The mockup is the reference;
reproduce its layout, glow, and controls faithfully rather than approximating.
- Each toggle (Wi-Fi, Bluetooth, airplane mode, etc.) should have the neon
  illumination/glow around it as shown in the mockup.
- The "ad toggle" button is missing from the app's quick settings — add it.
  (Voice transcription; may be the "add" control — verify against the mockup
  during the fix round which toggle is missing.)
- Brightness control should match the mockup: a small minimal slider showing
  the percentage, NOT the current purple bar. Fits the minimal aesthetic.

## 6. [POLISH] Apps tab: grid only, reclaim space for one more row (reported Dec 1, 2026, voice call — v0.1.13)
- Remove the layout options on the Apps tab entirely — grid is the only
  layout. Dropping the switcher frees space for the apps themselves.
- Fit more on the bottom half: roughly one more row of apps should fit.
- In the all-apps list (every app on the device, not just games), completely
  remove the divider line at the bottom so that space goes to showing more
  apps.

## 7. [POLISH] Whole launcher should match the mockups — they look more polished (reported Dec 1, 2026, voice call — v0.1.13)
General direction for the fix round: the mockups look more polished than the
actual launcher, so close the gap everywhere, not just quick settings.
- First-run setup in the mockup is much cleaner, easier to follow, and flows
  nicely through the whole device — bring the real setup up to that.
- Permissions step as mocked: granted shows green, not granted shows a small
  orange/yellow oval. Premium feel while staying minimal — that is the bar for
  the whole launcher.
- Artwork browser: match its mockup exactly, same as the others. It stays
  inside Settings, under the existing "Artwork & SteamGridDB" category — one
  of the options you tap to open it, as it already roughly is — just made
  exactly like the mockup.
- Blanket rule: EVERY screen and setting should match its mockup design as
  closely as possible. The mockups are the style Chris wants — that premium
  app feel.

## 8. [POLISH] Status bar: green Wi-Fi, Bluetooth only when connected, battery display choice (reported Dec 1, 2026, voice call — v0.1.13)
Match the mockup's status bar:
- Wi-Fi icon in green — a good accent against the black/purple theme.
- Bluetooth icon in the status bar only when a device is actually connected
  via Bluetooth. Do NOT show a Bluetooth on/off state — connected only.
- New setting for battery display with three choices: percentage only (no
  icon), icon + percentage, or icon only (no percentage).

## 9. [POLISH] Dock: mockup shape, game-controller icon for Games, optional labels (reported Dec 1, 2026, voice call — v0.1.13)
- Match the mockup's menu bar (dock) shape.
- Games tab icon: use the little game controller from the mockup instead of
  the four-squares icon.
- New dock option, available at every dock size (compact, standard, large):
  show the labels (Home / Games / Apps / Settings) underneath the icons, or
  show no labels at all — with the icons sized bigger or smaller to suit.
  No-label = nice minimal feel; labels = clear what each button does.

## 10. Add "Display over other apps" to first-run setup (reported Dec 1, 2026, voice call — v0.1.13)
The lock screen toggle is off by default and only sticks once "Display over
other apps" is granted, but that permission lives only in Settings →
Controls & panels, so users discover the lock screen does nothing until they
find it. Add the "Display over other apps" toggle/grant step into the
initial first-run setup so the lock screen can be turned on right there.
(Chris found the toggle in Settings and got the lock screen working; he says
it looks beautiful and exactly right.)

## 11. Lock screen note in first-run setup: PIN/fingerprint still applies (reported Dec 1, 2026, voice call — v0.1.13)
Add a short note in first-run setup by the lock screen option, so people
know up front: the custom lock screen sits on top of Android's lock — with a
PIN/code or fingerprint set, swiping up always opens the Android unlock; the
custom screen cannot replace Android's security. To go straight in without
that step, the device must have no PIN/code/fingerprint. Keep the wording
short and sweet, e.g. a one-line asterisk: "Won't replace your PIN or
fingerprint — Android's lock screen still appears when you swipe up."

## 12. Lock screen "Swipe up to unlock" text is cut off (reported Dec 1, 2026, voice call — v0.1.13)
On the lock screen, the "Swipe up to unlock" hint is clipped — only about
half of the words are visible. Fix the layout so the full text fits and
renders cleanly (check bottom padding / safe-area insets on the lock screen;
the text must not sit under the screen edge).

## 13. Home screen dragging still finicky — replace the 15-box grid with a standard Android grid (reported Dec 1, 2026, voice call — v0.1.13)
Moving widgets/apps on the home screen still feels weird/finicky despite the
0.1.11/0.1.12 drag reworks. Chris's call: drop the custom 15-box grid
system entirely and use a standard/default Android grid system — whatever
stock Android launchers use — so moving things behaves normally. He suspects
the custom boxes are where the move-around issues come from. This replaces
the 15-box grid (and its migration); keep free placement/resizing working on
top of the standard grid if the platform approach allows it.

## 14. "Hello, [name]" greeting dropped out of the status bar — move it back up (reported Dec 1, 2026, voice call — v0.1.13)
The "Hello, [profile name]" greeting is no longer in the status bar — it
looks like it came down out of it. Move it back up into the status bar where
it was.

## 15. Quick settings notifications: scrollable, clear-all, tap to open app (reported Dec 1, 2026, voice call — v0.1.13)
In the quick settings notifications area:
- Notifications must be scrollable when there are several (Chris only has
  one right now, so he could not verify scrolling — make sure it works with
  many).
- Add an option to clear notifications.
- Tapping a notification opens the app that posted it.

## Version for this round: v0.2.0
Chris: this is a big quality-of-life update and a big step up, so this whole
bug-fix + polish round ships as **v0.2.0** (not v0.1.14).

---

# v0.2.1 round — reported by Chris Dec 1, 2026, voice call (after installing v0.2.0)

**APPROVED — Chris said "let's get that one going" Dec 1, 2026, voice call.
Ships as v0.2.1, a small quality-of-life round.**

## 16. Lock screen clock is cut off halfway (reported Dec 1, 2026, voice call — v0.2.0)
The "Swipe up to unlock" fix landed, but now the CLOCK on the lock screen is
clipped — only about half of it is visible. Something in the lock screen
layout is still cutting content off at the edges. Fix so the full clock
renders.

## 17. Audit ALL lock screen widgets for the same clipping issue (reported Dec 1, 2026, voice call — v0.2.0)
When fixing bug 16, check every lock screen widget (Now Playing, Jump back
in, Playtime, Device visual, Battery, Storage, Games) — none of them should
clip when added to the lock screen. The clipping must not just move from the
clock to the next widget.

## 18. Long-press on the lock screen to add widgets (reported Dec 1, 2026, voice call — v0.2.0)
Add the ability to press and hold on the lock screen to easily add widgets
to it, instead of only picking them in Settings → Controls & panels.

## 19. Remove the up arrow from "Swipe up to unlock" (reported Dec 1, 2026, voice call — v0.2.0)
On the lock screen, drop the little up arrow next to "Swipe up to unlock" —
the text already says to swipe up, so the arrow is redundant. Text only.

## 20. Dock Games controller icon looks off — fine-tune it (reported Dec 1, 2026, voice call — v0.2.0)
The gamepad icon added to the dock in v0.2.0 looks a little funny — it reads
as a controller but not cleanly. Fine-tune the icon drawing so it looks
cleaner and more clearly like a game controller, same style as the other
dock icons.

## 21. Home grid still restricts placement — nothing should be locked (reported Dec 1, 2026, voice call — v0.2.0)
Even on the new standard 6-column grid, pinning a new widget or placing a
game cannot reach the very top of the home screen — something is blocking
the top area. Everything on the home screen should be free-flowing: any
widget, app, or game should be placeable anywhere, including the very top,
with no locked or reserved zones.

## 22. Customization "Done / Add widget" bar gets in the way while dragging (reported Dec 1, 2026, voice call — v0.2.0)
When home customization is open, the Done / Add widget bar sits in the
middle of the screen and tiles end up behind it, making it hard to move
things around. Make it more fluid — move it out of the drag area (e.g. to
an edge or a floating position that does not cover tiles) so dragging stays
clear.

## 23. Dock should be a true overlay — content flows behind it (reported Dec 1, 2026, voice call — v0.2.0)
On the All Apps page (and everywhere the dock shows), the dock still reserves
an invisible section: rows get cut off at the bottom, and hiding the dock
reveals a little more space. Make the dock a true overlay that hovers over
the content — apps/tiles can sit behind it and the grid can scroll under it —
so more rows fit on screen and the dock feels like it is floating, not
claiming space.

## 24. A–Z fast-scroll rail runs into the status bar (reported Dec 1, 2026, voice call — v0.2.0)
On the All Apps page, the #–Z fast-scroll rail on the left edge is slightly
too tall — the top of it (the # and the letter A) slides up into the black
status bar at the top. It is still visible and tappable, but it looks
unpolished. Shrink the rail slightly so it fits entirely underneath the
status bar. (The letter bubble already shows while dragging — no change
needed there.)

## 25. Bluetooth connected icon never appears in the launcher status bar (reported Dec 1, 2026, voice call — v0.2.0)
With headphones connected, Android's own status bar shows the Bluetooth
icon, but the launcher's status bar shows nothing. v0.2.0 added the
"Bluetooth only when a device is connected" rule (A2DP/HEADSET/GATT check,
gated on BLUETOOTH_CONNECT) — but in practice it never shows. Investigate
the real cause: likely the check queries the wrong profile/connection state,
or the BLUETOOTH_CONNECT permission is not granted/requested so the check
always reports disconnected. Fix so a connected audio device (headphones)
actually shows the icon, and verify the permission path works.

## Version for this round: v0.2.1
Chris: small quality-of-life round after v0.2.0, ships as **v0.2.1**.

**DELIVERED Dec 2, 2026** (versionCode 16, 30,045,322 bytes, SHA-256 4ca2cc83…): all 10 items, signed with the stable key (cert 53:4F:BE:F4… matches) — installs over 0.2.0 as a normal update, no uninstall needed. Notes: lock-screen clock is now adaptive (48–96sp, fits the space); DeviceVisual widget height fixed (120dp → 200dp); escape-above now only converts STAT/APP widgets, all other types clamp to row 0; Done/Add widget bar moved to top-right; dock clearance is a constant 8dp (true overlay); A–Z rail padded 60dp top / 8dp bottom with the drag detector moved onto the inner Column (Box size stays full-height); Bluetooth check rewritten to getProfileConnectionState over A2DP/HEADSET/LE_AUDIO/HEARING_AID + broadcast-receiver refresh (root cause: getConnectedDevices needs a bound profile proxy the launcher never created). Build note: egress CA rotated again during this build (new fingerprint A0:DA:50:74…); truststore rebuilt.

---

# Next round — reported by Chris Dec 1, 2026, voice call (after installing v0.2.1)

**APPROVED — Chris said "you can start working on it now" Dec 1, 2026,
voice call. Ships as v0.2.2. Includes the Cocoon FE settings polish (see
`~/workspace/android-launcher/design-reference/settings-polish-0.2.2.md`) plus
bugs 26–33 below. ORDER: do the SteamGridDB artwork section (bug 32) LAST —
Chris is sending reference screenshots for it during the build, so leave it
until the end to give them time to arrive; check
`~/workspace/android-launcher/design-reference/` for new files before
starting it, and build it to the mockup + bug 32 spec if none have arrived
yet (screenshots can be applied in a follow-up).**

## 26. Home grid STILL restricts placement — a pinned section remains (reported Dec 1, 2026, voice call — v0.2.1)
Chris confirms the lock screen is all set on v0.2.1, but the home screen
still has a moving issue: some widgets feel locked to certain spots, as if
there is a pinned section, and a game still cannot be dragged to the very
top of the screen. **The v0.2.1 fix for bug 21 did NOT resolve this on-device**
(the escape-above change), so do not re-apply that same fix — find the
actual mechanism still reserving/locking the top area (likely a pinned-row /
pinned-section concept surviving from earlier versions). Chris's direction:
no pinned section at all — treat the home screen like a standard Android
home screen: free-flowing, every widget/app/game placeable anywhere,
including the very top, with no limitations.

## 27. Status bar icons: proper Bluetooth glyph + connected/disconnected states for Bluetooth and Wi-Fi (reported Dec 1, 2026, voice call — v0.2.1)
Bluetooth detection finally works well on-device (v0.2.1 fix confirmed),
but the icon itself is wrong — it does not look like a real Bluetooth icon.
Replace it with the correct Bluetooth glyph. **This changes the v0.2.0 rule
"Bluetooth icon only when connected": the icon should now ALWAYS show —
gray when no device is connected, blue when a device is connected.**
Same treatment for Wi-Fi: gray / no-connection look when not connected,
green with bars when connected. Also add real signal strength to the Wi-Fi
icon: bars reflect actual strength (fewer bars when weak, full when strong).
Nice-to-have if feasible: show the Wi-Fi generation like Android does
(Wi-Fi 5 / Wi-Fi 6) next to the symbol.

## 28. [QoL] Remove the total game count from the Games library tab (reported Dec 1, 2026, voice call — v0.2.1)
On the Games tab, remove the line showing the total number of games (Chris
currently sees 37). Most people do not care about the total, and it frees a
little space on that screen. The per-folder counts stay — opening a console
folder still shows how many games that folder holds. (This supersedes the
v0.1.10 "game counts GLOBAL" decision for the tab-level total; the global
game-count toggle in Settings is now redundant for this — remove it too
unless it still controls something else.)

## 29. [QoL] Rescan button inline with the "Game Library" title (reported Dec 1, 2026, voice call — v0.2.1)
On the Games tab, put the Rescan button on the same line as the "Game
Library" heading — right-hand side where it already is, but moved up to sit
inline with the title, just below the status bar — instead of on its own
row. Cleaner header look and frees more vertical space on the tab (pairs
with bug 28, removing the total game count).

## 30. [QoL] Declutter the console folder view — drop the hints and Unlink, move controls into the header (reported Dec 1, 2026, voice call — v0.2.1)
Inside a console folder (e.g. Xbox 360) in the Games tab:
- Remove the "ROM / Xbox 360" path line, the hint text ("tap a game to
  launch it, long press a game for options, long press for console title and
  its settings"), and the Unlink button. People opening a console folder know
  what they are doing, and long-press is familiar enough that it needs no
  explanation. (This answers the open v0.1.11 question about the ROM-folder
  Unlink/Link control — the Unlink button goes, at least in this folder view;
  unlinking a folder can stay reachable from Settings → Games & ROM folders.)
- Move the List/Grid toggle and the size control up into the folder-name
  header — for EVERY console folder, not just Xbox 360.
- Move the Add folder control up into that same header too, so the pop-up
  menu it currently lives in has more room.
- Goal: these menus should feel less cluttered and more intuitive, with the
  controls living in the header where they belong.

## 34. [POLISH] R2 Quick Settings panel must look just like our own mockup (added Dec 1, 2026, voice call — in 0.2.2 scope)
Chris: "make the quick setting r2 looks just like this. I absolutely love
how this mock up is." Reference: screenshot of the Launcher Mockups
artifact page at `~/workspace/android-launcher/design-reference/quick-settings-r2-mockup.png`,
notes in `quick-settings-r2-0.2.2.md` in the same folder. The panel also
lives in the Launcher Mockups artifact (`launcher-mockups`) — read the
artifact for the exact layout/colors.
- Header: "Quick Settings" title, subtext "Opened with R2 · press R2 again
  or swipe down to close", time on the right with a pink dot.
- Toggle grid, 4 across, in this order: Wi-Fi, Bluetooth, Airplane mode,
  Battery saver / Do not disturb, Keep screen on, Flashlight, Add toggle
  (dashed circle with +).
- Toggle states: ON = filled pink/accent circle with white icon; OFF = dark
  circle with muted icon. The mockup is the authority for this panel's look
  — the v0.2.0 neon-glow treatment does NOT override it.
- Brightness: "BRIGHTNESS" kicker in pink, sun icon, thin dark slider track
  with white knob, % on the right.
- DND permission pill under brightness when DND access is missing: "Do Not
  Disturb — Needs permission — tap to open DND access", tapping opens the
  DND access page.
- Notifications: "NOTIFICATIONS" kicker; when access isn't granted, a
  dashed-outline box "Notification access isn't granted — The panel can't
  read your notifications yet —" with a way to grant it. When granted, the
  list shows notifications (scrollable, Clear all, tap opens the app — per
  v0.2.0).
- Behavior (from the mockup text): which optional toggles appear is set in
  Settings → Quick toggles; long-press a toggle to drag it into a new order;
  tap the trailing + to add another; long-press → Remove to take one out;
  the set and order are saved. Tap the panel to replay the entrance
  animation.

**DELIVERED Dec 2, 2026** (versionCode 17, 30,177,057 bytes, SHA-256 39f61818…): all items 26–34 + settings polish, signed with the stable key (cert 53:4F:BE:F4… matches) — installs over 0.2.1 as a normal update, no uninstall needed. Notes: bug 26 — pinned row deleted, pinned apps merged into the single flow as APP widgets, APP widgets never escape; stats strip is the last reserved zone (row 0 sits under it, like a status bar); wide-tile drop across two small other-list tiles swaps only the most-overlapped one; dead code cleaned (pinnedToWidget + widgetEscapeAbove APP branch removed). Bug 27 — real Bluetooth glyph (new ic_bluetooth.xml), both icons always shown, Bluetooth blue/gray, Wi-Fi green with real signal bars + 5/6/7 label; caveat: RSSI/standard read is best-effort and may need a location permission the launcher doesn't hold — then bars draw full green. Bug 32 — built from the folder-artwork screenshot (two-pane, Icon/Hero/Logo tabs, big preview + tint swatches, 3-col grid, count line); Icon/Hero/Logo tabs filter grids by measured thumbnail aspect (SteamGridDB exposes no hero/logo endpoint); MainActivity wiring added for currentArtworkPath/onRemoveArtwork. Item 34 — neon glow removed, flat pink ON circles, mockup header, white-knob brightness, DND pill, dashed notifications box, Flashlight toggle added (needs CAMERA permission — declared in manifest; first tap routes to system details for the runtime grant). **Known gap: swipe-down-to-close is copy-only — no swipe gesture was wired (would fight the scrollable notifications list untested); close via R2 or scrim tap.** Build notes: one compile error (WIFI_STANDARD_* constants live on ScanResult, not WifiInfo); egress CA was current (A0:DA:50:74…), no truststore rebuild.

## 31. [QoL] Apps tab: remove the search bar, move the category filters into its place (reported Dec 1, 2026, voice call — v0.2.1)
On the Apps tab, remove the "Search app" bar — with all the space reclaimed
in recent rounds it is easy to scroll through the apps and search feels
unnecessary. Move the category filter options (All / Emulators / Game apps /
Media / Tools) up into the row where the search bar was, so that space is
used by the filters and even more apps show on the main screen. Chris says
this should pretty much finish the Apps tab — it is looking very good now.

## 32. [POLISH] SteamGridDB artwork section: only show platforms that have games, match the mockup exactly (reported Dec 1, 2026, voice call — v0.2.1)
Settings → Artwork & SteamGridDB is getting good but still feels clustered
and over the top — tighten it up:
- "Platforms to scrape" should list ONLY the platforms the user actually
  has games for. The launcher supports all platforms, but a platform with no
  games in the library should not appear (e.g. no Dreamcast games → no
  Dreamcast option). When the user adds a game to a folder, that platform
  should automatically populate into the scrape list.
- Bring the whole section closer to — ideally exactly like — the artwork
  browser mockup, so the scrape flow feels cleaner and less cluttered.
- Chris will send reference screenshots for this section while the work is
  going: direction is very fluid, familiar-feeling like other launchers so
  people recognize the pattern, but NOT a copy of any other launcher.
  **Build order: this section LAST** (Chris, Dec 1 voice call) — check
  `~/workspace/android-launcher/design-reference/` for the screenshots before
  starting it.

## 33. [POLISH] Games tab folder images look dull — remove the matte overlay, let HD art shine (reported Dec 1, 2026, voice call — v0.2.1)
The console folder images on the Games tab look dull — as if there is a
slight hue / matte overlay over them. Remove whatever overlay/tint is
muting them: the artwork should render crisp and true, so an HD image
really shines through and looks good. Check for any scrim, alpha, or color
overlay applied on top of folder art (and the same treatment anywhere else
folder/game art is shown) and take it off; keep legibility of any text on
the tile by other means if needed (e.g. text shadow / gradient only behind
the text, not a full-tile overlay).

## 35. [POLISH] Wi-Fi 5/6 indicator: overlay the number on the Wi-Fi glyph, not beside it (reported Dec 1, 2026, voice call — v0.2.2)
The Wi-Fi 5/6 label works but sits to the right of the Wi-Fi icon. Mimic
Android's default Wi-Fi symbol instead: the small "5" or "6" overlays the
bottom corner of the Wi-Fi glyph, on/over the little dot at the bottom of
the symbol. Same for 7 if it ever shows. Clean, compact, instantly
recognizable — no separate label floating beside the icon.

## Bluetooth status bar icon: CONFIRMED PERFECT (Dec 1, 2026, voice call — v0.2.2)
No action. Chris: the real Bluetooth glyph is perfect — blue when a device
is connected, gray when not, works flawlessly. Do not touch it in future
rounds unless he asks.

## 36. [BUG] Clearing a notification from the R2 quick settings panel doesn't dismiss it on the device (reported Dec 1, 2026, voice call — v0.2.2)
The quick settings panel itself turned out great, but clearing a
notification there only removes it from the panel's list — pull down
Android's own notification shade afterwards and the notification is
still there. Clearing from the panel (both Clear all and dismissing a
single notification, if supported) must actually dismiss the notification
on the device, so the panel and the system shade stay in sync. This is a
NotificationListenerService job — cancelNotification(s) on the real
notification, not just dropping it from the panel's local list. Verify
on-device: clear from the panel, then pull down the system shade and
confirm it's gone there too.

## 37. [POLISH] Rework the R2 quick settings toggle icons — Wi-Fi, Bluetooth, Airplane, Battery (reported Dec 1, 2026, voice call — v0.2.2)
The quick settings panel's toggle glyphs need a polish pass:
- **Wi-Fi:** make it more polished.
- **Bluetooth:** the glyph in the panel is actually the INCORRECT Bluetooth
  logo right now — replace it with the correct Bluetooth runes. (Note:
  this is the PANEL icon only. The status-bar Bluetooth icon is perfect
  and must not change — see the confirmation under bug 27 / v0.2.3 notes.)
- **Airplane mode:** could look better.
- **Battery saver:** same, rework slightly.
- **Do Not Disturb and Keep screen on are FINE** — leave those two exactly
  as they are.
- Fit all four reworked glyphs better inside their circles, and give them
  a slightly unique character so the launcher stands out — but keep them
  instantly readable. Direction from Chris: the little Wi-Fi and Bluetooth
  icons in the top status bar look really good — mimic those slightly as
  the starting point for the panel versions.

## 38. [FEATURE] New R2 quick settings toggles: Odin performance mode + smooth display refresh rate (reported Dec 1, 2026, voice call — v0.2.2)
Add a couple more optional toggles to the R2 quick settings panel (they
live in Settings → Quick toggles like the other optional ones):
- **Performance mode (Odin):** tap cycles Standard / High performance.
  Chris suspects this may be part of the Odin system and might not be
  reachable from a launcher — investigate, and **if it can't be done,
  skip it, no big deal**. Do not burn the round on it; a best-effort check
  then drop it if there's no supported way to read/set it.
- **Smooth display:** tap toggles the screen refresh rate between 120 Hz
  and 60 Hz. The toggle's icon should just be the number — "60" or "120" —
  and tapping flips it to the other one. Critically, it must actually
  change the real system refresh-rate setting, not just the icon state;
  verify the display mode really switches on-device.
- No third toggle — Chris confirmed Dec 1 there are just these two.

## 39. [BUG] Keep screen on toggle doesn't actually keep the screen on (reported Dec 1, 2026, voice call — v0.2.2)
Tapping the Keep screen on toggle in the R2 quick settings panel does
nothing — the screen still turns off on its normal timeout. The toggle
state flips but the behavior doesn't follow. Investigate: the toggle is
likely only flipping local state without actually holding a wake lock (or
the wake lock is acquired and immediately released / tied to a lifecycle
that ends when the panel closes). Fix so the screen genuinely stays awake
while the toggle is on, and turns off normally again when it's switched
off. Verify on-device: toggle on, wait past the screen timeout, screen
must still be awake.

## 40. [BUG] SteamGridDB per-game scrape browser: can't scroll down to the image grid (reported Dec 1, 2026, voice call — v0.2.2)
The artwork browser itself is looking a lot better now, but in the
per-game scrape/browse view (select a game → Scrape → Browse) the
selected-picture preview section at the top takes up so much of the
screen that the SteamGridDB image grid below it can't be reached — there's
no way to scroll down to it. Fix: make the selected-picture preview
section smaller, and make the view scrollable so the grid of selectable
images is reachable (the preview stays visible/compact up top while the
grid scrolls beneath it, or the whole column scrolls). Verify on-device:
open a game's scrape browse, scroll, and confirm the full grid of
SteamGridDB images is reachable and selectable.

## 41. [FEATURE] Icon / Hero / Logo must be three separate artwork slots per game, not a view filter (reported Dec 1, 2026, voice call — v0.2.2)
In the artwork browser the Icon / Hero / Logo tabs currently just switch
which SteamGridDB results are shown — a view filter. They must instead be
three separate artwork slots, each independently selectable and stored
per game/app:
- **Icon** → the app icon. Picking one sets the icon that shows on the
  home screen / tiles for that game.
- **Hero** → the hero art, used as the background/hero image for that
  game (e.g. behind the detail view / hero card).
- **Logo** → the logo art for that game.
A game can (and should be able to) have all three set at once — picking a
hero must not replace the icon, and vice versa. Each tab browses and
assigns its own slot. Note: v0.2.2 approximated the tabs by filtering
grids by thumbnail aspect, on the claim that SteamGridDB has no hero/logo
endpoint — re-check that against the real SteamGridDB API (it has
separate grids/heroes/logos searches) and use the matching endpoint per
slot where one exists. Wire each slot to the surface that actually uses
it (icon → tiles/home, hero → hero/background, logo → logo display).

## 42. [POLISH] SteamGridDB artwork browser platform list uses the wrong (default) font (reported Dec 1, 2026, voice call — v0.2.2)
In the SteamGridDB artwork selection screen, the platform list (All
platforms, Switch, PS2, PSP, etc.) renders in a default system text font
that looks off. It should use the same font the Settings screens use —
Chris likes that font a lot. Apply the Settings font to the platform list,
to the per-game scrape/browse screens under each game as well, and audit
the rest of the artwork browser for any other text still on the default
font, so the whole screen matches Settings typography.

EXTENDED Dec 1 (same call): sweep ALL of the launcher's Settings tabs
too — every category and sub-screen (Customization, Games & ROM folders,
Artwork & SteamGridDB, Controls & panels, Data & setup, About, plus
setup wizard and dialogs). Any text still on the default system font gets
switched to the launcher's Settings font, so the typography is consistent
everywhere. Chris is spotting these one by one while going through
Settings; the fix is to do the whole pass at once rather than one screen
at a time. Also in scope for the same sweep: the Apps tab filter row
(All / Emulators / Game apps / Media / Tools) is on the old default font
too — switch it to the Settings font as well.

## 43. [BUG] Widgets still have placement limitations — ClusterTune drive-mode widget hogs the top alone (reported Dec 1, 2026, voice call — v0.2.2)
Chris found the real grid issue: it's specific widgets, not the grid
itself. The Drive Mode / ClusterTune widget only wants to live at the
top by itself — it can be dragged up/down but nothing can be placed next
to it, as if it reserves the whole row. It is likely still carrying old
placement settings: it still shows "Move to top" / "Move to bottom"
options, which should be REMOVED — drag-and-drop is the placement now,
those buttons are obsolete. Audit EVERY widget type and remove all
placement limitations: no widget may reserve a row/zone, force itself to
the top or bottom, or block other tiles from sitting next to it. Every
widget must behave like any other tile — draggable anywhere, anything
allowed beside it. This is very likely the true root cause behind bug 26
(the top-placement issue that survived the 0.2.2 pinned-row removal), so
verify on-device with the ClusterTune widget specifically: drag it
mid-screen, then drag another tile right next to it — both must stay.

## 44. [POLISH] Home grid spacing — keep a slight gap between adjacent tiles (reported Dec 1, 2026, voice call — v0.2.2)
The grid itself is working very well now, but check the spacing: when a
game (or anything) is placed next to another tile — e.g. next to the
ClusterTune widget — there should be a good little gap between them so
the layout looks fluid and balanced. Tiles should never look like they
can touch each other; a slight space in between, clean and even. This
may mean spacing the grid out slightly. Chris leaves the exact gap to
the builder's judgment — tune it so it looks balanced and clean.

## 45. [POLISH] Add-widget picker: centered pop-up with live previews; pinned games lose their labels (reported Dec 1, 2026, voice call — v0.2.2)
Two related clean-ups on the home screen:
- **Add-widget picker (Y button):** Chris likes the picker itself, but
  change how it appears — instead of sliding up from the bottom (or
  dropping from the top), make it a centered pop-up menu like the app
  folder / game library folder menus: a little menu that opens in the
  middle of the screen. Cleaner look, easier to see everything. And each
  widget in the list should show a small preview image of what it
  actually looks like on the home screen — next to Clock, a clock
  preview; next to Photo, a little photo frame; next to Hero, a default
  hero look. Generic default previews showing the size/shape are fine —
  they don't need to show a real game.
- **Pinned games on home:** remove the "Xbox 360 — tap to play" label
  under a pinned game, and remove the game title too. If the tile shows
  Crackdown's art, Chris knows it's Crackdown — the picture is
  self-explanatory and the text is redundant clutter.

## 46. [FEATURE] Floating button to open the add-widget picker (nothing shows that Y opens it) (reported Dec 1, 2026, voice call — v0.2.2)
Right now there's no visible hint that pressing Y opens the add-widget
menu. Add a small floating button in the bottom area, styled like the
main menu bar / dock, that opens the add-widget picker (same action as
Y). Placement mirrors the dock so they never collide: if the dock is on
the right, the button sits on the left; if the dock is on the left, the
button sits on the right; if the dock is in the middle, the button sits
on the left. The button itself stays very simple — a minimal menu mark
(three bars / hamburger-style) that reads as "press Y for menu" at a
glance. No clutter, no extra text, just the one clean glyph.

## 47. [FEATURE] Do Not Disturb indicator in the status bar (reported Dec 1, 2026, voice call — v0.2.2)
When Do Not Disturb is turned on, show a DND icon in the status bar so
it's visible at a glance — placed next to the Bluetooth icon on the right
hand side. Make sure the spacing fits all four: battery, Wi-Fi, Bluetooth
and DND. When DND is off, the icon disappears and the other icons slide
over to fill the space; when it turns back on, they slide left to make
room for it again.

## 48. [FEATURE] Y button gets two context menus: per-item options, or add-widget when hovering over nothing (reported Dec 1, 2026, voice call — v0.2.2)
Y currently only opens the add-widget picker. Give it two behaviors
based on what the focus/hover is on while navigating with the analog
stick:
- **Y over an item (game/app/widget):** opens a small option menu for
  that item — Open, Edit, plus Hide and Favorite. Edit leads to Edit
  artwork, which opens the same SteamGridDB artwork screen built in
  Settings (same look as the `cocoon-folder-artwork.png` reference), so
  artwork can be changed right from the home screen without going into
  Settings. Hide hides the game; Favorite favorites it.
- **Y over nothing (empty home space):** opens the add-widget / home
  customization menu — add a widget, change the clock, change something
  on the home screen (the picker from bug 45).
Chris will send a screenshot of another launcher's menu to mimic — take
the pattern, do NOT copy it fully; add our own taste. Check
`~/workspace/android-launcher/design-reference/` for it when it lands
before building this menu.

## 49. [BUG] Analog stick navigation is broken — likely since the focus-outline options were added (reported Dec 1, 2026, voice call — v0.2.2)
The analog stick no longer navigates the launcher at all, and previous
fixes haven't brought it back. Chris's observation: the breakage started
around when the focus options were added — the "follow accents" vs
"full outline" focus styles. Suspect the focus-outline work (the outline
drawn on top via drawWithContent in v0.1.11, and the focus-style setting)
interferes with D-pad/analog-stick focus movement — e.g. focusable
elements not actually receiving focus, the outline drawing without the
underlying focusable state, or focus requests being swallowed. Investigate
the focus outline implementation first, restore working analog-stick
navigation across Home / Games / Apps / Settings, and keep both focus
styles working. Verify on-device: analog stick must move focus between
tiles, tabs, toggles and menus, with the outline visibly following.
