package io.github.bertugbodur.otoyol.navigasyon

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.location.Location
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.PathParser
import androidx.core.graphics.createBitmap
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.location.LocationComponentActivationOptions
import org.maplibre.android.location.LocationComponentConstants
import org.maplibre.android.location.LocationComponentOptions
import org.maplibre.android.location.modes.CameraMode
import org.maplibre.android.location.modes.RenderMode
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyValue
import org.maplibre.android.style.layers.PropertyFactory as P
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import uniffi.ferrostar.GeographicCoordinate

/**
 * MapLibre haritası: tasarım rehberi §3.3 renkleri, §6.6 işaretleri, rota çizgisi, kamera.
 * Kütüphanenin stili (@otoyol/map) yüklenir; renkler ve işaret görselleri burada temaya göre değiştirilir.
 */
class HaritaDenetci(private val context: Context) {
    private var harita: MapLibreMap? = null
    private var stil: Style? = null
    private var ilkKonum = true
    private var tema: Renkler = ACIK
    /** Ekranın harita dışı panellerle kaplı kenarları (piksel): sol, üst, sağ, alt. */
    var dolgu = intArrayOf(0, 0, 0, 0)
    /** Haritada gri alternatif rotaya dokunulunca, rotanın önizlemedeki sırasıyla çağrılır. */
    var alternatifSec: ((Int) -> Unit)? = null
    private val yogunluk = context.resources.displayMetrics.density

    fun bagla(h: MapLibreMap, s: Style, r: Renkler) {
        harita = h; stil = s
        h.uiSettings.isCompassEnabled = false
        // Atıf her zaman görünen metin olarak durum çubuğunda (Ekran.kt).
        h.uiSettings.isAttributionEnabled = false
        h.uiSettings.isLogoEnabled = false
        val ustSembol = s.layers.firstOrNull { it is SymbolLayer }?.id
        s.addSource(GeoJsonSource(ROTA))
        s.addSource(GeoJsonSource(HEDEF))
        s.addSource(GeoJsonSource(BASLANGIC))
        s.addSource(GeoJsonSource(ALTERNATIF))
        s.addSource(GeoJsonSource(NOKTALAR))
        fun genislik(a: Float, b: Float, c: Float) =
            Expression.interpolate(Expression.exponential(1.5), Expression.zoom(), Expression.stop(8, a), Expression.stop(14, b), Expression.stop(18, c))
        // §3.3: rota haritadaki en belirgin çizgi; kalınlık zoom'a göre, otoyoldan biraz ince.
        val katmanlar = listOf(
            LineLayer(ALTERNATIF_KATMAN, ALTERNATIF).withProperties(P.lineCap(Property.LINE_CAP_ROUND), P.lineJoin(Property.LINE_JOIN_ROUND), P.lineWidth(genislik(2.5f, 6f, 16f)), P.lineOpacity(0.55f)),
            LineLayer(ROTA_KENAR, ROTA).withProperties(P.lineCap(Property.LINE_CAP_ROUND), P.lineJoin(Property.LINE_JOIN_ROUND), P.lineWidth(genislik(5f, 11f, 28f))),
            LineLayer(ROTA_CIZGI, ROTA).withProperties(P.lineCap(Property.LINE_CAP_ROUND), P.lineJoin(Property.LINE_JOIN_ROUND), P.lineWidth(genislik(3f, 7f, 20f))),
        )
        katmanlar.forEach { if (ustSembol != null) s.addLayerBelow(it, ustSembol) else s.addLayer(it) }
        // §6.5: önizlemede yalnız rotanın üstündeki gişe, tesis, akaryakıt ve şarj noktaları.
        s.addLayer(SymbolLayer(NOKTA_KATMAN, NOKTALAR).withProperties(P.iconImage(Expression.get("simge")), P.iconAllowOverlap(true), P.iconIgnorePlacement(true)))
        s.addLayer(SymbolLayer(BASLANGIC_KATMAN, BASLANGIC).withProperties(P.iconImage(IMG_BASLANGIC), P.iconAllowOverlap(true), P.iconIgnorePlacement(true)))
        s.addLayer(SymbolLayer(HEDEF_KATMAN, HEDEF).withProperties(P.iconImage(IMG_HEDEF), P.iconAnchor(Property.ICON_ANCHOR_BOTTOM), P.iconAllowOverlap(true), P.iconIgnorePlacement(true)))
        h.addOnMapClickListener { nokta ->
            val p = h.projection.toScreenLocation(nokta)
            val y = 24 * yogunluk
            val f = h.queryRenderedFeatures(RectF(p.x - y, p.y - y, p.x + y, p.y + y), ALTERNATIF_KATMAN).firstOrNull()
            val i = f?.getNumberProperty("i")?.toInt() ?: return@addOnMapClickListener false
            alternatifSec?.invoke(i); true
        }
        temaUygula(r, zorla = true)
        runCatching {
            val lc = h.locationComponent
            lc.activateLocationComponent(
                LocationComponentActivationOptions.builder(context, s)
                    .useDefaultLocationEngine(false)
                    .locationComponentOptions(
                        LocationComponentOptions.builder(context)
                            // §6.6: kart zeminli daire, içinde dolu yön oku (stil görseli, temaya göre).
                            .gpsName(IMG_KONUM).foregroundName(IMG_KONUM).foregroundStaleName(IMG_KONUM)
                            .backgroundName(IMG_BOS).backgroundStaleName(IMG_BOS).bearingName(IMG_BOS)
                            .accuracyAlpha(0f)
                            .enableStaleState(false)
                            .minZoomIconScale(1f)
                            .maxZoomIconScale(1f)
                            .build(),
                    ).build(),
            )
            @Suppress("MissingPermission")
            lc.isLocationComponentEnabled = true
            lc.cameraMode = CameraMode.NONE
            lc.renderMode = RenderMode.GPS
            // 3B'de konum işareti yere yatık (basık) görünmesin: ekrana dönük çizilir.
            for (id in listOf(LocationComponentConstants.FOREGROUND_LAYER, LocationComponentConstants.BACKGROUND_LAYER, LocationComponentConstants.SHADOW_LAYER)) {
                s.getLayer(id)?.setProperties(P.iconPitchAlignment(Property.ICON_PITCH_ALIGNMENT_VIEWPORT))
            }
        }
    }

