package io.github.bertugbodur.otoyol.navigasyon

import android.location.Location
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import uniffi.ferrostar.TripState
import java.time.ZonedDateTime

/** Sol menüden açılan sayfalar. Harita kartı hep yerinde kalır (MapView yeniden yaratılmaz). */
enum class Sayfa { HARITA, PAKETLER, AYARLAR }

enum class MenuOge(val etiket: String) { HARITA("Harita"), ARA("Ara"), ROTA("Rota"), PAKET("Harita paketleri"), AYARLAR("Ayarlar") }

@Composable
fun Ekran(vm: Seyir) {
    var an by remember { mutableStateOf(ZonedDateTime.now()) }
    LaunchedEffect(Unit) { while (true) { an = ZonedDateTime.now(); delay(15_000) } }
    OtoyolTema(vm.temaModu, vm.konum?.latitude, vm.konum?.longitude, an) {
        val r = renk
        var sayfa by remember { mutableStateOf(if (vm.veri.haritaHazir) Sayfa.HARITA else Sayfa.PAKETLER) }
        var aramaAcik by remember { mutableStateOf(false) }
        var bitirSor by remember { mutableStateOf(false) }
        var kavsakAcik by remember { mutableStateOf(false) }
        val context = LocalContext.current
        val a = vm.asama
        // §6.1: kilit (sürüş ya da hareket) gelince açık arama ve kavşak listesi kapanır.
        LaunchedEffect(vm.aramaKilitli) { if (vm.aramaKilitli) { aramaAcik = false; kavsakAcik = false; vm.aramayiTemizle() } }
        if (a !is Asama.Seyirde && bitirSor) bitirSor = false
        if (a !is Asama.Onizleme && kavsakAcik) kavsakAcik = false
        val kilitBildir = { Toast.makeText(context, vm.kilitMesaji, Toast.LENGTH_SHORT).show() }

        BoxWithConstraints(Modifier.fillMaxSize().background(r.zemin)) {
            val bilgiGenislik = if (maxWidth >= 1200.dp) Olcu.bilgiKarti else Olcu.bilgiKartiDar
            Row(Modifier.fillMaxSize()) {
                SolMenu(
                    secili = when {
                        sayfa == Sayfa.PAKETLER -> MenuOge.PAKET
                        sayfa == Sayfa.AYARLAR -> MenuOge.AYARLAR
                        aramaAcik -> MenuOge.ARA
                        a is Asama.Onizleme -> MenuOge.ROTA
                        else -> MenuOge.HARITA
                    },
                    aramaKilitli = vm.aramaKilitli,
                    kilitBildir = kilitBildir,
                ) { o ->
                    when (o) {
                        MenuOge.HARITA -> { sayfa = Sayfa.HARITA; aramaAcik = false }
                        MenuOge.ARA -> { sayfa = Sayfa.HARITA; if (a is Asama.Onizleme) vm.iptal(); aramaAcik = true }
                        MenuOge.ROTA -> { sayfa = Sayfa.HARITA; if (vm.asama is Asama.Bosta) { if (vm.aramaKilitli) kilitBildir() else aramaAcik = true } }
                        MenuOge.PAKET -> sayfa = Sayfa.PAKETLER
                        MenuOge.AYARLAR -> sayfa = Sayfa.AYARLAR
                    }
                }
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    DurumCubugu(vm, an)
                    Box(Modifier.weight(1f).padding(end = Olcu.disKenar, bottom = Olcu.disKenar)) {
                        if (vm.veri.haritaHazir) {
                            Row(horizontalArrangement = Arrangement.spacedBy(Olcu.kartAra)) {
                                BuyukKart(Modifier.width(bilgiGenislik).fillMaxHeight()) {
                                    when (a) {
                                        is Asama.Bosta -> AnaBilgiKarti(vm, an) { sayfa = Sayfa.PAKETLER }
                                        is Asama.Onizleme -> OnizlemeBilgiKarti(vm, a) {
                                            if (vm.aramaKilitli) Toast.makeText(context, AramaKilidi.MESAJ_LISTE, Toast.LENGTH_SHORT).show() else kavsakAcik = !kavsakAcik
                                        }
                                        is Asama.Seyirde -> SurusBilgiKarti(vm, a, an) { bitirSor = true }
                                    }
                                }
                                HaritaKarti(vm, aramaAcik, { aramaAcik = it }, kavsakAcik, { kavsakAcik = false }, Modifier.weight(1f).fillMaxHeight())
                            }
                        }
                        when {
                            sayfa == Sayfa.PAKETLER || !vm.veri.haritaHazir -> PaketlerSayfasi(vm) { sayfa = Sayfa.HARITA }
                            sayfa == Sayfa.AYARLAR -> AyarlarSayfasi(vm)
                        }
                    }
                }
            }
            if (bitirSor) Onay("Rotayı bitir?", "Sürüş sona erer ve ana haritaya dönülür.", evet = { bitirSor = false; vm.iptal() }, hayir = { bitirSor = false })
            if (!vm.uyariGoruldu) GuvenlikUyarisi(vm::uyariOnayla)
        }
    }
}

// ───────────────────────── Sol menü ve durum çubuğu ─────────────────────────

