# Faz 8: Yayın hazırlığı

Tarih: 17 Aralık 2026. **Yayın yapılmadı**; push, Play yüklemesi ve GitHub Release Bertuğ'un onayını bekliyor.
Kabul kriteri (devir §3): dosyalar hazır. Aşağıdaki dosyalar `dist/release/navigasyon/` altında (git dışı).

## Derleme

```
cd apps/navigasyon
./gradlew assembleRelease bundleRelease
```

| Dosya | Boyut | İmza |
|---|---|---|
| `otoyol-navigasyon-0.1.0.aab` | 63 MB | yükleme anahtarı |
| `otoyol-navigasyon-0.1.0-arm64-v8a.apk` | 60 MB | v2, yükleme anahtarı |
| `otoyol-navigasyon-0.1.0-armeabi-v7a.apk` | 54 MB | v2, yükleme anahtarı |
| `otoyol-navigasyon-0.1.0-x86_64.apk` | 61 MB | v2, yükleme anahtarı |

- `apksigner verify` üç APK için geçti; sertifika SHA-256 `42:B1:F4:8F:…:89:DE` (tamamı `magaza/play-beyanlari.md`).
- **NDK düzeltmesi:** AGP 8.13 NDK 27.0'ı arıyordu, kurulu olan 27.1. Bu yüzden yerel kütüphanelerin sembolleri
  silinmiyordu (APK 187 MB). `ndkVersion` sabitlendi: 187 → 60 MB.
- **İmza:** yükleme anahtarı `%USERPROFILE%\.otoyol-imza\` içinde, repoda değil. Anahtar dosyası yoksa sürüm
  derlemesi hata ayıklama anahtarıyla imzalanır, yani başkaları da derleyebilir. **Anahtarı yedekleyin**; kaybolursa
  Play App Signing ile yükleme anahtarı sıfırlanabilir.
- Sürüm APK'si emülatörde açıldı (veri içe aktarma ekranı, çökme yok). Uçtan uca sürüş testleri hata ayıklama
  derlemesiyle yapıldı; ikisinin tek farkı imza ve `BuildConfig.DEBUG` günlükleri.

## Gizlilik sertleştirmesi

MapLibre ve Ferrostar manifeste `INTERNET` ve `ACCESS_WIFI_STATE` ekliyordu. İkisi de `tools:node="remove"` ile
kaldırıldı. Uygulama artık teknik olarak ağa çıkamaz (devir §0: konum cihazdan çıkmaz). Harita, arama, rota ve ses
izin olmadan test edildi (FAZ6-NOTLAR).

## Mağaza dosyaları (`magaza/`)

- `aciklama-tr.md`: ad (19), kısa açıklama (80/80), tam açıklama (1503/4000), kategori, ekran görüntüsü listesi.
- `GIZLILIK.md`: gizlilik politikası. Play, veri toplamayan uygulamalar için de herkese açık bir URL istiyor.
  GitHub Pages'e konması push onayına bağlı.
- `play-beyanlari.md`: veri güvenliği yanıtları, ön plan hizmeti beyanı, izinler, boyut, içerik derecelendirmesi.
  DOĞRULA maddeleri resmi Play yardım sayfalarından yapıldı (bağlantılar dosyada).

## Yayından önce Bertuğ'un yapması gerekenler

1. Yayın onayı; Play geliştirici hesabı (tek seferlik kayıt ücreti var, "sıfır maliyet" kuralıyla çakışıyor:
   **karar Bertuğ'un**). Ücretsiz yol: APK'ler GitHub Releases'ta yan yükleme için.
2. Harita paketlerinin teslim yöntemi (Faz 1 önerisi: GitHub Releases).
3. Uygulama simgesi 512×512 ve öne çıkan grafik 1024×500 (tasarım, §14).
4. Ön plan hizmeti beyanı için kısa ekran kaydı.

## Faz 7 (Android Auto)

Yapılmadı. Devir §3'e göre isteğe bağlı ve "ancak Bertuğ onaylarsa" yapılıyor.
