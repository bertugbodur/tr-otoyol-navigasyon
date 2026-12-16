package io.github.bertugbodur.otoyol.navigasyon

import com.stadiamaps.ferrostar.core.NavigationState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

/** Sürüş modu kuralları: arama kilidi (§6.1, §11 kabul), Sıradaki, "Sonra" ve biçimler (§6.8). */
class SurusTest {
    private val yer = Yer("Örnek", "sehir", "", 31.6, 40.7)

    @Test fun aramaYalnizSurusteKilitli() {
        assertFalse(AramaKilidi.kilitli(Asama.Bosta))
        assertFalse(AramaKilidi.kilitli(Asama.Onizleme(yer)))
        assertTrue(AramaKilidi.kilitli(Asama.Seyirde(yer, NavigationState(), 1000.0)))
        assertEquals("Sürüş sırasında arama kapalı", AramaKilidi.MESAJ)
        // Hareket halindeyken sürüş dışında da kilitli; mesaj "durunca yazabilirsin".
        assertTrue(AramaKilidi.kilitli(Asama.Bosta, harekette = true))
        assertTrue(AramaKilidi.kilitli(Asama.Onizleme(yer), harekette = true))
        assertEquals("Araç hareket halinde · durunca yazabilirsin", AramaKilidi.mesaj(Asama.Bosta))
        assertEquals(AramaKilidi.MESAJ, AramaKilidi.mesaj(Asama.Seyirde(yer, NavigationState(), 1000.0)))
    }

    @Test fun hizHesabiDurusVeSicrama() {
        assertEquals(20f, HizHesabi.hiz(20f, 1.0, false, null)!!, 0.01f)
        // Durunca: ilk 3 sn son hız kalır, sonra 0; önceki hız yoksa hemen 0.
        assertEquals(20f, HizHesabi.hiz(0f, 2.0, true, 20f)!!, 0.01f)
        assertEquals(0f, HizHesabi.hiz(0f, 4.0, true, 20f)!!, 0.01f)
        assertEquals(0f, HizHesabi.hiz(0f, 1.0, true, null)!!, 0.01f)
        // GPS kaybından dönüşte ya da test konumunda 300 km sıçrama: hız bilinmiyor (11843 km/sa gösterilmez).
        assertNull(HizHesabi.hiz(300_000f, 1.0, false, 20f))
        assertNull(HizHesabi.hiz(5f, 0.1, false, null))
    }

    @Test fun hareketKilidi() {
        val k = HareketKilidi()
        assertFalse(k.guncelle(0.0, 0))
        assertFalse(k.guncelle(4.9, 1_000))          // durur hâldeki GPS oynaması kilitlemez
        assertTrue(k.guncelle(5.0, 2_000))           // eşik: 5 km/sa
        assertTrue(k.guncelle(null, 3_000))          // hız bilinmiyor: durum değişmez
        assertTrue(k.guncelle(2.0, 4_000))           // yavaşladı, 5 sn bekleniyor
        assertTrue(k.guncelle(1.0, 8_999))
        assertTrue(k.guncelle(30.0, 9_000))          // yeniden hızlandı: sayaç sıfırlanır
        assertTrue(k.guncelle(0.0, 10_000))
        assertTrue(k.guncelle(0.0, 14_999))
        assertFalse(k.guncelle(0.0, 15_000))         // 5 sn durdu: kilit açılır
    }

    private fun nokta(tur: NoktaTuru, ad: String?, numara: String? = null, metre: Double) =
        RotaNoktasi(Nokta(tur, ad, numara, null, "O-4", "ileri", null, 0.0, 0.0), metre)

    private val rota = listOf(
        nokta(NoktaTuru.KAVSAK, "Bolu Batı", "K-22", metre = 10_000.0),
        nokta(NoktaTuru.GISE, null, metre = 10_500.0),
        nokta(NoktaTuru.KAVSAK, "Bolu Doğu", "K-23", metre = 29_200.0),
        nokta(NoktaTuru.TESIS, "Örnek tesis", metre = 40_000.0),
    )

    @Test fun siradakilerGecilenleriAtlarUcTaneVerir() {
        val s = Bicim.siradakiler(rota, gidilen = 8_600.0)
        assertEquals(listOf("K-22 Bolu Batı", "Gişe", "K-23 Bolu Doğu"), s.map { it.first.etiket })
        assertEquals(listOf("1,4 km", "1,9 km", "20,6 km"), s.map { Bicim.mesafe(it.second) })
        assertEquals(listOf("Dinlenme tesisi"), Bicim.siradakiler(rota, gidilen = 30_000.0).map { it.first.etiket })
    }

    @Test fun sonraYalnizIkiKmIcinde() {
        assertTrue(Bicim.sonraGoster(500.0))
        assertTrue(Bicim.sonraGoster(2000.0))
        assertFalse(Bicim.sonraGoster(2001.0))
    }

