# Faz 1 — Veri paketleri (16 Aralık 2026)

Docker Desktop hâlâ kurulu değil (WSL yok). Rota karoları Docker olmadan, Valhalla projesinin resmi Windows paketi `pyvalhalla` ile üretildi. Sonuçlar en altta.
Kaynaklar 16 Aralık 2026'da okundu.

## Valhalla sürüm uyumu ve Türkçe

| Madde | Sonuç | Kaynak |
|---|---|---|
| Uygulamadaki sarmalayıcı | `io.github.rallista:valhalla-mobile` 0.6.6, MIT. 0.6.5 notu: "Valhalla 3.9.2". 0.6.6 yalnız CI düzeltmesi | github.com/Rallista/valhalla-mobile/releases |
| Karo üretimi için Docker imajı | `ghcr.io/valhalla/valhalla:3.9.2` mevcut (amd64 ve arm64). Docker kurulamadığı için kullanılmadı | ghcr.io etiket listesi |
| Karo üretimi için Windows aracı | PyPI `pyvalhalla`: 3.9.2 için Windows paketi yok; 3.9.1 ve 3.9.3 var. **3.9.1 kullanıldı.** Karolar cihazdaki 3.9.2 motorunda açıldı ve rota hesapladı (aşağıda) | pypi.org/project/pyvalhalla, emülatör logu |
| `tr-TR` dil dosyası | `locales/tr-TR.json` var (3.5.1'den beri, 2353 satır). Örnekler: "Devam edin.", "<RELATIVE_DIRECTION> yönelin." Kalitesi Faz 4'te manevra türü manevra türü sınanacak | github.com/valhalla/valhalla/tree/master/locales |

## Teslim seçeneklerinin sınırları (§5)

Ölçülen boyutlar: otoyol 13,5 MB + altlık 279,3 MB + arama 93,9 MB + rota 1.104,8 MB = **1.491,5 MB** (aşağıdaki tablo).

| Seçenek | Sınırlar | Ücret / kart | Değerlendirme |
|---|---|---|---|
| APK içine gömme | Eski APK sınırı 100 MB; AAB'de temel modül 500 MB (sıkıştırılmış) | Ücretsiz | Veri tek başına sınıra yakın. Rota karolarıyla aşar; güncelleme için her seferinde uygulama güncellemesi gerekir. **Önerilmez** |
| Play Asset Delivery | Paket başına 1,5 GB; install-time toplam 4 GB; fast-follow + on-demand toplam 30 GB; uygulama toplamı 34 GB | Ücretsiz ("free to use"). Play Core SDK hizmet şartlarına bağlı; kütüphane açık kaynak değil | Yalnız Play dağıtımında çalışır. Yan yüklenen APK'da yok. Bölgesel paketlere uygun |
| GitHub Releases | Dosya başına < 2 GiB; toplam boyut ve bant sınırı yok | Ücretsiz, kart yok | Uygulama içi indirme ve elle içe aktarma için uygun. Tarayıcı CORS sorunu uygulamayı etkilemez |
| GitHub Pages | Site ≤ 1 GB; aylık 100 GB yumuşak bant sınırı | Ücretsiz, kart yok | Birden fazla tarihli sürümü tutmaya yetmez. Kütüphanenin küçük PMTiles'ı için kalsın |
| Cloudflare R2 | 10 GB depolama, çıkış trafiği ücretsiz | **Kart zorunlu.** Hesaba R2 eklerken kart formu atlanamıyor; sabit harcama sınırı yok. Kaynak resmi doküman değil, Cloudflare Community | §5 kuralı gereği **elendi** |
| Kullanıcı kendisi üretir | — | Ücretsiz | Docker betiği dokümante edilir. Ek seçenek olarak sunulur |

**Ön öneri:** ölçümden sonra kesinleşecek, karar Bertuğ'un.
- Birincil kaynak GitHub Releases olsun (tarihli dosyalar, `latest.json`). Uygulama içinde indirme ekranı eklenir; klasörden içe aktarma kalır.
- Play'de yayın kararı verilirse aynı paketler Play Asset Delivery'nin fast-follow/on-demand paketleri olarak da eklenebilir.

## Sonuçlar

### Rota karoları (Valhalla 3.9.1, Windows, Docker'sız)

| Adım | Süre | Çıktı |
|---|---|---|
| `valhalla_build_admins` | 15 sn | `admins.sqlite` 12,9 MB. Uyarılar yalnız kesilmiş komşu ülke sınırları için (Gürcistan, Suriye vb.), beklenen durum |
| `valhalla_build_tiles` (6 iş parçacığı) | 5 dk 20 sn | `tiles/` 1,1 GB, 1.816 karo |
| `valhalla_build_extract.py` | 15 sn | **`valhalla_tiles.tar` 1.158.502.400 bayt (1.104,8 MB)** |

Girdi: `pipeline/work/turkey-261214.osm.pbf` (626,5 MB). Çalışma klasörü: `pipeline/work/valhalla/` (git dışı).

Tekrar üretmek için (PowerShell değil, Git Bash; `$V` = pyvalhalla kurulu venv):

```
pip install pyvalhalla==3.9.1
python $V/Lib/site-packages/valhalla/valhalla_build_config.py --mjolnir-tile-dir <klasör>/tiles --mjolnir-tile-extract <klasör>/valhalla_tiles.tar --mjolnir-admin <klasör>/admins.sqlite --mjolnir-concurrency 6 > valhalla.json
PATH="$V/Lib/site-packages/pyvalhalla.libs:$PATH" $V/Lib/site-packages/valhalla/bin/valhalla_build_admins.exe -c valhalla.json turkey.osm.pbf
PATH=... valhalla_build_tiles.exe -c valhalla.json turkey.osm.pbf
python $V/Lib/site-packages/valhalla/valhalla_build_extract.py -c valhalla.json -O
```

Not: `python -m valhalla <araç>` Windows'ta çalışmıyor ("Can't find executable"); exe'ler doğrudan, `pyvalhalla.libs` PATH'e eklenerek çağrıldı.

### Rota denemesi: Ankara Kızılay → Esenboğa Havalimanı

| Ortam | Sonuç |
|---|---|
| PC (pyvalhalla 3.9.1, tam tar) | 31,2 km, 26 dk, hesap 351 ms. Talimatlar Türkçe ("…caddesinde batı yönüne doğru sürün.") |
| Emülatör (valhalla-mobile 3.9.2, x86_64) | 29 km, 25 dk. Hedef arama ile seçildi. Karo **sürüm uyumu doğrulandı**: 3.9.1 karoları 3.9.2 motorunda açıldı |
| Emülatör, sürüş benzetimi | Manevra kartı, 3D takip, mesafe azalıyor (2,0 → 1,4 km). TTS ses çaldı |

Emülatör testinde tam tar yerine aynı karolardan Ankara bölgesi kesiti kullanıldı (`-b 32.4,39.7,33.3,40.3`, 25 karo, 60,7 MB). Sebep: emülatörün /data bölümünde 506 MB boş yer vardı. Tam tar'ın cihazda denenmesi için daha büyük disk bölümlü bir AVD ya da gerçek cihaz gerekiyor. **Açık madde.**

Ekranlar: `ekranlar/faz1-rota-onizleme.png`, `ekranlar/faz1-seyir.png`.

### Boyut tablosu ve teslim önerisi

| Dosya | Boyut |
|---|---|
| otoyol-*.pmtiles | 13,5 MB |
| altlik-*.pmtiles | 279,3 MB |
| arama-*.sqlite | 93,9 MB |
| valhalla_tiles.tar | 1.104,8 MB |
| **Toplam** | **1.491,5 MB** |

- Her dosya GitHub Releases'ın 2 GiB dosya sınırının altında. Rota tar'ı tek bir Play Asset Delivery paketine (1,5 GB) de sığıyor.
- APK içine gömme bu boyutta mümkün değil.
- **Öneri (karar Bertuğ'un):** GitHub Releases birincil kaynak; uygulama içi indirme ekranı ve klasörden içe aktarma. Play seçilirse aynı dosyalar fast-follow/on-demand paket olarak eklenebilir.

### Yapılamayanlar

- Kütüphanenin Docker yolu (`pipeline/Dockerfile`, tippecanoe) Docker olmadığı için çalıştırılmadı; Node çıktısıyla karşılaştırma yapılmadı.
- Altlık ve arama dizini 15 Aralık'ta aynı PBF'ten üretilmişti; yeniden üretilmedi.

### Testte görülen, sonraki fazlara bırakılan hatalar

1. Arama sonuç listesinin üstüne 3D ve ◎ düğmeleri biniyor (Faz 2).
2. Rota önizlemesinde harita rotayı kartın altında bırakıyor; sığdırma dolgusu yanlış (Faz 3).
3. Seyirde "Sonra:" satırı şu anki manevrayı tekrar ediyor, bir sonrakini göstermiyor (Faz 4).
4. Alt çubuktaki kalan süre/mesafe güncellenmiyor (25 dk / 29 km sabit kalıyor) (Faz 4).
5. Ses `USAGE_MEDIA` ile çalıyor; §6 navigasyon kanalı (`USAGE_ASSISTANCE_NAVIGATION_GUIDANCE`) ve ses odağı istiyor (Faz 4).
6. Seyirde 3D düğmesi alt çubuğa biniyor (Faz 5).
