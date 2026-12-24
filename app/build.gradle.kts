import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("app.cash.paparazzi")
}

// Stable signing key (v0.1.13): debug builds used to be signed with
// auto-generated debug keys that change per VM, so updates failed
// with "package conflicts with an existing package". All builds now
// use the one keystore in keystore.properties (local-only, never in
// a repo). If it is ever missing, builds fall back to the default
// debug key instead of failing — but that would break updates again,
// so treat a missing keystore as a real problem.
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) load(keystorePropertiesFile.inputStream())
}
val hasStableKey = keystorePropertiesFile.exists() &&
    keystoreProperties.containsKey("storeFile")

// ScreenScraper shared dev credentials (Dec 10, 2026): Rift's own
// developer id/password, read from local.properties (gitignored,
// local-only, never committed) into BuildConfig. Chris adds these two
// lines on his build machine — without them the build simply has no
// shared credentials and ScreenScraper shows as needing setup until
// the user enters their own in Settings. No credential value ever
// appears in source.
val localPropertiesFile = rootProject.file("local.properties")
val localProperties = Properties().apply {
    if (localPropertiesFile.exists()) load(localPropertiesFile.inputStream())
}
/** A string literal for buildConfigField, escaped so quotes/backslashes in a password can't break the build. */
fun configStringLiteral(value: String): String =
    "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

// Native code. With app/libs/discord_partner_sdk.aar present
// (Discord Social SDK 1.11.24259, prefab) the CMake build runs: it builds
// libra_hash.so from vendored rcheevos, and libdiscord_social.so from
// the current discord_jni.cpp. That glue is the full SDK login plus the
// 0.6 calling and invite JNI. The older jniLibs-discord-prebuilt
// libdiscord_social.so is not packaged: it lacks nativeCreateOrJoinLobby,
// nativeStartCall, and nativePollInvites. Set
// -Prift.discordNativeBuild=false to force the prebuilt path for the
// partner SDK and ra_hash libraries only.
val discordAar = file("libs/discord_partner_sdk.aar")
val discordNativeBuild = discordAar.exists() &&
    project.findProperty("rift.discordNativeBuild")?.toString() != "false"

