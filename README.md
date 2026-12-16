# Otoyol Navigasyon (Android)

Türkiye için internetsiz navigasyon uygulaması: otoyol kütüphanesinin haritası, bütün yollar ve 3D binalar,
cihazda arama, cihazda rota (Valhalla) ve Türkçe sesli yönlendirme (Ferrostar + Android TTS).
Android multimedya üniteleri (Android 10+) ve telefonlar için. İnternet izni yoktur; konum cihazdan çıkmaz.

## Derleme

```
cd apps/navigasyon
./gradlew :app:assembleDebug     # app/build/outputs/apk/debug/app-<abi>-debug.apk
./gradlew assembleRelease bundleRelease   # imzalı sürüm APK'leri ve AAB (FAZ8-NOTLAR.md)
```

Gereken: JDK 17+, Android SDK (compileSdk 36). **NDK kurulu değilse** Valhalla kütüphanesinin hata ayıklama
sembolleri silinmez ve APK ~190 MB olur; Android Studio → SDK Manager → SDK Tools → NDK kurulunca küçülür.
Multimedya ünitelerinin çoğu `arm64-v8a`, eskileri `armeabi-v7a`; emülatör `x86_64`.

## Veri dosyaları

Uygulama internet kullanmaz; veriler bir klasörden içe aktarılır (ilk açılışta "Çevrimdışı veri" ekranı) ya da adb ile
`Android/data/io.github.bertugbodur.otoyol.navigasyon/files/veri/` altına kopyalanır:

| Dosya | Üretim | Gerekli |
|---|---|---|
| `otoyol.pmtiles` (`otoyol-*.pmtiles`) | `npm run data:package` | evet |
| `altlik.pmtiles` (`altlik-*.pmtiles`) | `npm run data:altlik` | yollar ve binalar için |
| `arama.sqlite` (`arama-*.sqlite`) | `npm run data:arama` | arama için |
| `valhalla_tiles.tar` | Valhalla (Docker) | rota ve yönlendirme için |

Harita stili, fontlar ve sprite'lar APK'ya `packages/map/assets` klasöründen girer (tek kaynak).

## Bileşenler ve lisanslar

- MapLibre Native Android 13.8.0 (BSD-2-Clause)
- valhalla-mobile 0.6.6 (MIT), Valhalla 3.9.x (MIT)
- Ferrostar core 0.58.0 (BSD-3-Clause). 0.59+ compileSdk 37 / AGP 9.1 istiyor.
- Harita verisi © OpenStreetMap katkıcıları, ODbL.

Ses için cihazda Türkçe TTS sesi kurulu olmalı (Ayarlar → Metin okuma → Türkçe ses verisi).

Durum raporları: [FAZ0-ENVANTER.md](FAZ0-ENVANTER.md), [FAZ1-NOTLAR.md](FAZ1-NOTLAR.md), [FAZ2-NOTLAR.md](FAZ2-NOTLAR.md), [FAZ3-NOTLAR.md](FAZ3-NOTLAR.md), [FAZ4-NOTLAR.md](FAZ4-NOTLAR.md), [FAZ5-NOTLAR.md](FAZ5-NOTLAR.md), [FAZ6-NOTLAR.md](FAZ6-NOTLAR.md), [FAZ8-NOTLAR.md](FAZ8-NOTLAR.md).
Mağaza metinleri ve gizlilik politikası: [magaza/](magaza/).
