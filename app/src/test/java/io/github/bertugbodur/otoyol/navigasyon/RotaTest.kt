package io.github.bertugbodur.otoyol.navigasyon

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import uniffi.ferrostar.GeographicCoordinate
import uniffi.ferrostar.UserLocation
import uniffi.ferrostar.Waypoint
import uniffi.ferrostar.WaypointKind
import java.time.Instant

class RotaTest {
    private val konum = UserLocation(GeographicCoordinate(39.9208, 32.8541), 5.0, null, Instant.EPOCH, null)
    private val hedef = Waypoint(GeographicCoordinate(40.1281, 32.9951), WaypointKind.BREAK, null)

    @Test fun varsayilanIstekTercihsiz() {
        val j = Rota.istek(konum, listOf(hedef), RotaSecenek(), alternatif = 2)
        assertEquals("auto", j.getString("costing"))
        assertEquals("tr-TR", j.getString("language"))
        assertEquals("osrm", j.getString("format"))
        assertEquals(2, j.getInt("alternates"))
        assertEquals(0, j.getJSONObject("costing_options").getJSONObject("auto").length())
        assertEquals(2, j.getJSONArray("locations").length())
    }

    @Test fun kacinmaSecenekleriYumusakIstek() {
        val auto = Rota.istek(konum, listOf(hedef), RotaSecenek(otoyoldanKacin = true, ucretlidenKacin = true), 0)
            .getJSONObject("costing_options").getJSONObject("auto")
        assertEquals(0.0, auto.getDouble("use_highways"), 0.0)
        assertEquals(0.0, auto.getDouble("use_tolls"), 0.0)
        // Kesin yasak (exclude_*) kullanılmaz: belgeye göre çoğu zaman yol bulunamaz.
        assertFalse(auto.has("exclude_tolls")); assertFalse(auto.has("exclude_highways"))
    }

    @Test fun cokNoktalidaAlternatifYok() {
        assertEquals(0, Rota.istek(konum, listOf(hedef, hedef), RotaSecenek(), alternatif = 2).getInt("alternates"))
    }

    @Test fun yolSiniflariRotaBasina() {
        val osrm = """{"routes":[
          {"legs":[{"steps":[{"intersections":[{"classes":["motorway","toll"]},{}]},{"intersections":[{"classes":["tunnel"]}]}]}]},
          {"legs":[{"steps":[{"intersections":[{"location":[0,0]}]}]}]}
        ]}"""
        val s = Rota.yolSiniflari(osrm)
        assertEquals(2, s.size)
        assertEquals(setOf("motorway", "toll", "tunnel"), s[0])
        assertTrue(s[1].isEmpty())
        assertTrue(Rota.yolSiniflari("""{"code":"NoRoute"}""").isEmpty())
    }

