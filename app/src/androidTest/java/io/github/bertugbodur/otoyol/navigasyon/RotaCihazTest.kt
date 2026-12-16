package io.github.bertugbodur.otoyol.navigasyon

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.AfterClass
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.BeforeClass
import org.junit.Test
import org.junit.runner.RunWith
import uniffi.ferrostar.GeographicCoordinate
import uniffi.ferrostar.UserLocation
import uniffi.ferrostar.Waypoint
import uniffi.ferrostar.WaypointKind
import java.time.Instant

/**
 * Faz 3 kabul testi: 10 test rotası cihazda, gerçek valhalla_tiles.tar ile hesaplanır; süreler loga yazılır
 * ("ROTA10|" satırları). Uçlar şehir merkezleri ve kamuya açık yerler (kişisel adres yok).
 * Tam Türkiye verisi yoksa (ör. yalnız bölge kesiti) testler atlanır.
 */
@RunWith(AndroidJUnit4::class)
class RotaCihazTest {
    companion object {
        lateinit var rota: Rota
        var acilisMs = 0L

        val ROTALAR = listOf(
            Triple("Ankara Kızılay → Esenboğa Havalimanı", 32.8541 to 39.9208, 32.9951 to 40.1281),
            Triple("İstanbul Taksim → Kadıköy İskelesi", 28.9857 to 41.0370, 29.0230 to 40.9910),
            Triple("İstanbul Taksim → Ankara Kızılay", 28.9857 to 41.0370, 32.8541 to 39.9208),
            Triple("İzmir Konak → Manisa merkez", 27.1287 to 38.4189, 27.4296 to 38.6140),
            Triple("Bursa Heykel → İzmir Konak", 29.0665 to 40.1826, 27.1287 to 38.4189),
            Triple("Antalya Kalekapısı → Alanya merkez", 30.7056 to 36.8865, 31.9954 to 36.5444),
            Triple("Adana merkez → Mersin merkez", 35.3308 to 36.9914, 34.6415 to 36.8121),
            Triple("Trabzon Meydan → Rize merkez", 39.7300 to 41.0050, 40.5234 to 41.0201),
            Triple("Gaziantep merkez → Şanlıurfa merkez", 37.3833 to 37.0662, 38.7969 to 37.1591),
            Triple("Kayseri merkez → Nevşehir merkez", 35.4875 to 38.7225, 34.7142 to 38.6247),
        )

        @BeforeClass @JvmStatic fun ac() {
            val ctx = InstrumentationRegistry.getInstrumentation().targetContext
            val veri = Veri(ctx)
            // Tam Türkiye tar'ı ~1,1 GB; bölge kesitiyle bu test anlamsız.
            assumeTrue("tam valhalla_tiles.tar yok", veri.rota.isFile && veri.rota.length() > 500L shl 20)
            rota = Rota(ctx, veri.rota)
            val t = System.nanoTime()
            hesapla(ROTALAR[0]) // motoru açar (tar okunur)
            acilisMs = (System.nanoTime() - t) / 1_000_000
            println("ROTA10|ilk hesap (motor açılışı dahil)|$acilisMs ms")
        }

        @AfterClass @JvmStatic fun kapat() { if (::rota.isInitialized) rota.close() }

        fun hesapla(r: Triple<String, Pair<Double, Double>, Pair<Double, Double>>): List<RotaSonuc> {
            val (_, a, b) = r
            val konum = UserLocation(GeographicCoordinate(a.second, a.first), 5.0, null, Instant.now(), null)
            return rota.hesapla(konum, listOf(Waypoint(GeographicCoordinate(b.second, b.first), WaypointKind.BREAK, null)))
        }
    }

    @Test fun onTestRotasiHesaplanir() {
        rota.secenek = RotaSecenek()
        var basarili = 0
        for (r in ROTALAR) {
            val t = System.nanoTime()
            val s = hesapla(r)
            val ms = (System.nanoTime() - t) / 1_000_000
            val ana = s.firstOrNull()
            if (ana != null) basarili++
            println(
                "ROTA10|${r.first}|" + (ana?.let {
                    "%.1f km|%d dk|%d ms|alternatif %d|ücretli %s|otoyol %s|adım %d".format(
                        it.rota.distance / 1000, Math.round(it.rota.steps.sumOf { s -> s.duration } / 60), ms, s.size - 1, it.ucretli, it.otoyol, it.rota.steps.size,
                    )
                } ?: "ROTA YOK|$ms ms"),
            )
            assertTrue(r.first, ana != null && ana.rota.distance > 1000 && ana.rota.steps.isNotEmpty())
            // Talimatlar Türkçe (Valhalla tr-TR): ilk adımda Türkçe fiil ekleri.
            assertTrue(ana!!.rota.steps.first().instruction, ana.rota.steps.any { Regex("(in|ın|un|ün)\\.?$").containsMatchIn(it.instruction) })
        }
        assertTrue(basarili == ROTALAR.size)
    }

    @Test fun ucretlidenKacinma() {
        // Bursa → İzmir: ücretsiz bir yol var, ücretli kısım kalkmalı.
        rota.secenek = RotaSecenek(ucretlidenKacin = true)
        val bursa = hesapla(ROTALAR[4]).first()
        println("ROTA10|Bursa → İzmir, ücretliden kaçın|%.1f km|ücretli %s".format(bursa.rota.distance / 1000, bursa.ucretli))
        assertFalse(bursa.ucretli)
        // İstanbul (Avrupa) → Ankara: Boğaz'ı karayoluyla geçmek ücretli; kaçınma garanti değil ve bunu bildirmeli.
        val ist = hesapla(ROTALAR[2]).first()
        println("ROTA10|İstanbul → Ankara, ücretliden kaçın|%.1f km|ücretli %s".format(ist.rota.distance / 1000, ist.ucretli))
        assertTrue(ist.ucretli)
        rota.secenek = RotaSecenek()
    }

    @Test fun otoyoldanKacinma() {
        rota.secenek = RotaSecenek(otoyoldanKacin = true)
        val s = hesapla(ROTALAR[4]).first()
        println("ROTA10|Bursa → İzmir, otoyoldan kaçın|%.1f km|otoyol %s".format(s.rota.distance / 1000, s.otoyol))
        assertFalse(s.otoyol)
        rota.secenek = RotaSecenek()
    }
}
