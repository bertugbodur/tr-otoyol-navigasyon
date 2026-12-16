package io.github.bertugbodur.otoyol.navigasyon

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalTime

/** Faz 6: ekranda tek bakışta okunan değerlerin biçimi ve GPS durumu eşikleri. */
class BicimTest {
    @Test fun toplamMesafe() {
        assertEquals("300 m", Bicim.toplam(310.0))
        assertEquals("4,2 km", Bicim.toplam(4_240.0))
        assertEquals("14 km", Bicim.toplam(14_400.0))
        assertEquals("151 km", Bicim.toplam(151_000.0))
    }

    @Test fun sure() {
        assertEquals("13 dk", Bicim.sure(13 * 60.0))
        assertEquals("1 sa 0 dk", Bicim.sure(59.7 * 60))
        assertEquals("1 sa 42 dk", Bicim.sure(102 * 60.0))
    }

    @Test fun varisGeceYarisiniGecer() {
        assertEquals("00:20", Bicim.varis(40 * 60.0, LocalTime.of(23, 40)))
        assertEquals("09:13", Bicim.varis(13 * 60.0, LocalTime.of(9, 0)))
    }

    @Test fun hizKmSa() {
        assertEquals(96, Bicim.hiz(26.67f))
        assertEquals(0, Bicim.hiz(0f))
        assertNull(Bicim.hiz(null))
    }

    @Test fun gpsDurumuEsikleri() {
        assertEquals("GPS güçlü", gpsSeviye(1_000, 8f))
        assertEquals("GPS zayıf", gpsSeviye(1_000, 40f))
        assertEquals("GPS zayıf", gpsSeviye(1_000, null))
        // GPS kaybı: 10 sn sonra zayıf, 30 sn sonra yok.
        assertEquals("GPS zayıf", gpsSeviye(12_000, 8f))
        assertEquals("GPS yok", gpsSeviye(31_000, 8f))
    }
}