/** §6.1 sol menü: en üstte est imzası; Harita, Ara, Rota, Harita paketleri; en altta Ayarlar. */
@Composable
fun SolMenu(secili: MenuOge, aramaKilitli: Boolean, kilitBildir: () -> Unit, sec: (MenuOge) -> Unit) {
    val r = renk
    Column(
        Modifier.width(Olcu.menuGenislik).fillMaxHeight().background(r.menu).padding(vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // İmza: açık temada siyah, koyu temada beyaz; oran ve renk korunur.
        Image(
            painterResource(if (r.koyu) R.drawable.est_imza_beyaz else R.drawable.est_imza_siyah), "est",
            Modifier.padding(top = 2.dp, bottom = 18.dp).size(Olcu.imzaGenislik, Olcu.imzaYukseklik),
        )
        MenuDugmesi(Simge.menuHarita, MenuOge.HARITA, secili == MenuOge.HARITA) { sec(MenuOge.HARITA) }
        MenuDugmesi(Simge.menuAra, MenuOge.ARA, secili == MenuOge.ARA, pasif = aramaKilitli) { if (aramaKilitli) kilitBildir() else sec(MenuOge.ARA) }
        MenuDugmesi(Simge.menuRota, MenuOge.ROTA, secili == MenuOge.ROTA) { sec(MenuOge.ROTA) }
        MenuDugmesi(Simge.menuPaket, MenuOge.PAKET, secili == MenuOge.PAKET) { sec(MenuOge.PAKET) }
        Spacer(Modifier.weight(1f))
        MenuDugmesi(Simge.menuAyarlar, MenuOge.AYARLAR, secili == MenuOge.AYARLAR) { sec(MenuOge.AYARLAR) }
    }
}

/** 72×72, köşe 22, ikon 30. Pasif: opaklık %35, dokunulunca yalnız bildirim (§6.1). */
@Composable
private fun MenuDugmesi(ikon: ImageVector, oge: MenuOge, secili: Boolean, pasif: Boolean = false, tik: () -> Unit) {
    val r = renk
    Box(
        Modifier.size(Olcu.menuOge).clip(RoundedCornerShape(Olcu.koseYuzen)).background(if (secili) r.menuAktif else r.menu)
            .clickable(role = Role.Button, onClick = tik)
            .semantics { contentDescription = oge.etiket; selected = secili; if (pasif) disabled() }
            .testTag("menu-${oge.name}"),
        contentAlignment = Alignment.Center,
    ) { Icon(ikon, null, Modifier.size(Olcu.menuIkon).alpha(if (pasif) 0.35f else 1f), tint = r.yazi) }
}

/** §6.2: GPS, durum rozetleri; sağda OSM atfı, tarih, saat. */
@Composable
private fun DurumCubugu(vm: Seyir, an: ZonedDateTime) {
    val r = renk
    Row(Modifier.fillMaxWidth().height(Olcu.durumCubugu).padding(start = 28.dp, end = 32.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Simge.gps, null, Modifier.size(18.dp), tint = r.yazi)
        Spacer(Modifier.width(8.dp))
        Metin(gpsDurumu(vm.konum, an), Yazi.etiket)
        Spacer(Modifier.width(16.dp))
        if (vm.asama is Asama.Seyirde) { DurumRozeti("Sürüş modu · arama kilitli", ters = true); Spacer(Modifier.width(8.dp)) }
        DurumRozeti("Çevrimdışı harita", ters = false)
        Spacer(Modifier.weight(1f))
        // OSM atfı her ekranda görünür (OTOYOL-UYGULAMA-DEVIR §7).
        Metin("© OpenStreetMap katkıcıları", Yazi.ikincil, r.soluk)
        Spacer(Modifier.width(24.dp))
        Metin(Bicim.tarih(an), Yazi.etiket, r.soluk)
        Spacer(Modifier.width(24.dp))
        Metin(Bicim.saat(an), Yazi.saat)
    }
}

@Composable
private fun DurumRozeti(metin: String, ters: Boolean) {
    val r = renk
    Box(Modifier.clip(CircleShape).background(if (ters) r.ters else r.kutu).padding(horizontal = 12.dp, vertical = 5.dp)) {
        Metin(metin, if (ters) Yazi.ikincilOrta else Yazi.ikincil, if (ters) r.tersYazi else r.soluk)
    }
}

/** Hız göstergesi: bilinmiyorsa ya da GPS yoksa "—" (eski hız ya da 0 gösterilmez, tahmin edilmez). */
fun hizMetni(k: Location?, an: ZonedDateTime): String =
    if (k == null || gpsDurumu(k, an) == "GPS yok") "—" else Bicim.hiz(k.takeIf { it.hasSpeed() }?.speed)?.toString() ?: "—"

/** GPS güçlü / zayıf / yok: doğruluğa ve konumun yaşına göre. */
fun gpsDurumu(k: Location?, an: ZonedDateTime): String {
    if (k == null) return "GPS yok"
    // Konumun yaşı monoton saatle: cihaz saati ile GPS saati farklı olabilir.
    val yas = if (k.elapsedRealtimeNanos > 0) (android.os.SystemClock.elapsedRealtimeNanos() - k.elapsedRealtimeNanos) / 1_000_000
        else an.toInstant().toEpochMilli() - k.time
    return gpsSeviye(yas, k.takeIf { it.hasAccuracy() }?.accuracy)
}

/** 30 sn konum gelmezse "GPS yok"; 10 sn ya da 25 m üstü doğrulukta "GPS zayıf". */
fun gpsSeviye(yasMs: Long, dogrulukM: Float?): String = when {
    yasMs > 30_000 -> "GPS yok"
    dogrulukM == null || dogrulukM > 25f || yasMs > 10_000 -> "GPS zayıf"
    else -> "GPS güçlü"
}

// ───────────────────────── Sol bilgi kartları ─────────────────────────

/** Ana harita sol kartı (§6.3): hız, Yakında, Sesli rehber + Harita paketi. */
@Composable
private fun AnaBilgiKarti(vm: Seyir, an: ZonedDateTime, paketler: () -> Unit) {
    val r = renk
    val k = vm.konum
    val hiz = hizMetni(k, an)
    Column(Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 24.dp)) {
        Metin("Hız", Yazi.etiket, r.soluk)
        Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.Bottom) {
            Metin("$hiz", Yazi.hizPark)
            Spacer(Modifier.width(8.dp))
            Metin("km/s", Yazi.birim, modifier = Modifier.padding(bottom = 6.dp))
        }
        Metin(if (vm.harekette) "Hareket halinde · arama kilitli" else "Park halinde · arama açık", Yazi.ikincil, r.soluk, Modifier.padding(top = 8.dp))
        Ayirici(Modifier.padding(top = 28.dp))
        Column(Modifier.padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Metin("Yakında", Yazi.ikincilOrta, r.soluk)
            val n = vm.noktalar
            val enlem = k?.latitude?.let { Math.round(it * 500) }
            val boylam = k?.longitude?.let { Math.round(it * 500) }
            val yakin = remember(n, enlem, boylam) { if (k == null) emptyList() else n.yakinda(k.longitude, k.latitude) }
            when {
                k == null -> Metin("Konum bekleniyor", Yazi.satirDeger, r.soluk)
                yakin.isEmpty() -> Metin(if (n.liste.isEmpty()) "Otoyol noktaları yüklü değil" else "Yakında otoyol noktası yok", Yazi.satirDeger, r.soluk, satir = 2)
                else -> yakin.forEach { (nokta, km) -> DegerSatiri(nokta.etiket, Bicim.yakinMesafe(km * 1000)) }
            }
        }
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            BilgiKutusu(if (vm.sesAcik) Simge.ses else Simge.sessiz, "Sesli rehber", if (vm.sesAcik) "Açık" else "Kapalı", Modifier.weight(1f), kisa = "Ses") { vm.sesAyarla(!vm.sesAcik) }
            BilgiKutusu(Simge.paket, "Harita paketi", "Türkiye · ${if (vm.veri.haritaHazir) "yüklü" else "eksik"}", Modifier.weight(1f), kisa = "Paket", kisaAlt = if (vm.veri.haritaHazir) "Yüklü" else "Eksik", tik = paketler)
        }
    }
}

