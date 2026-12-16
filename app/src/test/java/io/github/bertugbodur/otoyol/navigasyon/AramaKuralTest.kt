package io.github.bertugbodur.otoyol.navigasyon

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AramaKuralTest {
    /** Dizini üreten pipeline ile aynı örnekler (kütüphanenin pipeline/test/arama-normallestir.json dosyası; Gradle indirir). */
    private val ornekler: List<Pair<String, String>> by lazy {
        val metin = File(System.getProperty("otoyol.kutuphane"), "arama-normallestir.json").readText()
        Regex("\\[\"([^\"]*)\",\\s*\"([^\"]*)\"\\]").findAll(metin).map { it.groupValues[1] to it.groupValues[2] }.toList()
    }

    @Test fun ortakOrneklerPipelineIleAyni() {
        assertTrue("örnek dosyası okunamadı", ornekler.size >= 10)
        for ((girdi, beklenen) in ornekler) assertEquals(girdi, beklenen, AramaKural.normallestir(girdi))
    }

    @Test fun istanbulYazimlariAyniAnahtar() {
        val anahtarlar = listOf("İSTANBUL", "ISTANBUL", "istanbul", "Istanbul").map(AramaKural::normallestir).toSet()
        assertEquals(setOf("istanbul"), anahtarlar)
    }

    @Test fun sorguIfadesiOnekArar() {
        assertEquals("bagdat* cad*", AramaKural.sorguIfadesi("bağdat cad"))
        assertEquals("a* b* c* d* e* f*", AramaKural.sorguIfadesi("a b c d e f g h"))
        assertNull(AramaKural.sorguIfadesi(" -- "))
    }

    @Test fun mesafeYaklasik() {
        // Kızılay → Esenboğa kuş uçuşu ≈ 25 km
        val km = AramaKural.mesafeKm(32.8541, 39.9208, 32.9951, 40.1281)
        assertTrue("$km", km in 24.0..27.0)
    }
}
