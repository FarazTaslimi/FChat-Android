plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.android.libraries.mapsplatform.secrets-gradle-plugin")
}

android {
    namespace = "com.fchat.mobile"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.fchat.mobile"
        minSdk = 26
        targetSdk = 35
        versionCode = (project.findProperty("fchat.versionCode")?.toString()?.toIntOrNull()
            ?: System.getenv("FCHAT_VERSION_CODE")?.toIntOrNull()
            ?: 10)
        versionName = (project.findProperty("fchat.versionName")?.toString()
            ?: System.getenv("FCHAT_VERSION_NAME")
            ?: "1.0.0")
        buildConfigField("String", "FCHAT_API_BASE_URL", "\"https://fchat-y673.onrender.com/\"")
        buildConfigField("String", "FCHAT_API_SOURCE", "\"android\"")
        buildConfigField("String", "GITHUB_REPO", "\"FarazTaslimi/FChat-Android\"")
    }

    signingConfigs {
        create("debugConfig") {
            storeFile = file("${rootDir}/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debugConfig")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    packaging { resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" } }
}

secrets {
    propertiesFileName = ".env"
    defaultPropertiesFileName = ".env.example"
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.02.00"))
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("io.github.webrtc-sdk:android:125.6422.06.1")
}
