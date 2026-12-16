package io.github.bertugbodur.otoyol.navigasyon

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/*
 * Uygulamanın bütün renk, yazı ve ölçüleri burada (tasarim/TASARIM-REHBERI.md §3–§6).
 * Başka dosyada renk kodu ya da sabit ölçü yazılmaz; değişiklik önce Bertuğ'a sorulur (rehber §1).
 */

/** §3.1 arayüz renkleri. */
@Immutable
data class Renkler(
    val zemin: Color,
    val menu: Color,
    val kart: Color,
    val kutu: Color,
    val yazi: Color,
    val soluk: Color,
    val cizgi: Color,
    val cipKenar: Color,
    val ters: Color,
    val tersYazi: Color,
    val menuAktif: Color,
    val otoyol: Color,
    /** §3.1 gölge rengi (0 8 24). */
    val golge: Color,
    val harita: HaritaRenkleri,
    val koyu: Boolean,
)

/** §3.3 MapLibre stil renkleri (ARGB). */
@Immutable
data class HaritaRenkleri(
    val zemin: Int,
    /** Türkiye dışı: rehberde yok, §3.1 zemin rengi kullanılır. */
    val disZemin: Int,
    val sokak: Int, val sokakKenar: Int,
    val cadde: Int, val caddeKenar: Int,
    val otoyol: Int, val otoyolKenar: Int,
    val su: Int,
    val yazi: Int, val hale: Int,
    val rota: Int, val rotaKenar: Int,
    /** Seçilmeyen alternatif rota: rehberde yok, §3.1 soluk. */
    val alternatif: Int,
    /** §3.3: zemine yakın, çok hafif gri. */
    val bina: Int,
    /** İl sınırı: §3.1 cip-kenar. */
    val sinir: Int,
)

private fun c(argb: Long) = Color(argb)
private fun i(argb: Long) = argb.toInt()

val ACIK = Renkler(
    zemin = c(0xFFE4E7EB), menu = c(0xFFFFFFFF), kart = c(0xFFFFFFFF), kutu = c(0xFFF1F2F4),
    yazi = c(0xFF111315), soluk = c(0xFF5C626A), cizgi = c(0xFFE3E5E8), cipKenar = c(0xFFD5D8DD),
    ters = c(0xFF111315), tersYazi = c(0xFFFFFFFF), menuAktif = c(0xFFE4E7EB), otoyol = c(0xFF14804A),
    golge = Color(17, 19, 21, 26),
    harita = HaritaRenkleri(
        zemin = i(0xFFF3F4F5), disZemin = i(0xFFE4E7EB),
        sokak = i(0xFFFFFFFF), sokakKenar = i(0xFFDCDFE3),
        cadde = i(0xFFFFFFFF), caddeKenar = i(0xFFC9CDD3),
        otoyol = i(0xFFFFFFFF), otoyolKenar = i(0xFFAEB4BC),
        su = i(0xFFD6E1EA),
        yazi = i(0xFF6B7178), hale = i(0xFFF3F4F5),
        rota = i(0xFF111315), rotaKenar = i(0xFFFFFFFF),
        alternatif = i(0xFF5C626A),
        bina = i(0xFFE9EBEE), sinir = i(0xFFD5D8DD),
    ),
    koyu = false,
)

val KOYU = Renkler(
    zemin = c(0xFF0A0B0D), menu = c(0xFF111316), kart = c(0xFF17191C), kutu = c(0xFF22252A),
    yazi = c(0xFFF2F3F5), soluk = c(0xFFA0A6AE), cizgi = c(0xFF2A2D32), cipKenar = c(0xFF3A3E45),
    ters = c(0xFFF2F3F5), tersYazi = c(0xFF111315), menuAktif = c(0xFF24272C), otoyol = c(0xFF14804A),
    golge = Color(0, 0, 0, 115),
    harita = HaritaRenkleri(
        zemin = i(0xFF1B1E22), disZemin = i(0xFF0A0B0D),
        sokak = i(0xFF262A30), sokakKenar = i(0xFF1B1E22),
        cadde = i(0xFF30353C), caddeKenar = i(0xFF1B1E22),
        otoyol = i(0xFF3C424A), otoyolKenar = i(0xFF15171A),
        su = i(0xFF16232E),
        yazi = i(0xFF8B929A), hale = i(0xFF1B1E22),
        rota = i(0xFFF2F3F5), rotaKenar = i(0xFF111315),
        alternatif = i(0xFFA0A6AE),
        bina = i(0xFF23272C), sinir = i(0xFF3A3E45),
    ),
    koyu = true,
)

