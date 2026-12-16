package io.github.bertugbodur.otoyol.navigasyon

import android.app.Application
import android.location.Location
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
import com.stadiamaps.ferrostar.core.service.ForegroundServiceManager
import com.stadiamaps.ferrostar.core.location.toUserLocation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uniffi.ferrostar.CourseFiltering
import uniffi.ferrostar.GeographicCoordinate
import uniffi.ferrostar.NavigationControllerConfig
import uniffi.ferrostar.Route
import uniffi.ferrostar.RouteDeviationTracking
import uniffi.ferrostar.RouteRequest
import uniffi.ferrostar.TripState
import uniffi.ferrostar.Waypoint
import uniffi.ferrostar.WaypointAdvanceMode
import uniffi.ferrostar.WaypointKind
import uniffi.ferrostar.stepAdvanceDistanceEntryAndExit
import uniffi.ferrostar.stepAdvanceDistanceToEndOfStep

/** Uygulamanın akışı: boşta → arama → rota önizleme → seyir. */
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
    ) : Asama {
        val sonuc: RotaSonuc? get() = rotalar.getOrNull(secili)
        val rota: Route? get() = sonuc?.rota
    }
    data class Seyirde(val hedef: Yer, val durum: NavigationState) : Asama
}

class Seyir(app: Application) : AndroidViewModel(app) {
    val veri = Veri(app)
    val ses = Ses(app)

    var asama by mutableStateOf<Asama>(Asama.Bosta); private set
    var sonuclar by mutableStateOf<List<Yer>>(emptyList()); private set
    var sorgu by mutableStateOf(""); private set
    var konum by mutableStateOf<Location?>(null); private set
    var simulasyon by mutableStateOf(false)
    var uc by mutableStateOf(true)
    var veriSurumu by mutableStateOf(0); private set

    private val ayarlar = app.getSharedPreferences("ayarlar", android.content.Context.MODE_PRIVATE)
    /** 3B binalar (ayar, kalıcı). Kapalıyken bina katmanı gizlenir; kamera eğimi (3D/2D düğmesi) ayrıdır. */
    var binalar by mutableStateOf(ayarlar.getBoolean("binalar", true)); private set
    fun binalariAyarla(acik: Boolean) { binalar = acik; ayarlar.edit().putBoolean("binalar", acik).apply() }

    /** Rota tercihleri (kalıcı). Değişince açık önizleme yeniden hesaplanır. */
    var secenek by mutableStateOf(RotaSecenek(ayarlar.getBoolean("otoyoldanKacin", false), ayarlar.getBoolean("ucretlidenKacin", false))); private set
    fun secenekAyarla(yeni: RotaSecenek) {
        secenek = yeni
        ayarlar.edit().putBoolean("otoyoldanKacin", yeni.otoyoldanKacin).putBoolean("ucretlidenKacin", yeni.ucretlidenKacin).apply()
        (asama as? Asama.Onizleme)?.let { sec(it.hedef) }
    }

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

    init { veriYenile() }

