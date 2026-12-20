import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Single source of truth for the version: the repo's version.properties.
val versionProps = Properties().apply { rootProject.file("version.properties").inputStream().use { load(it) } }
fun vp(k: String) = versionProps.getProperty(k, "0").trim().toInt()

android {
    namespace = "com.hereliesaz.smartfolders"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "com.hereliesaz.smartfolders"
        minSdk = 28
        targetSdk = 37
        // The central release workflows inject -PversionCode/-PversionName (one sequence for the
        // sideloaded APK and Play); version.properties is the fallback for local builds.
        versionCode = (project.findProperty("versionCode") as String?)?.trim()?.toIntOrNull()
            ?: versionProps.getProperty("versionCode")?.trim()?.toIntOrNull() ?: 1
        versionName = (project.findProperty("versionName") as String?)?.trim()
            ?: versionProps.getProperty("versionName")?.trim()
            ?: "${vp("versionMajor")}.${vp("versionMinor")}.${vp("versionPatch")}.${vp("versionBuild")}"
    }

    buildTypes {
        release {
            // R8 shrinks and obfuscates; the central Play workflow requires its mapping.txt.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    buildFeatures {
        compose = true
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.12.00")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.core:core-ktx:1.19.1")
    implementation("org.jsoup:jsoup:1.24.1")
    implementation("com.kieronquinn.smartspacer:sdk-plugin:1.1.2")
    implementation("androidx.work:work-runtime-ktx:2.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20261213")
}
