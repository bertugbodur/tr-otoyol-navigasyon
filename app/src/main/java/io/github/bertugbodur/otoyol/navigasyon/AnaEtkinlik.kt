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
        setContent { Ekran(vm) }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            vm.konumuBaslat()
        } else {
            val istek = mutableListOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= 33) istek += Manifest.permission.POST_NOTIFICATIONS
            izin.launch(istek.toTypedArray())
        }
    }
}
