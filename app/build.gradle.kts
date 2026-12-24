plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "com.harakattashkeel.app"
    compileSdk = 35

    val defaultFreeAiProxyUrl = (
        providers.gradleProperty("freeAiProxyUrl").orNull
            ?: System.getenv("FREE_AI_PROXY_URL")
            ?: ""
        ).trim().trimEnd('/').replace("\\", "\\\\").replace("\"", "\\\"")

    defaultConfig {
        applicationId = "com.harakattashkeel.app"
        minSdk = 24
        targetSdk = 35
        versionCode = 5
        versionName = "1.0.4"
        buildConfigField("String", "DEFAULT_FREE_AI_PROXY_URL", "\"$defaultFreeAiProxyUrl\"")
    }

    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a", "x86_64")
            isUniversalApk = false
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("debug")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            isMinifyEnabled = false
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
        jniLibs {
            useLegacyPackaging = true
        }
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "META-INF/DEPENDENCIES",
                "META-INF/LICENSE",
                "META-INF/LICENSE.txt",
                "META-INF/NOTICE",
                "META-INF/NOTICE.txt",
                "org/bouncycastle/pqc/**"
            )
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.activity:activity-compose:1.10.1")

    implementation(platform("androidx.compose:compose-bom:2025.04.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.datastore:datastore-preferences:1.1.4")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.1")

    // Offline Arabic neural diacritizer (Ichkil ONNX v0.3.0)
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.21.0")

    // Offline Arabic OCR (Tesseract 4 Android)
    implementation("cz.adaptech.tesseract4android:tesseract4android:4.9.0")

    // HTTP client for Free Proxy / BYOK Hybrid AI Repair & Vision OCR
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    // PDF text extraction
    implementation("com.tom-roush:pdfbox-android:2.0.27.0")

    // EXIF orientation handling
    implementation("androidx.exifinterface:exifinterface:1.4.0")

    // CameraX
    val cameraVersion = "1.4.2"
    implementation("androidx.camera:camera-core:$cameraVersion")
    implementation("androidx.camera:camera-camera2:$cameraVersion")
    implementation("androidx.camera:camera-lifecycle:$cameraVersion")
    implementation("androidx.camera:camera-view:$cameraVersion")

    testImplementation("junit:junit:4.13.2")
}
