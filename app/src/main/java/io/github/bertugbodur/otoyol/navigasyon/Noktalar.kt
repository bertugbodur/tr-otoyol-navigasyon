package io.github.bertugbodur.otoyol.navigasyon

import org.json.JSONObject
import java.io.File
import kotlin.math.cos
import kotlin.math.sqrt

enum class NoktaTuru(val genelAd: String) {
    KAVSAK("Kavşak"), GISE("Gişe"), TESIS("Dinlenme tesisi"), AKARYAKIT("Akaryakıt"), SARJ("Şarj istasyonu")
}

/** Kütüphane verisindeki bir otoyol noktası (sürümün geojson/ klasörü). */
data class Nokta(
    val tur: NoktaTuru,
    val ad: String?,
    val numara: String?,
    val hedef: String?,
    val otoyol: String?,
    val yon: String?,
    val km: Double?,
    val lon: Double,
    val lat: Double,
) {
    /** Listelerde görünen ad: kavşakta "K-14 İzmit Doğu", adsız kavşakta yön levhası. */
    val etiket: String get() = when (tur) {
        NoktaTuru.KAVSAK -> listOfNotNull(numara, ad).joinToString(" ").ifBlank { hedef?.split(';')?.firstOrNull()?.let { "$it yönü" } ?: "Kavşak" }
        NoktaTuru.GISE -> "Gişe"
        else -> tur.genelAd
    }

    /** Aynı kavşağın iki yöndeki kaydı aynı anahtarı taşır (§10 madde 2). */
    val anahtar: String get() = "${tur.name}|$otoyol|${numara ?: ""}|${ad ?: hedef ?: ""}"
}

/** Rotadaki bir nokta: rotanın başından metre. */
data class RotaNoktasi(val nokta: Nokta, val metre: Double)

class Noktalar(val liste: List<Nokta>) {

    /** Ana harita "Yakında": akaryakıt, tesis, şarj ve kavşaktan her birinin en yakını (kuş uçuşu, km). */
    /** Her türün en yakın noktası (en fazla YAKIN_KM), mesafeye göre sıralı. */
    fun yakinda(lon: Double, lat: Double): List<Pair<Nokta, Double>> =
        listOf(NoktaTuru.AKARYAKIT, NoktaTuru.TESIS, NoktaTuru.SARJ, NoktaTuru.KAVSAK).mapNotNull { t ->
            liste.asSequence().filter { it.tur == t }
                .map { it to AramaKural.mesafeKm(lon, lat, it.lon, it.lat) }
                .minByOrNull { it.second }
        }.filter { it.second <= YAKIN_KM }.sortedBy { it.second }

    /**
     * Rotanın üstündeki noktalar, rotadaki sırasıyla. Otoyolun iki yönündeki kayıtlardan yalnız
     * gidilen yöndeki kalır (noktaların km'si rotada artıyorsa "ileri"); tekrarlar birleşir.
     */
    fun rotaUzerinde(geometri: List<DoubleArray>): List<RotaNoktasi> {
        if (geometri.size < 2) return emptyList()
        val izdusum = Izdusum(geometri)
        val adaylar = liste.mapNotNull { n ->
            val esik = if (n.tur == NoktaTuru.TESIS || n.tur == NoktaTuru.AKARYAKIT || n.tur == NoktaTuru.SARJ) 150.0 else 40.0
            izdusum.bul(n.lon, n.lat, esik)?.let { RotaNoktasi(n, it) }
        }
        // Otoyol başına gidiş yönü: km değeri rota boyunca artıyor mu?
        val yonler = adaylar.filter { it.nokta.otoyol != null && it.nokta.km != null }
            .groupBy { it.nokta.otoyol!! }
            .mapValues { (_, l) -> l.groupBy { it.nokta.yon }.maxByOrNull { (y, ll) -> egilimUyumu(ll, y) }?.key }
        val secili = adaylar.filter { a ->
            val beklenen = yonler[a.nokta.otoyol]
            beklenen == null || a.nokta.yon == null || a.nokta.yon == beklenen
        }.sortedBy { it.metre }
        // Aynı anahtar 2 km içinde bir kez.
        val sonGorulen = HashMap<String, Double>()
        return secili.filter { r ->
            val once = sonGorulen[r.nokta.anahtar]
            sonGorulen[r.nokta.anahtar] = r.metre
            once == null || r.metre - once > 2000
        }
    }

    /** Konumun bulunduğu otoyolda yaklaşık km: aynı otoyoldaki en yakın iki noktanın km'si arasında. */
    fun otoyolKm(otoyol: String, lon: Double, lat: Double): Double? {
        val l = liste.filter { it.otoyol == otoyol && it.km != null }
            .map { it to AramaKural.mesafeKm(lon, lat, it.lon, it.lat) }
            .sortedBy { it.second }
        val a = l.getOrNull(0) ?: return null
        if (a.second > 15) return null
        // İkinci nokta ilkinden en az 1 km uzakta olmalı: aynı kavşağın iki yön kaydı birbirine
        // yüzlerce metre yakın; aralarında enterpolasyon km'yi bir yerde dondurur.
        val b = l.firstOrNull { (n, d) ->
            d < 25 && n.km!! != a.first.km!! && AramaKural.mesafeKm(a.first.lon, a.first.lat, n.lon, n.lat) >= 1.0
        } ?: return a.first.km
        val (ax, ay) = yerel(a.first.lon, a.first.lat, lat)
        val (bx, by) = yerel(b.first.lon, b.first.lat, lat)
        val (px, py) = yerel(lon, lat, lat)
        val dx = bx - ax; val dy = by - ay
        val t = (((px - ax) * dx + (py - ay) * dy) / (dx * dx + dy * dy)).coerceIn(-0.5, 1.5)
        return a.first.km!! + t * (b.first.km!! - a.first.km!!)
    }

