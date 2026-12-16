package io.github.bertugbodur.otoyol.navigasyon

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Faz 2 kabul testi: cihazdaki gerçek arama dizini (files/veri/arama.sqlite) ile.
 * Dizin yoksa test atlanır (başarısız sayılmaz); rapor bunu ayrıca belirtir.
 */
@RunWith(AndroidJUnit4::class)
class AramaCihazTest {
    private lateinit var arama: Arama

    // Konum: Ankara Kızılay (yakınlık sıralaması için)
    private val lon = 32.8541
    private val lat = 39.9208

    @Before fun ac() {
        val veri = Veri(InstrumentationRegistry.getInstrumentation().targetContext)
        assumeTrue("arama.sqlite cihazda yok", veri.arama.isFile)
        arama = Arama(veri.arama)
    }

    @After fun kapat() { if (::arama.isInitialized) arama.close() }

    private fun ilk(q: String, n: Int = 5) = arama.ara(q, lon, lat, n)

    @Test fun istanbulYazimlariAyniSonucuVerir() {
        val beklenen = ilk("istanbul")
        assertTrue(beklenen.isNotEmpty())
        assertEquals("İstanbul", beklenen.first().ad)
        assertEquals("sehir", beklenen.first().tur)
        for (q in listOf("İSTANBUL", "ISTANBUL", "Istanbul", "İstanbul", "ıstanbul")) assertEquals(q, beklenen, ilk(q))
    }

    @Test fun igdirNoktasizIleBulunur() {
        val a = ilk("IĞDIR"); val b = ilk("igdir")
        assertEquals(b, a)
        assertTrue(a.any { it.ad == "Iğdır" })
    }

    @Test fun aksansizYazimTurkceKarakterleriBulur() {
        assertEquals(ilk("Şile"), ilk("sile"))
        assertTrue(ilk("sile").any { it.ad == "Şile" })
        assertTrue(ilk("esenboga", 10).any { it.tur == "poi:aeroway=aerodrome" })
    }

    @Test fun cokSozcukluOnekArama() {
        assertTrue(ilk("bagdat cad", 10).any { it.ad.startsWith("Bağdat Caddesi") })
    }

    @Test fun anlamsizSorguBos() {
        assertTrue(arama.ara(" -- ", lon, lat).isEmpty())
        assertTrue(ilk("qqxxzzqq").isEmpty())
    }

    @Test fun aramaHizli() {
        ilk("ank") // ısınma
        val t = System.nanoTime()
        for (q in listOf("a", "an", "ank", "anka", "ankara", "kadikoy", "bagdat cad", "esenboga")) ilk(q, 30)
        val ortMs = (System.nanoTime() - t) / 8 / 1_000_000
        assertTrue("ortalama $ortMs ms", ortMs < 300)
        println("AramaCihazTest ortalama sorgu: $ortMs ms")
    }
}
