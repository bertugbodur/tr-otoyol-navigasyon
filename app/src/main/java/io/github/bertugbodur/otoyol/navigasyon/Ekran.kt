package io.github.bertugbodur.otoyol.navigasyon

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import uniffi.ferrostar.TripState
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val MAVI = Color(0xFF2F6FED)
private val YAZI = Color(0xFF1D2430)
private val SOLUK = Color(0xFF6B7480)
private val KART = Color.White
private val CIZGI = Color(0xFFE6E9EE)
private val TR = Locale.forLanguageTag("tr")

@Composable
fun Ekran(vm: Seyir) {
    MaterialTheme(colorScheme = lightColorScheme(primary = MAVI, onSurface = YAZI)) {
        var veriAcik by remember { mutableStateOf(!vm.veri.haritaHazir) }
        if (veriAcik || !vm.veri.haritaHazir) {
            VeriEkrani(vm, kapatilabilir = vm.veri.haritaHazir) { veriAcik = false }
            return@MaterialTheme
        }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val yatay = maxWidth > maxHeight && maxWidth >= 600.dp
            val panelGenislik: Dp = if (yatay) minOf(400.dp, maxWidth * 0.42f) else maxWidth
            // Üst panelin (arama / önizleme / manevra kartı) ekrandaki alt kenarı, piksel. Ölçülerek bulunur.
            var panelAlt by remember { mutableStateOf(0) }
            val yogunluk = LocalDensity.current
            val dolgu = with(yogunluk) {
                if (yatay) intArrayOf((panelGenislik + 32.dp).roundToPx(), 0, 0, 0)
                else intArrayOf(0, panelAlt + 12.dp.roundToPx(), 0, 120.dp.roundToPx())
            }
            // Haritanın panellerin altında kalan kısmı: kamera bunu hesaba katar.
            val denetci = rememberHarita(vm, dolgu)
            Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            // §7: OSM atfı her ekranda görünür; paneller onun üstünde kalır.
            Atif(Modifier.align(Alignment.BottomStart).padding(start = 16.dp, bottom = 6.dp))
            Box(Modifier.fillMaxSize().padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 28.dp)) {
                val a = vm.asama
                // Dikeyde arama listesi ya da uzun önizleme kartı açıkken yuvarlak düğmeler kartın üstüne binmesin.
                val dugmeGizli = !yatay && ((a is Asama.Bosta && vm.sorgu.isNotEmpty()) || a is Asama.Onizleme)
                Column(Modifier.width(panelGenislik).align(Alignment.TopStart).onGloballyPositioned { panelAlt = it.boundsInRoot().bottom.toInt() }, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    when (a) {
                        is Asama.Bosta -> AramaKarti(vm, onVeri = { veriAcik = true })
                        is Asama.Onizleme -> OnizlemeKarti(vm, a)
                        is Asama.Seyirde -> ManevraKarti(a)
                    }
                }
                // Dikey seyirde alt çubuk tam genişlikte; yuvarlak düğmeler onun üstünde durur.
                val dugmeAlt = if (a is Asama.Seyirde && !yatay) 104.dp else 0.dp
                if (!dugmeGizli) Column(Modifier.align(Alignment.BottomEnd).padding(bottom = dugmeAlt), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.End) {
                    YuvarlakDugme(if (vm.uc) "3D" else "2D") {
                        vm.uc = !vm.uc
                        if (a !is Asama.Seyirde) denetci.egim(if (vm.uc) 55.0 else 0.0)
                    }
                    if (a !is Asama.Seyirde) YuvarlakDugme("◎") { denetci.ortala(vm.konum, egim = if (vm.uc) 50.0 else 0.0) }
                }
                if (a is Asama.Seyirde) {
                    SeyirAltCubugu(vm, a, Modifier.align(Alignment.BottomStart).then(if (yatay) Modifier.width(panelGenislik) else Modifier.fillMaxWidth()))
                }
            }
            }
        }
    }
}