    /** Veri dosyaları değişince (içe aktarma sonrası) arama ve rota motorlarını yeniden açar. */
    fun veriYenile() {
        arama?.close(); arama = null
        rota?.close(); rota = null
        if (veri.arama.isFile) arama = runCatching { Arama(veri.arama) }.getOrNull()
        if (veri.rota.isFile) rota = Rota(getApplication(), veri.rota)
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
            runCatching { saglayici.locationUpdates(1000).collect { konum = it } }
        }
    }

    fun ara(metin: String) {
        sorgu = metin
        aramaIsi?.cancel()
        val a = arama ?: return
        if (metin.isBlank()) { sonuclar = emptyList(); return }
        aramaIsi = viewModelScope.launch {
            kotlinx.coroutines.delay(150)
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
        rotaIsi = viewModelScope.launch {
            val t = System.nanoTime()
            val sonuc = withContext(Dispatchers.IO) { runCatching { r.hesapla(k.toUserLocation(), listOf(hedefNoktasi(hedef))) } }
            val ms = (System.nanoTime() - t) / 1_000_000
            if (asama !== istek) return@launch
            asama = sonuc.fold(
                onSuccess = { l -> if (l.isEmpty()) Asama.Onizleme(hedef, hata = "Rota bulunamadı", hesaplaniyor = false) else Asama.Onizleme(hedef, l, 0, null, false, ms) },
                onFailure = { e -> Asama.Onizleme(hedef, hata = "Rota hesaplanamadı: ${e.message ?: e.javaClass.simpleName}", hesaplaniyor = false) },
            )
        }
    }

    fun iptal() { bitir(); asama = Asama.Bosta }

    fun baslat() {
        val o = asama as? Asama.Onizleme ?: return
        val route = o.rota ?: return
        val r = rota ?: return
        val saglayici: NavigationLocationProviding = if (simulasyon) {
            SimulatedLocationProvider(viewModelScope, warpFactor = 2u).also { it.setRoute(route) }
        } else AndroidLocationProvider(getApplication())
        val core = FerrostarCore(r, KullanilmayanHttp, saglayici, YAPILANDIRMA, OnPlanHizmeti)
        core.spokenInstructionObserver = ses
        cekirdek = core
        core.startNavigation(route, YAPILANDIRMA)
        seyirIsi = viewModelScope.launch {
            core.state.collect { d ->
                asama = Asama.Seyirde(o.hedef, d)
                (d.tripState as? TripState.Navigating)?.userLocation?.let { u ->
                    konum = Location("seyir").apply {
                        latitude = u.coordinates.lat; longitude = u.coordinates.lng
                        u.courseOverGround?.let { bearing = it.degrees.toFloat() }
                    }
                }
                if (d.tripState is TripState.Complete) ses.soyle("Varış noktasına ulaştınız")
            }
        }
    }

    fun bitir() {
        seyirIsi?.cancel(); seyirIsi = null
        cekirdek?.stopNavigation(); cekirdek = null
        ses.stopAndClearQueue()
        if (asama is Asama.Seyirde) asama = Asama.Bosta
    }

    override fun onCleared() {
        bitir(); ses.kapat(); arama?.close(); rota?.close()
    }

    companion object {
        fun hedefNoktasi(y: Yer) = Waypoint(GeographicCoordinate(y.lat, y.lon), WaypointKind.BREAK, null)

        val YAPILANDIRMA = NavigationControllerConfig(
            waypointAdvance = WaypointAdvanceMode.WaypointWithinRange(100.0),
            stepAdvanceCondition = stepAdvanceDistanceEntryAndExit(distanceToEndOfStep = 30u, distanceAfterEndOfStep = 5u, minimumHorizontalAccuracy = 32u),
            arrivalStepAdvanceCondition = stepAdvanceDistanceToEndOfStep(distance = 15u, minimumHorizontalAccuracy = 32u),
            routeDeviationTracking = RouteDeviationTracking.StaticThreshold(minimumHorizontalAccuracy = 25u, maxAcceptableDeviation = 50.0),
            snappedLocationCourseFiltering = CourseFiltering.SNAP_TO_ROUTE,
        )
    }
}

/** Rota cihazda hesaplandığı için HTTP hiç kullanılmaz. */
private object KullanilmayanHttp : HttpClientProvider {
    override suspend fun call(request: RouteRequest): IResponse = error("çevrimdışı: HTTP kullanılmaz")
}

/**
 * Ön plan hizmeti yok: multimedya ünitesinde uygulama sürüş boyunca ön planda ve ekran açık kalır.
 * (Arka planda seyir için Ferrostar'ın FerrostarForegroundServiceManager'ı eklenebilir.)
 */
private object OnPlanHizmeti : ForegroundServiceManager {
    override fun startService(stopNavigation: () -> Unit) {}
    override fun stopService() {}
    override fun onNavigationStateUpdated(state: NavigationState) {}
}
