package io.github.bertugbodur.otoyol.navigasyon

import android.database.sqlite.SQLiteDatabase
import java.io.File
import kotlin.math.ln

/** Arama sonucu. tur: sehir | kasaba | koy | semt | mahalle | sokak | poi:<anahtar>=<değer> */
data class Yer(val ad: String, val tur: String, val baglam: String, val lon: Double, val lat: Double, val km: Double? = null)

/**
 * Çevrimdışı arama: pipeline/src/arama.ts'in ürettiği arama-<sürüm>.sqlite (FTS4).
 * Metin kuralları: AramaKural.kt.
 */
class Arama(dosya: File) : AutoCloseable {
    private val db = SQLiteDatabase.openDatabase(dosya.absolutePath, null, SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS)

    fun ara(sorgu: String, konumLon: Double?, konumLat: Double?, adet: Int = 30): List<Yer> {
        val q = AramaKural.normallestir(sorgu)
        val ifade = AramaKural.sorguIfadesi(sorgu) ?: return emptyList()
        val sql = """
            SELECT y.ad, y.tur, y.baglam, y.lon, y.lat, y.onem, (y.anahtar = ?1) + (y.anahtar LIKE ?1 || '%') AS grup
            FROM ara JOIN yer y ON y.id = ara.docid WHERE ara MATCH ?2
            ORDER BY grup DESC, y.onem DESC LIMIT 300
        """.trimIndent()
        data class Aday(val yer: Yer, val puan: Double)
        val adaylar = ArrayList<Aday>()
        db.rawQuery(sql, arrayOf(q, ifade)).use { c ->
            while (c.moveToNext()) {
                val lon = c.getDouble(3); val lat = c.getDouble(4)
                val km = if (konumLon != null && konumLat != null) AramaKural.mesafeKm(konumLon, konumLat, lon, lat) else null
                // Önce ad eşleşmesi (tam > önek > içinde), sonra önem; yakın olan öne çıkar.
                val puan = c.getInt(6) * 1000.0 + c.getInt(5) - (km?.let { 12 * ln(1 + it) } ?: 0.0)
                adaylar += Aday(Yer(c.getString(0), c.getString(1), c.getString(2), lon, lat, km), puan)
            }
        }
        return adaylar.sortedByDescending { it.puan }.take(adet).map { it.yer }
    }

    /** Bir noktaya en yakın ilçe (yoksa il) adı: rota önizlemesinde başlangıç adı. */
    fun enYakinYerlesim(lon: Double, lat: Double): String? {
        for (turler in listOf("'kasaba'", "'sehir'")) {
            val sql = "SELECT ad, lon, lat FROM yer WHERE tur IN ($turler) AND lon BETWEEN ? AND ? AND lat BETWEEN ? AND ?"
            val d = 0.25
            db.rawQuery(sql, arrayOf("${lon - d}", "${lon + d}", "${lat - d}", "${lat + d}")).use { c ->
                var enIyi: String? = null; var enAz = Double.MAX_VALUE
                while (c.moveToNext()) {
                    val km = AramaKural.mesafeKm(lon, lat, c.getDouble(1), c.getDouble(2))
                    if (km < enAz) { enAz = km; enIyi = c.getString(0) }
                }
                if (enIyi != null) return enIyi
            }
        }
        return null
    }

    override fun close() = db.close()

    companion object {
        /** Tür kodunu kullanıcıya gösterilecek Türkçe etikete çevirir. */
        fun turAdi(tur: String): String = when {
            tur == "sehir" -> "Şehir"
            tur == "kasaba" -> "İlçe / kasaba"
            tur == "koy" -> "Köy"
            tur == "semt" -> "Semt"
            tur == "mahalle" -> "Mahalle"
            tur == "sokak" -> "Yol"
            else -> POI[tur.substringAfter("poi:")] ?: POI[tur.substringAfter("poi:").substringBefore("=")] ?: "Yer"
        }

        private val POI = mapOf(
            "amenity=fuel" to "Akaryakıt", "amenity=hospital" to "Hastane", "amenity=pharmacy" to "Eczane",
            "amenity=restaurant" to "Restoran", "amenity=cafe" to "Kafe", "amenity=school" to "Okul",
            "amenity=university" to "Üniversite", "amenity=parking" to "Otopark", "amenity=place_of_worship" to "İbadet yeri",
            "amenity=bus_station" to "Otogar", "amenity=ferry_terminal" to "İskele", "amenity=charging_station" to "Şarj istasyonu",
            "aeroway=aerodrome" to "Havalimanı", "aeroway=terminal" to "Terminal", "railway=station" to "Tren istasyonu", "railway=halt" to "Durak",
            "tourism=hotel" to "Otel", "tourism=attraction" to "Gezilecek yer", "tourism=museum" to "Müze",
            "historic=castle" to "Kale", "amenity" to "Hizmet", "shop" to "Mağaza", "tourism" to "Turizm",
            "leisure" to "Eğlence / spor", "historic" to "Tarihi yer",
        )
    }
}
