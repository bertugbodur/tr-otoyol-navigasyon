package io.github.bertugbodur.otoyol.navigasyon

import android.content.Context
import com.stadiamaps.ferrostar.core.CustomRouteProvider
import com.valhalla.valhalla.Valhalla
import com.valhalla.valhalla.config.ValhallaConfigFactory
import org.json.JSONArray
import org.json.JSONObject
import uniffi.ferrostar.Route
import uniffi.ferrostar.UserLocation
import uniffi.ferrostar.Waypoint
import uniffi.ferrostar.createOsrmResponseParser
import java.io.File

/**
 * Rota tercihleri. Valhalla 3.9.2 belgesi (docs/api/route/api-reference.md):
 * `use_highways` / `use_tolls` 0–1 arası bir istektir; 0 "kaçınmaya çalışır" ama garanti etmez.
 * `exclude_*` seçenekleri kesin yasaktır ama belge "büyük olasılıkla yol bulunamaz" diyor; bu yüzden
 * kullanılmıyor. Kaçınılamayan ücretli yol / otoyol rotada kalırsa RotaSonuc bunu bildirir.
 */
data class RotaSecenek(val otoyoldanKacin: Boolean = false, val ucretlidenKacin: Boolean = false)

/** Hesaplanan bir rota ve Valhalla'nın OSRM yanıtındaki yol sınıflarından çıkan bilgiler. */
data class RotaSonuc(val rota: Route, val ucretli: Boolean, val otoyol: Boolean, val adimlar: List<Adim> = emptyList())

/** OSRM yanıtındaki bir adım: yol adı, yol numarası (O-4, D-100), uzunluk ve otoyol mu. Sırası Route.steps ile aynı. */
data class Adim(val ad: String, val ref: String, val metre: Double, val otoyol: Boolean) {
    /** Adımın otoyol numarası (ref "O-4;E-80" gibi olabilir). */
    val otoyolNo: String? get() = ref.split(';', ' ').map { it.trim() }.firstOrNull { OTOYOL_NO.matches(it) }

    companion object { private val OTOYOL_NO = Regex("O-\\d+[A-Z]?") }
}

/**
 * Cihazda, internetsiz rota: Valhalla (valhalla_tiles.tar) → OSRM biçimi → Ferrostar Route.
 * Talimatlar Türkçe (Valhalla tr-TR yerel dili); afiş ve sesli talimatlar Valhalla'dan gelir.
 */
class Rota(private val context: Context, private val tar: File) : CustomRouteProvider, AutoCloseable {
    private var motor: Valhalla? = null
    private val ayristirici = createOsrmResponseParser(6u)

    /** Yeniden rota (Ferrostar getRoutes'u çağırır) da aynı tercihleri kullanır. */
    @Volatile var secenek = RotaSecenek()

    @Synchronized
    private fun motor(): Valhalla = motor ?: Valhalla(context, ValhallaConfigFactory.usingTileExtract(tar.absolutePath)).also { motor = it }

    /** Önizleme: ana rota ve (varsa) en çok 2 alternatif. */
    fun hesapla(konum: UserLocation, hedefler: List<Waypoint>): List<RotaSonuc> {
        val yanit = motor().routeRaw(istek(konum, hedefler, secenek, alternatif = 2).toString())
        val rotalar = ayristirici.parseResponse(yanit.toByteArray())
        val siniflar = yolSiniflari(yanit)
        val adimlar = adimlar(yanit)
        return rotalar.mapIndexed { i, r ->
            val s = siniflar.getOrElse(i) { emptySet() }
            val a = adimlar.getOrElse(i) { emptyList() }.takeIf { it.size == r.steps.size }.orEmpty()
            sonAdimlar = a
            RotaSonuc(r, ucretli = "toll" in s, otoyol = "motorway" in s, adimlar = a)
        }.also { l -> sonAdimlar = l.firstOrNull()?.adimlar.orEmpty() }
    }

    /** Son hesaplanan (ya da yeniden hesaplanan) rotanın adımları; seyir ekranı kullanır. */
    @Volatile var sonAdimlar: List<Adim> = emptyList(); private set

    /** Önizlemede seçilen rota başlatılınca onun adımları geçerli olur. */
    fun adimlariSec(a: List<Adim>) { sonAdimlar = a }

