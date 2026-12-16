import java.security.MessageDigest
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

// ───── Kütüphane (github.com/bertugbodur/turkiye-otoyol) ─────
// Harita stili, fontlar, sprite'lar (packages/map/assets) ve arama testinin örnekleri
// (pipeline/test/arama-normallestir.json) kopyalanmaz: sabit bir commit'ten indirilir, SHA-256 ile doğrulanır,
// build/otoyol-kutuphane altına konur. Yerel geliştirme: -PotoyolKutuphane=../turkiye-otoyol (doğrulama yapılmaz).
// Kütüphane güncellenince KUTUPHANE_COMMIT ve KUTUPHANE_SHA256 birlikte değişir (README "Kütüphane sürümü").
val KUTUPHANE_COMMIT = "0fe86be1b8b1d73fd4c5f6e604bfdbeaa33a1d2b"
val KUTUPHANE_SHA256 = "2f7b93665edfe3fe709f40386bb73ebaf6a447bb36394d02c33bc017a1d7d6fd"
val kutuphaneDizini = layout.buildDirectory.dir("otoyol-kutuphane").get().asFile
val yerelKutuphane = (findProperty("otoyolKutuphane") as String?)?.let { rootProject.file(it) }

/** Dosya adı + içerik özetlerinden tek özet (sıralı), sıkıştırma biçiminden bağımsız. */
fun kutuphaneOzeti(kok: File): String {
    val md = MessageDigest.getInstance("SHA-256")
    fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }
    kok.walkTopDown().filter { it.isFile }.map { it.relativeTo(kok).invariantSeparatorsPath to it }.sortedBy { it.first }
        .forEach { (yol, f) -> md.update("$yol\u0000${hex(MessageDigest.getInstance("SHA-256").digest(f.readBytes()))}\n".toByteArray()) }
    return hex(md.digest())
}

val kutuphaneyiAl by tasks.registering {
    description = "Kütüphanenin harita varlıklarını ve arama örneklerini build/otoyol-kutuphane altına koyar."
    inputs.property("commit", KUTUPHANE_COMMIT)
    inputs.property("yerel", yerelKutuphane?.absolutePath ?: "")
    inputs.property("dogrula", findProperty("otoyolKutuphaneDogrula") ?: "")
    if (yerelKutuphane != null) {
        inputs.dir(File(yerelKutuphane, "packages/map/assets"))
        inputs.file(File(yerelKutuphane, "pipeline/test/arama-normallestir.json"))
    }
    outputs.dir(kutuphaneDizini)
    doLast {
        delete(kutuphaneDizini)
        val kaynak: File
        if (yerelKutuphane != null) {
            kaynak = yerelKutuphane
        } else {
            val arsiv = File(temporaryDir, "kutuphane.tar.gz")
            uri("https://codeload.github.com/bertugbodur/turkiye-otoyol/tar.gz/$KUTUPHANE_COMMIT").toURL().openStream()
                .use { g -> arsiv.outputStream().use { g.copyTo(it) } }
            val acik = File(temporaryDir, "acik").also { delete(it) }
            copy { from(tarTree(resources.gzip(arsiv))); into(acik) }
            kaynak = acik.listFiles()!!.single { it.isDirectory }
        }
        copy { from(File(kaynak, "packages/map/assets")); into(File(kutuphaneDizini, "assets")) }
        copy { from(File(kaynak, "pipeline/test/arama-normallestir.json")); into(kutuphaneDizini) }
        if (yerelKutuphane == null || findProperty("otoyolKutuphaneDogrula") == "true") {
            val ozet = kutuphaneOzeti(kutuphaneDizini)
            check(ozet == KUTUPHANE_SHA256) { "Kütüphane doğrulanamadı: SHA-256 $ozet, beklenen $KUTUPHANE_SHA256" }
        }
    }
}
android.sourceSets["main"].assets.srcDir(File(kutuphaneDizini, "assets"))
tasks.named("preBuild") { dependsOn(kutuphaneyiAl) }
tasks.withType<Test>().configureEach { dependsOn(kutuphaneyiAl); systemProperty("otoyol.kutuphane", kutuphaneDizini.absolutePath) }