/** Rota önizleme sol kartı (§6.5): hedef, süre, yol kırılımı, not, Başlat, Kavşakları gör. */
@Composable
private fun OnizlemeBilgiKarti(vm: Seyir, a: Asama.Onizleme, kavsaklar: () -> Unit) {
    val r = renk
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Column {
            Metin("Mevcut konum →", Yazi.ikincilOrta, r.soluk)
            Metin(a.hedef.ad, Yazi.hedef, modifier = Modifier.padding(top = 4.dp), satir = 2)
        }
        val s = a.sonuc
        when {
            a.hesaplaniyor -> Metin("Rota hesaplanıyor…", Yazi.govdeNormal, r.soluk)
            s == null -> Metin(a.hata ?: "Rota bulunamadı", Yazi.govdeNormal, r.soluk, satir = 3)
            else -> {
                val sure = s.rota.steps.sumOf { it.duration }
                Column {
                    Metin(Bicim.sure(sure), Yazi.rotaSure)
                    Metin("${Bicim.toplam(s.rota.distance)} · Varış ${Bicim.varis(sure)}", Yazi.govdeNormal, r.soluk, Modifier.padding(top = 8.dp))
                }
                val parcalar = remember(s) { Bicim.yolKirilimi(s.adimlar) }
                if (parcalar.isNotEmpty()) {
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(Olcu.koseKutu)).background(r.kutu).padding(horizontal = 16.dp, vertical = 6.dp)) {
                        parcalar.forEachIndexed { i, p ->
                            if (i > 0) Ayirici()
                            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
                                Rozet(p.rozet, p.otoyol)
                                Spacer(Modifier.width(12.dp))
                                Metin(p.ad, Yazi.govde, modifier = Modifier.weight(1f))
                                Spacer(Modifier.width(12.dp))
                                Metin(Bicim.toplam(p.metre), Yazi.govdeSayi)
                            }
                        }
                    }
                }
                // Not kalan yeri kullanır; kısa ekranda (1024×600) kısalır, düğmeler kartın dışına itilmez.
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                    val sigan = with(LocalDensity.current) { (maxHeight.toPx() / 20.sp.toPx()).toInt() }.coerceAtMost(6)
                    if (sigan > 0) Metin(onizlemeNotu(vm, a, s), Yazi.ikincil.copy(lineHeight = 20.sp), r.soluk, satir = sigan)
                }
            }
        }
        if (s == null || a.hesaplaniyor) Spacer(Modifier.weight(1f))
        AnaDugme("Başlat", ikon = Simge.konumOk, etkin = s != null && !a.hesaplaniyor) { vm.baslat() }
        IkincilDugme("Kavşakları gör", tik = kavsaklar)
    }
}

/** Önizleme notu: son çıkış, çevrimdışı hesap, kaçınılamayan yol, alternatif rota ipucu. */
private fun onizlemeNotu(vm: Seyir, a: Asama.Onizleme, s: RotaSonuc): String = buildList {
    Bicim.sonCikis(s.adimlar, a.rotaNoktalari)?.let { add("Çıkış: ${it.nokta.etiket}.") }
    add("Rota cihazda hesaplandı, internet gerekmez. Canlı trafik yok, süre tahminidir.")
    val kalan = listOfNotNull(
        "ücretli yol".takeIf { vm.secenek.ucretlidenKacin && s.ucretli },
        "otoyol".takeIf { vm.secenek.otoyoldanKacin && s.otoyol },
    )
    if (kalan.isNotEmpty()) add("Bu rotada kaçınılamayan ${kalan.joinToString(" ve ")} var.")
    if (a.rotalar.size > 1) add("Diğer rotayı seçmek için haritadaki gri çizgiye dokun.")
}.joinToString(" ")

/** Sürüş sol kartı (§6.8): hız 96, bulunulan otoyol ve km, Sıradaki; Sesli rehber + Rotayı bitir. */
@Composable
private fun SurusBilgiKarti(vm: Seyir, a: Asama.Seyirde, an: ZonedDateTime, bitir: () -> Unit) {
    val r = renk
    val k = vm.konum
    val hiz = hizMetni(k, an)
    val n = a.durum.tripState as? TripState.Navigating
    Column(Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 24.dp)) {
        Metin("Hız", Yazi.etiket, r.soluk)
        Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.Bottom) {
            Metin("$hiz", Yazi.hizSurus)
            Spacer(Modifier.width(8.dp))
            Metin("km/s", Yazi.birim, modifier = Modifier.padding(bottom = 8.dp))
        }
        // Bulunulan yol: otoyoldaysa rozet + ad + yaklaşık km, değilse adımın yol adı.
        val adim = n?.let { a.adimlar.getOrNull(a.adimlar.size - it.remainingSteps.size) }
        val no = adim?.otoyolNo
        Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (no != null) {
                Rozet(no)
                Spacer(Modifier.width(8.dp))
                val km = k?.let { vm.noktalar.otoyolKm(no, it.longitude, it.latitude) }
                Metin(listOfNotNull(Bicim.OTOYOL_ADLARI[no], km?.let { "km ${Math.round(it)}" }).joinToString(" · ").ifBlank { no }, Yazi.etiket.copy(fontWeight = FontWeight.Normal), r.soluk)
            } else {
                n?.remainingSteps?.firstOrNull()?.roadName?.takeIf { it.isNotBlank() }?.let { Metin(it, Yazi.etiket.copy(fontWeight = FontWeight.Normal), r.soluk) }
            }
        }
        Ayirici(Modifier.padding(top = 28.dp))
        Column(Modifier.padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Metin("Sıradaki", Yazi.ikincilOrta, r.soluk)
            val gidilen = n?.let { a.toplamMetre - it.progress.distanceRemaining } ?: 0.0
            val siradaki = Bicim.siradakiler(a.noktalar, gidilen)
            if (siradaki.isEmpty()) Metin("Rotada otoyol noktası kalmadı", Yazi.satirDeger, r.soluk, satir = 2)
            else siradaki.forEach { (nokta, kalan) -> DegerSatiri(nokta.etiket, Bicim.mesafe(kalan)) }
        }
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            BilgiKutusu(if (vm.sesAcik) Simge.ses else Simge.sessiz, "Sesli rehber", if (vm.sesAcik) "Açık" else "Kapalı", Modifier.weight(1f), kisa = "Ses") { vm.sesAyarla(!vm.sesAcik) }
            BilgiKutusu(Simge.kapat, "Rotayı bitir", a.hedef.ad, Modifier.weight(1f), kisa = "Bitir", tik = bitir)
        }
    }
}

