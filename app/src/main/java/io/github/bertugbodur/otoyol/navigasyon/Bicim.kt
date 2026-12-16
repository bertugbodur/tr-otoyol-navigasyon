package io.github.bertugbodur.otoyol.navigasyon

import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/** Ekranda gösterilen sayıların biçimi (tasarım rehberi §6.8) ve rota özetleri. Saf Kotlin: JVM testli. */
object Bicim {

    /**
     * Otoyol numarası → adı. dist/release/geojson/motorway.geojson'dan üretildi: her numarada en çok
     * kullanılan `ad` (OSM, ODbL). Valhalla adımlarında otoyol adı çoğu zaman boş geliyor.
     */
    val OTOYOL_ADLARI = mapOf(
        "O-1" to "1. Çevre Yolu",
        "O-2" to "2. Çevre Yolu",
        "O-3" to "Avrupa Otoyolu",
        "O-4" to "Anadolu Otoyolu",
        "O-5" to "Bursa-İzmir Otoyolu",
        "O-6" to "Kınalı - Çanakkale Otoyolu",
        "O-7" to "Kuzey Marmara Otoyolu",
        "O-20" to "Ankara Çevre Yolu",
        "O-21" to "Ankara-Tarsus Otoyolu",
        "O-21A" to "Pozantı - Afyonkarahisar Otoyolu",
        "O-22" to "Bursa Çevre Yolu",
        "O-30" to "İzmir Çevre Yolu",
        "O-31" to "Aydın-Denizli Otoyolu",
        "O-32" to "İzmir-Çeşme Otoyolu",
        "O-33" to "Kuzey Ege Otoyolu",
        "O-51" to "Adana-Silifke Otoyolu",
        "O-52" to "Adana-Şanlıurfa Otoyolu",
        "O-53" to "Ceyhan-İskenderun Otoyolu",
        "O-54" to "Gaziantep Çevre Yolu",
    )
    val TR: Locale = Locale.forLanguageTag("tr")

    /** §6.8: 1 km üstü "1,4 km" (virgüllü, 1 ondalık; 100 km üstü tam sayı), altında "300 m" (50 m adım). */
    fun mesafe(metre: Double): String = when {
        metre < 975 -> "${maxOf(0, (metre / 50).roundToInt() * 50)} m"
        metre < 99_950 -> String.format(TR, "%.1f km", metre / 1000)
        else -> "${(metre / 1000).roundToInt()} km"
    }

    /** Yakında listesi: 50 m altı "Buradasın", üstü [mesafe]. */
    fun yakinMesafe(metre: Double): String = if (metre < 50.0) "Buradasın" else mesafe(metre)

    /** Toplam / kalan mesafe ("151 km", "14 km"; 10 km altında 1 ondalık). */
    fun toplam(metre: Double): String = when {
        metre < 975 -> mesafe(metre)
        metre < 9_950 -> String.format(TR, "%.1f km", metre / 1000)
        else -> "${(metre / 1000).roundToInt()} km"
    }

    /** "1 sa 42 dk", "13 dk". */
    fun sure(saniye: Double): String {
        val dk = (saniye / 60).roundToInt()
        return if (dk < 60) "$dk dk" else "${dk / 60} sa ${dk % 60} dk"
    }

    private val SAAT = DateTimeFormatter.ofPattern("HH:mm")
    private val TARIH = DateTimeFormatter.ofPattern("d MMM EEE", TR)

    fun saat(an: ZonedDateTime): String = an.format(SAAT)
    /** "16 Ara Çar". */
    fun tarih(an: ZonedDateTime): String = an.format(TARIH)
    fun varis(saniye: Double, simdi: LocalTime = LocalTime.now()): String = simdi.plusSeconds(saniye.toLong()).format(SAAT)

    /** Hız km/s; bilinmiyorsa null ("—" gösterilir, tahmin edilmez). */
    fun hiz(metreSaniye: Float?): Int? = metreSaniye?.let { (it * 3.6f).roundToInt() }

