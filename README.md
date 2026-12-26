# TodoApp

Android için yapılacaklar uygulaması: görevler, hatırlatıcılar, takvim, alışkanlıklar ve odak
zamanlayıcısı tek yerde. Hesap gerekmez, her şey cihazda saklanır, internet izni istenmez.
Arayüz ve doğal dille ekleme on dilde: Türkçe, İngilizce, Almanca, İspanyolca, Fransızca, İtalyanca, Portekizce
(Brezilya), Rusça, Lehçe ve Endonezce.

## Özellikler

**Görev ekleme**
- Doğal dille hızlı ekleme: `Kirayı öde yarın 09:00 her ay #ev @Kişisel !1 10 dk önce hatırlat`,
  `Rapor yaz 14:00-15:30`, `Koşu yarım saat`. Algılanan her parça ekranda görünür ve tek dokunuşla geri alınır.
- Çok satırlı metni ayrı görevlere bölme, sesle yazma
- Başka uygulamalardan paylaşma, seçili metinden ekleme, uygulama kısayolları, hızlı ayarlar kutucuğu

**Düzenleme**
- Listeler, etiketler, kayıtlı filtreler, öncelik, alt görevler, notlar, sabitleme
- Listeleri bölümlere ayırma ve pano görünümü: kartlar sütunlar arasında sürüklenir
- Şablonlar: altı hazır şablon, kendi listeni ya da görevini şablon olarak saklama, günleri başlangıç tarihine göre dağıtma
- Tekrar: aralık, haftanın günleri, bitiş tarihi veya sayısı, tamamlandığı günden itibaren sayma
- Sürükleyerek sıralama, kaydırarak tamamlama ve erteleme, çoklu seçim, geri alma, 30 günlük çöp kutusu

**Görünümler**
- Bugün, Takvim (gelecek tekrarlar dahil, liste kaydırılınca haftaya daralır), Eisenhower matrisi, arama,
  tamamlananlar, haftalık raporlu istatistikler
- Günü planla: geciken ve günü olmayan görevler tek tek gelir; bugün, yarın, başka gün ya da "bir gün"
- Günün akışı: görevler sürelerine göre saat saat dizilir, sürüklenerek taşınır ve uzatılır; saati olmayanları
  Miskin boşluklara yerleştirir
- Telefon takvimi: istenirse etkinlikler Bugün, Takvim ve günün akışında görünür. Yalnızca okunur, hiç değiştirilmez;
  hangi takvimlerin görüneceği seçilir
- İki ana ekran widget'ı: bugünün görevleri (oradan tamamlanır) ve güne laf atan Miskin; tablet düzeni

**Hatırlatıcılar**
- Görev başına birden fazla hatırlatıcı, bildirimden tamamlama ve erteleme, sabah özeti
- Seri uyarısı: üç günden uzun bir seri o akşam bozulacaksa haber verir (ayarlardan kapanır)
- Bildirim veya tam alarm izni kapalıysa uygulama bunu söyler ve ilgili ayara götürür

**Alışkanlık ve odak**
- Günlük hedef, seçili günler, seri takibi, ısı haritası
- Göreve bağlanabilen Pomodoro zamanlayıcısı
- Odaklanırken yağmur, orman, dalgalar, şömine ya da uyuyan Miskin; ekran kapalıyken de çalar

**Miskin, başarımlar ve sesler**
- Uygulamanın koçu bir tembel hayvan: iş yokken uyur, iş bittikçe uyanır, odak süresinde horlar, molada canlanır
- Arada sarmaşıkla iner; gecikenleri hatırlatır, kullanılmayan özellikleri tanıtır, laf atar. Ne sıklıkta
  konuşacağı ayarlanır, tamamen kapatılabilir. Yazı yazarken ve odak süresinde araya girmez
- Biten görev, alışkanlık, odak süresi, ricalar ve başarımlar yaprak kazandırır. Yapraklarla Miskin'e giysi ve eşya
  alınır ya da yemek verilir; kullanıcı çalıştıkça terfi eden de Miskin'dir
