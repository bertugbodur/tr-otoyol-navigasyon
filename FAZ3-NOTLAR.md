# Faz 3 — Rota (16 Aralık 2026)

Kabul kriteri (OTOYOL-UYGULAMA-DEVIR §3): "Belirlenen 10 test rotası emülatörde hesaplanıyor; süreler kaydediliyor." **Geçti.**

## 10 test rotası (emülatör, tam Türkiye verisi)

Ortam: yeni test emülatörü `Otoyol_Test_API_35` (Android 15, x86_64, 12 GB veri bölümü), `valhalla_tiles.tar` 1,1 GB, valhalla-mobile 0.6.6 (Valhalla 3.9.2). Test: `RotaCihazTest` (androidTest). Uçlar şehir merkezleri ve kamuya açık yerler.

| # | Rota | Mesafe | Süre | Hesap | Alternatif | Ücretli | Otoyol |
|---|---|---|---|---|---|---|---|
| 1 | Ankara Kızılay → Esenboğa Havalimanı | 31,2 km | 26 dk | 178 ms | 2 | hayır | hayır |
| 2 | İstanbul Taksim → Kadıköy İskelesi | 16,2 km | 16 dk | 362 ms | 2 | evet | evet |
| 3 | İstanbul Taksim → Ankara Kızılay | 447,1 km | 222 dk | 420 ms | 0 | evet | evet |
| 4 | İzmir Konak → Manisa merkez | 39,8 km | 31 dk | 187 ms | 0 | hayır | hayır |
| 5 | Bursa Heykel → İzmir Konak | 353,0 km | 170 dk | 455 ms | 1 | evet | evet |
| 6 | Antalya Kalekapısı → Alanya merkez | 135,7 km | 87 dk | 548 ms | 1 | hayır | hayır |
| 7 | Adana merkez → Mersin merkez | 66,1 km | 47 dk | 535 ms | 2 | hayır | hayır |
| 8 | Trabzon Meydan → Rize merkez | 79,2 km | 55 dk | 200 ms | 0 | hayır | hayır |
| 9 | Gaziantep merkez → Şanlıurfa merkez | 155,1 km | 83 dk | 692 ms | 2 | evet | evet |
| 10 | Kayseri merkez → Nevşehir merkez | 81,7 km | 60 dk | 564 ms | 2 | hayır | hayır |

- 10/10 hesaplandı. Hesap süresi 178–692 ms (alternatifler dahil).
- **İlk hesap 3,4–5,0 s**: motor ilk istekte açılıyor (tar okunuyor). Sonraki hesaplar yukarıdaki gibi. Uygulama açılırken motor arka planda ısıtılabilir; Faz 6'ya not.
- Sonuçlar PC'deki pyvalhalla 3.9.1 hesabıyla aynı (mesafe ve süre birebir).
- Her rotada talimatlar Türkçe (testte denetleniyor).
- Süreler Valhalla'nın hız varsayımları; trafik yok (v0.1 kapsamı dışı).

## Kaçınma seçenekleri (DOĞRULA)

Kaynak: Valhalla 3.9.2 belgesi, `docs/api/route/api-reference.md`.

| Seçenek | Belgedeki anlamı | Karar |
|---|---|---|
| `use_highways`, `use_tolls` (0–1) | Yumuşak tercih. 0 kaçınmaya çalışır, "garanti değil" | **Kullanılıyor** (0) |
| `exclude_highways`, `exclude_tolls` | Kesin yasak. Belge: "büyük olasılıkla yol bulunamaz" | Kullanılmıyor |

Kaçınılamayan kısım kalırsa uygulama bunu söylüyor. Bilgi, Valhalla'nın OSRM yanıtındaki yol sınıflarından (`intersections[].classes`: `toll`, `motorway`) okunuyor.

Cihazda doğrulanan:

| Durum | Sonuç |
|---|---|
| Bursa → İzmir, ücretliden kaçın | 337,0 km, ücretli yok ✔ (normalde 353 km, ücretli) |
| Bursa → İzmir, otoyoldan kaçın | 463,1 km, otoyol yok ✔ |
| İstanbul (Avrupa yakası) → Ankara, ücretliden kaçın | 459,4 km, **ücretli kalıyor**. Boğaz'ı karayoluyla geçmenin her yolu ücretli. Kartta "Bu rotada kaçınılamayan ücretli yol var." yazıyor ✔ |

