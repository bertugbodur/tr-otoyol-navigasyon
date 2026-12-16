# Google Play beyanları (hazır yanıtlar)

Yayın yapılmadı. Bu dosya, yayın onayı verilince Play Console'a girilecek yanıtları toplar.
Kaynaklar 17 Aralık 2026'da resmi yardım sayfalarından doğrulandı (aşağıda).

## Uygulama imzası

- Play App Signing kullanılır. Yükleme anahtarı yerelde: `%USERPROFILE%\.otoyol-imza\otoyol-yukleme.jks`
  (repoda değil; parola aynı klasördeki `imza.properties` içinde). **Yedekleyin.**
- Sertifika: `CN=Bertug Bodur (est), O=otoyol, C=TR`, RSA 4096, 10000 gün.
- SHA-256: `42:B1:F4:8F:A1:44:6B:1E:21:D5:3C:11:DA:BD:2C:EC:8B:0B:D3:07:4E:B2:61:A7:5B:39:7D:7C:40:F8:89:DE`

## Veri güvenliği (Data safety)

DOĞRULA (support.google.com/googleplay/android-developer/answer/10787469): "Collect", verinin cihazdan
gönderilmesidir; yalnız cihazda işlenip dışarı gönderilmeyen veri beyan edilmez. Gizlilik politikası bağlantısı
veri toplamayan uygulamalar için de zorunludur.

| Soru | Yanıt |
|---|---|
| Uygulama gerekli kullanıcı veri türlerinden herhangi birini topluyor ya da paylaşıyor mu? | Hayır |
| Veri aktarımda şifreleniyor mu? | Uygulanmaz (veri aktarılmıyor; internet izni yok) |
| Kullanıcı veri silme isteyebilir mi? | Uygulanmaz (veri toplanmıyor; uygulama kaldırılınca cihazdaki ayarlar silinir) |
| Gizlilik politikası URL'si | Yayında olmalı: `magaza/GIZLILIK.md` GitHub Pages'e konunca bağlantısı (push onayı gerekiyor) |

## Ön plan hizmeti beyanı (FOREGROUND_SERVICE_LOCATION)

DOĞRULA (support.google.com/googleplay/android-developer/answer/13392821): her tür için işlev açıklaması,
kullanıcıya etkisi, video bağlantısı ve kullanım durumu istenir. Navigasyon için kullanım durumu `location` türünde
"Background Location Updates: Navigation".

- **İşlev:** Kullanıcı bir rota için "Başlat"a bastığında adım adım sürüş yönlendirmesi başlar. Ekran kapansa ya da
  başka uygulamaya geçilse de konum güncellemeleri, sesli talimatlar ve yeniden rota sürer. Hizmet varışta ya da
  kullanıcı "Rotayı bitir"e (uygulamada ya da bildirimde) bastığında kapanır.
- **Ertelenirse ya da durdurulursa:** Sürücü bir sonraki dönüşün sesli uyarısını kaçırır, rotadan çıkınca yeniden
  rota hesaplanmaz; yönlendirme sürüş sırasında kesilir.
- **Video:** Uygulamada hedef arama → Başlat → ekranı kapatma → bildirimde ilerleyen yönlendirme. (Kaydedilecek;
  emülatör ekran kaydı yeterli. Yayın onayıyla birlikte.)

## İzinler

| İzin | Neden |
|---|---|
| ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION | Yönlendirme ve haritada konum (yalnız kullanılırken) |
| FOREGROUND_SERVICE, FOREGROUND_SERVICE_LOCATION | Ekran kapalıyken süren yönlendirme |
| POST_NOTIFICATIONS | Yönlendirme bildirimi |
| WAKE_LOCK | Yönlendirme sırasında (Ferrostar hizmeti) |
| ACCESS_NETWORK_STATE | MapLibre'nin bağlantı durumu dinleyicisi; ağ kullanılmaz (INTERNET izni kaldırıldı) |

## Boyut

DOĞRULA (support.google.com/googleplay/android-developer/answer/9859372): sınırlar sıkıştırılmış indirme boyutuyla;
taban modül 500 MB, bütün modüller 4 GB, eski APK yayını 100 MB.
AAB 63 MB (üç mimari birlikte); cihaza inen tek mimari ~60 MB'ın altında. Sınırın içinde.
Harita paketleri (birkaç GB) uygulamaya girmez; Faz 1 kararı bekleniyor (GitHub Releases ya da Play Asset Delivery).

## İçerik derecelendirmesi (IARC anketi)

Kategori: "Uygulama (Yardımcı program, verimlilik, iletişim ya da diğer)". Şiddet, cinsellik, küfür, kumar, kontrollü
madde, kullanıcılar arası etkileşim, konum paylaşımı, dijital satın alma: hiçbiri yok.

## Hedef kitle

18 yaş ve üstü (sürücüler). Çocuklara yönelik değil.
