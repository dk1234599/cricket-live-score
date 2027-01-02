import java.io.File

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val cricketApiKey: String = (System.getenv("CRICKET_API_KEY") ?: "")
    .trim()
    .replace("\\", "\\\\")
    .replace("\"", "\\\"")

val cricketApiKeyBackup: String = (System.getenv("CRICKET_API_KEY_BACKUP") ?: "")
    .trim()
    .replace("\\", "\\\\")
    .replace("\"", "\\\"")

val ciRunNumber: Int = (System.getenv("VERSION_CODE")
    ?: System.getenv("GITHUB_RUN_NUMBER"))
    ?.toIntOrNull()
    ?.takeIf { it > 0 }
    ?: 6
val appVersionCode: Int = 100 + ciRunNumber
val appVersionName: String = "1.0.$ciRunNumber"

val customDebugKeystorePath: String? = System.getenv("ANDROID_DEBUG_KEYSTORE_PATH")
    ?.trim()
    ?.takeIf { it.isNotEmpty() }
val debugKeystoreFile: File = if (customDebugKeystorePath != null) {
    file(customDebugKeystorePath)
} else {
    File(System.getProperty("user.home"), ".android/debug.keystore")
}

android {
    namespace = "com.cricketlivescore"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.cricketlivescore"
        minSdk = 24
        targetSdk = 35
        versionCode = appVersionCode
        versionName = appVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "CRICKET_API_KEY", "\"$cricketApiKey\"")
        buildConfigField("String", "CRICKET_API_KEY_BACKUP", "\"$cricketApiKeyBackup\"")
        buildConfigField("String", "AUTHOR_TAG", "\"dharamkarhana\"")
        buildConfigField("String", "AUTHOR_INITIALS", "\"DK\"")
    }

    signingConfigs {
        getByName("debug") {
            if (debugKeystoreFile.exists()) {
                storeFile = debugKeystoreFile
                storePassword = System.getenv("DEBUG_KEYSTORE_PASSWORD") ?: "android"
                keyAlias = System.getenv("DEBUG_KEY_ALIAS") ?: "androiddebugkey"
                keyPassword = System.getenv("DEBUG_KEY_PASSWORD") ?: "android"
            }
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debug")
        }
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.okhttp)
    implementation(libs.coil.compose)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)

    debugImplementation(libs.androidx.compose.ui.tooling)
}
