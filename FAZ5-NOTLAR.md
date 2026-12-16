# Faz 5 — Sürüş modu (16 Aralık 2026)

Kabul kriteri (OTOYOL-UYGULAMA-DEVIR §3): "§6 kontrol listesi madde madde geçiyor." **Geçti.** İki eksik bulundu ve kapatıldı. Tasarım kararı gerektiren bir konu sorulara yazıldı (aşağıda).

Ortam: `Otoyol_Test_API_35`, 1280×720 yatay, 160 dpi (1 px = 1 dp), salt okunur. Ayrıca 1024×600 denendi.

## §6 kontrol listesi

| Madde | Durum | Kanıt |
|---|---|---|
| **6.1** Hareket halinde klavyeyle arama kilitli, "Durunca yazabilirsin" uyarısı | **Eksikti, düzeltildi.** Önceden yalnız yönlendirmede kilitliydi; ana haritada hareket hâlinde "Hareket halinde · arama açık" yazıyordu | Emülatör: `faz5-hareket-kilidi.png`, `faz5-durunca-acik.png`; JVM: `SurusTest.hareketKilidi` |
| 6.1 Hareket halinde uzun listeler kilitli | **Eksikti, düzeltildi.** Kavşak listesi hareket başlayınca kapanıyor, dokununca "liste durunca açılır" | `faz5-kavsak-kilidi.png` |
| 6.1 Eşik (DOĞRULA) | 5 km/sa; açılma 5 sn durunca (aşağıda) | AOSP Car UX Restrictions |
| 6.1 Sürüş ekranında yalnız harita ve sürüş içeriği; animasyon, reklam, gereksiz bildirim yok | Geçti. Kodda süs animasyonu yok; yalnız kamera geçişleri (0,3–0,9 sn) var. Reklam ve izleme yok | Kod taraması (`animate*`) |
| 6.1 Büyük dokunma hedefleri (DOĞRULA) | Geçti. Bütün ekranlarda en küçük hedef **48 dp** | uiautomator ölçümü (aşağıda) |
| 6.1 Kritik bilgi tek bakışta, yüksek kontrast | Geçti. Bütün yazı/zemin çiftleri ≥ 4,5:1 | Kontrast tablosu (aşağıda) |
| 6.1 İlk kullanımda uyarı, her yolculukta tekrarlanmaz | **Eksikti, eklendi.** "Güvenli sürüş · Yol işaretleri ve trafik kuralları her zaman önceliklidir." + "Anladım". Bir kez gösteriliyor; yeniden açılışta çıkmıyor | `faz5-ilk-uyari.png`; ayar `uyariGoruldu` |
| 6.2 Kısa Türkçe komut, tek dokunuşla sessiz | Geçti. Sol karttaki "Sesli rehber" kutusu tek dokunuşla sessiz yapıyor | Faz 4 |
| 6.2 Navigasyon ses kanalı, müziği kısma | Geçti (Faz 4). Kısma kulakla gerçek cihazda denenecek (emülatör sessiz) | Faz 4 |
| 6.3 Konum izni yalnız kullanılırken; arka plan konumu yok; ön plan hizmeti yalnız yönlendirmede | Geçti | Faz 4; manifestte `ACCESS_BACKGROUND_LOCATION` yok |
| Gece teması | Geçti. Otomatik (gün doğumu/batımı, cihazda) / Açık / Koyu. Sürüş iki temada | `faz5-surus-koyu.png`, `faz5-surus-acik.png` |
| Yatay / dikey | Yatay geçti (1280×720 ve 1024×600). Dikey kapalı (aşağıda) | `faz5-1024x600-surus.png` |

## Hareket kilidi eşiği (DOĞRULA)

Kaynak: AOSP, Car UX Restrictions (source.android.com/docs/automotive/driver_distraction/car_uxr). Belgedeki tanımlar:
- park: "Gear in Park";
- rölanti: "Gear not in Park and speed is zero";
- hareket: "Gear not in Park and speed isn't zero".

Yani araçta sıfırdan büyük her hız hareket sayılıyor. Telefon vitesi bilemez, GPS hızı da dururken birkaç km/sa oynar. Bu yüzden kararlar şöyle (`HareketKilidi`, `Seyir.kt`):
- **5 km/sa ve üstü kilitler.** Devirdeki 10 km/sa örneğinden daha temkinli.
- **Kilit, hız 5 sn boyunca 5 km/sa altında kalınca açılır.** Kırmızı ışıkta yanıp sönmesin diye.
- Hız bilinmiyorsa (GPS yok) durum değişmez.
- Konumda hız yoksa (ağ konumu, test sağlayıcısı) hız iki konum arasından hesaplanır (`HizHesabi`). Önceden bu yalnız yönlendirmede yapılıyordu; artık her konuma uygulanıyor.

Emülatörde denendi:
- hareket başlayınca kutuda "Durunca yazabilirsin" yazıyor, ikon soluklaşıyor, kart "Hareket halinde · arama kilitli" diyor;
- dokununca uyarı çıkıyor, klavye açılmıyor (`mInputShown=false`);
- "Rota" menüsü de aramayı açmıyor;
- açık arama ve kavşak listesi hareket başlayınca kapanıyor;
- durduktan sonra 10 sn içinde kilit açıldı.