// ───────────────────────── Harita kartı ─────────────────────────

@Composable
private fun HaritaKarti(vm: Seyir, aramaAcik: Boolean, aramaAc: (Boolean) -> Unit, kavsakAcik: Boolean, kavsakKapat: () -> Unit, modifier: Modifier) {
    var alt by remember { mutableIntStateOf(0) }
    val ust = with(LocalDensity.current) { if (vm.asama is Asama.Onizleme) (Olcu.haritaKenar * 2 + Olcu.dugmeDaire).roundToPx() else 0 }
    BuyukKart(modifier) {
        // Kavşak listesi açıkken haritanın sol tarafı listenin altında kalır.
        val sol = with(LocalDensity.current) { if (kavsakAcik) (Olcu.haritaKenar * 2 + Olcu.aramaGenislik).roundToPx() else 0 }
        val denetci = rememberHarita(vm, intArrayOf(sol, ust, 0, alt))
        when (val a = vm.asama) {
            is Asama.Bosta -> AnaHaritaUstu(vm, denetci, aramaAcik, aramaAc)
            is Asama.Onizleme -> OnizlemeHaritaUstu(vm, a, denetci, kavsakAcik, kavsakKapat) { alt = it }
            is Asama.Seyirde -> SurusHaritaUstu(vm, a, denetci) { alt = it }
        }
    }
}

@Composable
private fun rememberHarita(vm: Seyir, dolgu: IntArray): HaritaDenetci {
    val context = LocalContext.current
    val r = renk
    val denetci = remember { HaritaDenetci(context) }
    denetci.dolgu = dolgu
    denetci.alternatifSec = vm::rotaSec
    val mapView = remember { MapView(context).apply { onCreate(null) } }
    DisposableEffect(mapView) {
        mapView.onStart(); mapView.onResume()
        onDispose { denetci.ayril(); mapView.onPause(); mapView.onStop(); mapView.onDestroy() }
    }
    var hazir by remember { mutableIntStateOf(0) }
    // Stil yalnız veri değişince yeniden yüklenir; tema değişimi katmanları yerinde boyar (§3.2, ≤300 ms).
    LaunchedEffect(vm.veriSurumu) {
        mapView.getMapAsync { map ->
            map.setStyle(Style.Builder().fromJson(vm.veri.stil(context, koyu = r.koyu))) { s ->
                denetci.bagla(map, s, r); denetci.konum(vm.konum)
                hazir++
            }
        }
    }
    LaunchedEffect(r, hazir) { if (hazir > 0) denetci.temaUygula(r) }
    // Önizlemede bütün noktalar yerine yalnız rotanın üstündeki noktalar (tasarım 2).
    val onizlemeNoktalari = (vm.asama as? Asama.Onizleme)?.rotaNoktalari
    LaunchedEffect(onizlemeNoktalari, hazir) {
        denetci.noktalarGoster(onizlemeNoktalari == null)
        denetci.rotaNoktalari(onizlemeNoktalari)
    }
    AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())

    val a = vm.asama
    LaunchedEffect(vm.konum, a is Asama.Seyirde, vm.uc, hazir) {
        val k = vm.konum
        denetci.konum(k)
        if (a is Asama.Seyirde && k != null) denetci.izle(k, vm.uc)
    }
    // Sürüş ya da önizleme bitince ana harita yine kuzey yukarı ve düz (tasarım 1).
    LaunchedEffect(a is Asama.Bosta) { if (a is Asama.Bosta && hazir > 0) denetci.ortala(vm.konum, egim = if (vm.uc) 55.0 else 0.0) }
    val geometri = when (a) {
        is Asama.Onizleme -> a.rota?.geometry
        is Asama.Seyirde -> a.durum.routeGeometry.takeIf { it.isNotEmpty() }
        else -> null
    }
    val hedef = (a as? Asama.Onizleme)?.hedef ?: (a as? Asama.Seyirde)?.hedef
    val alternatifler = (a as? Asama.Onizleme)?.let { o -> o.rotalar.mapIndexedNotNull { i, x -> if (i == o.secili) null else i to x.rota.geometry } }.orEmpty()
    LaunchedEffect(geometri, hedef, alternatifler, hazir) {
        denetci.rotaCiz(geometri, hedef?.lon, hedef?.lat, alternatifler, baslangicGoster = a is Asama.Onizleme)
    }
    // Önizlemede bütün rotalar kartların dışında kalan alana sığdırılır.
    val onizlemeRotalari = (a as? Asama.Onizleme)?.rotalar
    LaunchedEffect(onizlemeRotalari, dolgu.toList(), hazir) {
        val o = vm.asama as? Asama.Onizleme ?: return@LaunchedEffect
        val hepsi = o.rotalar.flatMap { it.rota.geometry }
        if (hepsi.isNotEmpty()) denetci.sigdir(hepsi)
        else if (!o.hesaplaniyor) denetci.git(o.hedef.lon, o.hedef.lat)
    }
    return denetci
}

