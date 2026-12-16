package io.github.bertugbodur.otoyol.navigasyon

import android.app.Notification
import android.content.Context
import androidx.core.app.NotificationCompat
import com.stadiamaps.ferrostar.core.service.ForegroundNotificationBuilder
import uniffi.ferrostar.TripState
import java.time.LocalTime

/**
 * Ön plan hizmetinin kalıcı bildirimi (devir §6.3): yönlendirme ekran kapalıyken ya da uygulama arka plandayken sürer.
 * Bildirim sessizdir (sesli talimatı TTS verir); yalnız sıradaki manevra ve kalan yol yazılır. Dokununca uygulama açılır,
 * "Rotayı bitir" yönlendirmeyi durdurur.
 */
class SeyirBildirimi(context: Context) : ForegroundNotificationBuilder(context) {
    override fun build(tripState: TripState?): Notification {
        val (baslik, metin) = BildirimMetni.uret(tripState)
        val b = NotificationCompat.Builder(context, channelId ?: KANAL)
            .setSmallIcon(R.drawable.ic_bildirim)
            .setContentTitle(baslik)
            .setContentText(metin)
            .setCategory(NotificationCompat.CATEGORY_NAVIGATION)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openPendingIntent)
        if (tripState is TripState.Navigating) b.addAction(0, "Rotayı bitir", stopPendingIntent)
        return b.build()
    }

    private companion object { const val KANAL = "ferrostar_navigation" }
}

/** Bildirim yazısı; Android'den bağımsız, birim testi var. */
object BildirimMetni {
    fun uret(t: TripState?): Pair<String, String> = when (t) {
        is TripState.Navigating -> seyir(
            t.visualInstruction?.primaryContent?.text ?: t.remainingSteps.getOrNull(1)?.instruction,
            t.progress.distanceToNextManeuver, t.progress.distanceRemaining, t.progress.durationRemaining,
        )
        is TripState.Complete -> VARIS
        else -> "Rota başlatılıyor" to "Otoyol Navigasyon"
    }

    val VARIS = "Varış noktasına ulaştınız" to "Yönlendirme bitti"

    fun seyir(talimat: String?, manevraMetre: Double, kalanMetre: Double, kalanSaniye: Double, simdi: LocalTime = LocalTime.now()): Pair<String, String> {
        val t = talimat?.trim()?.trimEnd('.')?.takeIf { it.isNotEmpty() } ?: "Yolu izleyin"
        return "${Bicim.mesafe(manevraMetre)} · $t" to
            "Kalan ${Bicim.toplam(kalanMetre)} · ${Bicim.sure(kalanSaniye)} · varış ${Bicim.varis(kalanSaniye, simdi)}"
    }
}
