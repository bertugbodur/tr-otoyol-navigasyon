import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "io.github.bertugbodur.otoyol.navigasyon"
    compileSdk = 36
    // Kurulu NDK: yerel kütüphanelerin hata ayıklama sembolleri silinir (Valhalla 133 MB → ~10 MB).
    ndkVersion = "27.1.12297006"

    defaultConfig {
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        applicationId = "io.github.bertugbodur.otoyol.navigasyon"
        // Android multimedya ünitelerinin çoğu Android 10 ve üstü.
        minSdk = 29
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
    }

    // Yükleme anahtarı repoda değil: ~/.otoyol-imza/imza.properties (ya da -PotoyolImza=<dosya>).
    // Yoksa sürüm derlemesi hata ayıklama anahtarıyla imzalanır (yalnız yan yükleme içindir, Play kabul etmez).
    val imzaDosyasi = file((findProperty("otoyolImza") as String?) ?: "${System.getProperty("user.home")}/.otoyol-imza/imza.properties")
    signingConfigs {
        if (imzaDosyasi.exists()) create("yukleme") {
            val p = Properties().apply { imzaDosyasi.inputStream().use { load(it) } }
            storeFile = file(p.getProperty("storeFile"))
            storePassword = p.getProperty("storePassword")
            keyAlias = p.getProperty("keyAlias")
            keyPassword = p.getProperty("keyPassword")
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("yukleme") ?: signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        // Ferrostar java.time vb. kullanıyor; eski Android sürümleri için gerekli
        isCoreLibraryDesugaringEnabled = true
    }
    buildFeatures { compose = true; buildConfig = true }
    // Mimari başına ayrı APK: multimedya üniteleri arm64-v8a/armeabi-v7a, emülatör x86_64.
    // Not: NDK kuruluysa AGP yerel kütüphanelerin hata ayıklama sembollerini siler (Valhalla 133 MB → ~10 MB).
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a", "x86_64")
            isUniversalApk = false
        }
    }
    packaging {
        jniLibs { useLegacyPackaging = false }
    }
}

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.03.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.10.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.10.0")
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.documentfile:documentfile:1.1.0")

    // Harita: MapLibre Native (BSD-2-Clause), PMTiles desteği ile
    implementation("org.maplibre.gl:android-sdk:13.8.0")
    // Rota: Valhalla, cihazda (MIT)
    implementation("io.github.rallista:valhalla-mobile:0.6.6")
    implementation("io.github.rallista:valhalla-models-config:0.6.0")
    // Yönlendirme çekirdeği: konum eşleme, adım ilerletme, yoldan çıkma (BSD-3-Clause)
    implementation("com.stadiamaps.ferrostar:core:0.58.0")

    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")
    testImplementation("junit:junit:4.13.2")
    // JVM testlerinde Android'in org.json'u yalnız taslak; gerçeği (Public Domain)
    testImplementation("org.json:json:20250517")
    // Emülatör testleri (Apache-2.0)
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
}

// Harita stili, fontlar ve sprite'lar doğrudan kütüphaneden (@otoyol/map) gelir: tek kaynak.
android.sourceSets["main"].assets.srcDir("../../../packages/map/assets")
