plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "id.local.clone"

    // Kunci tetap yang disimpan di repo, supaya setiap build punya tanda tangan yang sama
    // dan bisa dipasang sebagai pembaruan di atas versi sebelumnya.
    signingConfigs {
        create("localclone") {
            storeFile = file("keystore/localclone.jks")
            storePassword = "localclone123"
            keyAlias = "localclone"
            keyPassword = "localclone123"
        }
    }
    compileSdk = 35

    defaultConfig {
        applicationId = "id.local.clone"
        minSdk = 28
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"

        ndk {
            // Hanya arm64-v8a untuk mengecilkan APK. HP 32-bit lama tidak didukung.
            abiFilters += listOf("arm64-v8a")
        }
        externalNativeBuild {
            ndkBuild {
                // -DANDROID wajib agar JNI hev-jni.c ikut terkompilasi.
                // -Os dan gc-sections membuang kode yang tidak dipakai agar .so lebih kecil.
                arguments += listOf(
                    "APP_PLATFORM=android-28",
                    "APP_CFLAGS=-DANDROID -Os -ffunction-sections -fdata-sections",
                    "APP_LDFLAGS=-Wl,--gc-sections"
                )
            }
        }
    }

    externalNativeBuild {
        ndkBuild {
            path = file("src/main/cpp/Android.mk")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("localclone")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    // Hanya untuk FileProvider. Library lain tidak dipakai.
    implementation("androidx.core:core-ktx:1.13.1")
}
