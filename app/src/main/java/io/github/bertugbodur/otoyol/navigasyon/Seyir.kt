package io.github.bertugbodur.otoyol.navigasyon

import android.app.Application
import android.location.Location
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.stadiamaps.ferrostar.core.FerrostarCore
import com.stadiamaps.ferrostar.core.NavigationState
import com.stadiamaps.ferrostar.core.http.HttpClientProvider
import com.stadiamaps.ferrostar.core.http.IResponse
import com.stadiamaps.ferrostar.core.location.AndroidLocationProvider
import com.stadiamaps.ferrostar.core.location.NavigationLocationProviding
import com.stadiamaps.ferrostar.core.location.SimulatedLocationProvider
import com.stadiamaps.ferrostar.core.service.FerrostarForegroundServiceManager
import com.stadiamaps.ferrostar.core.location.toUserLocation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import uniffi.ferrostar.CourseFiltering
import uniffi.ferrostar.GeographicCoordinate
import uniffi.ferrostar.NavigationControllerConfig
import uniffi.ferrostar.Route
import uniffi.ferrostar.RouteDeviation
import uniffi.ferrostar.RouteDeviationTracking
import uniffi.ferrostar.RouteRequest
import uniffi.ferrostar.TripState
import uniffi.ferrostar.Waypoint
import uniffi.ferrostar.WaypointAdvanceMode
import uniffi.ferrostar.WaypointKind
import uniffi.ferrostar.stepAdvanceDistanceEntryAndExit
import uniffi.ferrostar.stepAdvanceDistanceToEndOfStep

/** Uygulamanın akışı (tasarım rehberi §7): ana harita → rota önizleme → sürüş → ana harita. */
sealed interface Asama {
    data object Bosta : Asama
    /** rotalar[0] Valhalla'nın önerdiği, gerisi alternatifler; secili kullanıcının seçtiği. */
    data class Onizleme(
        val hedef: Yer,
        val rotalar: List<RotaSonuc> = emptyList(),
        val secili: Int = 0,
        val hata: String? = null,
        val hesaplaniyor: Boolean = true,
        val sureMs: Long? = null,
        /** Rotaların üstündeki noktalar (rotalar ile aynı sırada). */
        val noktalar: List<List<RotaNoktasi>> = emptyList(),
        /** Başlangıca en yakın ilçe adı. */
        val baslangic: String? = null,
    ) : Asama {
        val sonuc: RotaSonuc? get() = rotalar.getOrNull(secili)
        val rota: Route? get() = sonuc?.rota
        val rotaNoktalari: List<RotaNoktasi> get() = noktalar.getOrNull(secili).orEmpty()
    }
    data class Seyirde(
        val hedef: Yer,
        val durum: NavigationState,
        val toplamMetre: Double,
        val noktalar: List<RotaNoktasi> = emptyList(),
        val adimlar: List<Adim> = emptyList(),
    ) : Asama
}

/** Son gidilenler (§6.7): yalnız bu cihazda saklanır. */
data class Gecmis(val yer: Yer, val yol: String?, val metre: Double, val saniye: Double)


class Seyir(app: Application) : AndroidViewModel(app) {
    val veri = Veri(app)
    val ses = Ses(app)

    var asama by mutableStateOf<Asama>(Asama.Bosta); private set
    var sonuclar by mutableStateOf<List<Yer>>(emptyList()); private set
    var sorgu by mutableStateOf(""); private set
    private var konumDurumu by mutableStateOf<Location?>(null)
    /** Son konum. Her yeni konum hareket kilidini de günceller (§6.1). */
    var konum: Location?
        get() = konumDurumu
        private set(v) {
            val y = v?.let { HizHesabi.tamamla(it, oncekiFarkli) }
            konumDurumu = y
            if (y != null && oncekiFarkli.let { it == null || it.latitude != y.latitude || it.longitude != y.longitude }) oncekiFarkli = y
            harekette = hareketKilidi.guncelle(y?.takeIf { it.hasSpeed() }?.let { it.speed * 3.6 }, android.os.SystemClock.elapsedRealtime())
        }
    /** Hız hesabı için bir önceki farklı konum. */
    private var oncekiFarkli: Location? = null
    private val hareketKilidi = HareketKilidi()
    /** Araç hareket halinde mi (§6.1): arama ve uzun listeler kilitli. */
    var harekette by mutableStateOf(false); private set
    var veriSurumu by mutableStateOf(0); private set
    var noktalar by mutableStateOf(Noktalar(emptyList())); private set