/** Ana harita üstü (§6.4): arama, konum + 2B/3B, yakınlaştırma, Son gidilenler. Katman çipi yok. */
@Composable
private fun BoxScope.AnaHaritaUstu(vm: Seyir, denetci: HaritaDenetci, aramaAcik: Boolean, aramaAc: (Boolean) -> Unit) {
    val odak = remember { FocusRequester() }
    LaunchedEffect(aramaAcik) { if (aramaAcik) runCatching { odak.requestFocus() } }
    val sonucVar = vm.sorgu.isNotEmpty()
    Column(Modifier.align(Alignment.TopStart).padding(Olcu.haritaKenar), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AramaKutusu(vm, odak)
        if (sonucVar) AramaSonuclari(vm) { aramaAc(false) }
    }
    HaritaDugmeleri(vm, denetci, Modifier.align(Alignment.TopEnd))
    YakinlastirmaKarti(Modifier.align(Alignment.TopEnd).padding(top = 200.dp, end = Olcu.haritaKenar), arti = { denetci.yakinlastir(1.0) }, eksi = { denetci.yakinlastir(-1.0) })
    if (!sonucVar && vm.gecmis.isNotEmpty()) {
        SonGidilenler(vm, Modifier.align(Alignment.BottomStart).padding(Olcu.haritaKenar).width(Olcu.sonGidilenler))
    }
}

/** Sağ üst: konumuma git (56) ve 2B/3B (56×44). Düğmede geçilecek mod yazar. */
@Composable
private fun HaritaDugmeleri(vm: Seyir, denetci: HaritaDenetci, modifier: Modifier, ortalaEtiket: String = "Konumuma git", ortala: (() -> Unit)? = null) {
    Column(modifier.padding(Olcu.haritaKenar), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.End) {
        DaireDugme(Simge.harita, ortalaEtiket) { ortala?.invoke() ?: denetci.ortala(vm.konum, egim = if (vm.uc) 55.0 else 0.0) }
        KucukDugme(if (vm.uc) "2B" else "3B", if (vm.uc) "İki boyutlu görünüm" else "Üç boyutlu görünüm") {
            vm.uc = !vm.uc
            if (vm.asama !is Asama.Seyirde) denetci.egim(if (vm.uc) 55.0 else 0.0)
        }
    }
}

/** Arama kutusu 440×64, köşe 20 (§6.4). */
@Composable
private fun AramaKutusu(vm: Seyir, odak: FocusRequester) {
    val r = renk
    val context = LocalContext.current
    val sekil = RoundedCornerShape(Olcu.koseKutu)
    Row(
        Modifier.size(Olcu.aramaGenislik, Olcu.aramaYukseklik).yuzenGolge(sekil, r).clip(sekil).background(r.kart)
            // Koyu temada kart, haritadan yalnız gölgeyle ayrılmıyor: 1 dp `cip-kenar` kenarlık (rehber §6.4).
            .then(if (r.koyu) Modifier.border(1.dp, r.cipKenar, sekil) else Modifier)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                if (vm.aramaKilitli) Toast.makeText(context, vm.kilitMesaji, Toast.LENGTH_SHORT).show() else runCatching { odak.requestFocus() }
            }
            .padding(start = 22.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Simge.ara, null, Modifier.size(24.dp), tint = r.yazi)
        Spacer(Modifier.width(14.dp))
        Box(Modifier.weight(1f)) {
            val ipucu = when { !vm.aramaHazir -> "Arama dizini yüklü değil"; vm.aramaKilitli -> "Durunca yazabilirsin"; else -> "Nereye gidiyorsun?" }
            if (vm.sorgu.isEmpty()) Metin(ipucu, Yazi.arama, r.soluk)
            BasicTextField(
                value = vm.sorgu, onValueChange = vm::ara, singleLine = true, enabled = vm.aramaHazir && !vm.aramaKilitli,
                textStyle = Yazi.arama.copy(color = r.yazi), cursorBrush = SolidColor(r.yazi),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier.fillMaxWidth().focusRequester(odak).testTag("arama-kutusu"),
            )
        }
        if (vm.sorgu.isNotEmpty()) {
            Box(Modifier.size(44.dp).clip(CircleShape).clickable(role = Role.Button) { vm.aramayiTemizle() }.semantics { contentDescription = "Aramayı temizle" }, contentAlignment = Alignment.Center) {
                Icon(Simge.kapat, null, Modifier.size(20.dp), tint = r.soluk)
            }
        }
    }
}

/** Arama sonuçları (§9: tasarlanmamış ekran, aynı dille sade). */
@Composable
private fun AramaSonuclari(vm: Seyir, secildi: () -> Unit) {
    val r = renk
    YuzenKart(Modifier.width(Olcu.aramaGenislik).heightIn(max = 420.dp)) {
        if (vm.sonuclar.isEmpty()) {
            Metin(if (vm.sorgu.length < 2) "Yazmaya devam edin" else "Sonuç yok", Yazi.govdeNormal, r.soluk, Modifier.padding(20.dp))
        } else LazyColumn(Modifier.padding(vertical = 6.dp)) {
            itemsIndexed(vm.sonuclar) { i, y ->
                if (i > 0) Ayirici(Modifier.padding(horizontal = 20.dp))
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable { secildi(); vm.sec(y) }.padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Metin(y.ad, Yazi.satir)
                        Metin(listOf(Arama.turAdi(y.tur), y.baglam).filter { it.isNotBlank() }.joinToString(" · "), Yazi.ikincil, r.soluk)
                    }
                    y.km?.let { Spacer(Modifier.width(12.dp)); Metin(Bicim.mesafe(it * 1000), Yazi.govde) }
                }
            }
        }
    }
}

/** Son gidilenler (§6.7): en fazla iki satır; ilk satır `ters` + iğne, diğerleri `kutu` + saat. */
@Composable
private fun SonGidilenler(vm: Seyir, modifier: Modifier) {
    val r = renk
    YuzenKart(modifier) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Metin("Son gidilenler", Yazi.ikincilOrta, r.soluk)
            vm.gecmis.take(2).forEachIndexed { i, g ->
                if (i > 0) Ayirici()
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { vm.sec(g.yer) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IkonDaire(if (i == 0) Simge.igne else Simge.saat, Olcu.listeIkon, RoundedCornerShape(Olcu.koseKucuk), ters = i == 0)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Metin(g.yer.ad, Yazi.satir)
                        Metin(listOfNotNull(g.yol?.let { "$it üzerinden" }, Bicim.toplam(g.metre)).joinToString(" · "), Yazi.ikincil, r.soluk)
                    }
                    Spacer(Modifier.width(12.dp))
                    Metin(Bicim.sure(g.saniye), Yazi.govde)
                }
            }
        }
    }
}

