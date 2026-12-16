package io.github.bertugbodur.otoyol.navigasyon

import android.content.Context
import java.io.File

/**
 * Cihazdaki veri dosyaları. Hepsi uygulamanın dış dosya klasöründe durur:
 *   Android/data/<paket>/files/veri/
 * Dosyalar USB/adb ile kopyalanabilir ya da uygulama içinden bir klasörden içe aktarılabilir.
 */
class Veri(context: Context) {
    val klasor: File = File(context.getExternalFilesDir(null), "veri").apply { mkdirs() }

    /** Otoyol katmanları (@otoyol/data: otoyol-<sürüm>.pmtiles) */
    val otoyol = File(klasor, "otoyol.pmtiles")
    /** Bütün yollar + 3D binalar (altlik-<sürüm>.pmtiles) */
    val altlik = File(klasor, "altlik.pmtiles")
    /** Valhalla rota verisi (valhalla_tiles.tar) */
    val rota = File(klasor, "valhalla_tiles.tar")
    /** Çevrimdışı arama dizini (SQLite FTS4) */
    val arama = File(klasor, "arama.sqlite")
    /** Otoyol noktaları (sürümün geojson/ klasörü): kavşak, gişe, tesis, akaryakıt, şarj */
    val noktaKlasoru: File = File(klasor, "noktalar").apply { mkdirs() }

    data class Durum(val ad: String, val dosya: File, val zorunlu: Boolean) {
        val varMi: Boolean get() = dosya.isFile && dosya.length() > 0
    }

    fun durum(): List<Durum> = listOf(
        Durum("Otoyol haritası", otoyol, zorunlu = true),
        Durum("Yollar ve binalar", altlik, zorunlu = false),
        Durum("Rota verisi", rota, zorunlu = false),
        Durum("Arama dizini", arama, zorunlu = false),
        Durum("Otoyol noktaları", File(noktaKlasoru, "junctions.geojson"), zorunlu = false),
    )

    val haritaHazir: Boolean get() = otoyol.isFile

    /**
     * Kütüphanenin statik stilini (assets/style-<tema>[-altlik].json) cihaz yollarına bağlar.
     * {data}/{altlik} → pmtiles://file://…, {base} → asset:// (fontlar ve sprite'lar APK içinde).
     */
    fun stil(context: Context, koyu: Boolean): String {
        val ad = buildString {
            append("style-").append(if (koyu) "koyu" else "acik")
            if (altlik.isFile) append("-altlik")
            append(".json")
        }
        val json = context.assets.open(ad).bufferedReader().use { it.readText() }
        return json
            .replace("pmtiles://{data}", "pmtiles://file://${otoyol.absolutePath}")
            .replace("pmtiles://{altlik}", "pmtiles://file://${altlik.absolutePath}")
            .replace("{base}/", "asset://")
    }
}
