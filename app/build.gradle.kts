plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.spiderstudio.songs.labs"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.spiderstudio.songs.labs"
        minSdk = 29
        targetSdk = 34
        versionCode = 1
        versionName = "labs-0.1"

        // تجربة: معمارية موبايلات اليوم فقط (بتوفّر حوالي 30 ميغا). لو التثبيت فشل بـ NO_MATCHING_ABIS ضيف "armeabi-v7a"
        ndk { abiFilters += listOf("arm64-v8a") }
    }

    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        debug { isMinifyEnabled = false }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    packaging {
        // مكتبة youtubedl-android بتحتاج استخراج المكتبات الأصلية (python/ffmpeg) من الـ APK
        jniLibs { useLegacyPackaging = true }
        resources.excludes += setOf("META-INF/*.kotlin_module", "META-INF/DEPENDENCIES", "META-INF/LICENSE*", "META-INF/NOTICE*")
    }
}

dependencies {
    implementation("io.github.junkfood02.youtubedl-android:library:0.18.1")
    implementation("io.github.junkfood02.youtubedl-android:ffmpeg:0.18.1")
}
