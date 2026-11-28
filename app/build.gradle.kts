plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Versi aplikasi. versionCode WAJIB naik setiap rilis agar update bisa menimpa versi lama.
// CI mengisi DAXIA_BUILD_NUMBER (nomor run GitHub Actions), jadi tiap build otomatis lebih baru.
val appVersionName = "3.4.0"
val buildNumber = (System.getenv("DAXIA_BUILD_NUMBER") ?: "0").toIntOrNull() ?: 0
val appVersionCode = 3400 + buildNumber

android {
    namespace = "com.feynjf.daxia"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.feynjf.daxia"
        minSdk = 24
        targetSdk = 35
        versionCode = appVersionCode
        versionName = appVersionName
        buildConfigField("String", "UPDATE_REPO", "\"FeynJf/World-of-dexia-v2\"")
    }

    // Tanda tangan TETAP. Android hanya mau meng-update aplikasi bila tanda tangannya sama dengan
    // versi yang sudah terpasang. Sebelumnya setiap build CI membuat kunci debug baru, sehingga
    // update gagal dan pemain harus uninstall (data akun ikut hilang).
    // Rilis resmi bisa memakai secret KEYSTORE_*; jika kosong dipakai app/dexia.keystore.
    signingConfigs {
        create("daxia") {
            val envStore = System.getenv("DAXIA_KEYSTORE_FILE")
            storeFile = if (!envStore.isNullOrBlank()) file(envStore) else file("dexia.keystore")
            storePassword = System.getenv("DAXIA_KEYSTORE_PASSWORD")?.takeIf { it.isNotBlank() } ?: "daxia-update"
            keyAlias = System.getenv("DAXIA_KEY_ALIAS")?.takeIf { it.isNotBlank() } ?: "daxia"
            keyPassword = System.getenv("DAXIA_KEY_PASSWORD")?.takeIf { it.isNotBlank() } ?: "daxia-update"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("daxia")
        }
        release {
            signingConfig = signingConfigs.getByName("daxia")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    buildFeatures {
        buildConfig = true
    }

    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.webkit:webkit:1.12.1")
}