    /** Rota özetindeki yol kırılımı satırı (§6.3): otoyol rozeti + ad + uzunluk. */
    data class Parca(val rozet: String, val ad: String, val metre: Double, val otoyol: Boolean)

    /** Otoyollar rotadaki sırasıyla (en çok 3), geri kalan yollar tek satırda. */
    fun yolKirilimi(adimlar: List<Adim>): List<Parca> {
        val otoyollar = LinkedHashMap<String, MutableList<Adim>>()
        var diger = 0.0
        for (a in adimlar) {
            val no = a.otoyolNo
            if (no != null) otoyollar.getOrPut(no) { mutableListOf() } += a else diger += a.metre
        }
        val sirali = otoyollar.entries.toList()
        val gosterilen = sirali.sortedByDescending { (_, l) -> l.sumOf { it.metre } }.take(3).map { it.key }.toSet()
        val parcalar = ArrayList<Parca>()
        for ((no, l) in sirali) {
            val m = l.sumOf { it.metre }
            if (no !in gosterilen) { diger += m; continue }
            val ad = OTOYOL_ADLARI[no]
                ?: l.filter { it.ad.isNotBlank() && it.ad != no }.groupBy { it.ad }.maxByOrNull { (_, x) -> x.sumOf { it.metre } }?.key ?: "Otoyol"
            parcalar += Parca(no, ad, m, true)
        }
        if (diger >= 50) parcalar += Parca("Yol", "Diğer yollar", diger, false)
        return parcalar
    }

    /** Rotada otoyoldan son çıkış: son otoyol adımının bittiği yerden önceki son kavşak. */
    fun sonCikis(adimlar: List<Adim>, noktalar: List<RotaNoktasi>): RotaNoktasi? {
        val son = adimlar.indexOfLast { it.otoyolNo != null }
        if (son < 0) return null
        val bitis = adimlar.take(son + 1).sumOf { it.metre }
        return noktalar.lastOrNull { it.nokta.tur == NoktaTuru.KAVSAK && it.metre <= bitis + 300 && it.metre >= bitis - 5000 }
    }

    /** Sürüş "Sıradaki" (§6.8): gidilen metreden sonraki ilk [adet] nokta ve kalan mesafeleri. */
    fun siradakiler(noktalar: List<RotaNoktasi>, gidilen: Double, adet: Int = 3): List<Pair<Nokta, Double>> =
        noktalar.asSequence().filter { it.metre > gidilen }.take(adet).map { it.nokta to (it.metre - gidilen) }.toList()

    /** §6.8: "Sonra" yalnız ikinci manevra ilkinden en çok 2 km sonra geliyorsa gösterilir. */
    fun sonraGoster(araMetre: Double): Boolean = araMetre <= 2000.0

    /** Manevra noktasına 400 m'den yakın kavşak (yön kartında "K-22 Bolu Batı · …" için). */
    fun manevraKavsagi(noktalar: List<RotaNoktasi>, manevraMetre: Double): RotaNoktasi? =
        noktalar.filter { it.nokta.tur == NoktaTuru.KAVSAK && kotlin.math.abs(it.metre - manevraMetre) <= 400.0 }
            .minByOrNull { kotlin.math.abs(it.metre - manevraMetre) }

    /**
     * Yön talimatı: sondaki nokta atılır. Otoyoldan çıkış ya da çatalda manevra noktasında kavşak varsa
     * tasarımdaki gibi "K-22 Bolu Batı · sağdan çık" yazılır (Valhalla metni çoğu zaman yalnız levha adıdır).
     */
    fun talimat(metin: String?, kavsak: String?, tur: String? = null, yon: String? = null): String {
        val m = metin.orEmpty().trim().trimEnd('.')
        if (kavsak == null) return m
        if (tur == "OFF_RAMP" || tur == "FORK" || tur == "EXIT") {
            return "$kavsak · ${if (yon?.contains("LEFT") == true) "soldan çık" else "sağdan çık"}"
        }
        if (m.isEmpty()) return kavsak
        return "$kavsak · ${m.replaceFirstChar { it.lowercase(TR) }}"
    }
}
