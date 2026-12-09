# R2 Quick Settings panel — v0.2.2 reference (our own mockup)

Chris sent this screenshot Dec 1, 2026 (22:45): a capture of the Launcher
Mockups artifact page showing the R2 Quick Settings panel. His words:
"make the quick setting r2 looks just like this. I absolutely love how
this mock up is."

Reference image in this folder: `quick-settings-r2-mockup.png`. The panel
itself also lives in the Launcher Mockups artifact (`launcher-mockups`) —
read the artifact for the exact layout/colors.

## What the panel must look like (match the mockup)

- **Header:** "Quick Settings" title, subtext "Opened with R2 · press R2
  again or swipe down to close", time on the right with a pink dot.
- **Toggle grid, 4 across, in this order:** Wi-Fi, Bluetooth, Airplane
  mode, Battery saver / Do not disturb, Keep screen on, Flashlight, Add
  toggle (dashed circle with +).
- **Toggle states:** ON = filled pink/accent circle with white icon;
  OFF = dark circle with muted icon. (This is the mockup's look — the
  neon-glow treatment from v0.2.0 does not override it; the mockup is the
  authority for this panel.)
- **Brightness section:** "BRIGHTNESS" kicker in pink, sun icon, a thin
  dark slider track with a white knob, percentage on the right (70% in
  the mockup).
- **Permission chip:** when DND access is missing, a pill under the
  brightness slider — "Do Not Disturb — Needs permission — tap to open
  DND access" — tapping opens the DND access page.
- **Notifications section:** "NOTIFICATIONS" kicker; when notification
  access isn't granted, a dashed-outline box: "Notification access isn't
  granted — The panel can't read your notifications yet —" with a way to
  grant it. When granted, the list shows notifications (scrollable, Clear
  all, tap opens the app — per v0.2.0).
- **Behavior from the mockup text:** which optional toggles appear is the
  user's call in Settings → Quick toggles; long-press any toggle to drag
  it into a new order; tap the trailing + to add another; long-press →
  Remove to take one out; the set and order are saved. Tap the panel to
  replay the entrance animation.