    /** §3.3 harita renkleri ve §6.6 işaretleri. Tema değişince yeniden çağrılır (stil yeniden yüklenmez). */
    fun temaUygula(r: Renkler, zorla: Boolean = false) {
        val s = stil ?: return
        if (!zorla && r == tema) return
        tema = r
        val h = r.harita
        fun boya(id: String, vararg p: PropertyValue<*>) { s.getLayer(id)?.setProperties(*p) }
        boya("otoyol-arka-plan", P.backgroundColor(h.disZemin))
        boya("otoyol-ulke", P.fillColor(h.zemin))
        boya("otoyol-deniz", P.fillColor(h.su))
        boya("otoyol-il-siniri", P.lineColor(h.sinir))
        val anaMi = Expression.match(Expression.get("sinif"), Expression.literal(false),
            Expression.stop("trunk", true), Expression.stop("primary", true), Expression.stop("secondary", true))
        fun sinif(ana: Int, ara: Int) = Expression.switchCase(anaMi, Expression.color(ana), Expression.color(ara))
        boya("altlik-yol-kenar", P.lineColor(sinif(h.caddeKenar, h.sokakKenar)))
        // Ülke/bölge görünümünde (kenar çizgisi yokken) yollar zeminden ayrılsın diye kenar rengiyle başlar.
        boya("altlik-yol", P.lineColor(Expression.interpolate(Expression.linear(), Expression.zoom(),
            Expression.stop(8.5, sinif(h.caddeKenar, h.sokakKenar)), Expression.stop(9.5, sinif(h.cadde, h.sokak)))))
        // §6.4: yapım halindeki yollar her zaman görünür; §3.1 soluk, %60 opaklık, kesikli (2-2), otoyoldan ince.
        boya("otoyol-yapim", P.lineColor(r.soluk.toArgb()), P.lineOpacity(0.6f), P.lineDasharray(arrayOf(2f, 2f)),
            P.lineWidth(Expression.interpolate(Expression.linear(), Expression.zoom(), Expression.stop(4, 0.8f), Expression.stop(14, 3f))),
            P.visibility(Property.VISIBLE))
        boya("otoyol-baglanti", P.lineColor(h.caddeKenar))
        // Otoyol: dolgu + kenar. Ülke görünümünde de kenar çizilsin diye kenar her zoom'da.
        s.getLayer("otoyol-kenar")?.let {
            it.minZoom = 0f
            it.setProperties(P.lineColor(h.otoyolKenar), P.lineWidth(Expression.interpolate(Expression.linear(), Expression.zoom(),
                Expression.stop(4, 2.6f), Expression.stop(8, 4.2f), Expression.stop(10, 5.5f), Expression.stop(14, 10f))))
        }
        boya("otoyol-cizgi", P.lineColor(h.otoyol))
        boya("otoyol-numarasiz", P.lineColor(h.otoyol))
        boya(BINA, P.fillExtrusionColor(h.bina), P.fillExtrusionOpacity(0.9f))
        for (id in listOf("otoyol-yerlesim", "altlik-yol-ad", "altlik-yol-no", "otoyol-akaryakit", "otoyol-sarj", "otoyol-tesis", "otoyol-ucret", "otoyol-cikis")) {
            boya(id, P.textColor(h.yazi), P.textHaloColor(h.hale), P.textHaloWidth(1.4f))
        }
        // §6.6 otoyol rozeti: yeşil, beyaz kalın yazı, 2 px beyaz kenar.
        s.addImage(IMG_ROZET, rozet(r))
        boya("otoyol-numara", P.iconImage(IMG_ROZET), P.iconTextFit(Property.ICON_TEXT_FIT_BOTH), P.iconTextFitPadding(arrayOf(3f, 8f, 3f, 8f)),
            P.textColor(android.graphics.Color.WHITE), P.textHaloWidth(0f), P.textSize(13f),
            // Tasarımda rozet yatay durur; çizgiyle dönmez.
            P.textRotationAlignment(Property.TEXT_ROTATION_ALIGNMENT_VIEWPORT), P.iconRotationAlignment(Property.ICON_ROTATION_ALIGNMENT_VIEWPORT))
        boya(ROTA_CIZGI, P.lineColor(h.rota))
        boya(ROTA_KENAR, P.lineColor(h.rotaKenar))
        boya(ALTERNATIF_KATMAN, P.lineColor(h.alternatif))
        // §6.6 nokta işaretleri. Sprite'taki adlarla çakışmasın diye "tasarim-" önekiyle eklenir
        // (aynı ad verilince sprite görseli kazanıyor); kütüphane katmanları bu görsellere yönlendirilir.
        val tesis = daire(r, Simge.Yol.TESIS)
        s.addImage(img("tesis"), tesis); s.addImage(img("dinlenme"), tesis)
        s.addImage(img("akaryakit"), daire(r, Simge.Yol.AKARYAKIT))
        s.addImage(img("sarj"), daire(r, Simge.Yol.SARJ))
        val gise = gise(r)
        s.addImage(img("gise"), gise); s.addImage(img("serbest_gecis"), gise)
        s.addImage(img("cikis"), kavsak(r))
        for (id in NOKTA_KATMANLARI) {
            boya(id, P.iconImage(Expression.concat(Expression.literal(ONEK), Expression.get("tur"))), P.iconSize(1f))
        }
        s.addImage(IMG_HEDEF, hedefIgne(r))
        s.addImage(IMG_BASLANGIC, baslangic(r))
        s.addImage(IMG_KONUM, konumOku(r))
        s.addImage(IMG_BOS, createBitmap(1, 1))
    }

