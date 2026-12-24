import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val firebaseProps = Properties().apply {
    val f = rootProject.file("firebase.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

fun cfg(name: String): String {
    val fromEnv = System.getenv(name)
    if (!fromEnv.isNullOrBlank()) return fromEnv.trim()
    return (firebaseProps.getProperty(name) ?: "").trim()
}

android {
    namespace = "com.moaz.sahaby"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.moaz.sahaby"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
        buildConfigField("String", "FB_API_KEY", "\"${cfg("FB_API_KEY")}\"")
        buildConfigField("String", "FB_APP_ID", "\"${cfg("FB_APP_ID")}\"")
        buildConfigField("String", "FB_PROJECT_ID", "\"${cfg("FB_PROJECT_ID")}\"")
        buildConfigField("String", "FB_SENDER_ID", "\"${cfg("FB_SENDER_ID")}\"")
        buildConfigField("String", "FB_STORAGE_BUCKET", "\"${cfg("FB_STORAGE_BUCKET")}\"")
        buildConfigField("String", "FB_AUTH_DOMAIN", "\"${cfg("FB_AUTH_DOMAIN")}\"")
    }

    signingConfigs {
        create("release") {
            storeFile = file("keystore.jks")
            storeType = "PKCS12"
            storePassword = (project.findProperty("SAHABY_STORE_PASSWORD") as String?) ?: "sahaby2026"
            keyAlias = (project.findProperty("SAHABY_KEY_ALIAS") as String?) ?: "sahaby"
            keyPassword = (project.findProperty("SAHABY_KEY_PASSWORD") as String?) ?: "sahaby2026"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.4")
    implementation("androidx.activity:activity-compose:1.9.1")
    implementation(platform("androidx.compose:compose-bom:2024.09.02"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.navigation:navigation-compose:2.8.0")
    implementation(platform("com.google.firebase:firebase-bom:33.3.0"))
    implementation("com.google.firebase:firebase-auth-ktx")
    implementation("com.google.firebase:firebase-firestore-ktx")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.8.1")
}
