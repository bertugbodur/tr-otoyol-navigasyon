package io.github.bertugbodur.otoyol.navigasyon

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Tasarımdaki ikonlar (tasarim/html dosyalarındaki 24×24 SVG yolları, birebir).
 * Çizgi kalınlığı ikonun kullanıldığı yerdeki SVG'den alınır (menü 1.8, diğerleri 2).
 * Renk Icon(tint) ile verilir.
 */
object Simge {
    /** SVG yol verileri (harita bitmapleri de bunları kullanır). */
    object Yol {
        const val HARITA = "M3 11 21 3l-8 18-2-8z"
        const val ARA = "M18 11a7 7 0 1 1-14 0a7 7 0 1 1 14 0M20 20l-4-4"
        const val ROTA = "M8.5 19a2.5 2.5 0 1 1-5 0a2.5 2.5 0 1 1 5 0M20.5 5a2.5 2.5 0 1 1-5 0a2.5 2.5 0 1 1 5 0M8.5 19H15a3.5 3.5 0 0 0 0-7H9a3.5 3.5 0 0 1 0-7h6.5"
        const val PAKET = "m12 3 9 5-9 5-9-5zM3 13l9 5 9-5"
        const val AYARLAR = "M4 7h10M18 7h2M4 17h4M12 17h8M18 7a2 2 0 1 1-4 0a2 2 0 1 1 4 0M12 17a2 2 0 1 1-4 0a2 2 0 1 1 4 0"
        const val GPS = "M15 12a3 3 0 1 1-6 0a3 3 0 1 1 6 0M12 2v3M12 19v3M2 12h3M19 12h3"
        const val SES = "M4 9v6h4l5 4V5L8 9z"
        const val SES_DALGA = "M16.5 8.5a5 5 0 0 1 0 7"
        const val SESSIZ = "M16 9l6 6M22 9l-6 6"
        const val KAPAT = "M6 6l12 12M18 6 6 18"
        const val KONUM_OK = "M12 2 20 21l-8-4-8 4z"
        const val ARTI = "M12 5v14M5 12h14"
        const val EKSI = "M5 12h14"
        const val GERI = "M15 5 8 12l7 7"
        const val IGNE = "M12 21s-7-6.2-7-11.5A7 7 0 0 1 19 9.5C19 14.8 12 21 12 21zM14.5 9.5a2.5 2.5 0 1 1-5 0a2.5 2.5 0 1 1 5 0"
        const val SAAT = "M20 12a8 8 0 1 1-16 0a8 8 0 1 1 16 0M12 8v4l3 2"
        const val AKARYAKIT = "M5 21V5a2 2 0 0 1 2-2h6a2 2 0 0 1 2 2v16M4 21h12M5 10h10M15 8l3 3v7a1.5 1.5 0 0 0 3 0V9l-2-2"
        const val TESIS = "M5 11h11v4a4 4 0 0 1-4 4H9a4 4 0 0 1-4-4zM16 12h1.5a2.5 2.5 0 0 1 0 5H16M8 4v3M12 4v3"
        const val SARJ = "M13 2 4 14h7l-1 8 9-12h-7z"
        /** Manevra okları (tasarımda sağdan çık; diğerleri aynı çizgiyle). */
        const val SAG = "M8 21v-8a4 4 0 0 1 4-4h7M15 5l4 4-4 4"
        const val SOL = "M16 21v-8a4 4 0 0 0-4-4H5M9 5 5 9l4 4"
        const val DUZ = "M12 21V4M7 9l5-5 5 5"
        const val HAFIF_SAG = "M8 21v-6.5a4 4 0 0 1 1.2-2.8L16 5M11 4.5h5.5V10"
        const val HAFIF_SOL = "M16 21v-6.5a4 4 0 0 0-1.2-2.8L8 5M13 4.5H7.5V10"
        const val U_DONUS = "M16 21V9a4 4 0 0 0-8 0v6M4.5 11.5 8 15l3.5-3.5"
    }

    private fun yap(ad: String, yollar: List<String>, kalinlik: Float, dolu: Boolean = false, yuvarlakUc: Boolean = true) =
        ImageVector.Builder(ad, 24.dp, 24.dp, 24f, 24f).apply {
            yollar.forEach { y ->
                addPath(
                    pathData = addPathNodes(y),
                    fill = if (dolu) SolidColor(Color.Black) else null,
                    stroke = if (dolu) null else SolidColor(Color.Black),
                    strokeLineWidth = kalinlik,
                    strokeLineCap = if (yuvarlakUc) StrokeCap.Round else StrokeCap.Butt,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()

    // Sol menü (§6.1): 30 dp, çizgi 1.8
    val menuHarita = yap("harita", listOf(Yol.HARITA), 1.8f)
    val menuAra = yap("ara", listOf(Yol.ARA), 1.8f)
    val menuRota = yap("rota", listOf(Yol.ROTA), 1.8f)
    val menuPaket = yap("paket", listOf(Yol.PAKET), 1.8f)
    val menuAyarlar = yap("ayarlar", listOf(Yol.AYARLAR), 1.8f)

    val harita = yap("konuma-git", listOf(Yol.HARITA), 2f)
    val ara = yap("ara2", listOf(Yol.ARA), 2f)
    val gps = yap("gps", listOf(Yol.GPS), 2f)
    val ses = yap("ses", listOf(Yol.SES, Yol.SES_DALGA), 2f)
    val sessiz = yap("sessiz", listOf(Yol.SES, Yol.SESSIZ), 2f)
    val paket = yap("paket2", listOf(Yol.PAKET), 2f)
    val kapat = yap("kapat", listOf(Yol.KAPAT), 2.2f)
    val konumOk = yap("konum-ok", listOf(Yol.KONUM_OK), 0f, dolu = true)
    val arti = yap("arti", listOf(Yol.ARTI), 2f)
    val eksi = yap("eksi", listOf(Yol.EKSI), 2f)
    val geri = yap("geri", listOf(Yol.GERI), 2f)
    val igne = yap("igne", listOf(Yol.IGNE), 2f)
    val saat = yap("saat", listOf(Yol.SAAT), 2f)
    val akaryakit = yap("akaryakit", listOf(Yol.AKARYAKIT), 2f)
    val tesis = yap("tesis", listOf(Yol.TESIS), 2f)
    val sarj = yap("sarj", listOf(Yol.SARJ), 2f)

    val sag = yap("sag", listOf(Yol.SAG), 2.2f)
    val sol = yap("sol", listOf(Yol.SOL), 2.2f)
    val duz = yap("duz", listOf(Yol.DUZ), 2.2f)
    val hafifSag = yap("hafif-sag", listOf(Yol.HAFIF_SAG), 2.2f)
    val hafifSol = yap("hafif-sol", listOf(Yol.HAFIF_SOL), 2.2f)
    val uDonus = yap("u-donus", listOf(Yol.U_DONUS), 2.2f)
    val varis = yap("varis", listOf(Yol.IGNE), 2.2f)

    /** Ferrostar manevra türü/yönü → ok. */
    fun manevra(tur: String?, yon: String?): ImageVector = when {
        tur == "ARRIVE" -> varis
        yon == "U_TURN" -> uDonus
        yon == "RIGHT" || yon == "SHARP_RIGHT" -> sag
        yon == "LEFT" || yon == "SHARP_LEFT" -> sol
        yon == "SLIGHT_RIGHT" -> hafifSag
        yon == "SLIGHT_LEFT" -> hafifSol
        else -> duz
    }
}