    /** Devir §9 risk 3: Valhalla tr-TR'de İngilizce kalmış, araçta çıkabilen ifadeler Türkçeye çevrilir. */
    @Test fun turkceEksikIfadelerDuzeltilir() {
        assertEquals("Bolu işaretine doğru 22 çıkışından çıkmak için sağda kalın.",
            TalimatDuzelt.duzelt("Keep sağ to take exit 22 toward Bolu."))
        assertEquals("<speak><prosody rate=\"1.08\">soldaki Bolu Batı çıkışından Bolu işaretine doğru çıkın.</prosody></speak>",
            TalimatDuzelt.duzelt("<speak><prosody rate=\"1.08\">Take the Bolu Batı exit on the sol toward Bolu.</prosody></speak>"))
        assertEquals("Çatalın orta yönünde kalın.", TalimatDuzelt.duzelt("Çatalın straight yönünde kalın."))
        assertEquals("Çatalın ortada kalın.", TalimatDuzelt.duzelt("Çatalın straightda kalın."))
        assertEquals("tünel üzerinde devam edin.", TalimatDuzelt.duzelt("the tunnel üzerinde devam edin."))
        assertEquals("köprü üzerinde devam edin.", TalimatDuzelt.duzelt("the bridge üzerinde devam edin."))
        assertEquals("Aracınızı park edin", TalimatDuzelt.duzelt("Park your vehicle"))
        // metric_lengths: "2.5kilometre" → "2,5 kilometre"; "10 kilometreden az" dokunulmaz.
        assertEquals("2,5 kilometre boyunca devam edin.", TalimatDuzelt.duzelt("2.5kilometre boyunca devam edin."))
        assertEquals("4 kilometre boyunca devam edin.", TalimatDuzelt.duzelt("4kilometre boyunca devam edin."))
        assertEquals("10 kilometreden az sonra çıkın.", TalimatDuzelt.duzelt("10 kilometreden az sonra çıkın."))
        // "caddesine / caddesinde / caddesi" kalıbı türü zaten taşıyan adlarda ikilenmez (ünlü uyumlu hâl eki).
        assertEquals("İnönü Caddesi'ne doğru sağ yönelin.", TalimatDuzelt.duzelt("İnönü Caddesi caddesine doğru sağ yönelin."))
        assertEquals("Tak-ı Zafer Caddesi'nde doğu yönüne ilerleyin.", TalimatDuzelt.duzelt("Tak-ı Zafer Caddesi caddesinde doğu yönüne ilerleyin."))
        assertEquals("Anadolu Otoyolu'nda kalın.", TalimatDuzelt.duzelt("Anadolu Otoyolu caddesinde kalın."))
        assertEquals("Vatan Bulvarı'na girin.", TalimatDuzelt.duzelt("Vatan Bulvarı caddesine girin."))
        assertEquals("Lale Sokak'a dönün.", TalimatDuzelt.duzelt("Lale Sokak caddesine dönün."))
        assertEquals("Boğaziçi Köprüsü'nde devam edin.", TalimatDuzelt.duzelt("Boğaziçi Köprüsü caddesinde devam edin."))
        assertEquals("tünelde devam edin.", TalimatDuzelt.duzelt("the tunnel caddesinde devam edin."))
        assertEquals("Atatürk Caddesi olarak devam edin.", TalimatDuzelt.duzelt("Atatürk Caddesi caddesi olarak devam edin."))
        // Türü olmayan adda kalıp olduğu gibi kalır.
        assertEquals("D-100 caddesine girin.", TalimatDuzelt.duzelt("D-100 caddesine girin."))
        // Zaten Türkçe olan metne dokunulmaz.
        for (m in listOf("Sağa dönün.", "Anadolu Otoyolu üzerinde devam edin.", "Çatalın sağ yönünde kalın.")) assertEquals(m, TalimatDuzelt.duzelt(m))
    }
}

class SigdirTest {
    @Test fun normalDolguKorunur() {
        // 1280 px ekran, üstte 300, altta 240 px panel, yoğunluk 2: pay 96 px
        assertEquals(396 to 336, HaritaDenetci.sigdirKenar(1280, 300, 240, 2f))
    }

    @Test fun uzunKartEnAz80dpBirakir() {
        val (ust, alt) = HaritaDenetci.sigdirKenar(1280, 875, 240, 2f)
        // Önce alt pay küçülür (16 dp); kartın alt kenarı (875 + 96) korunabiliyorsa korunur.
        assertEquals(32, alt)
        assertEquals(971, ust)
        assertTrue(1280 - ust - alt >= 160)
        // Kart daha da uzunsa üst dolgu kırpılır, yine en az 80 dp kalır.
        val (u2, a2) = HaritaDenetci.sigdirKenar(1280, 1150, 240, 2f)
        assertEquals(1280 - 32 - 160, u2); assertEquals(32, a2)
    }

    @Test fun ekrandanBuyukPanelNegatifOlmaz() {
        val (ust, alt) = HaritaDenetci.sigdirKenar(200, 900, 900, 2f)
        assertTrue(ust >= 0 && alt >= 0)
    }
}