    /** Nokta katmanları (§6.4: katman çipi yok, her zaman görünür). Yalnız rota önizlemesinde gizlenir. */
    fun noktalarGoster(gorunur: Boolean) {
        val s = stil ?: return
        NOKTA_KATMANLARI.forEach { s.getLayer(it)?.setProperties(P.visibility(if (gorunur) Property.VISIBLE else Property.NONE)) }
    }

    /** Rota üstündeki noktaları çiz (önizleme); null ise temizle. Kavşaklar çizilmez (listede). */
    fun rotaNoktalari(liste: List<RotaNoktasi>?) {
        val s = stil ?: return
        val f = liste.orEmpty().mapNotNull { r ->
            val simge = when (r.nokta.tur) {
                NoktaTuru.GISE -> img("gise"); NoktaTuru.TESIS -> img("tesis"); NoktaTuru.AKARYAKIT -> img("akaryakit"); NoktaTuru.SARJ -> img("sarj")
                NoktaTuru.KAVSAK -> return@mapNotNull null
            }
            Feature.fromGeometry(Point.fromLngLat(r.nokta.lon, r.nokta.lat)).apply { addStringProperty("simge", simge) }
        }
        (s.getSource(NOKTALAR) as? GeoJsonSource)?.setGeoJson(FeatureCollection.fromFeatures(f))
    }


