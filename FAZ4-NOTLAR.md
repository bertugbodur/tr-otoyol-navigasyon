# Faz 4 — Yönlendirme ve ses (16 Aralık 2026)

Kabul kriteri (OTOYOL-UYGULAMA-DEVIR §3): "Simüle sürüşte (GPX) 3 test rotası baştan sona sorunsuz; rotadan sapma testinde yeniden rota < 5 sn." **Geçti** (son APK ile; ayrıntılar aşağıda).

## Simüle sürüş sonuçları (son APK)

Ortam: `Otoyol_Test_API_35` (Android 15, x86_64), salt okunur (`-read-only`), yazılımsal GPU. Konum, Android'in kendi test sağlayıcısından (`gps` ve `fused`) saniyede bir veriliyor. Uygulamanın kendi sürüş benzetimi kapalı (`simulasyon=false`).

| # | Rota | İz | Sürüş | Varış | Sapma / yeniden rota | ANR |
|---|---|---|---|---|---|---|
| 1 | İstanbul Taksim → Kadıköy | 15,7 km, 3x, 307 nokta | 15:54:40 → 16:00:09 | kendiliğinden; hizmet 8 sn sonra durdu | yok | 0 |
| 2 | Adana → Mersin | 67,9 km, 6x, 499 nokta | 16:01:30 → 16:10:28 | kendiliğinden; hizmet 8 sn sonra durdu | 2 (104 ms, 68 ms); hızlandırma yan etkisi, aşağıda | 0 |
| 3 | İzmir Konak → Manisa | 40,0 km, 5x, 379 nokta | 15:31:52 → 15:38:42 | kendiliğinden (düzeltmeden sonra; aşağıda) | yok | 0 |
| 4 | Ankara Kızılay → Esenboğa Havalimanı, **sapma izi** | 29,3 km, 3x, 590 nokta; rotadan 1001 m'ye kadar uzaklaşıyor | 15:42:13 → 15:52:44 | kendiliğinden; hizmet 8 sn sonra durdu | 8 sapma, yeniden rota **116–2275 ms** | 0 |

- Yeniden rota süresi, sapmanın algılandığı andan yeni rota geometrisinin gelişine kadar ölçülüyor (DEBUG log `otoyol-seyir`).
  - Rota 4'teki 8 ölçüm: 150, 116, 335, 199, 132, 2259, 2275, 2230 ms. Hepsi 5 sn altında.
  - 2,2 sn'lik üçü art arda gelen sapmalar. Araç sapmayı sürdürdükçe her yeni rotadan da hemen çıkıyor. Ferrostar iki hesap arasına süre ve mesafe sınırı koyuyor (`minimumTimeBeforeRecalculation`, `minimumMovementBeforeRecalculation`).
- Uçlar kamuya açık yerler. Hedef, uygulamada aramanın ilk sonucu seçilerek belirlendi.

### Rota 2'deki iki sapma: hızlandırmanın yan etkisi

Rota 2 iki kez sürüldü, ikisinde de aynı iki yerde sapma oldu. Sebebi 6x hızlandırma:
- Örnekler yaklaşık 170 m arayla düşüyor.
- Ferrostar bir adımı bitirmek için adım sonuna 30 m'den yakın bir konum ister.
- Bu rotada 3 adım sonunun 30 m çevresine hiç örnek düşmüyor. Hesap: pyvalhalla rota adımları ile GPX noktaları karşılaştırıldı.
- Adım bitmeyince araç bir sonraki yola geçmiş oluyor, uygulama bunu sapma sayıp rotayı yeniden kuruyor.

Rota 1 ve 3'te böyle adım sonu yok; sapma da olmadı. Gerçek sürüşte 1 Hz GPS ile 130 km/sa'te konumlar 36 m arayla gelir, her adım sonuna 18 m'den yakın bir konum düşer. Yani gerçek araçta beklenmiyor. Gerçek cihazda ölçülecek (Faz 6).

## Bu fazda bulunan ve düzeltilen hatalar

