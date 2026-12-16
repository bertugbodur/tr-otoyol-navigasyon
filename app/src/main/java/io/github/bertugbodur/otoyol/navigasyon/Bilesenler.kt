package io.github.bertugbodur.otoyol.navigasyon

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Tasarımın ortak bileşenleri (rehber §6). Renk, yazı, ölçü yalnız Tema.kt'den. */

@Composable
fun Metin(
    metin: String, stil: TextStyle, boya: Color = renk.yazi, modifier: Modifier = Modifier,
    satir: Int = 1, kes: Boolean = true,
) = Text(metin, modifier, color = boya, style = stil, maxLines = satir, overflow = if (kes) TextOverflow.Ellipsis else TextOverflow.Clip)

/** Büyük kart (sol bilgi kartı, harita kartı): köşe 28, gölgesiz. */
@Composable
fun BuyukKart(modifier: Modifier = Modifier, icerik: @Composable BoxScope.() -> Unit) {
    val r = renk
    Box(modifier.clip(RoundedCornerShape(Olcu.koseBuyuk)).background(r.kart), content = icerik)
}

/** Harita üstünde yüzen kart: köşe 22, gölgeli. */
@Composable
fun YuzenKart(modifier: Modifier = Modifier, kose: Dp = Olcu.koseYuzen, zemin: Color? = null, icerik: @Composable ColumnScope.() -> Unit) {
    val r = renk
    val sekil = RoundedCornerShape(kose)
    Column(modifier.yuzenGolge(sekil, r).clip(sekil).background(zemin ?: r.kart), content = icerik)
}

/** 56 yuvarlak harita düğmesi (konum, geri). */
@Composable
fun DaireDugme(ikon: ImageVector, etiket: String, modifier: Modifier = Modifier, ikonBoy: Dp = 24.dp, tik: () -> Unit) {
    val r = renk
    Box(
        modifier.size(Olcu.dugmeDaire).yuzenGolge(CircleShape, r).clip(CircleShape).background(r.kart)
            .clickable(role = Role.Button, onClickLabel = etiket, onClick = tik).semantics { contentDescription = etiket },
        contentAlignment = Alignment.Center,
    ) { Icon(ikon, null, Modifier.size(ikonBoy), tint = r.yazi) }
}

/** 2B/3B: 56×44, köşe 14, üstünde geçilecek mod yazar. */
@Composable
fun KucukDugme(metin: String, etiket: String, modifier: Modifier = Modifier, tik: () -> Unit) {
    val r = renk
    val sekil = RoundedCornerShape(Olcu.koseKucuk)
    Box(
        modifier.size(Olcu.dugmeDaire, Olcu.dugme3b).yuzenGolge(sekil, r).clip(sekil).background(r.kart)
            .clickable(role = Role.Button, onClick = tik).semantics { contentDescription = etiket },
        contentAlignment = Alignment.Center,
    ) { Metin(metin, Yazi.cipAcik) }
}

/** Yakınlaştır / uzaklaştır: 56 genişlik, 56+56 yükseklik, tek kart, köşe 18. */
@Composable
fun YakinlastirmaKarti(modifier: Modifier = Modifier, arti: () -> Unit, eksi: () -> Unit) {
    val r = renk
    YuzenKart(modifier.width(Olcu.dugmeDaire), kose = Olcu.koseOrta) {
        Box(Modifier.fillMaxWidth().height(Olcu.dugmeDaire).clickable(role = Role.Button, onClick = arti).semantics { contentDescription = "Yakınlaştır" }, contentAlignment = Alignment.Center) {
            Icon(Simge.arti, null, Modifier.size(22.dp), tint = r.yazi)
        }
        Box(Modifier.padding(horizontal = 10.dp).fillMaxWidth().height(1.dp).background(r.cizgi))
        Box(Modifier.fillMaxWidth().height(Olcu.dugmeDaire).clickable(role = Role.Button, onClick = eksi).semantics { contentDescription = "Uzaklaştır" }, contentAlignment = Alignment.Center) {
            Icon(Simge.eksi, null, Modifier.size(22.dp), tint = r.yazi)
        }
    }
}

/** §6.4 çip: açıkken `ters` dolgu ve 600; kapalıyken `kart` zemin, `cip-kenar` kenar ve 500. */
@Composable
fun Cip(metin: String, acik: Boolean, modifier: Modifier = Modifier, tik: () -> Unit) {
    val r = renk
    Box(
        modifier.height(Olcu.cipYukseklik).clip(CircleShape)
            .background(if (acik) r.ters else r.kart)
            .then(if (acik) Modifier else Modifier.border(1.dp, r.cipKenar, CircleShape))
            .clickable(role = Role.Switch, onClick = tik)
            .semantics { contentDescription = "$metin, ${if (acik) "açık" else "kapalı"}" }
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) { Metin(metin, if (acik) Yazi.cipAcik else Yazi.cipKapali, if (acik) r.tersYazi else r.yazi) }
}