/** §4: Inter, uygulamanın içinde (res/font; lisans: licenses/Inter-OFL-1.1.txt). */
val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)

/**
 * §4 yazı ölçüleri. En küçük 14. Eşit genişlikli rakam (tnum) yalnız sayı gösteren stillerde:
 * Inter'de tnum kısa çizgiyi de genişletir ("O-4", "K-13-1" aralıklı görünür), tasarımda da yalnız değerlerde.
 */
object Yazi {
    private fun s(boyut: TextUnit, kalinlik: FontWeight, harfAraligi: TextUnit = TextUnit.Unspecified, satir: TextUnit = TextUnit.Unspecified, sayi: Boolean = false) =
        TextStyle(fontFamily = Inter, fontSize = boyut, fontWeight = kalinlik, letterSpacing = harfAraligi, lineHeight = satir, fontFeatureSettings = if (sayi) "tnum" else null)

    val hizPark = s(80.sp, FontWeight.SemiBold, (-2.5).sp, 80.sp, sayi = true)
    val hizSurus = s(96.sp, FontWeight.SemiBold, (-3).sp, 96.sp, sayi = true)
    val yonMesafe = s(40.sp, FontWeight.SemiBold, (-1).sp, 40.sp, sayi = true)
    val rotaSure = s(44.sp, FontWeight.SemiBold, (-1.5).sp, 44.sp, sayi = true)
    val hedef = s(28.sp, FontWeight.SemiBold, (-0.5).sp)
    val ozet = s(22.sp, FontWeight.SemiBold, sayi = true)
    val dugmeBuyuk = s(20.sp, FontWeight.SemiBold)
    val baslik = s(18.sp, FontWeight.SemiBold)
    val birim = s(18.sp, FontWeight.Medium)
    val arama = s(18.sp, FontWeight.Normal)
    val satir = s(17.sp, FontWeight.SemiBold)
    val satirDeger = s(17.sp, FontWeight.Normal, sayi = true)
    val yonTalimat = s(17.sp, FontWeight.Medium)
    val govde = s(16.sp, FontWeight.SemiBold)
    val govdeNormal = s(16.sp, FontWeight.Normal)
    val govdeSayi = s(16.sp, FontWeight.Normal, sayi = true)
    val cipAcik = s(15.sp, FontWeight.SemiBold)
    val cipKapali = s(15.sp, FontWeight.Medium)
    val etiket = s(15.sp, FontWeight.Medium)
    val ikincil = s(14.sp, FontWeight.Normal)
    val ikincilOrta = s(14.sp, FontWeight.Medium)
    /** Otoyol rozeti (O-4): HTML'de 12–13, §4 gereği 14'ün altına inilmez. */
    val rozet = s(14.sp, FontWeight.Bold)
    val saat = s(17.sp, FontWeight.SemiBold, sayi = true)
}

/** §5–§6 ölçüler (dp), 1280×720 referans. */
object Olcu {
    val menuGenislik = 104.dp
    val menuOge = 72.dp
    val menuIkon = 30.dp
    val imzaGenislik = 64.dp
    val imzaYukseklik = 49.dp
    val durumCubugu = 56.dp
    val bilgiKarti = 336.dp
    /** §2: 1024×600'de sol kart 280. */
    val bilgiKartiDar = 280.dp
    val kartAra = 20.dp
    val disKenar = 24.dp
    val haritaKenar = 20.dp

    val koseBuyuk = 28.dp
    val koseYuzen = 22.dp
    val koseKutu = 20.dp
    val koseOrta = 18.dp
    val koseKucuk = 14.dp

