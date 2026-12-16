package io.github.bertugbodur.otoyol.navigasyon

import android.content.Context
import android.graphics.Color
import android.location.Location
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.location.LocationComponentActivationOptions
import org.maplibre.android.location.LocationComponentOptions
import org.maplibre.android.location.modes.CameraMode
import org.maplibre.android.location.modes.RenderMode
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory as P
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import uniffi.ferrostar.GeographicCoordinate

/** MapLibre haritasına rota çizgisi, hedef noktası, araç simgesi ve kamera takibi. */
class HaritaDenetci(private val context: Context) {
    private var harita: MapLibreMap? = null
    private var stil: Style? = null
    private var ilkKonum = true
    /** Ekranın harita dışı panellerle kaplı kenarları (piksel): sol, üst, sağ, alt. */
    var dolgu = intArrayOf(0, 0, 0, 0)
    /** Haritada gri alternatif rotaya dokunulunca, rotanın önizlemedeki sırasıyla çağrılır. */
    var alternatifSec: ((Int) -> Unit)? = null

    fun bagla(h: MapLibreMap, s: Style) {
        harita = h; stil = s
        h.uiSettings.isCompassEnabled = false
        // Atıf haritanın üstünde her zaman görünen metin olarak çiziliyor (Ekran.kt, Atif).
        h.uiSettings.isAttributionEnabled = false
        h.uiSettings.isLogoEnabled = false
        val ustSembol = s.layers.firstOrNull { it is SymbolLayer }?.id
        s.addSource(GeoJsonSource(ROTA))
        s.addSource(GeoJsonSource(HEDEF))
        s.addSource(GeoJsonSource(ALTERNATIF))
        val alternatif = LineLayer(ALTERNATIF_KATMAN, ALTERNATIF).withProperties(
            P.lineColor(Color.parseColor("#9aa5b4")), P.lineCap(Property.LINE_CAP_ROUND), P.lineJoin(Property.LINE_JOIN_ROUND),
            P.lineWidth(Expression.interpolate(Expression.exponential(1.5), Expression.zoom(), Expression.stop(8, 3f), Expression.stop(14, 7f), Expression.stop(18, 18f))),
        )
        val kenar = LineLayer("rota-kenar", ROTA).withProperties(
            P.lineColor(Color.WHITE), P.lineCap(Property.LINE_CAP_ROUND), P.lineJoin(Property.LINE_JOIN_ROUND),
            P.lineWidth(Expression.interpolate(Expression.exponential(1.5), Expression.zoom(), Expression.stop(8, 5f), Expression.stop(14, 12f), Expression.stop(18, 30f))),
        )
        val cizgi = LineLayer("rota-cizgi", ROTA).withProperties(
            P.lineColor(Color.parseColor("#2f6fed")), P.lineCap(Property.LINE_CAP_ROUND), P.lineJoin(Property.LINE_JOIN_ROUND),
            P.lineWidth(Expression.interpolate(Expression.exponential(1.5), Expression.zoom(), Expression.stop(8, 3f), Expression.stop(14, 8f), Expression.stop(18, 22f))),
        )
        val hedef = CircleLayer("hedef", HEDEF).withProperties(
            P.circleRadius(9f), P.circleColor(Color.parseColor("#2f6fed")), P.circleStrokeColor(Color.WHITE), P.circleStrokeWidth(4f),
        )
        if (ustSembol != null) { s.addLayerBelow(alternatif, ustSembol); s.addLayerBelow(kenar, ustSembol); s.addLayerBelow(cizgi, ustSembol) }
        else { s.addLayer(alternatif); s.addLayer(kenar); s.addLayer(cizgi) }
        h.addOnMapClickListener { nokta ->
            val p = h.projection.toScreenLocation(nokta)
            val r = 24 * context.resources.displayMetrics.density
            val f = h.queryRenderedFeatures(android.graphics.RectF(p.x - r, p.y - r, p.x + r, p.y + r), ALTERNATIF_KATMAN).firstOrNull()
            val i = f?.getNumberProperty("i")?.toInt() ?: return@addOnMapClickListener false
            alternatifSec?.invoke(i); true
        }
        s.addLayer(hedef)
        runCatching {
            val lc = h.locationComponent
            lc.activateLocationComponent(
                LocationComponentActivationOptions.builder(context, s)
                    .useDefaultLocationEngine(false)
                    .locationComponentOptions(
                        LocationComponentOptions.builder(context)
                            .foregroundTintColor(Color.parseColor("#2f6fed"))
                            .bearingTintColor(Color.parseColor("#2f6fed"))
                            .gpsDrawable(org.maplibre.android.R.drawable.maplibre_user_puck_icon)
                            .accuracyAlpha(0f)
                            .enableStaleState(false)
                            .minZoomIconScale(0.5f)
                            .maxZoomIconScale(0.75f)
                            .build(),
                    ).build(),
            )
            @Suppress("MissingPermission")
            lc.isLocationComponentEnabled = true
            lc.cameraMode = CameraMode.NONE
            lc.renderMode = RenderMode.NORMAL
        }
    }

    /** 3B bina katmanını (altlik-bina) göster / gizle. Altlık yoksa katman da yoktur. */
    fun binalar(acik: Boolean) {
        stil?.getLayer(BINA)?.setProperties(P.visibility(if (acik) Property.VISIBLE else Property.NONE))
    }

    fun ayril() { harita = null; stil = null }