1. **Varış tetiklenmiyordu (İzmir → Manisa).** Araç hedefte durdu, ekran "0 m · sağa dönün / Sonra: Hedefinize vardınız" durumunda takılı kaldı (`ekranlar/faz4-varis-takilmasi-once.png`).
   - Sebep: son dönüş adımı çok kısaydı (Valhalla'da 3,0 m). Ferrostar son iki adıma kadar normal koşulu kullanıyor (Ferrostar 0.58 kaynağı, `is_arriving = remaining_steps.len() <= 2`). Normal koşul, adım sonunu **5 m geçmeyi** ister.
   - Hedef, önceki adımın sonundan 3 m sonra. Araç orada durunca önceki adım hiç bitmiyor.
   - Rota 2'de son adım 7 m olduğu için sorun çıkmamıştı. Gerçek araçta da olur.
   - Düzeltme (`Seyir.kt`): rotada 15 m'den az kaldıysa (`VARIS_METRE`, Ferrostar varış koşuluyla aynı eşik) varılmış sayılıyor. Bu düzeltmeyle rota 3 baştan yeniden sürüldü, varış kendiliğinden geldi.
2. **Durunca hız ekranda kalıyordu** (ör. hedefte 83 km/s). Aynı konum gelmeye devam ederse hız artık 3 sn sonra 0 oluyor. Konumda hız bilgisi yoksa hız iki konum arasından hesaplanıyor; benzetim böyle.
3. **"2.5kilometre boyunca devam edin."** Valhalla tr-TR kalıbında boşluk yok (`<KILOMETERS>kilometre`), ondalık ayıracı nokta. Düzeltildi: "2,5 kilometre". Cihazda duyuldu ("2,5 kilometre boyunca devam edin.").

## Ön plan hizmeti ve bildirim (§6.3)

- Ferrostar'ın `FerrostarForegroundService` hizmeti manifestte bildirildi (`foregroundServiceType="location"`). Kütüphane hizmeti kendi manifestinde bildirmiyor.
- Hizmet seyir başlayınca açılıyor. Varıştan 8 sn sonra ya da "Rotayı bitir" ile kapanıyor.
- `dumpsys activity services`: `isForeground=true`, `types=0x00000008` (konum).
- Bildirim (`ekranlar/faz4-bildirim.png`):
  - kanal "Yönlendirme", önem düşük; sessiz, tek sefer uyarı, kaydırılarak kapatılamaz;
  - kategori `navigation`, kilit ekranında görünür;
  - başlık "30,7 km · Sait Bolat Bulvarı", metin "Kalan 60 km · 44 dk · varış 16:46";
  - tek eylem "Rotayı bitir"; uygulamada da rotayı bitirip ana haritaya dönüyor.
- **Arka planda yönlendirme:** rota 3'te seyir sırasında ana ekrana çıkıldı (HOME), 40 sn sonra geri gelindi. Arka planda hizmet ön planda kaldı ve sesli komutlar sürdü ("700 metre sonunda, Anıt çıkışından çıkın." 15:37:10). Geri gelince seyir kaldığı yerden devam etti.
- Android 13+ bildirim izni: konum izni önceden verilmiş olsa bile ayrıca isteniyor (`AnaEtkinlik.kt`).

## Ses

- `TextToSpeech` sesli komutları navigasyon yönlendirmesi olarak çalıyor: `USAGE_ASSISTANCE_NAVIGATION_GUIDANCE`, `CONTENT_TYPE_SPEECH`.
- Ses odağı yalnız konuşurken alınıyor ve bırakılıyor (`AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`). Müzik kısılır, durmaz.
  - Emülatör sessiz (`-no-audio`) açıldığı için kısma kulakla denenmedi. Gerçek cihazda Faz 6'da denenecek.
- Sessiz düğmesi kuyruğu boşaltıyor ve odağı bırakıyor.

## Türkçe komutlar (DOĞRULA)

Kaynak: Valhalla 3.9.2 `locales/tr-TR.json` ile `en-US.json`, GitHub'daki resmi depo (etiket 3.9.2).

- 431 anahtarın hepsi tr-TR'de var. **16 ifade çevrilmemiş (İngilizce)**, ayrıca birkaç etiket: "straight" ve "the bridge / the tunnel / the crosswalk / the stairs".
- Sürüşte duyulabilecek olanlar düzeltiliyor (`TalimatDuzelt`, `Rota.kt`). Ekrandaki, sesli ve SSML metinlerin hepsi düzeltiliyor:
  - `keep/phrases/5`: "Keep sağ to take exit 22 toward Bolu." → "Bolu işaretine doğru 22 çıkışından çıkmak için sağda kalın."
  - `exit_verbal/phrases/12`: "Take the Bolu Batı exit on the sol toward Bolu." → "soldaki Bolu Batı çıkışından Bolu işaretine doğru çıkın."
  - `park_vehicle`, "straight", adsız köprü, tünel, yaya geçidi ve merdiven etiketleri.
- **"İnönü Caddesi caddesine"**: tr-TR kalıpları her yol adının ardına "caddesine / caddesinde / caddesi" ekliyor (100'den çok ifadede). OSM'de Türkçe adlar türünü zaten taşıyor.
  - Ad bir yol türüyle bitiyorsa kalıptaki kelime atılıyor, hâl eki ünlü uyumuyla ekleniyor: "İnönü Caddesi'ne", "Anadolu Otoyolu'nda", "Lale Sokak'a".
  - Türü olmayan adlar (ör. "D-100 caddesine") olduğu gibi kalıyor.
- Cihazda duyulanlar: "Meclis-i Mebusan Caddesi'ne doğru sola dönün", "İbrahim Gökçen Bulvarı'na doğru sola dönün", "Dr. Sadık Ahmet Caddesi'ne doğru sağa dönün", "İzmir Caddesi'ne girmek için sağda kalın", "Anıt çıkışından çıkın", "sağa dönün. Sonra Hedefinize varacaksınız."

## Simüle sürüş yöntemi

`surus-testi/gpx.py`:
- **uret**: pyvalhalla (Faz 1'in rota karoları) ile 4 rotayı GPX 1.1'e çeviriyor. Hız Valhalla manevra hızlarından alınıyor, rota başına hızlandırılıyor (3x–6x). Sapma izi rotanın %35'inde 1 km sola bir ara noktadan geçiyor. GPX üst verisinde ODbL atfı var.
- **betik**: GPX'i cihazda saniyede bir konum veren kabuk betiğine çeviriyor (`cmd location providers set-test-provider-location`, `gps` ve `fused`). Sonda araç 20 sn hedefte bekliyor (park etmiş araç).

Yeniden üretmek için:

```
python surus-testi/gpx.py uret <valhalla_tiles.tar> surus-testi
python surus-testi/gpx.py betik surus-testi/2-otoyol.gpx > 2-otoyol.sh
```

- Test sağlayıcılar eklendikten sonra uygulama yeniden başlatılmalı; yoksa konumu almıyor.
- İzdeki hız gerçek hız × hızlandırma. Ekrandaki hız bu yüzden yüksek (ör. 466 km/s, `ekranlar/faz4-seyir-yol.png`).

## Testler

| Test | Sonuç |
|---|---|
| JVM: `AramaKuralTest` 4, `RotaTest` 5 (yeni: Türkçe düzeltmeleri, km biçimi), `SigdirTest` 3, `SurusTest` 9 (yeni: bildirim metni) | 21/21 |
| Emülatör: 4 GPX sürüşü (yukarıdaki tablo) | 4/4 varış, en uzun yeniden rota 2275 ms |

## Gözlemler

1. **Uygulamanın kendi sürüş benzetimi (Ferrostar `SimulatedLocationProvider`) yolun ortasında takıldı.** Ayarlardaki `simulasyon` Faz 3'ten açık kalmıştı. İlk deneme bu yüzden geçersiz sayıldı, kabul ölçümleri GPX ile yapıldı. Benzetim yalnız geliştirme içindir. Faz 7'de kaldırılabilir ya da yalnız DEBUG'da bırakılabilir.
2. **ANR (İzmir Konak, emülatör):** arama yazarken uygulama 2 kez "yanıt vermiyor" oldu. Sokak yakınlığında, yoğun 3B bina görünümündeydi.
   - Kanıt (ANR izi ve simpleperf): ana iş parçacığı kare çizimini (`drawFrame`) bekliyor, haritanın çizim iş parçacığı %100 CPU'da. O sürenin %94'ü çekirdekte, emülatörün grafik borusunda (EGL "emulation", yazılımsal GPU).
   - Uygulama kodu (arama, veritabanı) yığında yok. Harita uzaklaştırılınca sorun kalmadı.
   - Emülatöre özgü olduğu düşünülüyor; **gerçek cihazda Faz 6'da denetlenmeli**. Tekrarlarsa 3B binalar yakın yakınlıkta sınırlanabilir; bu tasarım kararı olduğu için önce sorulur.
3. Emülatörde "İnonü / İnönü" gibi yazım farkları OSM verisinden geliyor, uygulamadan değil.

## Bertuğ'a sorular

1. **Hız birimi "km/s"**: tasarım rehberinde böyle. Türkçede "km/s" çoğunlukla "kilometre/saniye" diye okunur, "km/sa" ya da "km/h" daha açık. Değiştirelim mi? Değişiklik yapılmadı.
2. Önceki fazlardan yanıt bekleyen sorular sürüyor (FAZ3-NOTLAR).

Ekranlar: `ekranlar/faz4-*.png`.