## Dokunma hedefleri (DOĞRULA)

Kaynak: Android araç uygulaması kalite yönergeleri (developer.android.com/docs/quality-guidelines/car-app-quality):
- Araca uyumlu (car optimized) uygulama için büyük ekran yönergesi LS-U3 geçerli: dokunma hedefi en az **48 dp**.
- UX-1 (en az 64 dp, aralarında 24 dp) yalnız park hâlinde kullanılan kategoriler için (video, oyun, tarayıcı).
- Android Auto'da (Faz 7) ölçüleri şablonlar kendisi belirler.

Ölçüm: her ekranda uiautomator ile bütün tıklanabilir öğelerin sınırları alındı. Ana harita, arama sonuçları, rota önizleme, kavşak listesi, sürüş ve Ayarlar 1280×720'de; sürüş ayrıca 1024×600'de ölçüldü.

| Öğe | Boyut (dp) |
|---|---|
| Sol menü | 72×72 |
| Sesli rehber / Rotayı bitir / Harita paketi kutuları | 137×122 (1024×600'de 109×122) |
| Arama kutusu | 440×64; sonuç satırları 440×64 |
| Konumuma git, yakınlaştır, uzaklaştır, Geri | 56×56 |
| 2B/3B | 56×48 (görünür kutu 44, dokunma alanı 48) |
| Aramayı temizle, Kapat | 48×48 |
| Ayarlar seçim düğmeleri | en az 64×48; satırlar 720×56 |
| Başlat / Kavşakları gör | 288×68 / 288×56 |
| Son gidilenler satırları | 440×48 |

En küçük hedef 48 dp, yönergeyi karşılıyor. Büyütme gerekmedi.

## Kontrast (WCAG oranı, `Tema.kt` renklerinden hesaplandı)

| Çift | Açık | Koyu |
|---|---|---|
| yazı / zemin | 15,01 | 17,73 |
| yazı / kart | 18,62 | 15,86 |
| yazı / kutu | 16,62 | 13,85 |
| soluk / zemin | 4,96 | 8,03 |
| soluk / kart | 6,16 | 7,18 |
| soluk / kutu | 5,50 | 6,27 |
| ters yazı / ters | 18,62 | 16,77 |
| beyaz rozet yazısı / otoyol yeşili | 4,98 | 4,98 |

Bütün yazılar 4,5:1 üstünde. Otoyol yeşili koyu kart üstünde 3,54:1, ama yalnız 10 dp'lik bir nokta olarak kullanılıyor (yazı değil). Yazı olmayan öğeler için WCAG 3:1 ister; geçiyor.

## Dikey ekran

Devir Faz 5'te "yatay/dikey" diyor. Tasarım rehberi §2 ise "Yatay ekran zorunlu; dikey mod v0.1 kapsam dışı." diyor; rehber daha yeni ve tasarım senden geliyor, ona uyuldu. Uygulama `sensorLandscape`, telefon dik tutulsa da yatay kalıyor. Dikey düzen istenirse ayrı tasarım gerekir.

## Testler

| Test | Sonuç |
|---|---|
| JVM: `AramaKuralTest` 4, `RotaTest` 5, `SigdirTest` 3, `SurusTest` 10 (yeni: `hareketKilidi`; kilit testi hareket hâliyle genişledi) | 22/22 |
| Emülatör: ilk uyarı, hareket kilidi (arama, Rota menüsü, kavşak listesi), açılma, iki tema, 1024×600, dokunma hedefi ölçümü | Geçti |

## Gözlemler

1. Test sağlayıcısıyla konum geri sıçratılınca (Mersin yolundan başlangıca) iki konum arasından hesaplanan hız bir an 11843 km/s gösterdi, sonra 0'a indi. Gerçek GPS hızı kendisi verir, bu hesap yalnız hızsız konumlarda devreye girer. Yine de Faz 6'da (GPS kaybı testleri) bakılacak.
2. Sürüşte Ayarlar açılabiliyor. Kısa bir liste ve §6.1'in "uzun liste" tanımına girmiyor; kilitlenmedi.
3. Sürüşte kilitli "Ara" menü öğesinin etiketi alt öğede, TalkBack yine "Ara" okuyor.

## Bertuğ'a sorular

1. **1024×600'de sol karttaki iki kutunun adı kesiliyor:** "Sesli re…", "Rotayı b…" (`faz5-1024x600-surus.png`). Kutular 109 dp'ye iniyor; rehber §2 yazı küçültmeye izin vermiyor. Seçenekler:
   - dar ekranda iki kutuyu alt alta koymak;
   - dar ekranda kısa ad ("Ses", "Bitir");
   - olduğu gibi bırakmak (ikonlar anlamı taşıyor).
   Değişiklik yapılmadı.
2. **Hareket kilidi eşiği** 5 km/sa, 5 sn durunca açılıyor. Devirdeki örnek 10 km/sa idi; daha temkinli olan seçildi. Değiştirmek istersen tek sabit.
3. Faz 4'ten açık: hız birimi "km/s" mi "km/sa" mı.

Ekranlar: `ekranlar/faz5-*.png`.