    @Test fun manevraKavsagiVeTalimat() {
        val k = Bicim.manevraKavsagi(rota, 10_200.0)
        assertEquals("K-22 Bolu Batı", k?.nokta?.etiket)
        assertNull(Bicim.manevraKavsagi(rota, 15_000.0))
        assertEquals("K-22 Bolu Batı · sağdaki çıkışı kullanın", Bicim.talimat("Sağdaki çıkışı kullanın.", "K-22 Bolu Batı"))
        assertEquals("Sola dönün", Bicim.talimat("Sola dönün.", null))
    }

    @Test fun otoyolKmIkiYonKaydinaTakilmaz() {
        // Gerçek veri: K-21 Abant iki yön kaydı (250 m arayla) ve K-22 Bolu Batı (O-4).
        val n = Noktalar(listOf(
            Nokta(NoktaTuru.KAVSAK, "Abant", "K-21", null, "O-4", "ileri", 230.69, 31.474399, 40.722064),
            Nokta(NoktaTuru.KAVSAK, "Abant", "K-21", null, "O-4", "geri", 230.94, 31.477376, 40.721873),
            Nokta(NoktaTuru.KAVSAK, "Bolu Batı", "K-22", null, "O-4", "ileri", 238.64, 31.559701, 40.741146),
        ))
        val km = n.otoyolKm("O-4", 31.517, 40.7316)!!
        assertTrue("km $km", km in 233.5..235.8)
    }

    @Test fun mesafeBicimi() {
        assertEquals("300 m", Bicim.mesafe(310.0))
        assertEquals("950 m", Bicim.mesafe(960.0))
        assertEquals("1,0 km", Bicim.mesafe(980.0))
        assertEquals("1,4 km", Bicim.mesafe(1_420.0))
        assertEquals("151 km", Bicim.mesafe(151_000.0))
        assertEquals("14 km", Bicim.toplam(14_200.0))
        assertEquals("1 sa 42 dk", Bicim.sure(102 * 60.0))
        assertEquals("13 dk", Bicim.sure(13 * 60.0))
    }

    @Test
    fun kavsakListesiAdsizVeTesisGirisleriniAlmaz() {
        fun k(ad: String?, numara: String? = null, hedef: String? = null) =
            Nokta(NoktaTuru.KAVSAK, ad, numara, hedef, "O-4", "ileri", 10.0, 29.0, 41.0)
        assertFalse(Noktalar.kavsakMi(k(null)))
        assertFalse(Noktalar.kavsakMi(k("KGM 14.Bölge Bakım Şefliği")))
        assertFalse(Noktalar.kavsakMi(k("Çetin İşletmeleri Sapağı")))
        assertFalse(Noktalar.kavsakMi(k(null, hedef = "Ömerli Servis Alanı")))
        assertTrue(Noktalar.kavsakMi(k(null, hedef = "Ataşehir;Yenisahra")))
        assertTrue(Noktalar.kavsakMi(k("Etiler")))
        assertTrue(Noktalar.kavsakMi(k("Bolu Batı", numara = "K-22")))
    }

    @Test
    fun yakindaMesafeyeGoreSiraliVeBuradasin() {
        fun n(tur: NoktaTuru, ad: String, lon: Double) = Nokta(tur, ad, null, null, "O-4", "ileri", 10.0, lon, 40.0)
        val l = Noktalar(listOf(
            n(NoktaTuru.AKARYAKIT, "Akaryakıt", 30.020), n(NoktaTuru.TESIS, "Tesis", 30.005), n(NoktaTuru.KAVSAK, "K-1", 30.0001),
        ))
        assertEquals(listOf("K-1", "Tesis", "Akaryakıt"), l.yakinda(30.0, 40.0).map { it.first.ad })
        assertEquals("Buradasın", Bicim.yakinMesafe(49.0))
        assertEquals("50 m", Bicim.yakinMesafe(50.0))
    }

    /** Devir §6.3: ön plan hizmetinin kalıcı bildirimi; sıradaki manevra ve kalan yol, §6.8 biçimleriyle. */
    @Test fun bildirimMetni() {
        val (baslik, metin) = BildirimMetni.seyir("K-22 Bolu Batı · sağdan çık.", 1430.0, 151_000.0, 6120.0, LocalTime.of(14, 0))
        assertEquals("1,4 km · K-22 Bolu Batı · sağdan çık", baslik)
        assertEquals("Kalan 151 km · 1 sa 42 dk · varış 15:42", metin)
        assertEquals("300 m · Yolu izleyin", BildirimMetni.seyir(null, 310.0, 900.0, 60.0, LocalTime.NOON).first)
        assertEquals("Varış noktasına ulaştınız", BildirimMetni.VARIS.first)
    }
}
