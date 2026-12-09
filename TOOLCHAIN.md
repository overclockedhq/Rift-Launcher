# Overclocked Launcher — Toolchain

Set up 2026-11-30 on this Linux VM (Ubuntu 24.04, x86_64). Everything lives
under durable paths (`~/workspace/`); nothing in `/tmp` is needed at build time
except transient Gradle logs.

## What is installed, and where

| Component | Version | Location | How installed |
|---|---|---|---|
| JDK | Temurin 17.0.21.1 (OpenJDK 17) | `~/workspace/tools/jdk-17/` | Direct download from Adoptium API (`api.adoptium.net`), tarball `~/workspace/tools/temurin17.tar.gz` kept. `apt-get install openjdk-17-jdk` was attempted first but `apt-get update` hung on a slow mirror, so it was abandoned. |
| Android SDK command-line tools | 11076708 (latest) | `~/workspace/android-sdk/cmdline-tools/latest/` | Direct download from `dl.google.com` (`commandlinetools-linux-11076708_latest.zip`). |
| Android SDK platform | API 34, ext 7 (Android 14) | `~/workspace/android-sdk/platforms/android-34/` | Installed by `sdkmanager` (see below). `android.jar` present. |
| Android SDK build-tools | 34.0.0 | `~/workspace/android-sdk/build-tools/34.0.0/` | Installed by `sdkmanager`. |
| Android SDK platform-tools | 37.0.3 (adb, fastboot) | `~/workspace/android-sdk/platform-tools/` | Installed by `sdkmanager`. |
| Gradle | 8.7 | `~/workspace/tools/gradle-8.7/` (distribution zip kept as `~/workspace/tools/gradle-8.7-bin.zip`); the project also has a Gradle wrapper (`gradlew`, 8.7) | Direct download from `services.gradle.org`. |
| Egress CA truststore | JDK `cacerts` + Hatch Sandbox Egress CA | `~/workspace/tools/egress-ca.jks` (password `changeit`) | Built with `keytool`: copied the JDK `cacerts`, then imported the Hatch CA from `/run/hatch/egress-tls/ca-bundle.pem` (see "Truststore rotation" below). |
| Egress forward proxy | `egress-forward-proxy.py` | `~/workspace/tools/egress-forward-proxy.py` | Small Python stdlib proxy (see "Why a forward proxy" below). Listens on `127.0.0.1:18080` while a build runs. |
| Gradle proxy init script | — | `~/workspace/tools/gradle-proxy.init.gradle.kts` | Points the Gradle daemon at the forward proxy; forces TLS 1.2. |

No money was spent. No system packages were installed (the VM's `apt` mirror was
unusable, so everything came from direct downloads).

## How to build

```sh
cd ~/workspace/android-launcher
./build.sh            # runs ./gradlew assembleDebug with everything wired up
# or with another task:  ./build.sh assembleRelease
```

`build.sh` starts the forward proxy if it isn't already listening, sets
`JAVA_HOME`, `JAVA_TOOL_OPTIONS`, `LOCAL_FORWARD_PROXY` and `GRADLE_OPTS`, then
runs `./gradlew --no-daemon -I ~/workspace/tools/gradle-proxy.init.gradle.kts <task>`.

The debug APK lands at:
`~/workspace/android-launcher/app/build/outputs/apk/debug/app-debug.apk`

## The sandboxed network, and the four workarounds it forced

The VM reaches the internet only through an egress proxy in the
`https_proxy` env var (`http://user:password@hatch-egress-proxy:3128`).
Direct connections fail. Getting Gradle to work through it took four fixes,
in the order they were found:

1. **Gradle daemon IPC needs IPv4.** The daemon binds a loopback listener and
   the client connects to it; with the default dual-stack setup the client
   read garbage from the daemon (`Unexpected type tag 109`) and every build
   died with "Could not receive a message from the daemon". Fix:
   `-Djava.net.preferIPv4Stack=true` (in `JAVA_TOOL_OPTIONS` and
   `gradle.properties`; Gradle strips it from `org.gradle.jvmargs` for the
   daemon, so `JAVA_TOOL_OPTIONS` is what actually delivers it).