android {
    namespace = "com.overclocked.launcher"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.overclocked.launcher"
        minSdk = 33
        targetSdk = 34
        versionCode = 85
        versionName = "0.5.9"
        // ScreenScraper shared dev credentials (local.properties → BuildConfig; blank when absent).
        buildConfigField("String", "SCREENSCRAPER_DEV_ID", configStringLiteral(localProperties.getProperty("screenscraper.devId", "")))
        buildConfigField("String", "SCREENSCRAPER_DEV_PASSWORD", configStringLiteral(localProperties.getProperty("screenscraper.devPassword", "")))
        // v0.4.5/B54: NDK for the Discord Social SDK native glue (r27c).
        ndkVersion = "27.2.12479018"
        if (discordNativeBuild) {
            externalNativeBuild {
                cmake {
                    // Ask AGP for the live glue by name so a stale CMake
                    // cache cannot silently omit libdiscord_social.so.
                    targets += listOf("ra_hash", "discord_social")
                }
            }
        }
    }

    signingConfigs {
        create("overclocked") {
            keyAlias = keystoreProperties.getProperty("keyAlias")
            keyPassword = keystoreProperties.getProperty("keyPassword")
            storeFile = keystoreProperties.getProperty("storeFile")
                ?.let { rootProject.file(it) }
            storePassword = keystoreProperties.getProperty("storePassword")
        }
    }

    buildTypes {
        debug {
            if (hasStableKey) signingConfig = signingConfigs.getByName("overclocked")
        }
        release {
            isMinifyEnabled = false
            if (hasStableKey) signingConfig = signingConfigs.getByName("overclocked")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    androidResources {
        noCompress += "wav"
    }

    buildFeatures {
        compose = true
        buildConfig = true
        // v0.4.5/B54: prefab exposes the Discord AAR's discord_partner_sdk
        // package to CMake (find_package). Only on for the native build.
        prefab = discordNativeBuild
    }

    if (discordNativeBuild) {
        externalNativeBuild {
            cmake {
                path = file("src/main/cpp/CMakeLists.txt")
                version = "3.22.1"
            }
        }
    } else {
        sourceSets.getByName("main").jniLibs.srcDirs(
            "src/main/jniLibs-discord-partner-prebuilt",
            "src/main/jniLibs-ra-hash-prebuilt",
        )
    }
}

// Fail the native merge if the AAR packaged the partner SDK but the
// CMake-built Social SDK glue never landed in the APK libs. That is the
// state that makes Link Discord report that the Social SDK could not start.
if (discordNativeBuild) {
    listOf("debug", "release").forEach { variant ->
        val mergeTask = "merge${variant.replaceFirstChar { it.uppercase() }}NativeLibs"
        tasks.matching { it.name == mergeTask }.configureEach {
            doLast {
                val libRoot = layout.buildDirectory
                    .dir("intermediates/merged_native_libs/$variant/out/lib")
                    .get()
                    .asFile
                if (!libRoot.isDirectory) return@doLast
                libRoot.listFiles()?.filter { it.isDirectory }?.forEach { abiDir ->
                    val partner = abiDir.resolve("libdiscord_partner_sdk.so")
                    val social = abiDir.resolve("libdiscord_social.so")
                    if (partner.exists() && !social.exists()) {
                        throw GradleException(
                            "libdiscord_social.so is missing for ${abiDir.name}. " +
                                "A normal Android build must package the CMake-built Social SDK glue " +
                                "with full SDK login and 0.6 calling JNI."
                        )
                    }
                }
            }
        }
    }
}

dependencies {
    implementation(project(":overlay-core"))

    val composeBom = platform("androidx.compose:compose-bom:2024.09.00")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3:1.3.0")
    // NOTE: material-icons-extended is deliberately NOT a dependency — it is a
    // huge artifact and dexing it OOMs the Gradle daemon on this memory-limited
    // VM (384 MB heap). Only material-icons-core icons are used (they come in
    // transitively with material3): Home, Settings, List, PlayArrow, Edit.
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.5")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.5")
    implementation("androidx.navigation:navigation-compose:2.7.7")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.2")
    // v0.4.2: daily update check (WorkManager periodic work — the
    // launcher checks the Rift-Launcher GitHub releases once a day
    // and notifies when a newer build is out).
    implementation("androidx.work:work-runtime-ktx:2.9.0")
    // B47+: Steam QR token login (QR rendering + encrypted token store).
    implementation("com.google.zxing:core:3.5.3")
    implementation("androidx.security:security-crypto:1.1.0-alpha06")
    // androidx.browser for the Discord OAuth link (Custom Tabs).
    implementation("androidx.browser:browser:1.8.0")
    // Icon packs can include SVG files. Raster formats use BitmapFactory / ImageDecoder.
    implementation("com.caverock:androidsvg-aar:1.4")
    // 0.5.0: Cover Flow detail panel plays the ScreenScraper video
    // snap muted and looping. 1.4.x is the last line that builds
    // against compileSdk 34.
    implementation("androidx.media3:media3-exoplayer:1.4.1")
    implementation("androidx.media3:media3-ui:1.4.1")
    // RVZ hashing for RetroAchievements: RvzAccess decompresses
    // Dolphin RVZ groups with zstd (Dolphin's default RVZ
    // compression). 1.5.7-12 is the newest 1.5.7 AAR that builds
    // against compileSdk 34: 1.5.7-13 and later declare
    // minCompileSdk=37 in their AAR metadata, and this project is
    // on compileSdk 34 (AGP 8.5.2, max 34) — 1.5.7-29 failed the
    // build on that check. 1.5.7-12 ships no AAR metadata (no
    // minCompileSdk constraint) and the same Zstd API the reader
    // uses (Zstd.decompress only); verified on Maven Central it
    // ships jni/arm64-v8a/libzstd-jni-1.5.7-12.so plus the other
    // three ABIs. Trade-off: 1.5.7-12 predates the CVE-2026-87823
    // fix that landed in 1.5.7-16, so moving back to 1.5.7-29 (or
    // 1.6.0) needs a compileSdk 37 + AGP toolchain bump first.
    // The AAR form is required on Android: the plain jar's native
    // lib loads from classpath resources (/linux/aarch64/...) that
    // are never packaged into an APK, so every RVZ decompress
    // failed on-device (logcat Dec 9: dlopen failed, library
    // "libzstd-jni-1.5.7-29.so" not found). The AAR ships
    // jni/arm64-v8a/libzstd-jni-1.5.7-12.so, which AGP packages
    // into the APK's lib/ so System.loadLibrary finds it — this is
    // the declaration zstd-jni's own README prescribes for Android.
    // The plain jar stays on the unit-test classpath (same README).
    implementation("com.github.luben:zstd-jni:1.5.7-12@aar")
    testImplementation("com.github.luben:zstd-jni:1.5.7-12")
    // Discord Social SDK 1.11.24259. No client secret anywhere: the app ID
    // is baked in as DiscordSocial.DEFAULT_CLIENT_ID.
    if (discordNativeBuild) {
        implementation(files("libs/discord_partner_sdk.aar"))
    } else {
        // The SDK's Java side (com.discord.socialsdk.*, com.discord.org.webrtc.*)
        // converted unchanged from the B73 APK's dex.
        implementation(files("libs/discord-social-sdk-java.jar"))
    }
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.13")
    testImplementation("androidx.test:core:1.6.1")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("org.hamcrest:hamcrest:2.2")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