    /** alternatifler: (önizlemedeki sıra, geometri); seçili rota bu listede olmaz. */
    fun rotaCiz(geometri: List<GeographicCoordinate>?, hedefLon: Double?, hedefLat: Double?, alternatifler: List<Pair<Int, List<GeographicCoordinate>>> = emptyList()) {
        val s = stil ?: return
        val alt = alternatifler.filter { it.second.size >= 2 }.map { (i, g) ->
            Feature.fromGeometry(LineString.fromLngLats(g.map { Point.fromLngLat(it.lng, it.lat) })).apply { addNumberProperty("i", i) }
        }
        (s.getSource(ALTERNATIF) as? GeoJsonSource)?.setGeoJson(FeatureCollection.fromFeatures(alt))
        val cizgi = geometri?.takeIf { it.size >= 2 }?.let { g -> Feature.fromGeometry(LineString.fromLngLats(g.map { Point.fromLngLat(it.lng, it.lat) })) }
        (s.getSource(ROTA) as? GeoJsonSource)?.setGeoJson(FeatureCollection.fromFeatures(listOfNotNull(cizgi)))
        val nokta = if (hedefLon != null && hedefLat != null) Feature.fromGeometry(Point.fromLngLat(hedefLon, hedefLat)) else null
        (s.getSource(HEDEF) as? GeoJsonSource)?.setGeoJson(FeatureCollection.fromFeatures(listOfNotNull(nokta)))
    }

    fun konum(k: Location?) {
        val h = harita ?: return
        if (k == null) return
        runCatching { h.locationComponent.forceLocationUpdate(k) }
        if (ilkKonum) { ilkKonum = false; ortala(k, zoom = 16.0, egim = 55.0) }
    }

    /** Boşta: konuma git. */
    fun ortala(k: Location?, zoom: Double = 16.0, egim: Double? = null) {
        val h = harita ?: return
        val hedef = k ?: return
        val b = CameraPosition.Builder().target(LatLng(hedef.latitude, hedef.longitude)).zoom(zoom).padding(dolgu.map { it.toDouble() }.toDoubleArray())
        egim?.let { b.tilt(it) }
        h.animateCamera(CameraUpdateFactory.newCameraPosition(b.build()), 700)
    }

    /** Seyirde yön oklu araç simgesi, boşta yuvarlak nokta. */
    fun seyirSimgesi(acik: Boolean) {
        runCatching { harita?.locationComponent?.renderMode = if (acik) RenderMode.GPS else RenderMode.NORMAL }
    }

    /** Kamerayı eğ / düzle (boştayken 3D düğmesi). */
    fun egim(derece: Double) {
        val h = harita ?: return
        h.animateCamera(CameraUpdateFactory.tiltTo(derece), 600)
    }

    /** Bir noktaya uç (rota çizilemediğinde hedefi göstermek için). */
    fun git(lon: Double, lat: Double, zoom: Double = 14.0) {
        val h = harita ?: return
        h.animateCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.Builder().target(LatLng(lat, lon)).zoom(zoom).tilt(0.0).padding(dolgu.map { it.toDouble() }.toDoubleArray()).build()), 900)
    }

    /** Seyir: aracı ekranın alt üçte birinde, yön yukarı, eğik kamerayla izle. */
    fun izle(k: Location, uc: Boolean) {
        val h = harita ?: return
        val yukseklik = h.height.toDouble()
        val p = doubleArrayOf(dolgu[0].toDouble(), dolgu[1] + yukseklik * 0.35, dolgu[2].toDouble(), dolgu[3].toDouble())
        val kamera = CameraPosition.Builder()
            .target(LatLng(k.latitude, k.longitude))
            .zoom(if (uc) 17.2 else 16.5)
            .tilt(if (uc) 58.0 else 0.0)
            .bearing(if (k.hasBearing()) k.bearing.toDouble() else h.cameraPosition.bearing)
            .padding(p)
            .build()
        h.easeCamera(CameraUpdateFactory.newCameraPosition(kamera), 900)
    }

    /** Önizleme: bütün rotayı panellerin dışında kalan alana sığdır. */
    fun sigdir(geometri: List<GeographicCoordinate>) {
        val h = harita ?: return
        if (geometri.size < 2) return
        val b = LatLngBounds.Builder()
        geometri.forEach { b.include(LatLng(it.lat, it.lng)) }
        val d = context.resources.displayMetrics.density
        val (sol, sag) = sigdirKenar(h.width.toInt(), dolgu[0], dolgu[2], d)
        val (ust, alt) = sigdirKenar(h.height.toInt(), dolgu[1], dolgu[3], d)
        h.animateCamera(CameraUpdateFactory.newLatLngBounds(b.build(), 0.0, 0.0, sol, ust, sag, alt), 800)
    }

    companion object {
        /**
         * Bir eksende sığdırma dolgusu (piksel): panel dolgusu + 48 dp kenar payı.
         * Panel büyükse (dikey ekranda uzun önizleme kartı) kalan alan en az 80 dp olacak şekilde küçültülür;
         * yoksa newLatLngBounds geçersiz kamera üretir ve harita boş kalır.
         */
        fun sigdirKenar(boy: Int, bas: Int, son: Int, yogunluk: Float): Pair<Int, Int> {
            val pay = (48 * yogunluk).toInt()
            val enAz = (80 * yogunluk).toInt()
            var a = bas + pay; var b = son + pay
            if (boy - a - b < enAz) {
                b = minOf(b, (16 * yogunluk).toInt())
                a = maxOf(0, minOf(a, boy - b - enAz))
            }
            return a to b
        }

        private const val ROTA = "seyir-rota"
        private const val HEDEF = "seyir-hedef"
        private const val ALTERNATIF = "seyir-alternatif"
        private const val ALTERNATIF_KATMAN = "rota-alternatif"
        /** packages/map stilindeki 3B bina katmanı. */
        const val BINA = "altlik-bina"
    }
}
