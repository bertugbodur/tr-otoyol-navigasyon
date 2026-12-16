# Faz 2 — Harita ve arama (16 Aralık 2026)

Kabul kriteri (OTOYOL-UYGULAMA-DEVIR §3): "Emülatörde arama testleri geçiyor (İSTANBUL / ISTANBUL / istanbul aynı sonucu verir)." **Geçti.**

## Arama

### Katlama kuralı (OTOYOL-DEVIR §5.1)

- §5.1'in istediği sıra korunuyor: önce `tr-TR` küçük harf (İ → i, I → ı), sonra ı → i.
- Uygulama ayrıca ş/ç/ğ/ö/ü ve â/î/û/é'yi de katlar. Bu, kütüphanedeki `aksanKatla: true` seçeneğinin karşılığı. Gerekçe: araç ekranlarının çoğunda Türkçe klavye yok; "sile" yazan "Şile"yi bulmalı.
- Kural `AramaKural.kt` dosyasına taşındı. Android'e bağımlı değil, JVM'de test ediliyor.
- Dizini üreten pipeline (`pipeline/src/arama-kural.ts`) ile uygulama **aynı örnek dosyasını** sınıyor: `pipeline/test/arama-normallestir.json`, 17 örnek. Biri değişip öbürü değişmezse iki taraftan biri kırılır.

### Testler

| Test | Yer | Sonuç |
|---|---|---|
| `pipeline/test/arama-kural.test.ts` (ortak örnekler dahil) | Node / vitest | 4/4 geçti |
| `AramaKuralTest` (ortak örnekler, İSTANBUL yazımları, sorgu ifadesi, mesafe) | JVM birim testi | 4/4 geçti |
| `AramaCihazTest`: gerçek `arama.sqlite` (605.026 kayıt) ile | Emülatör, Android 15 x86_64 | **6/6 geçti** |

`AramaCihazTest` içeriği:
1. "istanbul", "İSTANBUL", "ISTANBUL", "Istanbul", "İstanbul", "ıstanbul": ilk 5 sonuç birebir aynı; ilk sonuç İstanbul (şehir).
2. "IĞDIR" ile "igdir" aynı sonucu veriyor; Iğdır bulunuyor.
3. "sile" ile "Şile" aynı; "esenboga" havalimanını buluyor.
4. "bagdat cad" Bağdat Caddesi'ni buluyor (çok sözcüklü önek arama).
5. Anlamsız sorgu boş dönüyor.
6. Hız: 8 sorgunun ortalaması **86 ms** (emülatör; sınır 300 ms).

Ayrıca arayüzde elle "ISTANBUL" yazıldı: ilk sonuç İstanbul (şehir). Ekran: `ekranlar/faz2-arama-ISTANBUL.png`.

Emülatör testini çalıştırmak (veri dosyaları cihazda olmalı; yoksa testler atlanır):

```
./gradlew :app:connectedDebugAndroidTest
```

## Harita

| Madde | Durum |
|---|---|
| Harita stili | Değişmedi. Kütüphanenin stili (`packages/map/assets`) kullanılıyor; tasarım referansı gelene kadar yeni görsel karar yok (§11) |
| Otoyol vurgusu | Stilde zaten var: beyaz kenar üstünde mavi (#2f6fed) otoyol çizgisi, mavi otoyol numaraları. Değişiklik yok |
| 3B binalar, ayarla kapatılabilir | **Yeni.** Veri ekranında "Ayarlar → 3B binalar" seçeneği. Kalıcı (SharedPreferences); uygulama kapatılıp açıldığında da geçerli olduğu emülatörde denendi. Yanında §4'ün istediği açıklama var: yükseklikler çoğunlukla tahmin. Kamera eğimi (3D/2D düğmesi) ayrı kaldı |
| OSM atfı her zaman görünür (§7) | **Yeni.** Harita ekranının sol altında "© OpenStreetMap katkıcıları" yazısı. Arama, önizleme ve seyirde görünür. MapLibre'nin ⓘ düğmesi kaldırıldı |

## Düzeltilen arayüz hataları

1. Dikeyde arama sonuçları açıkken 3D ve ◎ düğmeleri listenin üstüne biniyordu. Liste açıkken gizleniyorlar.
2. Seyirde 3D düğmesi alt çubuğa biniyordu. Dikeyde alt çubuk tam genişlikte, düğme üstünde.
3. Veri ekranı yatayda taşıyordu (düğmeler görünmüyordu). Artık kayıyor; yatay ve dikeyde denendi.
4. Veri ekranında "Klasörden içe aktar" dar ekranda sözcük ortasından bölünüyordu. Düğmeler alt alta.

Ekranlar: `ekranlar/faz2-*.png`.

## Eklenen bağımlılıklar

Yalnız test için (APK'ya girmez): `androidx.test.ext:junit` 1.3.0 ve `androidx.test:runner` 1.7.0, ikisi de Apache-2.0. Sürümler Google Maven'daki son kararlı sürümler (16 Aralık 2026).

## Notlar

- Kütüphanenin tam test takımı (`npm run ci`): ilk çalıştırmada `tile.test.ts` içindeki bir test başarısız oldu. Tek başına ve tekrar çalıştırmada 162/162 geçti; o sırada emülatör çalışıyordu. Sebep kesinleşmedi; yük altında zaman aşımı olabilir. Faz 6'da (dayanıklılık) bakılacak. Tip denetimi ve lisans denetimi (232 paket) geçti.
- Test sırasında yanlış bir dokunuş emülatördeki başka bir uygulamayı açtı ve o uygulama yanıt vermedi. Yalnızca o açılışı geri almak için durduruldu; başka bir şeyine dokunulmadı.

## Açık sorular (Bertuğ)

- 3B binalar varsayılanı: devir dosyası "kapalı" öneriyor (§10), şu an **açık**. Tek satırla değişir.
- Daha önceki açık sorular sürüyor: minSdk 29 / 26, klasör adı `apps/navigasyon` / `apps/android`, dağıtım kanalı, 3848 km ölçütü, kütüphane Faz 6 onayı.

## Sonraki fazlara kalanlar

Faz 1 raporundaki şu maddeler Faz 3–4'te: rota önizlemesinde sığdırma, "Sonra:" satırı, kalan süre/mesafenin güncellenmemesi, ses kanalı.
