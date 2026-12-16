package io.github.bertugbodur.otoyol.navigasyon

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import org.maplibre.android.MapLibre

class AnaEtkinlik : ComponentActivity() {
    private val vm: Seyir by viewModels()

    private val izin = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { sonuc ->
        if (sonuc[Manifest.permission.ACCESS_FINE_LOCATION] == true || sonuc[Manifest.permission.ACCESS_COARSE_LOCATION] == true) vm.konumuBaslat()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MapLibre.getInstance(this)
        if (BuildConfig.DEBUG) org.maplibre.android.log.Logger.setVerbosity(org.maplibre.android.log.Logger.VERBOSE)
        enableEdgeToEdge()
        // Araç ekranı: sistem çubukları gizli (kaydırınca geçici görünür).
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        // Tasarım rehberi §2 DOĞRULA: gerçek ekran boyutu ve yoğunluğu.
        resources.displayMetrics.let { m ->
            android.util.Log.i("otoyol", "ekran ${m.widthPixels}x${m.heightPixels} px, ${m.densityDpi} dpi, ${(m.widthPixels / m.density).toInt()}x${(m.heightPixels / m.density).toInt()} dp")
        }
        setContent { Ekran(vm) }
        // Konum yalnız "uygulama kullanılırken" (devir §6.3); bildirim izni ön plan hizmetinin yönlendirme bildirimi için.
        fun izinli(ad: String) = ContextCompat.checkSelfPermission(this, ad) == PackageManager.PERMISSION_GRANTED
        val istek = mutableListOf<String>()
        if (izinli(Manifest.permission.ACCESS_FINE_LOCATION)) vm.konumuBaslat()
        else istek += listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (Build.VERSION.SDK_INT >= 33 && !izinli(Manifest.permission.POST_NOTIFICATIONS)) istek += Manifest.permission.POST_NOTIFICATIONS
        if (istek.isNotEmpty()) izin.launch(istek.toTypedArray())
    }
}
