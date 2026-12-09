# Rift 0.4.5 build 74: on-device checks

Build 74 is rebuilt from source: the build 44 tree plus 44 original build 73
`.kt` files from Chris, used verbatim. Everything else was adapted to match them.
These checks cover what a box build can't prove. Install over build 73. It
should update in place with no uninstall, because it uses the same signing key.

## Install and basics
- [ ] The APK installs over B73 as a normal update. Settings, ROM folders, artwork and playtime are all kept.
- [ ] Settings > About shows 0.4.5 (build 74).
- [ ] The app cold-starts with no crash and shows the Home greeting and status pill.

## Backgrounds
- [ ] All 17 stock live wallpapers animate. The credit line reads "Provided by Bao Vu".
- [ ] Lock screen override works in each mode: Both, Home only and Lock only.

## Downloads
- [ ] Settings > Downloads lists the emulators, each with its logo. Installed ones show the green check.
- [ ] An emulator APK downloads from GitHub and the system install prompt appears.
- [ ] The driver list loads. The GPU filter defaults to "This device", and a driver zip saves to Downloads/Rift.

## Library and metadata
- [ ] The top bar reads "Game Library · Tap a console · hold for its settings" and there is no Rescan button.
- [ ] Console games menu: Grid and List persist. Cover Flow only lasts for the session and opens the full detail screen.
- [ ] Y opens the detail sheet. Its favorite star toggles Favorites, and favorited apps show up in Favorites too.
- [ ] Scrape all metadata works. Edit metadata saves, and a re-scrape doesn't overwrite the edits.

## Social and notifications
- [ ] L2 opens Social and R2 opens Notifications, both as dialogs. Back closes them, and tapping outside does nothing.
- [ ] L1 and R1 switch between the Steam and Discord tabs.

## Steam
- [ ] Settings > Accounts > Steam shows a QR code. Scan it with the Steam app and approve the sign-in.
- [ ] After sign-in, the friends list loads in the L2 panel with no API key.
- [ ] Wait more than a day, or until the access token expires, then reopen. Friends should reload through the refresh token without asking you to sign in again.
- [ ] Sign out clears it, and the QR code comes back.

## RetroAchievements
- [ ] Settings > Accounts > RetroAchievements accepts a username and Web API key.
- [ ] Library > Achievements resolves the sets for NES, SNES, N64 and at least one disc system (PS1, PSP), so native libra_hash.so is in use.
- [ ] The full detail page shows the achievement list with unlocked counts and points.

## Discord
- [ ] The Social tab shows the Link card. Link opens the Discord sign-in, and the return to rift://discord-callback finishes the link.
- [ ] After linking, the friends list shows online first, then alphabetical, with offline last.
- [ ] Rich Presence: start a game and check from another account that it shows on your profile, then confirm it clears when you return to Rift.
- [ ] DMs: open a friend, read the history and send a message. The Call button is shown but disabled.
- [ ] Settings > Reset Discord unlinks you, and linking again works.
- [ ] The app never asks for a client secret. Sign-in uses PKCE only.

## Control center
- [ ] The edge handle, the panel over emulators, the ClusterTune tile, screenshot and screen record still work. These files are unchanged from B44.
