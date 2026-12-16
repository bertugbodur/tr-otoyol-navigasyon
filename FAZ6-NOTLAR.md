# Faz 6: Test ve dayanıklılık

Tarih: 17 Aralık 2026. Emülatör: `Otoyol_Test_API_35` (Android 15, x86_64, 1280×720, salt okunur başlatıldı).
Kabul kriteri (devir §3): test raporu ve bilinen hatalar listesi. İkisi de aşağıda.

## Birim testleri (JVM)

`./gradlew testDebugUnitTest`: **28/28 geçti.**

| Sınıf | Test | Kapsam |
|---|---|---|
| AramaKuralTest | 4 | Türkçe büyük/küçük harf, ı/i katlama |
| BicimTest (yeni) | 5 | toplam mesafe, süre, gece yarısını geçen varış saati, km/sa, GPS durumu eşikleri |
| RotaTest | 5 | Valhalla tr-TR düzeltmeleri, km biçimi |
| SigdirTest | 3 | harita sığdırma |
| SurusTest | 11 | arama kilidi, hareket kilidi, hız hesabı (yeni), kavşak listesi, Sıradaki, bildirim metni |

Test edilebilsin diye iki saf işlev ayrıldı: `HizHesabi.hiz` (Android `Location`'dan bağımsız) ve `gpsSeviye`.

## Simüle sürüş testleri

Faz 4'ün GPX izleri (`surus-testi/`) yeniden oynatıldı. Uygulamada INTERNET izni kaldırıldıktan sonra da
İzmir → Manisa sürüşü yapıldı (arama, rota, ses, yönlendirme çalıştı; çökme, SecurityException yok).

| Test | Yöntem | Sonuç |
|---|---|---|
| GPS kaybı | Adana → Mersin, yolda 45 sn konum kesildi (`2-otoyol` izine `sleep 45`) | ✅ 10 sn sonra "GPS zayıf", 30 sn sonra "GPS yok"; hız "—". Konum dönünce yönlendirme kaldığı yerden sürdü, yanlış yeniden rota yok (`ekranlar/faz6-gps-kaybi.png`, `faz6-gps-donusu.png`, `faz6-gps-yok-hiz.png`) |
| Arka planda yönlendirme | Sürüşte ANA EKRAN tuşu, 60 sn bekleme | ✅ Ön plan hizmeti çalışıyor (`types=0x8` konum), bildirim ilerledi (49 → 35 km), dönüşte ekran güncel (`faz6-arka-plan-bildirim.png`) |
| Düşük pil | `dumpsys battery set level 4`, şarj kesik, pil tasarrufu açık; ön planda ve arka planda | ✅ Konum, ses ve yeniden rota (321 ms) sürdü; varışta hizmet kapandı (`faz6-pil-tasarrufu.png`) |
| Varışta hizmet | Varıştan sonra `dumpsys activity services` | ✅ 8 sn sonra ön plan hizmeti yok |
| 1024×600 | `wm size 1024x600`: ana harita, önizleme, sürüş | ✅ düzeltmeden sonra (aşağıda) |
| İnternetsiz | INTERNET izni kaldırılmış derleme, İzmir → Manisa | ✅ |

### Bellek (risk #5)

Yönlendirme sırasında `dumpsys meminfo`: toplam PSS 225 MB (yerel yığın 114 MB: harita + Valhalla, Java 28 MB).
CPU %103 göründü, ama emülatör haritayı yazılımla (swiftshader) çiziyor; telefonu temsil etmez.
**Pil tüketimi emülatörde ölçülemez**; gerçek cihazda (multimedya ünitesi) ölçülmeli.

## Bu fazda düzeltilenler

1. **Konum sıçramasında saçma hız.** Faz 5'te bir an 11843 km/sa görülmüştü. 250 km/sa üstü hesaplanan hız artık
   "bilinmiyor" sayılır. Test: `hizHesabiDurusVeSicrama`.
2. **Bilinmeyen hız "0" görünüyordu.** GPS yokken ya da hız bilinmiyorken gösterge "—". Durmuş araçta 0 doğru kalır.
3. **1024×600'de kesilen kutu adları** (Faz 5 sorusu). Başlık sığmazsa kısa ad yazılır ("Sesli rehber" → "Ses",
   "Rotayı bitir" → "Bitir", "Harita paketi" → "Paket"; alt satır "Yüklü"). Yazı boyu küçültülmedi, düzen değişmedi.
   1280×720'de görünüm aynı.
4. **1024×600'de "Kavşakları gör" kartın dışına itiliyordu** (önizleme). Bilgi notu artık kalan yere sığan kadar tam
   satır gösteriyor; sığmazsa gizleniyor. Düğmeler hep görünür (`faz6-1024x600-onizleme.png`).

## Bilinen hatalar ve sınırlar

| # | Konu | Durum |
|---|---|---|
| 1 | İzmir'de sokak yakınlığında ANR (emülatör). Bu fazda bir kez daha görüldü, bu kez ana iş parçacığı metin kutusuna adb ile yazı girerken | Faz 4'teki iz emülatörün GPU borusunu gösteriyordu. Gerçek cihazda denenmedi; **açık** |
| 2 | 6× hızlandırılmış izde döner kavşakta gereksiz yeniden rota | Test düzeneğinden (örnekler 170 m arayla). Gerçek hızda beklenmez |
| 3 | Hızlandırılmış izlerde hız "—" görünüyor (250 km/sa üstü) | Test düzeneğinden |
| 4 | Aramada aynı adlı yakın sonuçlar birleşmiyor (5 ayrı "Kadıköy İskele") | Arama indeksinde; v0.1 sonrası |
| 5 | "Kadıköy · İlçe / kasaba · Üsküdar" bağlam adı yanlış ilçe | Arama indeksi bağlamı (en yakın ilçe merkezi); v0.1 sonrası |
| 6 | Pil tüketimi ve gerçek GPS kaybı (tünel) ölçülmedi | Gerçek cihaz gerekiyor |
| 7 | Bir test sırasında yarıda kesilen iz yüzünden bir kez "Hareket halinde" kaldı; yeniden başlatınca düzeldi, tekrar edilemedi | İzleniyor |
