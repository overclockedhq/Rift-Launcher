pluginManagement {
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
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "overclocked-launcher"
include(":app")
include(":overlay-core")
include(":overlay")
