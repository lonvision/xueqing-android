plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.example.xueqing"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.example.xueqing"
        minSdk = 26
        targetSdk = 35
        val ciVersionCode = System.getenv("APP_VERSION_CODE")?.toIntOrNull() ?: 1
        val ciVersionName = System.getenv("APP_VERSION_NAME")?.takeIf { it.isNotBlank() } ?: "0.3.0"
        versionCode = ciVersionCode
        versionName = ciVersionName

        // 只打包手机常用的 ARM 架构，避免 ONNX Runtime / ML Kit 的原生库让安装包过大
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }

        vectorDrawables {
            useSupportLibrary = true
        }
    }

    val keystorePath = System.getenv("SIGNING_KEYSTORE_PATH")
    val hasCustomSigning = !keystorePath.isNullOrBlank() && File(keystorePath).exists()

    signingConfigs {
        if (hasCustomSigning) {
            create("release") {
                storeFile = File(keystorePath!!)
                storePassword = System.getenv("SIGNING_KEYSTORE_PASSWORD") ?: ""
                keyAlias = System.getenv("SIGNING_KEY_ALIAS") ?: ""
                keyPassword = System.getenv("SIGNING_KEY_PASSWORD") ?: ""
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // 未配置自定义签名时自动使用默认 debug 签名，确保零配置编译出的 APK 可直接在手机上安装
            signingConfig = if (hasCustomSigning) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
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

    // assets 里的 PaddleOCR 模型不压缩，读取更快
    androidResources {
        noCompress += listOf("onnx")
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.security.crypto)
    implementation(libs.androidx.exifinterface)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.okhttp)
    implementation(libs.mlkit.document.scanner)
    implementation(libs.onnxruntime.android)
    implementation(libs.mlkit.text.chinese)
}
