# Building the Rift launcher and Rift Overlay APKs

This repo builds two Android apps from one project:

| App | Gradle module | Application id | Android Studio module name |
| --- | --- | --- | --- |
| Rift launcher | `:app` | `com.overclocked.launcher` | `app` |
| Rift Overlay | `:overlay` | `com.overclocked.overlay` | `overlay` |

Shared overlay code lives in the `:overlay-core` library. Overlay fixes belong there so both APKs pick them up.

## Android Studio signed APK

1. Open this repo in Android Studio and wait for Gradle sync.
2. Use **Build > Generate Signed App Bundle / APK**.
3. Choose **APK**.
4. In the module list, pick:
   - **app** to build the Rift launcher
   - **overlay** to build Rift Overlay
5. Use the same signing key as the existing launcher builds (`keystore.properties` on the build machine).
6. Finish the wizard. Repeat with the other module when you need the other APK.

The two apps can be installed together. If both are installed, Rift Overlay steps aside and the launcher keeps drawing the overlay.

## Gradle assemble tasks

From the repo root:

```sh
# Launcher debug / release
sh ./gradlew :app:assembleDebug
sh ./gradlew :app:assembleRelease

# Overlay app debug / release
sh ./gradlew :overlay:assembleDebug
sh ./gradlew :overlay:assembleRelease
```

Quick compile check for both apps:

```sh
sh ./gradlew :app:compileDebugKotlin :overlay:compileDebugKotlin --no-daemon
```

Outputs land under `app/build/outputs/apk/` and `overlay/build/outputs/apk/`.