    /** Ferrostar: seyir sırasında rotadan çıkınca. Alternatif istenmez (daha hızlı). */
    override suspend fun getRoutes(userLocation: UserLocation, waypoints: List<Waypoint>): List<Route> {
        val yanit = motor().routeRaw(istek(userLocation, waypoints, secenek, alternatif = 0).toString())
        val rotalar = ayristirici.parseResponse(yanit.toByteArray())
        adimlar(yanit).firstOrNull()?.takeIf { it.size == rotalar.firstOrNull()?.steps?.size }?.let { sonAdimlar = it }
        return rotalar
    }

    override fun close() { motor?.close(); motor = null }

    companion object {
        /** Valhalla /route isteği (OSRM biçiminde yanıt, Türkçe talimatlar). */
        fun istek(konum: UserLocation, hedefler: List<Waypoint>, secenek: RotaSecenek, alternatif: Int): JSONObject {
            val noktalar = JSONArray()
            noktalar.put(JSONObject().apply {
                put("lat", konum.coordinates.lat); put("lon", konum.coordinates.lng)
                konum.courseOverGround?.let { put("heading", it.degrees.toInt()); put("heading_tolerance", 45) }
            })
            for (w in hedefler) noktalar.put(JSONObject().put("lat", w.coordinate.lat).put("lon", w.coordinate.lng).put("type", "break"))
            val tercih = JSONObject()
            if (secenek.otoyoldanKacin) tercih.put("use_highways", 0.0)
            if (secenek.ucretlidenKacin) tercih.put("use_tolls", 0.0)
            return JSONObject()
                .put("locations", noktalar)
                .put("costing", "auto")
                .put("costing_options", JSONObject().put("auto", tercih))
                .put("units", "kilometers")
                .put("language", "tr-TR")
                .put("format", "osrm")
                .put("banner_instructions", true)
                .put("voice_instructions", true)
                // Valhalla: alternatifler yalnız 2 noktalı rotalarda desteklenir.
                .put("alternates", if (hedefler.size == 1) alternatif else 0)
        }

        /** OSRM yanıtında her rota için adımlar (bacaklar sırayla birleştirilir, Ferrostar'daki gibi). */
        fun adimlar(osrmJson: String): List<List<Adim>> {
            val rotalar = JSONObject(osrmJson).optJSONArray("routes") ?: return emptyList()
            return (0 until rotalar.length()).map { i ->
                val liste = ArrayList<Adim>()
                val bacaklar = rotalar.getJSONObject(i).optJSONArray("legs") ?: JSONArray()
                for (b in 0 until bacaklar.length()) {
                    val adimlar = bacaklar.getJSONObject(b).optJSONArray("steps") ?: continue
                    for (a in 0 until adimlar.length()) {
                        val o = adimlar.getJSONObject(a)
                        var motorway = false
                        val kesisimler = o.optJSONArray("intersections")
                        if (kesisimler != null) for (k in 0 until kesisimler.length()) {
                            val c = kesisimler.getJSONObject(k).optJSONArray("classes") ?: continue
                            for (j in 0 until c.length()) if (c.getString(j) == "motorway") motorway = true
                        }
                        liste += Adim(o.optString("name"), o.optString("ref"), o.optDouble("distance", 0.0), motorway)
                    }
                }
                liste
            }
        }

        /** OSRM yanıtında her rota için kesişimlerdeki yol sınıfları (toll, motorway, ferry, …). */
        fun yolSiniflari(osrmJson: String): List<Set<String>> {
            val rotalar = JSONObject(osrmJson).optJSONArray("routes") ?: return emptyList()
            return (0 until rotalar.length()).map { i ->
                val siniflar = HashSet<String>()
                val bacaklar = rotalar.getJSONObject(i).optJSONArray("legs") ?: JSONArray()
                for (b in 0 until bacaklar.length()) {
                    val adimlar = bacaklar.getJSONObject(b).optJSONArray("steps") ?: continue
                    for (a in 0 until adimlar.length()) {
                        val kesisimler = adimlar.getJSONObject(a).optJSONArray("intersections") ?: continue
                        for (k in 0 until kesisimler.length()) {
                            val c = kesisimler.getJSONObject(k).optJSONArray("classes") ?: continue
                            for (j in 0 until c.length()) siniflar += c.getString(j)
                        }
                    }
                }
                siniflar
            }
        }
    }
}
