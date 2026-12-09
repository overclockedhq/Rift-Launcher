# Discord for Rift — setup checklist (v0.4.3)

Status: **Kotlin side done, native side not started.** The Discord tab
in the L2 social panel is fully built and runs today in its
NotConfigured / NotLinked states. Nothing below is a surprise — this
doc is the exact list of what is left, in order, and who does what.

## What is already done (this workstream)

- `app/src/main/java/com/overclocked/launcher/data/DiscordSocial.kt` —
  data model (`DiscordFriend`, `DiscordActivity`), link-state machine
  (`NotConfigured` / `NotLinked` / `Linked` / `Error`), OAuth2
  browser entry point, Rich Presence write path, and a guarded JNI
  bridge that no-ops when the native library is absent. Client ID is
  read from DataStore key `discord_client_id` via the existing
  `LauncherRepository.discordClientIdFlow` / `setDiscordClientId()`.
- `app/src/main/java/com/overclocked/launcher/ui/components/DiscordFriendsTab.kt` —
  the tab UI: setup steps, link card, friends list, own-presence card.
- `app/src/main/cpp/discord_jni.cpp` + `app/src/main/cpp/CMakeLists.txt` —
  JNI scaffold only, NOT compiled, NOT wired into `build.gradle.kts`.
- The launcher must call `DiscordSocial.init(context)` once at app
  start (e.g. from MainActivity) — coordinator wiring, one line.

## Research (verified 2026-12-06)

- **Current SDK: 1.11.24259** (2026-11-17). Supported window is
  1.7–1.11; 1.6 is end-of-life. Three minor releases a year
  (April / July / November).
  Sources: https://discord.com/developers/docs/slayer-sdk/release_notes.html
  and https://docs.discord.com/developers/discord-social-sdk/core-concepts/release-cadence-and-support
- **Mobile is generally available since 1.10** (July 2026):
  Android 7.0+ (API 24), iOS 15.1+. Rift's minSdk 33 is well above
  the floor.
  Source: https://discord.com/blog/mobile-platform-support-arrives-in-discord-social-sdk
- **Distribution: Developer Portal only.** There is NO public GitHub
  repo — `github.com/discord/discord-social-sdk` is a 404 (checked
  2026-12-06, repo + releases API). Binaries are downloaded from the
  Developer Portal after enabling the Social SDK for your app.
  The SDK is a native C++ library (`discordpp::Client`) with Unity /
  Unreal wrappers; there is no Kotlin/Java SDK and no .aar.
- **C API surface:** `discordpp::Client` — `SetApplicationId`,
  `Authorize` / `GetToken` / `UpdateToken` / `Connect`,
  `GetRelationships()`, `UpdateRichPresence()`,
  `GetDefaultPresenceScopes()`. `discordpp.h` is a header-only
  wrapper; exactly one TU must `#define DISCORDPP_IMPLEMENTATION`.
- **OAuth2 scopes (friends + presence):** `openid` +
  `sdk.social_layer_presence` — that is what
  `Client::GetDefaultPresenceScopes()` returns. The REST scopes
  `identify` / `relationships.read` are NOT Social SDK scopes.
- **Review:** friends + Rich Presence need NO separate Discord
  review. Only the communication features (messaging / voice /
  lobbies) need a production rate-limit increase — apply via Dev
  Portal → app → Discord Social SDK → **Comms Access**, and only
  after the integration has account linking, Rich Presence, game
  invites, and full friends access working end-to-end. Rift does
  not use comms features, so this is not on the critical path.
  Note: the `relationships.read` REST scope no longer needs
  approval once the Social SDK terms are accepted for the app.

## Checklist

### 1. Create the Discord app — CHRIS (Developer Portal)
- https://discord.com/developers/applications → New Application.
  Name it **Rift** (icon: the Rift R logo when final).
- In the app sidebar under **Discord Social SDK**, open
  **Getting Started** and enable the Social SDK for the app.
  (This is what unlocks the SDK download in step 4.)