@Composable
private fun rememberHarita(vm: Seyir, dolgu: IntArray): HaritaDenetci {
    val context = LocalContext.current
    val denetci = remember { HaritaDenetci(context) }
    denetci.dolgu = dolgu
    denetci.alternatifSec = vm::rotaSec
    val mapView = remember { MapView(context).apply { onCreate(null) } }
    DisposableEffect(mapView) {
        mapView.onStart(); mapView.onResume()
        onDispose { denetci.ayril(); mapView.onPause(); mapView.onStop(); mapView.onDestroy() }
    }
    LaunchedEffect(vm.veriSurumu) {
        mapView.getMapAsync { map ->
            map.setStyle(Style.Builder().fromJson(vm.veri.stil(context, koyu = false))) { s ->
                denetci.bagla(map, s); denetci.binalar(vm.binalar); denetci.konum(vm.konum)
            }
        }
    }
    LaunchedEffect(vm.binalar) { denetci.binalar(vm.binalar) }
    AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())

    val a = vm.asama
    LaunchedEffect(vm.konum, a is Asama.Seyirde, vm.uc) {
        val k = vm.konum
        denetci.konum(k)
        denetci.seyirSimgesi(a is Asama.Seyirde)
        if (a is Asama.Seyirde && k != null) denetci.izle(k, vm.uc)
    }
    val geometri = when (a) {
        is Asama.Onizleme -> a.rota?.geometry
        is Asama.Seyirde -> a.durum.routeGeometry.takeIf { it.isNotEmpty() }
        else -> null
    }
    val hedef = (a as? Asama.Onizleme)?.hedef ?: (a as? Asama.Seyirde)?.hedef
    val alternatifler = (a as? Asama.Onizleme)?.let { o -> o.rotalar.mapIndexedNotNull { i, r -> if (i == o.secili) null else i to r.rota.geometry } }.orEmpty()
    LaunchedEffect(geometri, hedef, alternatifler) {
        denetci.rotaCiz(geometri, hedef?.lon, hedef?.lat, alternatifler)
    }
    // Önizlemede bütün rotaları (seçili + alternatifler) kartın dışında kalan alana sığdır.
    // Kartın yüksekliği değişince (hesaplanıyor → sonuç) yeniden sığdırılır.
    val onizlemeRotalari = (a as? Asama.Onizleme)?.rotalar
    LaunchedEffect(onizlemeRotalari, dolgu.toList()) {
        val o = vm.asama as? Asama.Onizleme ?: return@LaunchedEffect
        val hepsi = o.rotalar.flatMap { it.rota.geometry }
        if (hepsi.isNotEmpty()) denetci.sigdir(hepsi)
        else if (!o.hesaplaniyor) denetci.git(o.hedef.lon, o.hedef.lat)
    }
    return denetci
}