    fun ayril() { harita = null; stil = null }

    /** alternatifler: (önizlemedeki sıra, geometri); seçili rota bu listede olmaz. */
    fun rotaCiz(
        geometri: List<GeographicCoordinate>?, hedefLon: Double?, hedefLat: Double?,
        alternatifler: List<Pair<Int, List<GeographicCoordinate>>> = emptyList(), baslangicGoster: Boolean = false,
    ) {
        val s = stil ?: return
        val alt = alternatifler.filter { it.second.size >= 2 }.map { (i, g) ->
            Feature.fromGeometry(LineString.fromLngLats(g.map { Point.fromLngLat(it.lng, it.lat) })).apply { addNumberProperty("i", i) }
        }
        (s.getSource(ALTERNATIF) as? GeoJsonSource)?.setGeoJson(FeatureCollection.fromFeatures(alt))
        val g = geometri?.takeIf { it.size >= 2 }
        val cizgi = g?.let { Feature.fromGeometry(LineString.fromLngLats(it.map { c -> Point.fromLngLat(c.lng, c.lat) })) }
        (s.getSource(ROTA) as? GeoJsonSource)?.setGeoJson(FeatureCollection.fromFeatures(listOfNotNull(cizgi)))
        val nokta = if (hedefLon != null && hedefLat != null) Feature.fromGeometry(Point.fromLngLat(hedefLon, hedefLat)) else null
        (s.getSource(HEDEF) as? GeoJsonSource)?.setGeoJson(FeatureCollection.fromFeatures(listOfNotNull(nokta)))
        val bas = if (baslangicGoster && g != null) Feature.fromGeometry(Point.fromLngLat(g[0].lng, g[0].lat)) else null
        (s.getSource(BASLANGIC) as? GeoJsonSource)?.setGeoJson(FeatureCollection.fromFeatures(listOfNotNull(bas)))
    }

    fun konum(k: Location?) {
        val h = harita ?: return
        if (k == null) return
        runCatching { h.locationComponent.forceLocationUpdate(k) }
        if (ilkKonum) { ilkKonum = false; ortala(k, zoom = 15.0, egim = 0.0) }
    }

    /** Konuma git; harita kuzey yukarı. */
    fun ortala(k: Location?, zoom: Double = 15.0, egim: Double? = null) {
        val h = harita ?: return
        val hedef = k ?: return
        val b = CameraPosition.Builder().target(LatLng(hedef.latitude, hedef.longitude)).zoom(zoom).bearing(0.0).padding(dolgu.map { it.toDouble() }.toDoubleArray())
        egim?.let { b.tilt(it) }
        h.animateCamera(CameraUpdateFactory.newCameraPosition(b.build()), 700)
    }

    fun yakinlastir(fark: Double) {
        harita?.animateCamera(CameraUpdateFactory.zoomBy(fark), 300)
    }

    /** Kamerayı eğ / düzle (2B/3B düğmesi). */
    fun egim(derece: Double) {
        harita?.animateCamera(CameraUpdateFactory.tiltTo(derece), 600)
    }

