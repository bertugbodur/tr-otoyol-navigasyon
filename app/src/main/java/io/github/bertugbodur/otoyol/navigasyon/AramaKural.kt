package io.github.bertugbodur.otoyol.navigasyon

import java.text.Normalizer
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sqrt

/**
 * Arama metni kuralları (Android'e bağımlı değil; JVM birim testleriyle sınanır).
 * pipeline/src/arama-kural.ts ile birebir aynı olmalı: dizin o kuralla üretiliyor.
 *
 * OTOYOL-DEVIR §5.1: önce tr-TR küçük harf, sonra ı → i. Uygulama ayrıca ş/ç/ğ/ö/ü'yü de katlar
 * (kütüphanedeki `aksanKatla: true` karşılığı): araç ekranlarının çoğunda Türkçe klavye yok.
 */
object AramaKural {
    private val TR = Locale.forLanguageTag("tr")
    private val AKSAN = Regex("[\\u0300-\\u036f]")
    private val AYRAC = Regex("[^\\p{L}\\p{N}]+")

    /** "Kadıköy İskelesi" → "kadikoy iskelesi" */
    fun normallestir(s: String): String {
        val k = s.lowercase(TR).replace("i̇", "i")
        val b = StringBuilder(k.length)
        for (h in k) b.append(
            when (h) {
                'ç' -> 'c'; 'ğ' -> 'g'; 'ı' -> 'i'; 'ö' -> 'o'; 'ş' -> 's'; 'ü' -> 'u'
                'â' -> 'a'; 'î' -> 'i'; 'û' -> 'u'; 'é' -> 'e'
                else -> h
            },
        )
        return Normalizer.normalize(b, Normalizer.Form.NFKD).replace(AKSAN, "").replace(AYRAC, " ").trim()
    }

    /** FTS4 sorgusu: her sözcük önek araması, en çok 6 sözcük. Boş sorguda null. */
    fun sorguIfadesi(s: String): String? =
        normallestir(s).split(" ").filter { it.isNotEmpty() }.take(6).takeIf { it.isNotEmpty() }?.joinToString(" ") { "$it*" }

    /** Kısa mesafeler için düzlem yaklaşımı (km). */
    fun mesafeKm(lon1: Double, lat1: Double, lon2: Double, lat2: Double): Double {
        val k = cos(Math.toRadians((lat1 + lat2) / 2))
        val dx = (lon2 - lon1) * k * 111.32
        val dy = (lat2 - lat1) * 110.57
        return sqrt(dx * dx + dy * dy)
    }
}