/** Önizleme harita üstü (§6.5): geri + başlık, yakınlaştırma, rota şeridi, Rota üzerinde; Kavşaklar listesi. */
@Composable
private fun BoxScope.OnizlemeHaritaUstu(vm: Seyir, a: Asama.Onizleme, denetci: HaritaDenetci, kavsakAcik: Boolean, kavsakKapat: () -> Unit, altAyarla: (Int) -> Unit) {
    val r = renk
    Row(Modifier.align(Alignment.TopStart).padding(Olcu.haritaKenar), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        DaireDugme(Simge.geri, "Geri") { vm.iptal() }
        val sekil = RoundedCornerShape(Olcu.koseKutu)
        Box(Modifier.height(Olcu.dugmeDaire).yuzenGolge(sekil, r).clip(sekil).background(r.kart).padding(horizontal = 22.dp), contentAlignment = Alignment.Center) {
            Metin(if (kavsakAcik) "Kavşaklar" else "Rota önizleme", Yazi.satir)
        }
    }
    YakinlastirmaKarti(Modifier.align(Alignment.TopEnd).padding(Olcu.haritaKenar), arti = { denetci.yakinlastir(1.0) }, eksi = { denetci.yakinlastir(-1.0) })
    val s = a.sonuc
    val yogunluk = LocalDensity.current
    if (kavsakAcik) {
        KavsakListesi(a, denetci, kavsakKapat, Modifier.align(Alignment.TopStart).padding(start = Olcu.haritaKenar, top = Olcu.haritaKenar * 2 + Olcu.dugmeDaire, bottom = Olcu.haritaKenar).width(Olcu.aramaGenislik))
    } else if (s != null) {
        Row(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(Olcu.haritaKenar)
                .onSizeChanged { altAyarla(it.height + with(yogunluk) { (Olcu.haritaKenar * 2).roundToPx() }) },
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            YuzenKart(Modifier.weight(1f)) {
                Column(Modifier.padding(horizontal = 22.dp, vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row {
                        Metin(a.baslangic ?: "Mevcut konum", Yazi.cipAcik, modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(12.dp))
                        Metin(a.hedef.ad, Yazi.cipAcik)
                    }
                    RotaSeridi(a.rotaNoktalari, s.rota.distance)
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        Row { Metin("G", Yazi.ikincil.copy(fontWeight = FontWeight.Bold)); Metin(" gişe", Yazi.ikincil, r.soluk) }
                        Row { Metin("●", Yazi.ikincil.copy(fontWeight = FontWeight.Bold)); Metin(" tesis, akaryakıt, şarj", Yazi.ikincil, r.soluk) }
                    }
                }
            }
            // 0 olan türler yazılmaz; hiçbiri yoksa kart da gösterilmez.
            val say = a.rotaNoktalari.groupingBy { it.nokta.tur }.eachCount()
            val satirlar = listOf(NoktaTuru.TESIS, NoktaTuru.AKARYAKIT, NoktaTuru.SARJ, NoktaTuru.GISE).filter { (say[it] ?: 0) > 0 }
            if (satirlar.isNotEmpty()) YuzenKart(Modifier.width(Olcu.darKart)) {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Metin("Rota üzerinde", Yazi.ikincilOrta, r.soluk)
                    satirlar.forEach { t -> DegerSatiri(t.genelAd, "${say[t]}", Yazi.govde, Yazi.govdeSayi) }
                }
            }
        }
    }
    if (kavsakAcik || s == null) LaunchedEffect(Unit) { altAyarla(0) }
}

/**
 * Rota şeridi (§6.5): rotanın başından sonuna çizgi; gişeler "G" kareleri, tesis/akaryakıt/şarj noktalar.
 * Birbirine çok yakın işaretlerden yalnız ilki çizilir.
 */
@Composable
private fun RotaSeridi(noktalar: List<RotaNoktasi>, toplam: Double) {
    val r = renk
    BoxWithConstraints(Modifier.fillMaxWidth().height(28.dp)) {
        val genislik = maxWidth
        Box(Modifier.padding(top = 12.dp).fillMaxWidth().height(4.dp).clip(CircleShape).background(r.ters))
        var son = -100.dp
        noktalar.filter { it.nokta.tur != NoktaTuru.KAVSAK && toplam > 0 }.forEach { n ->
            val gise = n.nokta.tur == NoktaTuru.GISE
            val boy = if (gise) 24.dp else 20.dp
            val x = (genislik * (n.metre / toplam).toFloat().coerceIn(0f, 1f) - boy / 2).coerceIn(0.dp, genislik - boy)
            if (x - son < 26.dp) return@forEach
            son = x
            if (gise) {
                Box(
                    Modifier.offset(x = x, y = 2.dp).size(boy).clip(RoundedCornerShape(7.dp)).background(r.kart).border(2.dp, r.ters, RoundedCornerShape(7.dp)),
                    contentAlignment = Alignment.Center,
                ) { Metin("G", Yazi.ikincil.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold, lineHeight = 12.sp)) }
            } else {
                Box(Modifier.offset(x = x, y = 4.dp).size(boy).clip(CircleShape).background(r.kart).padding(2.dp).clip(CircleShape).background(r.ters))
            }
        }
    }
}

/** "Kavşakları gör" (§9: tasarlanmamış): rotadaki kavşaklar sırayla; dokununca harita oraya gider. */
@Composable
private fun KavsakListesi(a: Asama.Onizleme, denetci: HaritaDenetci, kapat: () -> Unit, modifier: Modifier) {
    val r = renk
    val kavsaklar = a.rotaNoktalari.filter { it.nokta.tur == NoktaTuru.KAVSAK }
    YuzenKart(modifier) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Metin("Rotadaki kavşaklar · ${kavsaklar.size}", Yazi.ikincilOrta, r.soluk, Modifier.weight(1f))
            Box(Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = kapat).semantics { contentDescription = "Kapat" }, contentAlignment = Alignment.Center) {
                Icon(Simge.kapat, null, Modifier.size(20.dp), tint = r.yazi)
            }
        }
        if (kavsaklar.isEmpty()) Metin("Bu rotada otoyol kavşağı yok", Yazi.govdeNormal, r.soluk, Modifier.padding(20.dp))
        else LazyColumn(Modifier.padding(bottom = 6.dp)) {
            itemsIndexed(kavsaklar) { i, k ->
                if (i > 0) Ayirici(Modifier.padding(horizontal = 20.dp))
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable { denetci.git(k.nokta.lon, k.nokta.lat, 15.0) }.padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Metin(k.nokta.etiket, Yazi.satir)
                        val alt = listOfNotNull(k.nokta.otoyol, k.nokta.hedef?.split(';')?.filter { it.isNotBlank() }?.take(2)?.joinToString(", ")).joinToString(" · ")
                        if (alt.isNotBlank()) Metin(alt, Yazi.ikincil, r.soluk)
                    }
                    Spacer(Modifier.width(12.dp))
                    Metin(Bicim.toplam(k.metre), Yazi.govdeSayi)
                }
            }
        }
    }
}

