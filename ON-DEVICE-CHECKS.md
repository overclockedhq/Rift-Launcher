# Rift 0.5.0 (build 75): on-device checks

0.5.0 builds on 0.4.5 build 74. Install it over build 74. It's signed with the
same key, so it should update in place with no uninstall. These checks cover
what a box build can't prove (real touch, controller, storage and network).
The build 74 checks are kept below and still apply, except where 0.5.0 replaces them.

## Install and basics
- [ ] The APK installs over build 74 as a normal update. Settings, ROM folders, artwork, metadata and playtime are all kept.
- [ ] Settings > About shows Version 0.5.0, Build 75, and a CREDITS row: "Live wallpapers: Bao Vu".
- [ ] Cold start shows no crash.

## Rift Launcher folder
- [ ] After updating (with no data folder set), a one-time prompt appears: "Set up your Rift Launcher folder". "Not now" dismisses it for good.
- [ ] "Choose folder" opens the system folder picker. Create a folder named "Rift Launcher" at the top of internal storage, then tap "Use this folder" and Allow. A toast confirms.
- [ ] In a file manager, Rift Launcher contains: Drivers, Emulators, Live Wallpapers, SteamGridDB, ScreenScraperDB, Metadata, RetroAchievements, Steam, Updates.
- [ ] If the picked folder has another name, Rift creates a "Rift Launcher" folder inside it. If the folders already exist, they're reused, not duplicated and not emptied.
- [ ] Fresh install: the setup wizard's "Launcher data folder" step explains the Rift Launcher folder.
- [ ] Decline everything, then download a wallpaper and an emulator. Both still work (private storage). Pick a folder later in Settings > Data folder, and new downloads go there.
- [ ] Revoke the folder (Android Settings > Apps > Rift > Storage, or delete the folder). Rift falls back to private storage with no crash.

## Cover Flow
- [ ] Games tab: a "Console / Cover Flow" pill sits next to Games / Milestones / Achievements. Console is the old console-tile view and is unchanged.
- [ ] The choice is remembered across restarts.
- [ ] Cover Flow: the face-on game shows full box art, and every other game is a thin spine (an edge slice of its box art with its title).
- [ ] Swiping flips covers in 3D and tracks the finger. A fling coasts and snaps to a cover.
- [ ] D-pad left/right and the left stick step one game at a time. Holding repeats smoothly. LB/RB jump 10. The right stick also scrolls.
- [ ] Tapping a spine turns it to the front. Tapping the front cover, or pressing A, opens the detail view and never launches the game.
- [ ] Detail view: the cover slides left at full size. On the right are Launch and Favorite, the ScreenScraper description, and the video preview (muted, autoplays, loops) when ScreenScraper has one.
- [ ] Launch starts the game with its normal emulator. Favorite toggles the star, and the game shows up in Favorites.
- [ ] B, Back, or tapping outside the panel returns to the carousel. The D-pad reaches Launch, Favorite and the text.
- [ ] A game with no metadata shows "Fetching details from ScreenScraper..." and then fills in. With no video, the video box is simply absent.
- [ ] Scrolling a large library (500+ games) stays smooth on the Odin 3 Pro. Check the FPS overlay in the control center.
- [ ] After the first play, the video is saved in Rift Launcher/ScreenScraperDB (video-*.mp4) and plays offline after that.

## Live wallpapers (on demand)
- [ ] The APK is about 48 MB smaller than build 74.
- [ ] Home background shows 16 stock wallpapers (no Late Train). Each one shows its still preview, label, size and a Download button.
- [ ] The credit line reads "Live wallpapers by Bao Vu".
- [ ] Download shows a progress bar and percent. When it finishes, the tile animates, gets a green check badge, a "Set" button and a small X.
- [ ] The GIF lands in Rift Launcher/Live Wallpapers/<id>.gif. It works offline afterwards and stays after a restart.
- [ ] X opens "Are you sure you want to delete this?" with Cancel and Delete, both reachable with the D-pad. Delete removes only the local GIF. Cancel keeps it.
- [ ] Deleting the wallpaper that's currently set: the home screen shows its still preview with a small "Live wallpaper not downloaded" prompt, never blank.
- [ ] Updating from build 74 with a stock wallpaper set: before downloading, the still preview plus the prompt appear. After downloading, it animates. A Late Train selection now shows Night City.
- [ ] Airplane mode: the grid still shows all 16 (bundled manifest), and Download fails with a toast.

## Downloads routing
- [ ] Settings > Downloads: an emulator APK goes to Rift Launcher/Emulators, and the system installer opens from there.
- [ ] A recommended or listed driver zip goes to Rift Launcher/Drivers and gets its check mark. Old ones in Download/Rift still show as downloaded.
- [ ] Settings > Updates > Download puts Rift-<tag>.apk in Rift Launcher/Updates, and the installer opens.
- [ ] Scraping artwork (SteamGridDB) and picking art in the artwork browser saves to Rift Launcher/SteamGridDB. Art scraped by older builds still shows.
- [ ] Full game details: screenshots and fan art are cached in ScreenScraperDB (from ScreenScraper) or Metadata (from other sources). metadata-*.json files appear in ScreenScraperDB.
- [ ] RetroAchievements tab: rom-hashes.json and gamelist-<console>.json appear in Rift Launcher/RetroAchievements. Re-opening the tab after a restart doesn't re-hash ROMs.
- [ ] Steam friends: avatars are cached in Rift Launcher/Steam.

---

# Build 74 checks (still apply)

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