/** Otoyol rozeti (O-4): yeşil, beyaz kalın yazı. Diğer yollar için kenarlı nötr rozet. */
@Composable
fun Rozet(metin: String, otoyol: Boolean = true) {
    val r = renk
    val sekil = RoundedCornerShape(8.dp)
    Box(
        Modifier.clip(sekil).background(if (otoyol) r.otoyol else r.kart)
            .then(if (otoyol) Modifier else Modifier.border(1.dp, r.cipKenar, sekil))
            .padding(horizontal = 9.dp, vertical = 2.dp),
    ) { Metin(metin, Yazi.rozet, if (otoyol) Color.White else r.yazi) }
}

/** Sol karttaki dokunulabilir kutu (§6.3): kutu zemin, köşe 20, en az 120 yükseklik. */
@Composable
fun BilgiKutusu(ikon: ImageVector, baslik: String, alt: String, modifier: Modifier = Modifier, kisa: String? = null, kisaAlt: String? = null, tik: () -> Unit) {
    val r = renk
    // Dar ekranda (ör. 1024×600) başlık sığmazsa kısa ad yazılır; yazı boyu küçültülmez.
    var sigmadi by remember(baslik) { mutableStateOf(false) }
    Column(
        modifier.heightIn(min = Olcu.kutuYukseklik).clip(RoundedCornerShape(Olcu.koseKutu)).background(r.kutu)
            .clickable(role = Role.Button, onClick = tik).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IkonDaire(ikon, Olcu.ikonDaire)
        Column {
            Text(if (sigmadi && kisa != null) kisa else baslik, color = r.yazi, style = Yazi.govde, maxLines = 1, overflow = TextOverflow.Ellipsis,
                onTextLayout = { if (it.hasVisualOverflow && kisa != null) sigmadi = true })
            Metin(if (sigmadi && kisaAlt != null) kisaAlt else alt, Yazi.ikincil, r.soluk, Modifier.padding(top = 2.dp), satir = 2)
        }
    }
}

/** `ters` zeminli ikon dairesi. */
@Composable
fun IkonDaire(ikon: ImageVector, boy: Dp, sekil: Shape = CircleShape, ters: Boolean = true) {
    val r = renk
    Box(Modifier.size(boy).clip(sekil).background(if (ters) r.ters else r.kutu), contentAlignment = Alignment.Center) {
        Icon(ikon, null, Modifier.size(20.dp), tint = if (ters) r.tersYazi else r.yazi)
    }
}

/** Ad – değer satırı (Yakında, Sıradaki, Rota üzerinde). */
@Composable
fun DegerSatiri(ad: String, deger: String, stil: TextStyle = Yazi.satir, degerStil: TextStyle = Yazi.satirDeger, tik: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().then(if (tik != null) Modifier.clickable(onClick = tik) else Modifier), verticalAlignment = Alignment.CenterVertically) {
        Metin(ad, stil, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        Metin(deger, degerStil)
    }
}

/** Ana düğme (Başlat): 68 yükseklik, `ters`, köşe 22. */
@Composable
fun AnaDugme(metin: String, modifier: Modifier = Modifier, ikon: ImageVector? = null, etkin: Boolean = true, tik: () -> Unit) {
    val r = renk
    val sekil = RoundedCornerShape(Olcu.koseYuzen)
    Row(
        modifier.fillMaxWidth().height(Olcu.baslatYukseklik).clip(sekil).background(if (etkin) r.ters else r.cizgi)
            .clickable(enabled = etkin, role = Role.Button, onClick = tik),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        ikon?.let { Icon(it, null, Modifier.size(22.dp), tint = if (etkin) r.tersYazi else r.soluk); Spacer(Modifier.width(12.dp)) }
        Metin(metin, Yazi.dugmeBuyuk, if (etkin) r.tersYazi else r.soluk)
    }
}

/** İkincil düğme (Kavşakları gör): 56, `cip-kenar` kenar, köşe 20. */
@Composable
fun IkincilDugme(metin: String, modifier: Modifier = Modifier, yukseklik: Dp = Olcu.ikincilDugme, tik: () -> Unit) {
    val r = renk
    val sekil = RoundedCornerShape(Olcu.koseKutu)
    Box(
        modifier.fillMaxWidth().height(yukseklik).clip(sekil).border(1.dp, r.cipKenar, sekil).clickable(role = Role.Button, onClick = tik),
        contentAlignment = Alignment.Center,
    ) { Metin(metin, Yazi.govde) }
}

/** İnce ayırıcı. */
@Composable
fun Ayirici(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(renk.cizgi))
}