Tercihler kalıcı (SharedPreferences). Seyirde rotadan çıkınca yeniden rota da aynı tercihlerle hesaplanır.

## Alternatif rota

- Valhalla `alternates: 2`. Belgeye göre yalnız 2 noktalı rotalarda var; çok noktalıda 0 gönderiliyor.
- Önizleme kartında her rota bir satır: süre, mesafe, varış, Ücretli / Otoyol etiketi. Dokununca seçilir.
- Haritada seçilmeyen rotalar gri çiziliyor; gri çizgiye dokunmak da o rotayı seçiyor (emülatörde denendi).
- Not: Ücretliden kaçınma açıkken ilk sıradaki rota alternatiflerden birkaç dakika yavaş olabiliyor (İstanbul → Ankara: 5 sa 34 dk / 5 sa 28 dk). Valhalla sıralamayı süreye değil, tercih cezası dahil "maliyete" göre yapıyor.

## Düzeltilen hatalar

1. **Önizlemede harita rotayı kartın altında bırakıyordu** (Faz 1, madde 2). Sabit 140 dp yerine kartın gerçek yüksekliği ölçülüyor. Kart çok uzunsa en az 80 dp harita kalacak şekilde dolgu küçültülüyor; yoksa MapLibre geçersiz kamera üretip haritayı boş bırakıyordu. Birim testi: `SigdirTest`.
2. **Yatayda önizleme kartı ekrandan taşıyor, Başlat görünmüyordu.** Kartın üst kısmı kayıyor; Başlat / Vazgeç her zaman görünür.
3. Dikey önizlemede 3D ve ◎ düğmeleri kartın üstüne biniyordu; önizlemede gizleniyorlar.
4. Rota satırında varış saati kesiliyordu; satır iki satıra ayrıldı.

## Testler

| Test | Sonuç |
|---|---|
| JVM: `AramaKuralTest` 4, `RotaTest` 4 (istek gövdesi, kaçınma, çok noktalı, yol sınıfları), `SigdirTest` 3 | 11/11 |
| Emülatör: `AramaCihazTest` 6, `RotaCihazTest` 3 (10 rota, ücretliden kaçınma, otoyoldan kaçınma) | 9/9, atlanan 0 |

Not: `am instrument` atlanan testleri de "OK" sayıyor. Rapordaki sayılar atlanan test olmadığı denetlenerek yazıldı (ilk denemede klasör izni yüzünden atlanmışlardı; düzeltilip yeniden koşuldu).

## Ortam notları

- Eski emülatörde (`Small_Phone_API_35`) yer yoktu ve üzerinde başka uygulamalar var; ona dokunulmadı. Ayrı bir test emülatörü (`Otoyol_Test_API_35`, 12 GB) oluşturuldu. İstenirse silinebilir: `%USERPROFILE%\.android\avd\Otoyol_Test_API_35*`.
- Yalnız test için eklenen bağımlılık: `org.json:json:20250517` (Public Domain). JVM testlerinde Android'in org.json'u yalnız taslak olduğu için.
- Emülatörde ilk harita çizimi ~15 s sürüyor (yazılımsal GPU, swiftshader). Gerçek cihazda Faz 6'da ölçülecek.

## Bertuğ'a sorular

1. **Rota rengi otoyol rengiyle aynı** (#2f6fed). Haritada rota, otoyol çizgilerinden ayırt edilemiyor (`ekranlar/faz3-ucretliden-kacin.png`). Seçenekler:
   - rota için ayrı bir renk;
   - önizleme ve seyirde otoyol katmanını soluklaştırmak.
   Tasarım kararı senin (§11).
2. **Dikey küçük ekranda** (360×640 dp) üç alternatifli kart haritanın çoğunu kaplıyor. Araç ekranında (yatay) sorun yok. Telefon dikey kullanımı hedefse kart düzeni tasarımda ele alınmalı.
3. Önceki açık sorular sürüyor: 3B binalar varsayılanı, minSdk, klasör adı, dağıtım kanalı.

Ekranlar: `ekranlar/faz3-*.png`.
