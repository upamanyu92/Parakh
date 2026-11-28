pluginManagement {
    repositories {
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

rootProject.name = "parakh"

// Pure-JVM modules: build and test anywhere with just a JDK.
include(":core:detection")
include(":backend")

// The Android app needs an Android SDK. Include it only when one is configured
// (local.properties `sdk.dir`, ANDROID_HOME or ANDROID_SDK_ROOT) so the JVM modules
// stay buildable on machines and CI jobs without the SDK.
val localProperties = java.util.Properties().apply {
    val file = file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
val hasAndroidSdk = localProperties.getProperty("sdk.dir") != null ||
    !System.getenv("ANDROID_HOME").isNullOrBlank() ||
    !System.getenv("ANDROID_SDK_ROOT").isNullOrBlank()

if (hasAndroidSdk) {
    include(":app")
} else {
    logger.warn("Parakh: no Android SDK found, skipping :app (set sdk.dir in local.properties or ANDROID_HOME).")
}