    val aramaGenislik = 440.dp
    val aramaYukseklik = 64.dp
    val cipYukseklik = 44.dp
    val dugmeDaire = 56.dp
    val dugme3b = 44.dp
    val baslatYukseklik = 68.dp
    val ikincilDugme = 56.dp
    val kutuYukseklik = 120.dp
    val ikonDaire = 40.dp
    val listeIkon = 44.dp
    val sonGidilenler = 480.dp
    val darKart = 236.dp
    val yonKarti = 360.dp
    val sonraYukseklik = 44.dp
    val ilerleme = 6.dp
    val golge = 8.dp
}

/** §3.2: gündüz / gece seçimi (ayar). */
enum class TemaModu(val ad: String) { OTOMATIK("Otomatik"), ACIK("Açık"), KOYU("Koyu") }

val LocalRenk = staticCompositionLocalOf { ACIK }

/** Şu anki tema renkleri. */
val renk: Renkler @Composable get() = LocalRenk.current

/**
 * Otomatik modda konum biliniyorsa gün doğumu/batımı cihazda hesaplanır (internet yok);
 * bilinmiyorsa Android'in gece modu ayarı kullanılır. §3.2 DOĞRULA: araç ekranında hangisinin
 * daha güvenilir olduğu gerçek cihazda denenecek. Geçiş animasyonsuz.
 */
@Composable
fun OtoyolTema(mod: TemaModu, enlem: Double?, boylam: Double?, an: ZonedDateTime, icerik: @Composable () -> Unit) {
    val sistemKoyu = isSystemInDarkTheme()
    val koyu = when (mod) {
        TemaModu.ACIK -> false
        TemaModu.KOYU -> true
        TemaModu.OTOMATIK -> if (enlem != null && boylam != null) Gunes.geceMi(enlem, boylam, an) ?: sistemKoyu else sistemKoyu
    }
    CompositionLocalProvider(LocalRenk provides if (koyu) KOYU else ACIK) { icerik() }
}

/** §3.1 gölge (0 8 24): yalnız harita üstünde yüzen öğelerde. */
fun Modifier.yuzenGolge(sekil: Shape, r: Renkler): Modifier =
    shadow(Olcu.golge, sekil, clip = false, ambientColor = r.golge, spotColor = r.golge)

/** Gün doğumu / batımı (NOAA yaklaşık formülü, birkaç dakika hassasiyet). */
object Gunes {
    /** Kutup gecesi/gündüzü gibi hesaplanamayan durumda null. */
    fun geceMi(enlem: Double, boylam: Double, an: ZonedDateTime): Boolean? {
        val (dogus, batis) = dogusBatisUtcDakika(enlem, boylam, an.dayOfYear) ?: return null
        val utc = an.withZoneSameInstant(ZoneOffset.UTC)
        val dk = utc.hour * 60 + utc.minute
        val d = ((dogus.toInt() % 1440) + 1440) % 1440
        val b = ((batis.toInt() % 1440) + 1440) % 1440
        return if (d < b) dk < d || dk >= b else dk in b until d
    }

    /** Gün doğumu ve batımı, UTC gece yarısından dakika. */
    fun dogusBatisUtcDakika(enlem: Double, boylam: Double, gun: Int): Pair<Double, Double>? {
        val g = 2 * Math.PI / 365 * (gun - 1)
        val denklem = 229.18 * (0.000075 + 0.001868 * cos(g) - 0.032077 * sin(g) - 0.014615 * cos(2 * g) - 0.040849 * sin(2 * g))
        val egim = 0.006918 - 0.399912 * cos(g) + 0.070257 * sin(g) - 0.006758 * cos(2 * g) + 0.000907 * sin(2 * g) - 0.002697 * cos(3 * g) + 0.00148 * sin(3 * g)
        val e = Math.toRadians(enlem)
        val x = cos(Math.toRadians(90.833)) / (cos(e) * cos(egim)) - tan(e) * tan(egim)
        if (x < -1 || x > 1) return null
        val ha = Math.toDegrees(acos(x))
        val ogle = 720 - 4 * boylam - denklem
        return (ogle - 4 * ha) to (ogle + 4 * ha)
    }
}
