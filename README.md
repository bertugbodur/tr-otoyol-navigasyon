# tr-otoyol-navigasyon

Türkiye için internetsiz Android navigasyon uygulaması: otoyollar, kavşaklar, bütün yollar ve 3B binalar,
cihazda arama, cihazda rota (Valhalla) ve Türkçe sesli yönlendirme (Ferrostar + Android TTS).
Android multimedya üniteleri (Android 10+) ve telefonlar için, yatay ekran.

> **Google Play'de yok.** Mağazada yayımlanmadı; şimdilik yalnızca kaynaktan derlenip yan yüklenebilir (sideload).
> Geliştirme aşamasında (v0.1).

- Uygulamanın internet izni yoktur; konum cihazdan çıkmaz. Hesap, reklam, analiz ya da izleme yok.
- Harita stili ve veri [turkiye-otoyol](https://github.com/bertugbodur/turkiye-otoyol) kütüphanesinden gelir.

## Sürüş güvenliği

Yol işaretleri ve trafik kuralları her zaman önceliklidir. Uygulamayı araç dururken ayarlayın.
Araç hareket halindeyken (5 km/sa ve üstü) klavyeyle arama ve uzun listeler kilitlenir. Süreler tahminidir:
canlı trafik ve hız kamerası uyarısı yoktur. Uygulama bir yardımcıdır; sürüş sorumluluğu sürücüdedir.

## Derleme

Gereken: JDK 17+, Android SDK (compileSdk 36), Android NDK 27.1.12297006 (SDK Manager → SDK Tools → NDK).
NDK yoksa yerel kütüphanelerin hata ayıklama sembolleri silinmez ve APK ~190 MB olur.

```
./gradlew assembleDebug           # app/build/outputs/apk/debug/app-<abi>-debug.apk
./gradlew testDebugUnitTest       # JVM birim testleri
./gradlew assembleRelease bundleRelease
```

Mimari başına ayrı APK çıkar: multimedya ünitelerinin çoğu `arm64-v8a`, eskileri `armeabi-v7a`, emülatör `x86_64`.
Sürüm derlemesi `~/.otoyol-imza/imza.properties` varsa o anahtarla, yoksa hata ayıklama anahtarıyla imzalanır.
Anahtar ve parolası bu depoda yoktur.

### Kütüphaneden gelenler

Uygulama kütüphaneyi kopyalamaz. Derleme sırasında `kutuphaneyiAl` görevi turkiye-otoyol deposunun sabit bir
commit'ini indirir (`app/build.gradle.kts`: `KUTUPHANE_COMMIT`), SHA-256 ile doğrular ve şunları
`app/build/otoyol-kutuphane/` altına koyar:

- `packages/map/assets`: harita stilleri (açık/koyu), Noto Sans glyph'leri, sprite'lar → APK'nin `assets/` klasörü
- `pipeline/test/arama-normallestir.json`: arama normalleştirme örnekleri (birim testi kütüphaneyle aynı kuralı sınar)

Bu yüzden ilk derleme internet ister; uygulamanın kendisi istemez. Kütüphane yanınızda klonluysa:

```
./gradlew assembleDebug -PotoyolKutuphane=../turkiye-otoyol            # yerel klasör, doğrulama yok
./gradlew assembleDebug -PotoyolKutuphane=../turkiye-otoyol -PotoyolKutuphaneDogrula=true
```

**Kütüphane sürümü:** kütüphane güncellenince `KUTUPHANE_COMMIT` ve `KUTUPHANE_SHA256` birlikte değiştirilir.
Yeni özet, doğrulama hatasında Gradle'ın yazdığı değerdir; önce değişikliği gözden geçirin.

## Veri dosyaları

Harita, rota ve arama verisi APK'ye girmez (birkaç yüz MB). Dosyalar turkiye-otoyol'un veri hattıyla
üretilir ve bir klasörden (telefon belleği ya da USB bellek) uygulamanın **Harita paketleri** ekranından içe
aktarılır. Geliştirirken adb ile `Android/data/io.github.bertugbodur.otoyol.navigasyon/files/veri/` altına da
kopyalanabilir.

| Dosya | Kütüphanede üretim | Gerekli |
|---|---|---|
| `otoyol-*.pmtiles` | `npm run data:package` | evet |
| `altlik-*.pmtiles` | `npm run data:altlik` | yollar ve binalar için |
| `arama-*.sqlite` | `npm run data:arama` | arama için |
| `valhalla_tiles.tar` | Valhalla (Docker) | rota ve yönlendirme için |

Hazır veri dosyaları ileride kütüphanenin GitHub Release sayfasında yayımlanacak.

Ses için cihazda Türkçe TTS sesi kurulu olmalı (Ayarlar → Metin okuma → Türkçe ses verisi).

## Belgeler

- Geliştirme notları ([docs/gelistirme/](docs/gelistirme/)): [FAZ0-ENVANTER](docs/gelistirme/FAZ0-ENVANTER.md) · [FAZ1](docs/gelistirme/FAZ1-NOTLAR.md) ·
  [FAZ2](docs/gelistirme/FAZ2-NOTLAR.md) · [FAZ3](docs/gelistirme/FAZ3-NOTLAR.md) · [FAZ4](docs/gelistirme/FAZ4-NOTLAR.md) · [FAZ5](docs/gelistirme/FAZ5-NOTLAR.md) ·
  [FAZ6](docs/gelistirme/FAZ6-NOTLAR.md) · [FAZ8](docs/gelistirme/FAZ8-NOTLAR.md). Faz 0–2 notlarındaki yollar uygulamanın eski, ortak depodaki yerini anlatır.
- Simüle sürüş izleri: [surus-testi/](surus-testi/)
- Mağaza metinleri ve gizlilik politikası (yayımlanmadı): [magaza/](magaza/)

## Lisans

- **Kod:** MIT, [LICENSE](LICENSE). Copyright (c) 2026 Bertuğ Bodur (est)
- **Harita verisi:** © OpenStreetMap katkıcıları, ODbL 1.0
- **Üçüncü taraf yazılım ve yazı tipleri:** [NOTICE](NOTICE) (MapLibre BSD-2-Clause, Valhalla MIT,
  Ferrostar BSD-3-Clause, Inter ve Noto Sans OFL 1.1 ve diğerleri)

---

# tr-otoyol-navigasyon (English)

An offline Android navigation app for Turkey: motorways, junctions, all roads and 3D buildings, on-device search,
on-device routing (Valhalla) and Turkish voice guidance (Ferrostar + Android TTS). Landscape, for Android head
units (Android 10+) and phones.

> **Not on Google Play.** It is not published in any store; for now it can only be built from source and sideloaded.
> Work in progress (v0.1).

**Driving safety:** road signs and traffic rules always come first. Set the app up while parked. Search and long
lists are locked while the vehicle is moving. There is no live traffic or speed camera warning.

**Build:** JDK 17+, Android SDK 36, NDK 27.1.12297006, then `./gradlew assembleDebug`. The first build downloads
the map styles, fonts and sprites from a pinned commit of
[turkiye-otoyol](https://github.com/bertugbodur/turkiye-otoyol) and checks their SHA-256; use
`-PotoyolKutuphane=../turkiye-otoyol` for a local checkout. The app itself has no internet permission.

**Data:** map, routing and search data are not in the APK. They are produced by the turkiye-otoyol data pipeline
and imported from a folder in the app's "Harita paketleri" screen.

**License:** code MIT ([LICENSE](LICENSE)), map data © OpenStreetMap contributors (ODbL 1.0), third-party
notices in [NOTICE](NOTICE).
