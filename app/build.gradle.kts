import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Release signing. Secrets never live in git: they come from keystore.properties (git-ignored,
// see keystore.properties.example) or, in CI, from PARAKH_* environment variables.
// With neither present the release build still works but is unsigned, so contributors and CI
// without secrets can build it. Google Play re-signs with its own key (Play App Signing);
// this is only the *upload* key.
val keystoreProperties = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

fun signingValue(property: String, env: String): String? =
    keystoreProperties.getProperty(property) ?: System.getenv(env)

android {
    // applicationId is permanent once published to Google Play. Confirm it before the first upload.
    namespace = "app.parakh"

    // The latest AndroidX libraries require compiling against API 37.1+. compileSdk only unlocks
    // newer APIs at build time; targetSdk (below) is what changes runtime behavior and what Google
    // Play enforces. A brand-new app has no legacy behavior to preserve, so it targets the latest API.
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "app.parakh"
        minSdk = 35
        targetSdk = 37
        // Bump for every Play upload, or pass -PversionCode=N (the Release bundle workflow does).
        versionCode = providers.gradleProperty("versionCode").map(String::toInt).getOrElse(1)
        versionName = "0.1.0"
    }

    val releaseStoreFile = signingValue("storeFile", "PARAKH_STORE_FILE")
    if (releaseStoreFile != null) {
        signingConfigs {
            create("release") {
                storeFile = rootProject.file(releaseStoreFile)
                storePassword = signingValue("storePassword", "PARAKH_STORE_PASSWORD")
                keyAlias = signingValue("keyAlias", "PARAKH_KEY_ALIAS")
                keyPassword = signingValue("keyPassword", "PARAKH_KEY_PASSWORD")
            }
        }
    } else {
        logger.warn("Parakh: no signing config found; release builds will be unsigned (see keystore.properties.example).")
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    lint {
        abortOnError = true
    }
}

dependencies {
    implementation(project(":core:detection"))

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.core.ktx)

    // Subscriptions (Google Play) and on-device text recognition for screenshots.
    // Both ML Kit models are bundled, so OCR works offline and no image ever leaves the phone.
    implementation(libs.play.billing.ktx)
    implementation(libs.mlkit.text.recognition)
    implementation(libs.mlkit.text.recognition.devanagari)

    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit4)
}
