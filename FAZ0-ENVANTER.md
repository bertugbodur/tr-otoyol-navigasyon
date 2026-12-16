# Faz 0 — Mevcut durum envanteri (16 Aralık 2026)

OTOYOL-UYGULAMA-DEVIR.md §3 Faz 0 raporu. Bu rapor için yeni özellik eklenmedi, kod değiştirilmedi.
Repoda henüz hiç commit yok: bütün dosyalar izlenmeyen (untracked) durumda. Push, tag ve yayın yapılmadı.

## 1. Dosyalar

Uygulama kodu kütüphaneden ayrı tutuluyor: `apps/navigasyon/`. Bu klasör npm workspace'lerinin dışında.
Uygulama kütüphaneden yalnızca `packages/map/assets` klasörünü (stil, font, sprite) Gradle asset kaynağı olarak okuyor.
Kütüphaneye uygulamaya özgü kod girmedi.

| Alan | Dosyalar |
|---|---|
| Kök | `package.json` (workspaces, betikler), `tsconfig*.json`, `vitest.config.ts`, `.editorconfig`, `.gitattributes`, `.gitignore` (`*-DEVIR.md` hariç tutuluyor), `.nvmrc`, `LICENSE` (MIT, "Copyright (c) 2026 Bertuğ Bodur (est)"), `LICENSE-DATA` (ODbL), `README.md` |
| CI | `.github/workflows/ci.yml`, `data.yml` (haftalık cron, yayın yok), `pages.yml`. Push yapılmadığı için hiç çalışmadı |
| `packages/core` | `ara.ts` (Türkçe arama), `veri.ts`, `meta.ts`, `tipler.ts`, `index.ts` + testler |
| `packages/map` | `harita.ts`, `stil.ts` (açık/koyu, altlık), `sprite.ts`, `scripts/varlik-uret.mjs`, `assets/` (8 statik stil JSON, Noto Sans glyph PBF'leri, sprite'lar) + testler |
| `packages/react` | `OtoyolMap.tsx`, `OtoyolListe.tsx`, `useOtoyol.ts` + SSR testi |
| `packages/data` | npm veri paketi iskeleti, `meta.schema.json`, ODbL lisansı |
| `pipeline/` | `Dockerfile`, `fetch.sh`, `filter.sh`, `tile.sh`, `run.sh`, `otoyollar.config.json`; `src/`: `build.ts`, `validate.ts`, `paketle.ts`, `graf.ts`, `ref.ts`, `insa.ts`, `geo.ts`, `filtre.ts`, `taban.ts`, `tile.ts`, `osmpbf.ts`, `okuyucu.ts`, `isci.ts`, `model.ts`, `pmtiles-yaz.ts`, `karo-geom.ts`, `altlik.ts`, `altlik-isci.ts`, `altlik-filtre.ts`, `arama.ts`, `arama-isci.ts`, `arama-kural.ts`; `test/`: 10 test dosyası + fixture'lar |
| `demo/` | Vite demo: `src/main.tsx`, `src/demo.css`, `scripts/veri-kopyala.mjs` |
| `docs/` | `API.md`, `ATTRIBUTION.md`, `CONTRIBUTING-DATA.md`, `DATA.md`, `INSTALL.md` |
| `scripts/` | `check-licenses.mjs` (npm lisans denetimi), `veri-paketi.mjs` |
| `apps/navigasyon/` | Gradle 8.14.3 wrapper, `settings.gradle.kts`, `build.gradle.kts`, `app/build.gradle.kts`, `AndroidManifest.xml`, kaynaklar (tema, simge, metinler), `README.md`, `ekranlar/`. Kotlin: `AnaEtkinlik.kt`, `Ekran.kt` (Compose arayüzü), `HaritaDenetci.kt` (MapLibre: rota çizgisi, konum simgesi, kamera), `Seyir.kt` (durum + Ferrostar), `Rota.kt` (Valhalla), `Arama.kt` (SQLite FTS4), `Ses.kt` (TTS), `Veri.kt`, `VeriAktar.kt` (klasörden içe aktarma) |
| `dist/release/` (yerel, commit'lenmez) | `otoyol-2026-12-14.pmtiles` 13,5 MB, `altlik-2026-12-14.pmtiles` 279,3 MB, `arama-2026-12-14.sqlite` 93,9 MB, `index.json`, `meta.json`, `latest.json`, `boyutlar.json`, `report.md/json`, `geojson/`, lisanslar |

## 2. Kütüphaneler ve lisanslar

### npm (kütüphane, veri hattı, demo)
- `npm run check:licenses`: **232 paket, denetim geçti** (GPL/AGPL yok).
- Doğrudan bağımlılıklar:
  - `pmtiles` 4.5.0 (BSD-3-Clause), `maplibre-gl` >=6 <7 (peer, BSD-3-Clause), `react` (peer, MIT).
  - Veri hattı: `@mapbox/vector-tile`, `@turf/turf`, `geojson-vt`, `pbf`, `shapefile`, `vt-pbf`.
  - Geliştirme: TypeScript 7.0.2, vitest 5.1.2.
- Fontlar: Noto Sans Regular/Medium glyph'leri, SIL OFL 1.1 (protomaps/basemaps-assets, sabit commit).

### Android (`releaseRuntimeClasspath`, 144 artifact)
Lisanslar Gradle önbelleğindeki POM dosyalarından okundu. POM'u önbellekte olmayanlar Google Maven / Maven Central'dan kontrol edildi.

| Lisans | Adet | Önemliler |
|---|---|---|
| Apache-2.0 | ~136 | AndroidX/Compose, Kotlin stdlib, kotlinx-coroutines, OkHttp/Okio, Moshi, MapLibre turf/geojson, JetBrains annotations, JSpecify, Guava listenablefuture |
| BSD-2-Clause | 2 | MapLibre Native Android 13.8.0, maplibre-android-gestures |
| BSD-3-Clause | 2 | Ferrostar core 0.58.0, osrm-openapi |
| MIT | 3 | valhalla-mobile 0.6.6, valhalla-models, valhalla-models-config |
| LGPL-2.1-or-later **veya** Apache-2.0 | 1 | JNA 5.18.1 (Ferrostar getiriyor). Çift lisanslı, Apache-2.0 seçilebilir |

**GPL/AGPL yok.** Açık konular:
- JNA çift lisanslı. Hakkında ekranında Apache-2.0 seçimiyle listelenmeli.
- valhalla-mobile'ın yerel kütüphanesi (`libvalhalla-wrapper.so`) Valhalla'nın gömülü bağımlılıklarını içeriyor (Boost, protobuf, zlib vb.). Bunların bildirimleri Faz 1/8'de kaynak repodan çıkarılmalı.
- Ferrostar'ın Rust yerel kütüphanesi için de aynısı geçerli.
- Uygulamada otomatik lisans listesi (hakkında ekranı) yok.

## 3. Veri kaynakları

| Veri | Kaynak | Lisans |
|---|---|---|
| Bütün yol ve bina verisi | Geofabrik Türkiye özütü `turkey-261214.osm.pbf` (OSM 2026-12-14), md5 doğrulandı | ODbL |
| Kara/deniz poligonları | osmdata.openstreetmap.de sadeleştirilmiş land/water | ODbL |
| Glyph'ler | protomaps/basemaps-assets | OFL 1.1 |
| Resmi otoyol uzunluğu (karşılaştırma) | KGM / Ulaştırma Bakanlığı 3848 km | yalnızca karşılaştırma |
| Rota karoları | **henüz üretilmedi** (Docker gerekiyor) | ODbL olacak |

## 4. Çalışan / çalışmayan özellikler

Emülatör: `Small_Phone_API_35` (Android 15, x86_64). Konum, test sağlayıcısıyla Kadıköy'e ayarlandı (emülatörün GPS'i takılıyor).

