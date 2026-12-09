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

android {
    namespace = "com.overclocked.launcher"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.overclocked.launcher"
        minSdk = 33
        targetSdk = 34
        versionCode = 74
        versionName = "0.4.5"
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

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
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
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.13")
    testImplementation("androidx.test:core:1.6.1")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("org.hamcrest:hamcrest:2.2")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