    private val ayarlar = app.getSharedPreferences("ayarlar", android.content.Context.MODE_PRIVATE)

    var simulasyon by mutableStateOf(ayarlar.getBoolean("simulasyon", false)); private set
    fun simulasyonAyarla(acik: Boolean) { simulasyon = acik; ayarlar.edit().putBoolean("simulasyon", acik).apply() }

    /** Kamera eğik (3B) mi. Ana harita 2B açılır (tasarım 1), sürüş 3B başlar (tasarım 3). */
    var uc by mutableStateOf(false)


    var temaModu by mutableStateOf(runCatching { TemaModu.valueOf(ayarlar.getString("tema", "OTOMATIK")!!) }.getOrDefault(TemaModu.OTOMATIK)); private set
    fun temaAyarla(m: TemaModu) { temaModu = m; ayarlar.edit().putString("tema", m.name).apply() }


    var sesAcik by mutableStateOf(ayarlar.getBoolean("ses", true)); private set
    fun sesAyarla(acik: Boolean) { sesAcik = acik; ses.setMuted(!acik); ayarlar.edit().putBoolean("ses", acik).apply() }

    /** Rota tercihleri (kalıcı). Değişince açık önizleme yeniden hesaplanır. */
    var secenek by mutableStateOf(RotaSecenek(ayarlar.getBoolean("otoyoldanKacin", false), ayarlar.getBoolean("ucretlidenKacin", false))); private set
    fun secenekAyarla(yeni: RotaSecenek) {
        secenek = yeni
        ayarlar.edit().putBoolean("otoyoldanKacin", yeni.otoyoldanKacin).putBoolean("ucretlidenKacin", yeni.ucretlidenKacin).apply()
        (asama as? Asama.Onizleme)?.let { sec(it.hedef) }
    }

    var gecmis by mutableStateOf(gecmisOku()); private set

    /** §6.1: sürüş modunda ve araç hareket halindeyken arama (ve uzun listeler) kilitli. */
    val aramaKilitli: Boolean get() = AramaKilidi.kilitli(asama, harekette)

    /** Kilitliyken dokunulursa gösterilecek kısa uyarı. */
    val kilitMesaji: String get() = AramaKilidi.mesaj(asama)

    /** §6.1: ilk kullanımda bir kez gösterilen güvenlik uyarısı. */
    var uyariGoruldu by mutableStateOf(ayarlar.getBoolean("uyariGoruldu", false)); private set
    fun uyariOnayla() { uyariGoruldu = true; ayarlar.edit().putBoolean("uyariGoruldu", true).apply() }

    fun rotaSec(i: Int) {
        val o = asama as? Asama.Onizleme ?: return
        if (i in o.rotalar.indices) asama = o.copy(secili = i)
    }

    private var arama: Arama? = null
    private var rota: Rota? = null
    private var cekirdek: FerrostarCore? = null
    private var aramaIsi: Job? = null
    private var konumIsi: Job? = null
    private var seyirIsi: Job? = null
    private var rotaIsi: Job? = null

    /** Devir §6.3: yönlendirme yalnız seyir sırasında ön plan hizmetiyle (kalıcı bildirim) sürer, varışta/bitince kapanır. */
    private val onPlan by lazy { FerrostarForegroundServiceManager(getApplication(), SeyirBildirimi(getApplication())) }

    init { ses.setMuted(!sesAcik); veriYenile() }

    /** Veri dosyaları değişince (içe aktarma sonrası) arama, rota ve nokta verisini yeniden açar. */
    fun veriYenile() {
        arama?.close(); arama = null
        rota?.close(); rota = null
        if (veri.arama.isFile) arama = runCatching { Arama(veri.arama) }.getOrNull()
        if (veri.rota.isFile) rota = Rota(getApplication(), veri.rota)
        viewModelScope.launch { noktalar = withContext(Dispatchers.IO) { Noktalar.yukle(veri.noktaKlasoru) } }
        veriSurumu++
    }

    val aramaHazir get() = arama != null
    val rotaHazir get() = rota != null

    /** Konum izni verildikten sonra çağrılır. */
    fun konumuBaslat() {
        if (konumIsi != null) return
        val saglayici = AndroidLocationProvider(getApplication())
        konumIsi = viewModelScope.launch {
            runCatching { saglayici.lastLocation() }.getOrNull()?.let { konum = it }
            // Sürüşte konum Ferrostar'dan (rotaya oturtulmuş) gelir.
            runCatching { saglayici.locationUpdates(1000).collect { if (asama !is Asama.Seyirde) konum = it } }
        }
    }