    /** Bir noktaya uç (listeden seçilen kavşak, rota çizilemeyen hedef). */
    fun git(lon: Double, lat: Double, zoom: Double = 14.0) {
        val h = harita ?: return
        h.animateCamera(CameraUpdateFactory.newCameraPosition(CameraPosition.Builder().target(LatLng(lat, lon)).zoom(zoom).tilt(0.0).padding(dolgu.map { it.toDouble() }.toDoubleArray()).build()), 900)
    }

    /** Sürüş: araç haritanın alt üçte birinde, yön yukarı (§6.6, §7). */
    fun izle(k: Location, uc: Boolean) {
        val h = harita ?: return
        val yukseklik = h.height.toDouble()
        val p = doubleArrayOf(dolgu[0].toDouble(), dolgu[1] + yukseklik * 0.30, dolgu[2].toDouble(), dolgu[3].toDouble())
        val kamera = CameraPosition.Builder()
            .target(LatLng(k.latitude, k.longitude))
            .zoom(if (uc) 16.8 else 16.0)
            .tilt(if (uc) 55.0 else 0.0)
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
        val (sol, sag) = sigdirKenar(h.width.toInt(), dolgu[0], dolgu[2], yogunluk)
        val (ust, alt) = sigdirKenar(h.height.toInt(), dolgu[1], dolgu[3], yogunluk)
        h.animateCamera(CameraUpdateFactory.newLatLngBounds(b.build(), 0.0, 0.0, sol, ust, sag, alt), 800)
    }

    // --- §6.6 işaret görselleri: ölçüler dp, yoğunluğa göre piksel ---

    private fun tuval(gen: Float, yuk: Float, ciz: Canvas.() -> Unit): Bitmap {
        val b = createBitmap((gen * yogunluk).toInt(), (yuk * yogunluk).toInt())
        b.density = context.resources.displayMetrics.densityDpi
        Canvas(b).apply { scale(yogunluk, yogunluk); ciz() }
        return b
    }