| Özellik | Durum | Kanıt |
|---|---|---|
| Harita: PMTiles cihazdan (`file://`), otoyol katmanı + bütün yollar | ✅ çalışıyor | `ekranlar/yatay-3d.png` |
| 3D binalar, 2D/3D düğmesi | ✅ çalışıyor. Ayarla kapatma yok (yalnızca düğme). Şu an varsayılan açık; devir dosyası kapalı öneriyor | `ekranlar/yatay-3d.png` |
| Çevrimdışı arama, mesafe gösterimi | ✅ çalışıyor (0–50 ms) | `ekranlar/arama.png` |
| Türkçe katlama: İSTANBUL / ISTANBUL / istanbul / Istanbul → aynı anahtar | ✅ (uygulama ve `arama-kural.ts`; Şile = sile) | `ekranlar/arama-buyuk-harf.png` |
| Yatay (araç ekranı) ve dikey düzen | ✅ arama ve harita ekranlarında | ekran görüntüleri |
| Rota önizleme kartı (süre, mesafe, varış, Başlat/Vazgeç) | ⚠️ kart çalışıyor; rota verisi olmadığı için "Rota verisi yok" gösteriyor | `ekranlar/onizleme.png` |
| Cihazda rota (Valhalla) | ❌ denenmedi: `valhalla_tiles.tar` yok (Docker yok). Kod yazıldı, derleniyor | — |
| Adım adım yönlendirme, manevra kartı, alt çubuk, yeniden rota (Ferrostar) | ❌ denenmedi (rota gerekiyor). Kod yazıldı, derleniyor | — |
| Türkçe ses (Android TTS tr-TR) | ❌ denenmedi | — |
| Sürüş benzetimi (SimulatedLocationProvider) | ❌ denenmedi (rota gerekiyor) | — |
| Veri içe aktarma ekranı | ⚠️ dosya durumu doğru. **Hata:** yatay ekranda kart taşıyor; "Arama dizini" satırı ve düğmeler görünmüyor (kaydırma yok). Klasörden içe aktarma denenmedi | `ekranlar/veri.png` |
| OSM atfı | ⚠️ yalnız MapLibre'nin (i) düğmesinde. Devir §7 "her zaman görünür" istiyor; veri ekranında metin var | — |
| Ön plan servisi (yönlendirme sürerken ekran kapalı) | ❌ yok. Manifestte izinler var ama servis tanımlı değil, boş bir yönetici kullanılıyor | — |
| Hareket halinde klavye kilidi, ilk kullanım uyarısı (§6.1) | ❌ yok | — |
| Gece teması | ❌ uygulamada yok (kütüphanede koyu stil hazır) | — |
| Ses odağı / navigasyon ses kanalı (§6.2) | ❌ ayarlanmadı | — |
| Otoyoldan/ücretli yoldan kaçın, alternatif rota | ❌ yok | — |
| Hakkında / lisanslar / veri tarihi ekranı | ❌ yok | — |

