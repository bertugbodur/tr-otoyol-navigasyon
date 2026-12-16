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