    private fun kalem(renk: Int, cizgi: Float? = null) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = renk
        style = if (cizgi != null) Paint.Style.STROKE else Paint.Style.FILL
        strokeWidth = cizgi ?: 0f
        strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }

    private fun golgeli(p: Paint, r: Renkler) = p.apply { setShadowLayer(4f, 0f, 2f, r.golge.toArgb()) }

    /** 24×24 SVG yolunu (x, y) merkezli, boy dp genişlikte çizer; çizgi kalınlığı SVG biriminde. */
    private fun Canvas.ikon(yol: String, x: Float, y: Float, boy: Float, p: Paint) {
        save(); translate(x - boy / 2, y - boy / 2); scale(boy / 24f, boy / 24f)
        drawPath(PathParser.createPathFromPathData(yol), p)
        restore()
    }

    /** Tesis / akaryakıt / şarj: 36 `ters` daire, ikon `ters-yazi`, 2 kenar `kart`. */
    private fun daire(r: Renkler, yol: String) = tuval(40f, 40f) {
        drawCircle(20f, 20f, 18f, golgeli(kalem(r.kart.toArgb()), r))
        drawCircle(20f, 20f, 16f, kalem(r.ters.toArgb()))
        ikon(yol, 20f, 20f, 18f, kalem(r.tersYazi.toArgb(), 2f))
    }

    /** Gişe: 32 köşeli kare, `kart` zemin, `ters` 2 kenar, içinde "G". */
    private fun gise(r: Renkler) = tuval(36f, 36f) {
        drawRoundRect(RectF(2f, 2f, 34f, 34f), 10f, 10f, golgeli(kalem(r.kart.toArgb()), r))
        drawRoundRect(RectF(3f, 3f, 33f, 33f), 9f, 9f, kalem(r.ters.toArgb(), 2f))
        val yazi = kalem(r.yazi.toArgb()).apply { textSize = 14f; textAlign = Paint.Align.CENTER; typeface = ResourcesCompat.getFont(context, R.font.inter_bold) }
        drawText("G", 18f, 18f - (yazi.descent() + yazi.ascent()) / 2, yazi)
    }

    /** Kavşak: rehberde ayrı işaret yok; küçük `kart` daire, `ters` kenar ve nokta. */
    private fun kavsak(r: Renkler) = tuval(20f, 20f) {
        drawCircle(10f, 10f, 8f, golgeli(kalem(r.kart.toArgb()), r))
        drawCircle(10f, 10f, 7f, kalem(r.ters.toArgb(), 2f))
        drawCircle(10f, 10f, 2.5f, kalem(r.ters.toArgb()))
    }

    /** Hedef: damla biçimli iğne (html: 44, üç köşe tam yuvarlak, -45°), `ters` zemin, 3 `kart` kenar, beyaz nokta. */
    private fun hedefIgne(r: Renkler) = tuval(56f, 66f) {
        val damla = Path().apply {
            addRoundRect(RectF(-22f, -22f, 22f, 22f), floatArrayOf(22f, 22f, 22f, 22f, 22f, 22f, 4f, 4f), Path.Direction.CW)
        }
        save(); translate(28f, 32f); rotate(-45f)
        drawPath(damla, golgeli(kalem(r.kart.toArgb()), r))
        scale(19f / 22f, 19f / 22f); drawPath(damla, kalem(r.ters.toArgb()))
        restore()
        drawCircle(28f, 32f, 6f, kalem(r.tersYazi.toArgb()))
    }

    /** Başlangıç: 32 `kart` daire, içinde 14 `ters` nokta. */
    private fun baslangic(r: Renkler) = tuval(36f, 36f) {
        drawCircle(18f, 18f, 16f, golgeli(kalem(r.kart.toArgb()), r))
        drawCircle(18f, 18f, 7f, kalem(r.ters.toArgb()))
    }

    /** Konum: 52 `kart` daire, dolu yön oku (`yazi`), gölgeli. */
    private fun konumOku(r: Renkler) = tuval(60f, 60f) {
        drawCircle(30f, 30f, 26f, golgeli(kalem(r.kart.toArgb()), r))
        ikon(Simge.Yol.KONUM_OK, 30f, 30f, 26f, kalem(r.yazi.toArgb()))
    }

    /** Otoyol rozeti zemini: `otoyol` yeşil, 2 beyaz kenar, köşe 8. */
    private fun rozet(r: Renkler) = tuval(40f, 26f) {
        drawRoundRect(RectF(1f, 1f, 39f, 25f), 8f, 8f, kalem(android.graphics.Color.WHITE))
        drawRoundRect(RectF(3f, 3f, 37f, 23f), 6f, 6f, kalem(r.otoyol.toArgb()))
    }

    companion object {
        /** @otoyol/map nokta katmanları: akaryakıt, şarj, tesis, gişe, kavşak. */
        private val NOKTA_KATMANLARI = listOf("otoyol-akaryakit", "otoyol-sarj", "otoyol-tesis", "otoyol-ucret", "otoyol-cikis")
        /**
         * Bir eksende sığdırma dolgusu (piksel): panel dolgusu + 48 dp kenar payı.
         * Panel büyükse kalan alan en az 80 dp olacak şekilde küçültülür;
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
        private const val BASLANGIC = "seyir-baslangic"
        private const val ALTERNATIF = "seyir-alternatif"
        private const val ALTERNATIF_KATMAN = "rota-alternatif"
        private const val ROTA_KENAR = "rota-kenar"
        private const val ROTA_CIZGI = "rota-cizgi"
        private const val HEDEF_KATMAN = "hedef"
        private const val BASLANGIC_KATMAN = "baslangic"
        private const val NOKTALAR = "seyir-noktalar"
        private const val ONEK = "tasarim-"
        private fun img(ad: String) = ONEK + ad
        private const val NOKTA_KATMAN = "rota-noktalari"
        private const val IMG_ROZET = "otoyol-rozet"
        private const val IMG_HEDEF = "hedef-igne"
        private const val IMG_BASLANGIC = "baslangic-nokta"
        private const val IMG_KONUM = "konum-ok"
        private const val IMG_BOS = "bos"
        /** packages/map stilindeki 3B bina katmanı. */
        const val BINA = "altlik-bina"
    }
}