    fun ara(metin: String) {
        if (aramaKilitli) return
        sorgu = metin
        aramaIsi?.cancel()
        val a = arama ?: return
        if (metin.isBlank()) { sonuclar = emptyList(); return }
        aramaIsi = viewModelScope.launch {
            delay(150)
            val k = konum
            sonuclar = withContext(Dispatchers.IO) { runCatching { a.ara(metin, k?.longitude, k?.latitude) }.getOrDefault(emptyList()) }
        }
    }

    fun aramayiTemizle() { sorgu = ""; sonuclar = emptyList() }

    fun sec(hedef: Yer) {
        aramayiTemizle()
        val r = rota
        val k = konum
        if (r == null) { asama = Asama.Onizleme(hedef, hata = "Rota verisi yok (valhalla_tiles.tar)", hesaplaniyor = false); return }
        if (k == null) { asama = Asama.Onizleme(hedef, hata = "Konum bekleniyor", hesaplaniyor = false); return }
        r.secenek = secenek
        val istek = Asama.Onizleme(hedef)
        asama = istek
        rotaIsi?.cancel()
        val n = noktalar
        val a = arama
        rotaIsi = viewModelScope.launch {
            val t = System.nanoTime()
            val sonuc = withContext(Dispatchers.IO) { runCatching { r.hesapla(k.toUserLocation(), listOf(hedefNoktasi(hedef))) } }
            val ms = (System.nanoTime() - t) / 1_000_000
            if (asama !== istek) return@launch
            val l = sonuc.getOrElse { e ->
                asama = Asama.Onizleme(hedef, hata = "Rota hesaplanamadı: ${e.message ?: e.javaClass.simpleName}", hesaplaniyor = false)
                return@launch
            }
            if (l.isEmpty()) { asama = Asama.Onizleme(hedef, hata = "Rota bulunamadı", hesaplaniyor = false); return@launch }
            val rn = withContext(Dispatchers.Default) { l.map { n.rotaUzerinde(it.rota.geometry.map { c -> doubleArrayOf(c.lng, c.lat) }) } }
            val bas = withContext(Dispatchers.IO) { runCatching { a?.enYakinYerlesim(k.longitude, k.latitude) }.getOrNull() }
            if (asama !== istek) return@launch
            asama = Asama.Onizleme(hedef, l, 0, null, false, ms, rn, bas)
        }
    }

    fun iptal() { bitir(); asama = Asama.Bosta; uc = false }