- Her gün üç küçük rica, yalnızca o gün yapılabilecek şeylerden
- Tembellik izni: boş geçen bir gün seriyi bozmaz. Seri buna değiyorsa kendiliğinden kullanılır
- Bildirimlerde de konuşur; konuşma sıklığı "hiç" ise orada da susar
- Miskin'in yolculuğu: her odak dakikası onu dört metre ilerletir, vardığı on durağın her birinden kartpostal yollar
- Haftanın hikâyesi: biten haftayı sayfa sayfa anlatır, paylaşılabilir bir kartla biter
- 27 başarım, konfetili kutlamalar ve kısa sesler (telefon sessizdeyken çalmaz)

**Veri ve görünüm**
- JSON yedekleme ve geri yükleme (bölümler, şablonlar, başarımlar, dolap, eşyalar ve kartpostallar dahil), CSV dışa aktarma
- Otomatik yedek: seçilen klasöre günlük ya da haftalık. Son beş yedek ile son üç ayın birer yedeği kalır; klasördeki
  başka dosyalara ve önceki kurulumların yedeklerine dokunulmaz. Klasöre ulaşılamazsa bildirimle haber verir
- Açık ve koyu tema, altı renk, Material You

## Derleme

Android Studio veya JDK 21 yeterli. En düşük sürüm Android 8.0 (API 26).

```
./gradlew :app:assembleDebug          # APK
./gradlew :app:testDebugUnitTest      # testler
./gradlew :app:assembleRelease        # küçültülmüş, imzasız APK
```

## Yapı

Kotlin, Jetpack Compose, Room, DataStore, Hilt, Navigation, Glance, WorkManager. Tek modül, `com.mea.todoapp` altında:

| Paket | İçerik |
|---|---|
| `domain` | Android'e bağlı olmayan kurallar: tekrar hesabı, hızlı ekleme ayrıştırıcısı, filtreler, yolculuk, haftanın hikâyesi |
| `data` | Room veritabanı, ayarlar, telefon takvimi, elle ve otomatik yedekleme |
| `reminders` | Sıradaki hatırlatıcıyı bulma, alarm kurma, bildirimler |
| `focus` | Odak zamanlayıcısı ve ona eşlik eden ses |
| `sound` | Kısa seslerin çalınması, odak seslerinin üretilmesi |
| `widget` | Ana ekran widget'ları ve hızlı ayarlar kutucuğu |
| `ui` | Compose ekranları ve ViewModel'ler |

**Tasarım.** Renkler, yazı ve hareketler `ui/theme/Theme.kt` içinde; kart, rozet, düğme gibi ortak
parçalar `ui/components` altındadır. Yeni bir ekran bunlarla kurulmalı, kendi rengini veya köşe
yarıçapını tanımlamamalıdır. Yazı tipi Nunito'dur (SIL Open Font License 1.1, `licenses/Nunito-OFL.txt`).
Material 3 sürümü Compose BOM'undan bilerek yenidir: Expressive şekiller ve dalgalı halka 1.5 ile açıldı.

**Maskot.** `ui/mascot/SlothPainter.kt` Miskin'i kodla çizer, resim dosyası yoktur; duruşları `Sloth.kt`
içindedir. Ne zaman ne söyleyeceğine `MascotViewModel.kt` karar verir, başarım kuralları
`domain/Achievement.kt`, yaprak, giysi ve unvan kuralları `domain/Belongings.kt`, eşyalar `domain/Decor.kt`, günlük ricalar `domain/Favor.kt`,
duraklar `domain/Journey.kt` içindedir. Kartpostal resimlerini `ui/journey/Scenery.kt` çizer. Kazanılan yaprak geçmişten hesaplanır ama en yüksek değeri saklanır, yani bir görev silinince azalmaz.

**Sesler.** Kısa sesleri `tools/make_sounds.py` sıfırdan üretir. Odak sesleri dosya değildir: `sound/Synth.kt` onları
çalarken örnek örnek hesaplar, bu yüzden tekrar etmez ve yer kaplamaz. Dinlemek ya da incelemek için `SYNTH_OUT` ortam
değişkenine bir klasör verip `SynthTest` çalıştırmak ham ses dosyalarını (32 bit float, stereo, 48 kHz) oraya yazar.

`app/schemas` klasörü Room'un şema geçmişidir. Veritabanı sürümü değiştiğinde geçiş yazmak ve
sınamak için gerekir, silinmemelidir.
