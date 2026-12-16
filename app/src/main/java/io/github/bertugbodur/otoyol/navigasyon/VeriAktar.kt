package io.github.bertugbodur.otoyol.navigasyon

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import java.io.File

/**
 * Bir klasördeki (USB bellek, SD kart, İndirilenler) veri dosyalarını uygulamanın veri klasörüne kopyalar.
 * Tanınan adlar: otoyol-*.pmtiles, altlik-*.pmtiles, arama-*.sqlite, valhalla_tiles*.tar ve
 * sürümdeki geojson/ klasöründen nokta dosyaları (junctions, toll_points, services, fuel, charging).
 */
object VeriAktar {
    fun hedef(veri: Veri, ad: String): File? {
        val a = ad.lowercase()
        return when {
            a.startsWith("otoyol") && a.endsWith(".pmtiles") -> veri.otoyol
            a.startsWith("altlik") && a.endsWith(".pmtiles") -> veri.altlik
            a.startsWith("arama") && a.endsWith(".sqlite") -> veri.arama
            a.startsWith("valhalla") && a.endsWith(".tar") -> veri.rota
            a in Noktalar.DOSYALAR -> File(veri.noktaKlasoru, a)
            else -> null
        }
    }

    /** ilerleme(dosya adı, kopyalanan bayt, toplam bayt). Kopyalanan dosya sayısını döner. */
    fun aktar(context: Context, klasor: Uri, veri: Veri, ilerleme: (String, Long, Long) -> Unit): Int {
        val kok = DocumentFile.fromTreeUri(context, klasor) ?: return 0
        var sayi = 0
        // Sürüm klasöründe nokta dosyaları geojson/ alt klasöründe durur.
        val dosyalar = kok.listFiles().flatMap { if (it.isDirectory && it.name == "geojson") it.listFiles().toList() else listOf(it) }
        for (d in dosyalar) {
            val ad = d.name ?: continue
            val hedef = hedef(veri, ad) ?: continue
            val gecici = File(hedef.parentFile, "${hedef.name}.gecici")
            val toplam = d.length()
            context.contentResolver.openInputStream(d.uri)?.use { giris ->
                gecici.outputStream().use { cikis ->
                    val tampon = ByteArray(1 shl 20)
                    var kopya = 0L
                    while (true) {
                        val n = giris.read(tampon)
                        if (n < 0) break
                        cikis.write(tampon, 0, n)
                        kopya += n
                        ilerleme(ad, kopya, toplam)
                    }
                }
            } ?: continue
            hedef.delete()
            if (!gecici.renameTo(hedef)) error("$ad taşınamadı")
            sayi++
        }
        return sayi
    }
}
