// Overclocked Launcher — root build file
buildscript {
    repositories {
        all {
            if (this is org.gradle.api.artifacts.repositories.MavenArtifactRepository &&
                url.toString().contains("localMvnRepository")
            ) {
                content {
                    excludeGroup("com.google.errorprone")
                    excludeGroup("com.google.j2objc")
                }
            }
        }
        google()
        mavenCentral()
    }
}

plugins {
    id("com.android.application") version "8.5.2" apply false
    id("com.android.library") version "8.5.2" apply false
    id("org.jetbrains.kotlin.android") version "2.0.20" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.20" apply false
    id("org.jetbrains.kotlin.plugin.serialization") version "2.0.20" apply false
    // v0.2.4: emulator-free Compose screenshot renders of the control center.
    id("app.cash.paparazzi") version "1.3.4" apply false
}