    fun baslat() {
        val o = asama as? Asama.Onizleme ?: return
        val sonuc = o.sonuc ?: return
        val route = sonuc.rota
        val r = rota ?: return
        r.adimlariSec(sonuc.adimlar)
        uc = true
        gecmisEkle(Gecmis(o.hedef, anaYol(sonuc.adimlar), route.distance, route.steps.sumOf { it.duration }))
        val saglayici: NavigationLocationProviding = if (simulasyon) {
            SimulatedLocationProvider(viewModelScope, warpFactor = 2u).also { it.setRoute(route) }
        } else AndroidLocationProvider(getApplication())
        val core = FerrostarCore(r, KullanilmayanHttp, saglayici, YAPILANDIRMA, onPlan)
        core.spokenInstructionObserver = ses
        cekirdek = core
        core.startNavigation(route, YAPILANDIRMA)
        var sonGeometri: List<GeographicCoordinate>? = null
        var seyirNoktalari = o.rotaNoktalari
        var toplam = route.distance
        var varisIsi: Job? = null
        var gezindi = false
        var sapmaAni: Long? = null
        var sonTalimat: String? = null
        seyirIsi = viewModelScope.launch {
            core.state.collect { d ->
                val ts = d.tripState
                if (ts is TripState.Navigating) gezindi = true
                // Bildirimdeki "Rotayı bitir" çekirdeği durdurur; durum boşa döner, ekran da ana haritaya döner.
                if (gezindi && ts is TripState.Idle) { iptal(); return@collect }
                if (BuildConfig.DEBUG && ts is TripState.Navigating) {
                    if (ts.deviation is RouteDeviation.Deviation && sapmaAni == null) {
                        sapmaAni = System.nanoTime(); Log.i(ETIKET, "sapma algılandı")
                    }
                    val talimat = ts.visualInstruction?.primaryContent?.text
                    if (talimat != sonTalimat) { sonTalimat = talimat; Log.i(ETIKET, "talimat: $talimat") }
                }
                // Yeniden rota: geometri değişince rota üstündeki noktalar yeniden bulunur.
                if (d.routeGeometry.isNotEmpty() && sonGeometri != null && d.routeGeometry != sonGeometri) {
                    val g = d.routeGeometry.map { c -> doubleArrayOf(c.lng, c.lat) }
                    val n = noktalar
                    seyirNoktalari = withContext(Dispatchers.Default) { n.rotaUzerinde(g) }
                    toplam = Izdusum(g).toplam
                    sapmaAni?.let { Log.i(ETIKET, "yeniden rota: ${(System.nanoTime() - it) / 1_000_000} ms (sapmadan yeni rotaya)") }
                    sapmaAni = null
                }
                if (d.routeGeometry.isNotEmpty()) sonGeometri = d.routeGeometry
                asama = Asama.Seyirde(o.hedef, d, toplam, seyirNoktalari, r.sonAdimlar)
                (d.tripState as? TripState.Navigating)?.userLocation?.let { u ->
                    konum = Location("seyir").apply {
                        latitude = u.coordinates.lat; longitude = u.coordinates.lng
                        u.courseOverGround?.let { bearing = it.degrees.toFloat() }
                        u.speed?.let { speed = it.value.toFloat() }
                        accuracy = u.horizontalAccuracy.toFloat()
                        time = System.currentTimeMillis()
                        elapsedRealtimeNanos = android.os.SystemClock.elapsedRealtimeNanos()
                    }
                }
                // Varış: Ferrostar Complete ya da rotada VARIS_METRE'den az kaldı. İkincisi gerekli: son dönüş adımı
                // çok kısaysa (ör. 3 m) bir önceki adım "5 m geç" çıkış koşulunu hiç sağlamaz, araç hedefte durur, trip
                // Complete olmaz (Faz 4, İzmir → Manisa sürüşünde görüldü).
                val vardi = d.tripState is TripState.Complete ||
                    (ts is TripState.Navigating && ts.progress.distanceRemaining <= VARIS_METRE)
                if (vardi && varisIsi == null) {
                    if (BuildConfig.DEBUG) Log.i(ETIKET, "varış")
                    ses.soyle("Varış noktasına ulaştınız")
                    // §7: hedefe varınca ana haritaya dönülür.
                    varisIsi = launch { delay(8000); iptal() }
                }
            }
        }
    }

    fun bitir() {
        seyirIsi?.cancel(); seyirIsi = null
        cekirdek?.stopNavigation(); cekirdek = null
        ses.stopAndClearQueue()
        if (asama is Asama.Seyirde) asama = Asama.Bosta
    }

    private fun gecmisOku(): List<Gecmis> = runCatching {
        val a = JSONArray(ayarlar.getString("gecmis", "[]"))
        (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            Gecmis(
                Yer(o.getString("ad"), o.getString("tur"), o.getString("baglam"), o.getDouble("lon"), o.getDouble("lat")),
                o.optString("yol").ifBlank { null }, o.getDouble("metre"), o.getDouble("saniye"),
            )
        }
    }.getOrDefault(emptyList())

    private fun gecmisEkle(g: Gecmis) {
        gecmis = (listOf(g) + gecmis.filterNot { it.yer.ad == g.yer.ad && it.yer.lat == g.yer.lat && it.yer.lon == g.yer.lon }).take(GECMIS_EN_COK)
        val a = JSONArray()
        gecmis.forEach { x ->
            a.put(JSONObject().put("ad", x.yer.ad).put("tur", x.yer.tur).put("baglam", x.yer.baglam).put("lon", x.yer.lon).put("lat", x.yer.lat)
                .put("yol", x.yol ?: "").put("metre", x.metre).put("saniye", x.saniye))
        }
        ayarlar.edit().putString("gecmis", a.toString()).apply()
    }

    override fun onCleared() {
        bitir(); ses.kapat(); arama?.close(); rota?.close()
    }