    companion object {
        /** Sürümün geojson/ klasöründen alınan dosyalar. */
        val DOSYALAR: Map<String, NoktaTuru> = mapOf(
            "junctions.geojson" to NoktaTuru.KAVSAK, "toll_points.geojson" to NoktaTuru.GISE,
            "services.geojson" to NoktaTuru.TESIS, "fuel.geojson" to NoktaTuru.AKARYAKIT, "charging.geojson" to NoktaTuru.SARJ,
        )

        private const val YAKIN_KM = 50.0

        fun yukle(klasor: File): Noktalar = Noktalar(DOSYALAR.flatMap { (ad, tur) ->
            val f = File(klasor, ad)
            if (f.isFile) runCatching { ayristir(tur, f.readText()) }.getOrDefault(emptyList()) else emptyList()
        })

        fun ayristir(tur: NoktaTuru, geojson: String): List<Nokta> {
            val ozellikler = JSONObject(geojson).getJSONArray("features")
            return (0 until ozellikler.length()).mapNotNull { i ->
                val f = ozellikler.getJSONObject(i)
                val g = f.optJSONObject("geometry") ?: return@mapNotNull null
                if (g.optString("type") != "Point") return@mapNotNull null
                val k = g.getJSONArray("coordinates")
                val p = f.optJSONObject("properties") ?: JSONObject()
                fun s(a: String) = p.optString(a).takeIf { p.has(a) && !p.isNull(a) && it.isNotBlank() }
                val n = Nokta(
                    tur, s("ad"), s("numara"), s("hedef"), s("otoyol"), s("yon"),
                    if (p.has("hesaplananKm") && !p.isNull("hesaplananKm")) p.getDouble("hesaplananKm") else null,
                    k.getDouble(0), k.getDouble(1),
                )
                n.takeIf { tur != NoktaTuru.KAVSAK || kavsakMi(it) }
            }
        }

        /**
         * §10 madde 3: kavşak listesine adı, numarası ve yön levhası olmayan kayıtlar ile
         * kavşak olmayan tesis girişleri (ör. "KGM … Bakım Şefliği") girmez.
         */
        fun kavsakMi(n: Nokta): Boolean {
            if (n.numara != null) return true
            val etiket = listOfNotNull(n.ad, n.hedef).joinToString(" ")
            return etiket.isNotBlank() && !KAVSAK_DEGIL.containsMatchIn(etiket)
        }

        /** Kütüphanedeki (@otoyol/core) kuralla aynı. Büyük İ/Ş/Ü açıkça yazıldı: büyük-küçük katlama onlara güvenilmez. */
        private val KAVSAK_DEGIL = Regex("\\bKGM\\b|[Bb]ak[ıi]m|[Şş]efli|[Mm]üdürlü|[İi]şletme|[Ss]ervis [Aa]lan|[Tt]esis")

        /** Bir yön grubunun km değerleri rota boyunca ne kadar düzenli artıyor/azalıyor. */
        private fun egilimUyumu(l: List<RotaNoktasi>, yon: String?): Int {
            if (yon == null) return -1
            val s = l.sortedBy { it.metre }
            var artan = 0
            for (i in 1 until s.size) if (s[i].nokta.km!! > s[i - 1].nokta.km!!) artan++
            return if (yon == "ileri") artan * 2 + l.size else (s.size - 1 - artan) * 2 + l.size
        }

        private fun yerel(lon: Double, lat: Double, lat0: Double): Pair<Double, Double> =
            lon * 111_320.0 * cos(Math.toRadians(lat0)) to lat * 110_540.0
    }
}

/** Bir çizgi üzerinde noktanın izdüşümü: çizgiye uzaklık eşiğin altındaysa çizginin başından metre. */
class Izdusum(private val g: List<DoubleArray>) {
    private val lat0 = g[0][1]
    private val kx = 111_320.0 * cos(Math.toRadians(lat0))
    private val ky = 110_540.0
    private val birikim = DoubleArray(g.size).also { b ->
        for (i in 1 until g.size) b[i] = b[i - 1] + uz(g[i - 1], g[i])
    }
    private val minLon = g.minOf { it[0] } - 0.02; private val maxLon = g.maxOf { it[0] } + 0.02
    private val minLat = g.minOf { it[1] } - 0.02; private val maxLat = g.maxOf { it[1] } + 0.02

    val toplam: Double get() = birikim.last()

    private fun uz(a: DoubleArray, b: DoubleArray): Double {
        val dx = (b[0] - a[0]) * kx; val dy = (b[1] - a[1]) * ky
        return sqrt(dx * dx + dy * dy)
    }

    fun bul(lon: Double, lat: Double, esikMetre: Double): Double? {
        if (lon < minLon || lon > maxLon || lat < minLat || lat > maxLat) return null
        var enIyi = Double.MAX_VALUE; var konum = 0.0
        for (i in 1 until g.size) {
            val ax = g[i - 1][0] * kx; val ay = g[i - 1][1] * ky
            val bx = g[i][0] * kx; val by = g[i][1] * ky
            val px = lon * kx; val py = lat * ky
            val dx = bx - ax; val dy = by - ay
            val l2 = dx * dx + dy * dy
            val t = if (l2 == 0.0) 0.0 else (((px - ax) * dx + (py - ay) * dy) / l2).coerceIn(0.0, 1.0)
            val qx = ax + t * dx - px; val qy = ay + t * dy - py
            val d = qx * qx + qy * qy
            if (d < enIyi) { enIyi = d; konum = birikim[i - 1] + t * sqrt(l2) }
        }
        return if (sqrt(enIyi) <= esikMetre) konum else null
    }
}