- Leave the app as a **Public Client** while testing; switch to
  **Confidential Client** with proper secret handling before any
  production release (Discord's own guidance).

### 2. Copy the client ID into the launcher — CHRIS (Settings)
- In the portal, General Information → **Application ID**. That
  number IS the client ID (public by design, not a secret).
- In Rift: Settings → Discord → paste the client ID. It is stored
  in DataStore key `discord_client_id`. Until this is set, the
  Discord tab shows the setup steps instead of a link button.
- Do NOT paste the **client secret** anywhere in the launcher.

### 3. Add the OAuth2 redirect URI — CHRIS (Developer Portal)
- OAuth2 tab → Redirects → add:
  `discord-<Application ID>:/authorize/callback`
  (replace `<Application ID>` with the number from step 2).
  This is the mobile deep-link scheme: the Discord Android app
  intercepts it; the browser is the fallback when the app is not
  installed. The launcher's `beginLink()` builds exactly this URI.

### 4. Download the Social SDK — COORDINATOR
- Dev Portal → the Rift app → Discord Social SDK → Downloads.
  Get the **1.11.24259** (or newer) C++ package.
- Unpack it next to the working copy (NOT inside it, NOT in git)
  and set `DISCORD_SOCIAL_SDK_DIR` in
  `app/src/main/cpp/CMakeLists.txt` to that folder. Verify the
  on-disk layout matches the placeholder comments there
  (`include/discordpp.h`, `lib/android/<abi>/libdiscord_social.so`).

### 5. Install the NDK + wire the native build — COORDINATOR
- Install the Android NDK (via Android Studio's SDK Manager or
  `sdkmanager "ndk;<version>"`). This environment currently has
  NO NDK — do not attempt the native build until it exists.
- Add the `externalNativeBuild { cmake { ... } }` block to
  `app/build.gradle.kts` as shown at the top of
  `app/src/main/cpp/CMakeLists.txt`.
- Confirm the exact `RelationshipHandle` / `UserHandle` accessor
  names in the shipped `discordpp.h` against the VERIFY comments
  in `app/src/main/cpp/discord_jni.cpp` — they are the only
  uncertain API names in the scaffold.
- Build once and confirm `libdiscord_social.so` lands in the APK
  for `arm64-v8a` (the Odin 3's ABI). The Kotlin side needs NO
  changes: `DiscordNative.nativeAvailable` flips to true on its
  own and the guarded calls start working.

### 6. Finish the link flow (token exchange) — COORDINATOR
- `DiscordSocial.onLinkCodeReceived()` is a documented stub on
  purpose. The authorization code must be exchanged for tokens
  WITHOUT the client secret ever shipping in the app. Two
  supported paths — pick one:
  - **(a) Preferred — native PKCE:** do the exchange inside the
    JNI layer with `Client::GetToken()` (PKCE code verifier,
    no secret in the app), then `UpdateToken()` + `Connect()`,
    then call `DiscordSocial.recordLinked()` with the username /
    user ID. See the comment in `nativeInit` in `discord_jni.cpp`.
  - **(b) Tiny backend:** a server that holds the secret and
    performs the code → token exchange; the app only ever sees
    the access token.
- Do NOT "fix" the stub by embedding the client secret in the app
  or calling the token endpoint from Kotlin.

### 7. Discord review — CHRIS, only if comms are ever added
- Friends + Rich Presence: no review needed.
- If messaging / voice / lobbies are ever wanted: Dev Portal →
  Comms Access application, with a 1–5 min video capture of the
  integration, a feature list, and a release timeline. Minimum
  feature set for approval: account linking, Rich Presence,
  game invites, full friends access.
- Side note: on Android 1.10+, Rich Presence alone can be
  published WITHOUT OAuth via the unauthenticated RPC transport
  (the installed Discord Android app must be signed in). That is
  a possible shortcut for `setOwnActivity()` before linking is
  finished — it does NOT cover the friends list, which needs
  linking.

## What is intentionally NOT done

- No native library is bundled (no NDK in this environment, no
  SDK download — the download requires a logged-in Developer
  Portal session and an enabled app that does not exist yet).
- No `build.gradle.kts` changes, no GitHub changes.
- No Discord app, client ID, secret, or token exists or is
  hardcoded anywhere in this workstream.
- No image loading: friend avatars are letter placeholders until
  a library (e.g. Coil) is added — `DiscordFriend.avatarUrl` is
  already a full CDN URL for that swap.