Diğer bulgular:
- **APK boyutu:** arm64 195 MB, x86_64 194 MB, armeabi-v7a 169 MB. NDK yok, Valhalla `.so` hata ayıklama sembolleriyle geliyor. `--strip-debug` ile 9,5 MB'a indiği ölçüldü. NDK kurulunca AGP bunu kendisi yapar.
- **İzinler** (birleşik manifest): konum (kullanılırken), foreground service + location, notifications, wake lock. MapLibre `INTERNET` ve `ACCESS_NETWORK_STATE` ekliyor. Uygulama ağ isteği yapmıyor; telemetri ve reklam SDK'sı yok.
- **minSdk 29** (Android 10). Devir dosyası API 26'yı öneriyor. MapLibre/valhalla-mobile minimumları henüz DOĞRULANMADI.
- **Paket adı** `io.github.bertugbodur.otoyol.navigasyon`, klasör `apps/navigasyon` (devir dosyasında `apps/android` önerilmiş). Karar Bertuğ'un (§10.2).
- **Ferrostar 0.58.0'da kaldı:** 0.59+ compileSdk 37 ve AGP 9.1 istiyor.
- **GraphHopper elendi:** Android'de çalışmıyor (janino çalışma anında JVM bytecode üretiyor).
- **Test:** `npm run ci` → 16 test dosyası, 161 test geçiyor, typecheck ve lisans denetimi geçiyor. Android tarafında birim testi yok.

## 5. Kütüphane fazları (OTOYOL-DEVIR §11)

