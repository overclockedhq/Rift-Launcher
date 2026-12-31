# Emulator catalog

Rift's Downloads emulator list can change without a new app build. The website already publishes the catalog at `https://overclockedhq.com/emulators-hub.json`. Rift fetches that file, caches the last good copy, and falls back to that cache and then to the list bundled in the APK.

Version numbers still come from each project's live GitHub or Forgejo releases. The hub file decides which rows exist, how they are labeled, and which repo the live checker polls.

## How Rift loads the list

1. Fetch `https://overclockedhq.com/emulators-hub.json` (same 24 hour cache window as `https://overclockedhq.com/drivers.json`). The URL lives in one constant: `EMULATOR_CATALOG_URL`.
2. If the fetch fails or the body is invalid, keep the last cached copy.
3. If nothing valid is cached, use the bundled list in the app.

A bad file never replaces a good cache. Unknown fields are ignored. Malformed rows are skipped. Missing optional fields do not crash Rift.

## Hub file shape

The published file is a dict with `checked` and `emulators`:

```json
{
  "checked": "2026-12-31",
  "emulators": [
    {
      "id": "banana-native",
      "name": "Banana Native",
      "systems": ["Switch", "Switch 2"],
      "platforms": ["Android"],
      "status": "active",
      "src": {
        "type": "forgejo",
        "host": "git.eden-emu.dev",
        "repo": "Wick3dPhant0m/BananaNative"
      },
      "links": [
        {
          "label": "Download (official releases)",
          "url": "https://git.eden-emu.dev/Wick3dPhant0m/BananaNative/releases",
          "kind": "forgejo"
        }
      ],
      "notes": "Switch and Switch 2 native layer for Android.",
      "logo": { "src": "/emu-logos/banana-native.svg" },
      "latest": { "tag": "r0.4.0-preview" }
    }
  ]
}
```

`emulators` is a list in the current file. Rift also accepts a dict of id to entry.

### Fields Rift reads

| Field | Meaning |
| --- | --- |
| `checked` | Site check date. Optional. |
| `id` | Stable id. Used as the cache key and to find the bundled overlay. |
| `name` | Display name. |
| `systems` | Console labels shown on the row. |
| `platforms` | Rift shows the row only when this list includes `Android`. |
| `status` | `discontinued` or `hidden` removes the row. |
| `src.type` | `github` or `forgejo`. Used by the live release checker. |
| `src.repo` | `owner/name`. |
| `src.host` | Forgejo host, for example `git.eden-emu.dev` or `git.peanuts-native.dev`. |
| `links` | Official pages. The first `https` URL is the link-out when there is no direct APK. |
| `notes` | Hub notes shown as the row description. |
| `logo.src` | Official logo. Site-relative paths such as `/emu-logos/eden.svg` resolve against `https://overclockedhq.com`. PNG and SVG both load. |
| `android.packages` | Optional Android package ids. Merged with Rift's built-in mapping so the site can add a variant without an app update. |
| `android.launch` | Optional launch recipe: `component`, `action`, `data` (`none`, `content`, `file`, `path`), `mime`, `extras`, `flags`, and per-system overrides. Invalid values are dropped. |

Other hub fields such as `latest`, `apk`, `guide`, and `compat` are ignored. See `docs/hub-android-fields.txt` for the schema and ready-to-paste blocks.

## Bundled overlay

Rift keeps a bundled overlay keyed by `id` for details the hub does not carry:

- APK pick rules and filename patterns
- warnings and own-copy caveat text
- package names for the installed check
- bundled logos, used when the hub row has no logo or the hub image has not loaded yet

A hub entry with no overlay still shows. Rift uses the hub name, notes, and links, and polls `src` when it is present.

Machlator keeps the overlay pattern `Machlator-<version>.apk` so the Ludashi and PUBG variants are never picked. MaliBridge keeps `DroidDeck-MaliBridge-v<version>.apk`. xbased keeps the hub link `https://github.com/crazyriddler/xbased/releases/latest`.

## Editing the live list

Edit the website file `emulators-hub.json` and publish it at `https://overclockedhq.com/emulators-hub.json`. Keep each Android row's `id` stable so the bundled overlay and cached versions still match. Set `status` to `discontinued` or `hidden` to remove a row from Rift. Leave `Android` out of `platforms` to keep a PC-only row off the handheld list.

Rift picks up the new file on the next catalog refresh (Downloads open, Refresh, or the 24 hour stale check). No app update is required. New hub logos are fetched the same way and cached on disk, so a later offline open still shows the last good image. Fallback order is hub logo, then the bundled logo, then the letter tile.

## Source rules

- Official sources only: the project's GitHub releases, its Forgejo releases, the Play Store, or its own site.
- `github` rows are checked at `https://api.github.com/repos/{owner}/{repo}/releases`.
- `forgejo` rows are checked at `https://{host}/api/v1/repos/{owner}/{repo}/releases`.
- Rows with no `src` are link-outs. Rift does not download an APK for them.

## UI copy

Do not use em dashes in catalog strings shown in Rift. Hub notes that contain an em dash are rewritten with a comma before display.