/** Sürüş harita üstü (§6.8): yön kartı, "Sonra", ortala + 2B/3B, alttaki ilerleme kartı. */
@Composable
private fun BoxScope.SurusHaritaUstu(vm: Seyir, a: Asama.Seyirde, denetci: HaritaDenetci, altAyarla: (Int) -> Unit) {
    val r = renk
    val ts = a.durum.tripState
    val n = ts as? TripState.Navigating
    val gidilen = n?.let { a.toplamMetre - it.progress.distanceRemaining } ?: 0.0
    Column(Modifier.align(Alignment.TopStart).padding(Olcu.haritaKenar), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        YuzenKart(Modifier.width(Olcu.yonKarti), zemin = r.ters) {
            Row(Modifier.padding(horizontal = 22.dp, vertical = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                when {
                    a.durum.isCalculatingNewRoute -> Metin("Yeni rota hesaplanıyor…", Yazi.baslik, r.tersYazi, satir = 2)
                    n != null -> {
                        val ana = n.visualInstruction?.primaryContent
                        Icon(Simge.manevra(ana?.maneuverType?.name, ana?.maneuverModifier?.name), null, Modifier.size(52.dp), tint = r.tersYazi)
                        Spacer(Modifier.width(18.dp))
                        Column {
                            Metin(Bicim.mesafe(n.progress.distanceToNextManeuver), Yazi.yonMesafe, r.tersYazi)
                            val kavsak = Bicim.manevraKavsagi(a.noktalar, gidilen + n.progress.distanceToNextManeuver)
                            Metin(Bicim.talimat(ana?.text ?: n.remainingSteps.getOrNull(1)?.instruction, kavsak?.nokta?.etiket, ana?.maneuverType?.name, ana?.maneuverModifier?.name), Yazi.yonTalimat, r.tersYazi, Modifier.padding(top = 6.dp), satir = 2)
                        }
                    }
                    ts is TripState.Complete -> Metin("Varış noktasına ulaştınız", Yazi.baslik, r.tersYazi, satir = 2)
                    else -> Metin("Rota başlatılıyor…", Yazi.baslik, r.tersYazi)
                }
            }
        }
        // §6.8: "Sonra" yalnız ikinci manevra yakınsa (2 km içinde).
        val sonraki = n?.remainingSteps?.getOrNull(1)
        if (sonraki != null && !a.durum.isCalculatingNewRoute && Bicim.sonraGoster(sonraki.distance)) {
            val metin = sonraki.visualInstructions.firstOrNull()?.primaryContent?.text ?: n.remainingSteps.getOrNull(2)?.instruction
            if (!metin.isNullOrBlank()) {
                val sekil = RoundedCornerShape(Olcu.koseKucuk)
                Row(
                    Modifier.height(Olcu.sonraYukseklik).widthIn(max = Olcu.aramaGenislik).yuzenGolge(sekil, r).clip(sekil).background(r.kart).padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Metin("Sonra", Yazi.etiket, r.soluk)
                    Spacer(Modifier.width(8.dp))
                    Metin(Bicim.talimat(metin, null), Yazi.cipAcik)
                }
            }
        }
    }
    HaritaDugmeleri(vm, denetci, Modifier.align(Alignment.TopEnd), ortalaEtiket = "Haritayı ortala") { vm.konum?.let { denetci.izle(it, vm.uc) } }

    val yogunluk = LocalDensity.current
    YuzenKart(
        Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(Olcu.haritaKenar)
            .onSizeChanged { altAyarla(it.height + with(yogunluk) { (Olcu.haritaKenar * 2).roundToPx() }) },
    ) {
        Column(Modifier.padding(horizontal = 22.dp, vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IkonDaire(Simge.igne, Olcu.listeIkon, RoundedCornerShape(Olcu.koseKucuk))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Metin(a.hedef.ad, Yazi.baslik)
                    val cikis = Bicim.sonCikis(a.adimlar, a.noktalar)?.takeIf { it.metre > gidilen }
                    val alt = cikis?.let { "${it.nokta.numara ?: it.nokta.etiket} çıkışından sonra ${Bicim.toplam(a.toplamMetre - it.metre)}" }
                        ?: listOf(Arama.turAdi(a.hedef.tur), a.hedef.baglam).filter { it.isNotBlank() }.joinToString(" · ")
                    if (alt.isNotBlank()) Metin(alt, Yazi.ikincil, r.soluk)
                }
            }
            val oran = if (a.toplamMetre > 0) (gidilen / a.toplamMetre).toFloat().coerceIn(0f, 1f) else 0f
            Box(Modifier.fillMaxWidth().height(Olcu.ilerleme).clip(CircleShape).background(r.cizgi)) {
                Box(Modifier.fillMaxWidth(oran).fillMaxHeight().clip(CircleShape).background(r.ters))
            }
            if (n != null) Row(verticalAlignment = Alignment.Bottom) {
                Metin(Bicim.toplam(n.progress.distanceRemaining), Yazi.ozet, modifier = Modifier.alignByBaseline())
                Metin("  ·  ", Yazi.ikincil, r.soluk, Modifier.alignByBaseline())
                Metin(Bicim.sure(n.progress.durationRemaining), Yazi.ozet, modifier = Modifier.alignByBaseline())
                Spacer(Modifier.weight(1f))
                Metin("Varış", Yazi.ikincil, r.soluk, Modifier.alignByBaseline())
                Spacer(Modifier.width(10.dp))
                Metin(Bicim.varis(n.progress.durationRemaining), Yazi.ozet, modifier = Modifier.alignByBaseline())
            }
        }
    }
}