2. **The egress proxy rejects JVM clients that don't authenticate
   preemptively.** curl sends `Proxy-Authorization` on the first CONNECT and
   works. Java clients (Gradle's Apache HttpClient, `sdkmanager`) send CONNECT
   without auth first and wait for a 407 — but this proxy never sends 407; it
   answers with a plaintext denial ("Other TCP connections is turned off...")
   and closes the connection. Fix: `~/workspace/tools/egress-forward-proxy.py`,
   a localhost forwarder that adds the `Proxy-Authorization` header itself.
   It reads the credentials from the `https_proxy` env var at startup and
   keeps them only in memory; Gradle connects to it without credentials
   (`LOCAL_FORWARD_PROXY=127.0.0.1:18080`). Start it with
   `python3 ~/workspace/tools/egress-forward-proxy.py 18080`.

3. **TLS interception (MITM).** The proxy intercepts TLS with its own CA
   ("Hatch Sandbox Egress CA"). Java doesn't trust it by default, so a
   truststore was built (JDK `cacerts` + the Hatch CA from
   `/run/hatch/egress-tls/ca-bundle.pem`): `~/workspace/tools/egress-ca.jks`
   (password `changeit`), passed as
   `-Djavax.net.ssl.trustStore=... -Djavax.net.ssl.trustStorePassword=changeit`.

4. **The MITM stalls on Java's TLS 1.3 ClientHello.** Verified 2026-11-30:
   a minimal Java HTTPS fetch hangs on TLS 1.3 and succeeds on TLS 1.2
   (curl/OpenSSL with TLS 1.3 works fine). Fix: force TLS 1.2 with
   `-Djdk.tls.client.protocols=TLSv1.2` (in `JAVA_TOOL_OPTIONS` and the init
   script; Gradle strips it from `org.gradle.jvmargs`, so `JAVA_TOOL_OPTIONS`
   is what delivers it to the daemon).

## Truststore rotation warning

The egress CA **rotates**: the bundle at `/run/hatch/egress-tls/ca-bundle.pem`
contained a different Hatch CA key (fingerprint `1C:B5:…`) when the truststore
was first built than it does now (`B2:77:18:78:…`, current). If a build starts
failing with `PKIX path validation failed: ... signature check failed` on a
MITM'd host (e.g. `dl.google.com`), rebuild the truststore from the current
bundle. **Rotated again 2026-11-30: current fingerprint is
`A4:01:18:F0:02:79:87:4B:E7:7A:63:FE:E6:DD:E2:6C:FE:4E:B2:17:D0:16:55:D0:92:E3:1B:6C:69:25:FC:7C`.**
Rotated a third time the same day (during the v0.1.2 build): current
fingerprint is now `F3:1F:2D:AD:6E:05:D5:8D:07:64:19:F9:CB:11:6D:17:AB:B2:06:76:45:8E:B7:D0:6F:AC:C0:E0:C8:C4:33:29`.
Rotated again Dec 1 (during the v0.1.13 build): current fingerprint is
`A9:CD:04:60:38:6D:7A:4E:36:CA:C7:8C:EE:69:C7:E7:68:1B:60:03:0E:1E:4D:C2:B6:16:F2:C2:B8:3F:81:09`.
Rotated again Dec 2 (during the v0.2.1 build): current fingerprint is
`A0:DA:50:74:25:15:B8:A3:D8:7C:A0:CC:D2:A9:C3:A6:03:E3:17:E2:0E:ED:A6:F3:78:5F:59:E8:BD:66:C6:35`.
Note the documented snippet below checks the raw PEM text for the subject
string, which never matches (PEM bodies are base64) — decode each cert with
`openssl x509 -noout -subject` and pick the one whose subject is
`CN = Hatch Sandbox Egress CA` (it is the last cert in the bundle as of
2026-11-30). Also note the truststore must be in `JAVA_TOOL_OPTIONS` in
`build.sh`, not only in `GRADLE_OPTS`: the Gradle wrapper JVM downloads the
distribution itself and never sees `GRADLE_OPTS`, so a rotated CA breaks the
wrapper download first.

```sh
export JAVA_HOME=~/workspace/tools/jdk-17
cp $JAVA_HOME/lib/security/cacerts ~/workspace/tools/egress-ca.jks
# extract the current Hatch CA cert from the bundle first, e.g.:
python3 - <<'EOF'
import re
data = open('/run/hatch/egress-tls/ca-bundle.pem').read()
certs = re.findall(r'-----BEGIN CERTIFICATE-----.*?-----END CERTIFICATE-----', data, re.S)
# the Hatch cert is the one whose subject contains "Hatch Sandbox Egress CA"
for c in certs:
    if 'Hatch Sandbox Egress CA' in c:
        # (verify with: openssl x509 -in <file> -noout -subject)
        open('/tmp/hatch-ca.pem', 'w').write(c)
EOF
$JAVA_HOME/bin/keytool -importcert -noprompt -trustcacerts \
  -alias hatch-egress-ca -file /tmp/hatch-ca.pem \
  -keystore ~/workspace/tools/egress-ca.jks -storepass changeit
```

## Memory constraints

The VM reports ~7.7 GB RAM but only ~1.3 GB is free while the runtime is
running, so the Gradle and Kotlin daemons are capped low:

- `gradle.properties`: `org.gradle.jvmargs=-Xmx512m -XX:MaxMetaspaceSize=256m
  -XX:+UseSerialGC ...` and `kotlin.daemon.jvmargs=-Xmx384m -XX:+UseSerialGC`.
- Builds are run with `--no-daemon` (single-use daemon) to avoid stale
  daemons accumulating.
- If the machine has more free RAM, raise both heaps (e.g. `-Xmx2g`); the
  Kotlin/Compose compile is the hungriest step.

**Dexing OOM (2026-11-30):** the first full build died in the D8 dex step
with `OutOfMemoryError: Java heap space` — the heap was 100% full and the
daemon GC-thrashed for 20 minutes. Two fixes: the Gradle daemon heap was
raised 384 MB → 512 MB, and the `material-icons-extended` dependency was
removed (it is a huge artifact; dexing it alone blows the heap). The app now
uses only `material-icons-core` icons (Home, Settings, List, PlayArrow, Edit),
which arrive transitively with material3. Do NOT re-add
material-icons-extended without also raising the daemon heap.

## SDK install notes

- `sdkmanager` works only when given the same JVM flags as Gradle
  (`JDK_JAVA_OPTIONS` with the forwarder proxy, truststore and TLS 1.2).
  Always use **absolute** paths with it: `--sdk_root=~/workspace/...` does
  NOT expand the `~` after `=` — the first install went to a literal
  `/home/hatch/~/workspace/android-sdk/` directory and had to be moved.
- SDK licenses are accepted in `~/workspace/android-sdk/licenses/`
  (`android-sdk-license` hash currently
  `24333f8a63b6825ea9c5514f83c2829b004d1fee`; the older well-known hash
  `8933bad161af4178b1185d1a37fbf41ea5269c55` is no longer accepted for the
  current platform package).
- The platform was installed by `sdkmanager` as `platforms;android-34`
  (ext 7). Manually unzipping the platform/build-tools zips is NOT enough:
  `sdkmanager` doesn't recognise them (no `package.xml`) and AGP then fails
  on the license check.

## Project layout

```
~/workspace/android-launcher/
  build.sh                 one-command build (see above)
  TOOLCHAIN.md             this file
  README.md                project overview (app design, screens, next steps)
  settings.gradle.kts      root project "overclocked-launcher", includes :app
  build.gradle.kts         root plugins: AGP 8.5.2, Kotlin 2.0.20, Compose, serialization
  gradle.properties        low-memory JVM args, proxy/TLS/truststore flags
  local.properties         sdk.dir=/home/hatch/workspace/android-sdk
  gradlew / gradle/        Gradle 8.7 wrapper
  app/
    build.gradle.kts       app module: minSdk 33, targetSdk 34, Compose BOM 2024.09.00,
                           navigation-compose, datastore-preferences, kotlinx-serialization-json
    src/main/AndroidManifest.xml   HOME/DEFAULT/LAUNCHER intent filters, QUERY_ALL_PACKAGES,
                           <queries> for the ClusterTune API provider
    src/main/java/com/overclocked/launcher/
      MainActivity.kt      MaterialTheme (Overclocked palette), NavHost + bottom dock
                           (Home / Apps / Games / Settings / Edit home)
      data/Models.kt       HomeStyle, TileSize, PinnedItem, GameEntry, GameSystem, SAMPLE_GAMES
      data/LauncherRepository.kt   DataStore persistence (home style, pinned items,
                           per-game emulator choice) + PackageManager app listing
                           (A–Z, category guess) + app launching
      clustertune/ClusterTune.kt   fallback-only integration (see research/clustertune.md)
      ui/theme/Theme.kt    colors #121116 / #1C1B21 / #C258A0, monospace kickers
      ui/components/Common.kt      Kicker, StatCard, DeviceVisual, AppRow
      ui/screens/ShowroomScreen.kt       home style A (device picker, battery/storage/
                           playtime stats, jump-back-in, pinned row)
      ui/screens/NowPlayingScreen.kt     home style B (hero game, up-next, drive-mode
                           toggle, fan slider — placeholder, does nothing)
      ui/screens/EssentialScreen.kt      home style C (clock, battery, four big tiles)
      ui/screens/DrawerScreen.kt         app drawer: search + category filters + PIN
      ui/screens/LibraryScreen.kt        per-system folders + launch sheet with
                           per-game emulator picker (choice persisted)
      ui/screens/SettingsScreen.kt       home-style picker (persisted)
      ui/screens/HomeEditScreen.kt       reorder (up/down), resize S/M/L, remove pinned items
    src/main/res/          themes.xml (platform NoActionBar parent — Compose material3
                           ships no XML themes), colors.xml, adaptive launcher icon
                           (placeholder gauge mark)
  research/clustertune.md  ClusterTune API v1 research (pre-existing; the launcher's
                           ClusterTune module follows it — fallback only for now)
```

## Build status

- `gradle help` and `gradle wrapper`: **BUILD SUCCESSFUL** (2026-11-30).
- `./gradlew assembleDebug`: **BUILD SUCCESSFUL** (2026-11-30, final clean
  build 16:08 UTC, zero warnings), after the fixes above plus two code fixes
  (XML theme parent changed from `Theme.Material3.DayNight.NoActionBar` —
  Compose material3 ships no XML themes, that name lives in the views
  `material` library — to the platform `android:Theme.Material.NoActionBar`;
  and `GameEntry.defaultEmulator` usages corrected to
  `game.system.defaultEmulator`).
- Debug APK: `~/workspace/android-launcher/app/build/outputs/apk/debug/app-debug.apk`
  (27.0 MB, package `com.overclocked.launcher`, versionCode 1 / versionName
  0.1.0, minSdk 33, targetSdk 34 — verified with `aapt2 dump badging`).
- Rebuilt 2026-11-30 17:31 UTC after the ClusterTune API v1 integration
  landed (`clustertune/ClusterTune.kt`, `ClusterTuneClient.kt`,
  `com.aure.clustertune.api.contract.ClusterTuneApi`): **BUILD SUCCESSFUL**
  in 8m 2s. That build first failed on the egress-CA rotation (wrapper
  download, PKIX "signature check failed"); fixed by rebuilding
  `egress-ca.jks` from the current bundle (new Hatch CA fingerprint
  `A4:01:…`) and adding the truststore to `JAVA_TOOL_OPTIONS` in `build.sh`
  so the wrapper JVM trusts it too (see "Truststore rotation" above).
- Not installed on any device. Next: sideload onto an Odin 3 / Retroid Pocket 6
  and test the drawer, game launching, and ClusterTune detection on hardware.