/** OSM atfı: harita ekranında her zaman görünür (OTOYOL-UYGULAMA-DEVIR §7). */
@Composable
private fun Atif(modifier: Modifier) {
    Text(
        "© OpenStreetMap katkıcıları",
        color = YAZI, fontSize = 11.sp,
        modifier = modifier.background(Color(0xCCFFFFFF), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
private fun Kart(modifier: Modifier = Modifier, renk: Color = KART, icerik: @Composable () -> Unit) {
    Surface(modifier.shadow(10.dp, RoundedCornerShape(20.dp), clip = false), shape = RoundedCornerShape(20.dp), color = renk) { icerik() }
}

@Composable
private fun AramaKarti(vm: Seyir, onVeri: () -> Unit) {
    Kart(Modifier.fillMaxWidth()) {
        Column {
            Row(Modifier.padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Buyutec(Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
                Box(Modifier.weight(1f)) {
                    if (vm.sorgu.isEmpty()) Text(if (vm.aramaHazir) "Nereye gidiyoruz?" else "Arama dizini yok", color = SOLUK, fontSize = 18.sp)
                    BasicTextField(
                        value = vm.sorgu, onValueChange = vm::ara, singleLine = true, enabled = vm.aramaHazir,
                        textStyle = TextStyle(color = YAZI, fontSize = 18.sp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (vm.sorgu.isNotEmpty()) Text("✕", color = SOLUK, fontSize = 18.sp, modifier = Modifier.clickable { vm.aramayiTemizle() }.padding(start = 12.dp))
                else Text("⋮", color = SOLUK, fontSize = 22.sp, modifier = Modifier.clickable(onClick = onVeri).padding(start = 12.dp))
            }
            if (vm.sonuclar.isNotEmpty()) {
                HorizontalDivider(color = CIZGI)
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(vm.sonuclar) { y ->
                        Column(Modifier.fillMaxWidth().clickable { vm.sec(y) }.padding(horizontal = 18.dp, vertical = 12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(y.ad, color = YAZI, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                y.km?.let { Text(mesafe(it * 1000), color = SOLUK, fontSize = 14.sp, modifier = Modifier.padding(start = 8.dp)) }
                            }
                            Text(listOf(Arama.turAdi(y.tur), y.baglam).filter { it.isNotBlank() }.joinToString(" · "), color = SOLUK, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            } else if (vm.sorgu.length >= 2) {
                HorizontalDivider(color = CIZGI)
                Text("Sonuç yok", color = SOLUK, modifier = Modifier.padding(18.dp))
            }
        }
    }
}

@Composable
private fun OnizlemeKarti(vm: Seyir, a: Asama.Onizleme) {
    Kart(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Kısa ekranda (yatay araç ekranı) üst kısım kayar; Başlat / Vazgeç her zaman görünür kalır.
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(a.hedef.ad, color = YAZI, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(listOf(Arama.turAdi(a.hedef.tur), a.hedef.baglam).filter { it.isNotBlank() }.joinToString(" · "), color = SOLUK, fontSize = 15.sp)
            Spacer(Modifier.height(4.dp))
            when {
                a.hesaplaniyor -> Text("Rota hesaplanıyor…", color = SOLUK, fontSize = 17.sp, modifier = Modifier.heightIn(min = 52.dp))
                a.rotalar.isNotEmpty() -> {
                    a.rotalar.forEachIndexed { i, r -> RotaSatiri(r, secili = i == a.secili) { vm.rotaSec(i) } }
                    // Kaçınma bir istek: kaçınılamayan kısım kaldıysa söyle (Valhalla belgesi: garanti değil).
                    val s = a.sonuc
                    val kalan = listOfNotNull(
                        "ücretli yol".takeIf { vm.secenek.ucretlidenKacin && s?.ucretli == true },
                        "otoyol".takeIf { vm.secenek.otoyoldanKacin && s?.otoyol == true },
                    )
                    if (kalan.isNotEmpty()) Text("Bu rotada kaçınılamayan ${kalan.joinToString(" ve ")} var.", color = Color(0xFFB26A00), fontSize = 14.sp)
                }
                else -> Text(a.hata ?: "Rota yok", color = Color(0xFFDD4A48), fontSize = 16.sp)
            }
            Row(Modifier.fillMaxWidth()) {
                Box(Modifier.weight(1f)) { Secim("Otoyoldan kaçın", vm.secenek.otoyoldanKacin) { vm.secenekAyarla(vm.secenek.copy(otoyoldanKacin = !vm.secenek.otoyoldanKacin)) } }
                Box(Modifier.weight(1f)) { Secim("Ücretli yoldan kaçın", vm.secenek.ucretlidenKacin) { vm.secenekAyarla(vm.secenek.copy(ucretlidenKacin = !vm.secenek.ucretlidenKacin)) } }
            }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Dugme("Başlat", ana = true, etkin = a.rota != null && !a.hesaplaniyor, modifier = Modifier.weight(1f)) { vm.baslat() }
                Dugme("Vazgeç", ana = false) { vm.iptal() }
            }
            Row(Modifier.clickable { vm.simulasyon = !vm.simulasyon }.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(18.dp).background(if (vm.simulasyon) MAVI else CIZGI, RoundedCornerShape(5.dp)))
                Text("  Sürüş benzetimi (GPS olmadan dene)", color = SOLUK, fontSize = 14.sp)
            }
        }
    }
}

/** Önizlemedeki bir rota: süre, mesafe, varış; ücretli / otoyol etiketi. Seçili olan mavi. */
@Composable
private fun RotaSatiri(r: RotaSonuc, secili: Boolean, tik: () -> Unit) {
    val sure = r.rota.steps.sumOf { it.duration }
    val etiket = listOfNotNull("Ücretli".takeIf { r.ucretli }, "Otoyol".takeIf { r.otoyol }).joinToString(" · ")
    Column(
        Modifier.fillMaxWidth().heightIn(min = 52.dp)
            .background(if (secili) Color(0xFFEAF1FE) else Color.Transparent, RoundedCornerShape(12.dp))
            .clickable(onClick = tik).padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(sureYaz(sure), color = if (secili) MAVI else YAZI, fontSize = if (secili) 24.sp else 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text(mesafe(r.rota.distance), color = YAZI, fontSize = 15.sp, maxLines = 1, modifier = Modifier.padding(start = 8.dp, bottom = 3.dp))
        }
        Text(listOf("varış ${varis(sure)}", etiket).filter { it.isNotEmpty() }.joinToString(" · "), color = SOLUK, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ManevraKarti(a: Asama.Seyirde) {
    val ts = a.durum.tripState
    if (ts is TripState.Complete) {
        Kart(Modifier.fillMaxWidth(), renk = MAVI) {
            Text("Varış noktasına ulaştınız", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(22.dp))
        }
        return
    }
    val n = ts as? TripState.Navigating ?: return
    val gorsel = n.visualInstruction
    val ana = gorsel?.primaryContent
    Kart(Modifier.fillMaxWidth(), renk = MAVI) {
        Column {
            Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                ManevraOku(ana?.maneuverType?.name, ana?.maneuverModifier?.name, Modifier.size(56.dp))
                Spacer(Modifier.width(18.dp))
                Column {
                    Text(mesafe(n.progress.distanceToNextManeuver), color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold)
                    Text(ana?.text ?: n.remainingSteps.firstOrNull()?.instruction ?: "", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            if (a.durum.isCalculatingNewRoute) {
                Text("Yeni rota hesaplanıyor…", color = Color.White, fontSize = 15.sp, modifier = Modifier.padding(start = 20.dp, bottom = 14.dp))
            } else n.remainingSteps.getOrNull(1)?.let { sonraki ->
                Box(Modifier.fillMaxWidth().background(Color(0x22000000), RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp)).padding(horizontal = 20.dp, vertical = 10.dp)) {
                    Text("Sonra: ${sonraki.instruction}", color = Color.White, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun SeyirAltCubugu(vm: Seyir, a: Asama.Seyirde, modifier: Modifier) {
    val n = a.durum.tripState as? TripState.Navigating
    val sessiz by vm.ses.muteState.collectAsState()
    Kart(modifier) {
        Row(Modifier.padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                if (n != null) {
                    Text(sureYaz(n.progress.durationRemaining), color = Color(0xFF129673), fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Text("${mesafe(n.progress.distanceRemaining)} · ${varis(n.progress.durationRemaining)}", color = SOLUK, fontSize = 15.sp)
                } else Text(a.hedef.ad, color = YAZI, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            }
            YuvarlakDugme(if (sessiz) "🔇" else "🔊", boyut = 48.dp) { vm.ses.setMuted(!sessiz) }
            Spacer(Modifier.width(10.dp))
            Dugme("Bitir", ana = false) { vm.iptal() }
        }
    }
}


@Composable
private fun Dugme(metin: String, ana: Boolean, etkin: Boolean = true, modifier: Modifier = Modifier, tik: () -> Unit) {
    val zemin = when { !etkin -> CIZGI; ana -> MAVI; else -> Color(0xFFF1F3F6) }
    Box(
        modifier.heightIn(min = 52.dp).background(zemin, RoundedCornerShape(14.dp)).clickable(enabled = etkin, onClick = tik).padding(horizontal = 22.dp),
        contentAlignment = Alignment.Center,
    ) { Text(metin, color = if (ana && etkin) Color.White else YAZI, fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
}

/** Açık/kapalı satırı (sürüş benzetimi seçimiyle aynı kutu görünümü). */
@Composable
private fun Secim(metin: String, acik: Boolean, aciklama: String? = null, tik: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = tik).heightIn(min = 48.dp).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(22.dp).background(if (acik) MAVI else CIZGI, RoundedCornerShape(6.dp)))
        Column(Modifier.padding(start = 12.dp)) {
            Text(metin, color = YAZI, fontSize = 16.sp)
            aciklama?.let { Text(it, color = SOLUK, fontSize = 13.sp) }
        }
    }
}

@Composable
private fun YuvarlakDugme(metin: String, boyut: Dp = 56.dp, tik: () -> Unit) {
    Surface(Modifier.size(boyut).shadow(8.dp, CircleShape).clickable(onClick = tik), shape = CircleShape, color = KART) {
        Box(contentAlignment = Alignment.Center) { Text(metin, color = YAZI, fontSize = 17.sp, fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun Buyutec(modifier: Modifier) = Canvas(modifier) {
    val r = size.minDimension * 0.33f
    val m = Offset(size.width * 0.42f, size.height * 0.42f)
    drawCircle(SOLUK, r, m, style = Stroke(width = size.minDimension * 0.11f))
    drawLine(SOLUK, Offset(m.x + r * 0.72f, m.y + r * 0.72f), Offset(size.width * 0.92f, size.height * 0.92f), strokeWidth = size.minDimension * 0.12f, cap = StrokeCap.Round)
}

/** Manevra oku: düz ok, sağa/sola açıyla döndürülür; U dönüşü ve varış ayrı çizilir. */
@Composable
private fun ManevraOku(tur: String?, yon: String?, modifier: Modifier) {
    val aci = when (yon) {
        "SLIGHT_RIGHT" -> 40f; "RIGHT" -> 90f; "SHARP_RIGHT" -> 135f
        "SLIGHT_LEFT" -> -40f; "LEFT" -> -90f; "SHARP_LEFT" -> -135f
        "U_TURN" -> 180f; else -> 0f
    }
    if (tur == "ARRIVE") {
        Canvas(modifier) {
            drawCircle(Color.White, size.minDimension * 0.36f, style = Stroke(width = size.minDimension * 0.1f))
            drawCircle(Color.White, size.minDimension * 0.14f)
        }
        return
    }
    Canvas(modifier.rotate(aci)) {
        val w = size.width; val h = size.height
        val govde = w * 0.14f
        drawLine(Color.White, Offset(w / 2, h * 0.92f), Offset(w / 2, h * 0.3f), strokeWidth = govde, cap = StrokeCap.Round)
        val uc = Path().apply { moveTo(w / 2, h * 0.04f); lineTo(w * 0.86f, h * 0.42f); lineTo(w * 0.14f, h * 0.42f); close() }
        drawPath(uc, Color.White)
    }
}

@Composable
private fun VeriEkrani(vm: Seyir, kapatilabilir: Boolean, kapat: () -> Unit) {
    val context = LocalContext.current
    val kapsam = rememberCoroutineScope()
    var mesaj by remember { mutableStateOf<String?>(null) }
    var yenile by remember { mutableStateOf(0) }
    val secici = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        kapsam.launch {
            vm.bitir()
            val sonuc = withContext(Dispatchers.IO) {
                runCatching {
                    VeriAktar.aktar(context, uri, vm.veri) { ad, k, t ->
                        if (k % (16L shl 20) < (1 shl 20)) mesaj = "$ad: ${k shr 20} / ${t shr 20} MB"
                    }
                }
            }
            mesaj = sonuc.fold({ "$it dosya aktarıldı" }, { "Aktarılamadı: ${it.message}" })
            vm.veriYenile(); yenile++
        }
    }
    Box(Modifier.fillMaxSize().background(Color(0xFFE8EBEF)).windowInsetsPadding(WindowInsets.safeDrawing).padding(24.dp), contentAlignment = Alignment.Center) {
        Kart(Modifier.widthIn(max = 520.dp).fillMaxWidth()) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Çevrimdışı veri", color = YAZI, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text("Dosyaları bir USB belleğe ya da telefona koyup klasörü seçin. Uygulama internet kullanmaz.", color = SOLUK, fontSize = 15.sp)
                Spacer(Modifier.height(4.dp))
                key(yenile) {
                    vm.veri.durum().forEach { d ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(12.dp).background(if (d.varMi) Color(0xFF129673) else if (d.zorunlu) Color(0xFFDD4A48) else CIZGI, CircleShape))
                            Text("  ${d.ad}", color = YAZI, fontSize = 16.sp, modifier = Modifier.weight(1f))
                            Text(if (d.varMi) "${d.dosya.length() shr 20} MB" else if (d.zorunlu) "gerekli" else "yok", color = SOLUK, fontSize = 14.sp)
                        }
                    }
                }
                Text("Dosya adları: otoyol-*.pmtiles, altlik-*.pmtiles, arama-*.sqlite, valhalla_tiles.tar", color = SOLUK, fontSize = 13.sp)
                mesaj?.let { Text(it, color = MAVI, fontSize = 15.sp) }
                Spacer(Modifier.height(6.dp))
                // Alt alta: dar ekranda "Klasörden içe aktar" sözcük ortasından bölünmesin.
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Dugme("Klasörden içe aktar", ana = true, modifier = Modifier.fillMaxWidth()) { secici.launch(null) }
                    if (kapatilabilir || vm.veri.haritaHazir) Dugme("Haritaya dön", ana = false, modifier = Modifier.fillMaxWidth()) { kapat() }
                }
                HorizontalDivider(color = CIZGI, modifier = Modifier.padding(vertical = 6.dp))
                Text("Ayarlar", color = YAZI, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Secim(
                    "3B binalar", vm.binalar,
                    aciklama = "Bina yükseklikleri çoğunlukla kat sayısından tahmin edilir; bilgi yoksa sabit düşük yükseklik kullanılır.",
                ) { vm.binalariAyarla(!vm.binalar) }
                Text("Harita verisi © OpenStreetMap katkıcıları (ODbL)", color = SOLUK, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun key(k: Any, icerik: @Composable () -> Unit) = androidx.compose.runtime.key(k) { icerik() }

fun mesafe(metre: Double): String = when {
    metre < 950 -> "${(Math.round(metre / 10) * 10)} m"
    metre < 9950 -> String.format(TR, "%.1f km", metre / 1000)
    else -> "${Math.round(metre / 1000)} km"
}

fun sureYaz(saniye: Double): String {
    val dk = Math.round(saniye / 60).toInt()
    return if (dk < 60) "$dk dk" else "${dk / 60} sa ${dk % 60} dk"
}

private val SAAT = DateTimeFormatter.ofPattern("HH:mm")
fun varis(saniye: Double): String = LocalTime.now().plusSeconds(saniye.toLong()).format(SAAT)
