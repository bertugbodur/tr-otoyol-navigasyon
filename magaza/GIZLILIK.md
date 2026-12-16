# Gizlilik politikası: Otoyol Navigasyon

Son güncelleme: 17 Aralık 2026

Otoyol Navigasyon ("uygulama") açık kaynaklı, internetsiz bir navigasyon uygulamasıdır. Bu metin uygulamanın
hangi verileri nasıl kullandığını anlatır.

## Toplanan veri

Uygulama hiçbir kişisel veriyi toplamaz, saklamak için bir sunucuya göndermez ve kimseyle paylaşmaz.
Uygulamanın internet izni yoktur (Android `INTERNET` izni kaldırılmıştır); bu yüzden cihazdan veri gönderemez.

## Konum

- Konum izni yalnız **uygulama kullanılırken** istenir; arka plan konumu ("her zaman izin ver") istenmez.
- Konum yalnızca cihazda kullanılır: haritada yerinizi göstermek, rota hesaplamak, adım adım yönlendirmek ve
  araç hareket halindeyken arama gibi işlemleri kilitlemek için.
- Yönlendirme sırasında ekran kapansa da yönlendirme bir ön plan hizmeti ve kalıcı bildirimle sürer. Hizmet
  varışta ya da "Rotayı bitir" ile kapanır.
- Konum kaydedilmez, geçmişi tutulmaz.

## Cihazda saklananlar

- Ayarlar (tema, ses, kaçınma seçenekleri) ve son gidilen en fazla birkaç hedef, yalnız uygulamanın kendi alanında
  saklanır. Uygulama kaldırılınca silinir. Yedeklemeye (Android otomatik yedekleme) dahil edilmez.
- İçe aktardığınız harita paketleri uygulamanın kendi klasöründe durur.

## Bildirimler

Bildirim izni, yönlendirme sırasında kalıcı bildirimi göstermek için istenir. Reklam ya da tanıtım bildirimi yoktur.

## Reklam, analiz, izleme

Yok. Uygulamada reklam, analiz, hata raporu gönderimi ya da üçüncü taraf izleme kütüphanesi bulunmaz.

## Çocuklar

Uygulama çocuklara yönelik değildir ve kimseden veri toplamaz.

## Değişiklikler ve iletişim

Bu politika değişirse güncel metin uygulamanın kaynak deposunda yayımlanır. Sorular için deponun "Issues" bölümü
kullanılabilir.