// ───────────────────────── Sayfalar (§9: tasarlanmamış, sade) ─────────────────────────

@Composable
private fun SayfaKarti(baslik: String, icerik: @Composable () -> Unit) {
    val r = renk
    BuyukKart(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 32.dp, vertical = 28.dp)) {
            Metin(baslik, Yazi.hedef)
            Spacer(Modifier.height(20.dp))
            Column(Modifier.widthIn(max = 720.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) { icerik() }
        }
    }
}

@Composable
private fun PaketlerSayfasi(vm: Seyir, kapat: () -> Unit) {
    val r = renk
    val context = LocalContext.current
    val kapsam = rememberCoroutineScope()
    var mesaj by remember { mutableStateOf<String?>(null) }
    var yenile by remember { mutableIntStateOf(0) }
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
    SayfaKarti("Harita paketleri") {
        Metin("Dosyaları bir USB belleğe ya da telefona koyup klasörü seçin. Uygulama internet kullanmaz.", Yazi.govdeNormal, r.soluk, satir = 3)
        key(yenile) {
            Column(Modifier.clip(RoundedCornerShape(Olcu.koseKutu)).background(r.kutu).padding(horizontal = 16.dp, vertical = 6.dp)) {
                vm.veri.durum().forEachIndexed { i, d ->
                    if (i > 0) Ayirici()
                    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).clip(CircleShape).background(if (d.varMi) r.otoyol else if (d.zorunlu) r.yazi else r.cipKenar))
                        Spacer(Modifier.width(12.dp))
                        Metin(d.ad, Yazi.govde, modifier = Modifier.weight(1f))
                        Metin(if (d.varMi) "${d.dosya.length() shr 20} MB" else if (d.zorunlu) "gerekli" else "yok", Yazi.govdeNormal, r.soluk)
                    }
                }
            }
        }
        Metin("Dosya adları: otoyol-*.pmtiles, altlik-*.pmtiles, arama-*.sqlite, valhalla_tiles.tar, geojson klasörü", Yazi.ikincil, r.soluk, satir = 2)
        mesaj?.let { Metin(it, Yazi.govde, satir = 2) }
        AnaDugme("Klasörden içe aktar") { secici.launch(null) }
        if (vm.veri.haritaHazir) IkincilDugme("Haritaya dön", tik = kapat)
    }
}

@Composable
private fun AyarlarSayfasi(vm: Seyir) {
    val r = renk
    SayfaKarti("Ayarlar") {
        Metin("Tema", Yazi.ikincilOrta, r.soluk)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TemaModu.entries.forEach { m -> Cip(m.ad, vm.temaModu == m) { vm.temaAyarla(m) } }
        }
        Metin("Otomatik: gün doğumu ve batımına göre; konum yoksa sistemin gece modu.", Yazi.ikincil, r.soluk, satir = 2)
        Ayirici(Modifier.padding(vertical = 6.dp))
        Metin("Rota", Yazi.ikincilOrta, r.soluk)
        AyarSatiri("Otoyoldan kaçın", null, vm.secenek.otoyoldanKacin) { vm.secenekAyarla(vm.secenek.copy(otoyoldanKacin = !vm.secenek.otoyoldanKacin)) }
        AyarSatiri("Ücretli yoldan kaçın", null, vm.secenek.ucretlidenKacin) { vm.secenekAyarla(vm.secenek.copy(ucretlidenKacin = !vm.secenek.ucretlidenKacin)) }
        AyarSatiri("Sürüş benzetimi", "GPS olmadan rotayı dener.", vm.simulasyon) { vm.simulasyonAyarla(!vm.simulasyon) }
        Ayirici(Modifier.padding(vertical = 6.dp))
        Metin("Lisanslar", Yazi.ikincilOrta, r.soluk)
        Metin("Harita verisi © OpenStreetMap katkıcıları, ODbL 1.0.\nInter yazı tipi © The Inter Project Authors, SIL Open Font License 1.1.\nUygulama MIT lisanslıdır.", Yazi.ikincil, r.soluk, satir = 4)
    }
}

@Composable
private fun AyarSatiri(ad: String, aciklama: String?, acik: Boolean, tik: () -> Unit) {
    val r = renk
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Switch, onClick = tik), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Metin(ad, Yazi.govde)
            aciklama?.let { Metin(it, Yazi.ikincil, r.soluk, satir = 2) }
        }
        Spacer(Modifier.width(16.dp))
        Cip(if (acik) "Açık" else "Kapalı", acik, tik = tik)
    }
}

/** Onay penceresi (§9): "Rotayı bitir?" gibi geri alınamaz işlemler. Düğmeler 68 yükseklik. */
/** §6.1: ilk kullanımda bir kez gösterilen uyarı (§9: tasarlanmamış ekran, Onay ile aynı dil). Her yolculukta tekrarlanmaz. */
@Composable
private fun GuvenlikUyarisi(tamam: () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
        contentAlignment = Alignment.Center,
    ) {
        YuzenKart(Modifier.width(440.dp), kose = Olcu.koseBuyuk) {
            Column(Modifier.padding(28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Metin("Güvenli sürüş", Yazi.hedef)
                Metin("Yol işaretleri ve trafik kuralları her zaman önceliklidir.", Yazi.govdeNormal, renk.soluk, satir = 3)
                Spacer(Modifier.height(8.dp))
                AnaDugme("Anladım", Modifier.fillMaxWidth(), tik = tamam)
            }
        }
    }
}

@Composable
private fun Onay(baslik: String, aciklama: String, evet: () -> Unit, hayir: () -> Unit) {
    val r = renk
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = hayir),
        contentAlignment = Alignment.Center,
    ) {
        YuzenKart(Modifier.width(440.dp).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}, kose = Olcu.koseBuyuk) {
            Column(Modifier.padding(28.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Metin(baslik, Yazi.hedef)
                Metin(aciklama, Yazi.govdeNormal, r.soluk, satir = 3)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    IkincilDugme("Hayır", Modifier.weight(1f), yukseklik = Olcu.baslatYukseklik, tik = hayir)
                    AnaDugme("Evet", Modifier.weight(1f), tik = evet)
                }
            }
        }
    }
}