| Faz | Durum | Not |
|---|---|---|
| 0 İskelet, lisanslar, CI dosyaları, `meta.json` şeması | ✅ bitti | CI dosyaları yazıldı; push onayı olmadığı için çalıştırılmadı |
| 1 Veri hattı | ⚠️ bitti, Docker yolu denenmedi | Docker olmadığı için Node yolu kullanıldı; `Dockerfile`/tippecanoe yolu yazılı ama hiç çalışmadı. **`O-*` toplamı 3205 km, resmi 3848 km'ye göre −%16,7: ±%5 kriteri GEÇMEDİ** (sebebi raporda: KGM bağlantı yollarını sayıyor; OSM'de yapım/proje hâlindeki O- yolları var). O-4 çıkış sırası ve km'leri km 95'e kadar ≤0,6 km tuttu (karşılaştırılabilir tek tablo İngilizce Vikipedi'deki, km 95 sonrası kendi içinde tutarsız) |
| 2 PMTiles, `index.json`, taban katmanı, bütçe, `dist/release/`, barındırma testi | ✅ bitti | 13,48 MB / 18 MiB, index gzip 47 KB / 300 KiB. GitHub Pages seçildi; Range/CORS testi başka bir PMTiles dosyasıyla yapıldı (kendi dosyamız yayında değil). Cloudflare Pages/Vercel hesap gerektirdiği için test edilmedi |
| 3 `@otoyol/core` | ✅ bitti | Türkçe arama testleri (İSTANBUL/ISTANBUL/istanbul/Istanbul, Şile) geçiyor |
| 4 `@otoyol/map` | ✅ bitti | Stil doğrulayıcı ve Native uyumluluk testi geçiyor; koyu stil var |
| 5 `@otoyol/react` + demo | ✅ bitti | Demo yerelde çalışıyor (masaüstü/390 px, açık/koyu) |
| 6 Tasarım (§14) | ⚠️ yapıldı, açık onay yok | Bertuğ'un 1. referansına (açık zemin, mavi otoyol, beyaz kartlar) göre yapıldı. Kapsam onayla genişledi: bütün yollar + 3D binalar altlığı. Son onay alınmadı |
| 7 README, docs, haftalık CI | ⚠️ dosyalar hazır, yayın adımları yapılmadı | Push, veri Release'i, npm yayını, Pages dağıtımı onay bekliyor. npm `@otoyol` org'unun sahipliği doğrulanamadı (Bertuğ'un ücretsiz org açması gerekiyor) |

**Atlanan/eksik kalanlar için plan:**
1. **Docker yolu (Faz 1):** Docker Desktop kurulunca `pipeline/Dockerfile` ile aynı PBF'ten üretim. Node çıktısıyla karşılaştırma yapılacak (karo sayısı, otoyol uzunlukları). Uygulama Faz 1'in Valhalla üretimiyle aynı oturumda yapılabilir.
2. **3848 km kriteri:** eşiği sonuca göre ayarlamayacağız. İki seçenek var, karar Bertuğ'un:
   - (a) kriter "OSM'deki açık O- yolları" diye yeniden tanımlanır ve fark raporda açıklanır;
   - (b) yapım hâlindeki ve bağlantı yolları ayrı bir toplamla raporlanır.
3. **Kendi PMTiles'ımızla Range/CORS testi:** Pages dağıtımı onaylanınca.
4. **Faz 6 onayı:** mevcut demo ve uygulama ekranlarıyla Bertuğ'un "tamam"ı.
5. **Faz 7 yayın adımları:** her biri ayrı onayla (push → Release → npm → Pages).

## 6. Docker

`docker` komutu yok, `C:\Program Files\Docker` yok: **Docker kurulu değil.** Faz 1 başlamadı.

## 7. Ekran görüntüleri (`ekranlar/`)

| Dosya | Ne gösteriyor |
|---|---|
| `yatay-3d.png` | Yatay düzen, 3D binalar, Kadıköy |
| `arama.png` | "esenboga" araması, dikey düzen, mesafeler |
| `arama-buyuk-harf.png` | "ISTANBUL" araması, yatay düzen (soldaki araç çubuğu klavyenin kendisi, uygulamanın değil) |
| `onizleme.png` | Rota önizleme kartı, rota verisi yok uyarısı |
| `veri.png` | Veri ekranı, yatay düzende taşma hatası |