    companion object {
        private const val GECMIS_EN_COK = 5
        /** Yalnız hata ayıklama derlemesinde; konum yazılmaz (devir §0.9). */
        const val ETIKET = "otoyol-seyir"
        /** Hedefe bu kadar metre kala varılmış sayılır (Ferrostar'ın varış adımı koşuluyla aynı eşik). */
        const val VARIS_METRE = 15.0

        fun hedefNoktasi(y: Yer) = Waypoint(GeographicCoordinate(y.lat, y.lon), WaypointKind.BREAK, null)

        /** Rotada en uzun gidilen otoyolun numarası (Son gidilenler: "O-4 üzerinden"). */
        fun anaYol(adimlar: List<Adim>): String? =
            adimlar.filter { it.otoyolNo != null }.groupBy { it.otoyolNo!! }.maxByOrNull { (_, l) -> l.sumOf { it.metre } }?.key

        val YAPILANDIRMA = NavigationControllerConfig(
            waypointAdvance = WaypointAdvanceMode.WaypointWithinRange(100.0),
            stepAdvanceCondition = stepAdvanceDistanceEntryAndExit(distanceToEndOfStep = 30u, distanceAfterEndOfStep = 5u, minimumHorizontalAccuracy = 32u),
            arrivalStepAdvanceCondition = stepAdvanceDistanceToEndOfStep(distance = VARIS_METRE.toInt().toUShort(), minimumHorizontalAccuracy = 32u),
            routeDeviationTracking = RouteDeviationTracking.StaticThreshold(minimumHorizontalAccuracy = 25u, maxAcceptableDeviation = 50.0),
            snappedLocationCourseFiltering = CourseFiltering.SNAP_TO_ROUTE,
        )
    }
}

/** §6.1 ve kabul kriteri: sürüş modunda ve araç hareket halindeyken arama kilitli. */
object AramaKilidi {
    fun kilitli(a: Asama, harekette: Boolean = false): Boolean = a is Asama.Seyirde || harekette
    fun mesaj(a: Asama): String = if (a is Asama.Seyirde) MESAJ else MESAJ_HAREKET
    const val MESAJ = "Sürüş sırasında arama kapalı"
    const val MESAJ_HAREKET = "Araç hareket halinde · durunca yazabilirsin"
    const val MESAJ_LISTE = "Araç hareket halinde · liste durunca açılır"
}

/** Hızı olmayan konuma (ağ konumu, test sağlayıcısı, sürüş benzetimi) iki konum arasından hız ekler. */
object HizHesabi {
    fun tamamla(yeni: Location, once: Location?): Location {
        if (yeni.hasSpeed() || once == null) return yeni
        val ayni = once.latitude == yeni.latitude && once.longitude == yeni.longitude
        val sn = (yeni.elapsedRealtimeNanos - once.elapsedRealtimeNanos) / 1e9
        val v = hiz(if (ayni) 0f else once.distanceTo(yeni), sn, ayni, once.takeIf { it.hasSpeed() }?.speed)
        return if (v == null) yeni else Location(yeni).apply { speed = v }
    }

    /** Hız (m/sn) ya da bilinmiyorsa null. Aynı konum sürerse araç durmuştur: 3 sn sonra 0 (eski hız ekranda kalmasın). */
    fun hiz(metre: Float, sn: Double, ayni: Boolean, onceHiz: Float?): Float? = when {
        ayni -> if (sn > 3.0 || onceHiz == null) 0f else onceHiz
        sn > 0.2 -> (metre / sn).toFloat().takeIf { it <= AZAMI_MS }
        else -> null
    }

    /** 250 km/sa. Üstü konum sıçramasıdır (GPS kaybından dönüş, test konumu); hız bilinmiyor sayılır. */
    const val AZAMI_MS = 250f / 3.6f
}

/**
 * §6.1: araç hareket halindeyken arama ve uzun listeler kilitlenir.
 *
 * Eşik (DOĞRULA): AOSP "Car UX Restrictions" belgesinde araç, vites park dışında ve hız sıfır değilse "moving"
 * sayılır. Telefon vitesi bilemez ve GPS hızı dururken birkaç km/sa oynar; bu yüzden eşik 5 km/sa. Kilit, hız
 * [bekleMs] boyunca eşiğin altında kalınca açılır (kırmızı ışıkta yanıp sönmesin). Hız bilinmiyorsa durum değişmez.
 */
class HareketKilidi(private val esikKmSa: Double = 5.0, private val bekleMs: Long = 5_000) {
    var kilitli = false; private set
    private var yavasBasi: Long? = null

    fun guncelle(hizKmSa: Double?, simdiMs: Long): Boolean {
        if (hizKmSa == null) return kilitli
        if (hizKmSa >= esikKmSa) { kilitli = true; yavasBasi = null }
        else if (kilitli) {
            val bas = yavasBasi ?: simdiMs.also { yavasBasi = it }
            if (simdiMs - bas >= bekleMs) { kilitli = false; yavasBasi = null }
        }
        return kilitli
    }
}

/** Rota cihazda hesaplandığı için HTTP hiç kullanılmaz. */
private object KullanilmayanHttp : HttpClientProvider {
    override suspend fun call(request: RouteRequest): IResponse = error("çevrimdışı: HTTP kullanılmaz")
}
