# Yapılacaklar — Android sürümü

Bu dosya Android portunun yol haritasıdır. `zikir-uygulamasi/YAPILACAKLAR.md`'nin
Android karşılığı — oraya bakmadan bu dosyayı okuyan biri de yeterli bağlamı
bulsun diye bazı şeyler kasıtlı tekrar ediliyor.

Güncelleme: 9 Eylül 2026.

---

## Durum

Android sürümü, iOS uygulamasının **tek commit'lik, erken bir hâlinin**
Kotlin + Jetpack Compose çevirisi (`996ac82`). O günden bu yana iOS tarafında
çok şey eklendi; sırayla kapatılıyor:

| Var (Android'de de bitti) | Yok (iOS'ta var, Android'de yok) |
|---|---|
| Sayaç (dokunma / sürükleme) | Vird programları (tesbihat, sabah–akşam ezkârı) — adım adım, otomatik ilerleyen |
| Ebced (kebîr + sagîr, artık kendi ekranı — sekmede değil) | Zen modu (dalga, uzun basışla çıkış) |
| 7 tema | Tesbih sesi (sentezlenen tık sesi) |
| Titreşim (3 kademeli yetenek tespiti, bkz. README) | Otomatik zikir (metronom) |
| Günün virdi (gün bazlı, bağımsız zikir listesi) | Hakkında sayfası |
| İstatistik | |
| İsim: Zikirmatik → **Tesbih** | |
| Yedekleme (dışa aktarma / içe aktarma) | |
| Hedeflerim sekmesi | |
| Esmâ detay sayfaları (Kur'ân'da geçtiği yer) | |
| Hatırlatıcılar (bildirim) | |

**Önemli mimari fark keşfedildi:** Android'deki "Günün Virdi" (`GunGorunum.kt`)
iOS'taki eski basit gün-listesiyle aynı — her gün için bağımsız zikirlerin
listesi, "Çek" deyince sayaç sekmesine atlıyor. iOS'taki yeni **Vird**
kavramı (`Vird.swift`: adımlı, adedi kendinde, otomatik ilerleyen program —
tesbihat, sabah/akşam ezkârı gibi) Android'de **hiç yok**. Bu yüzden "vird
sekmesi yeniden yapılanması" küçük bir ekleme değil, yeni bir alt sistem:
`VirdAdimi`/`VirdDurumu` modelleri, `Virdler.kt` (sabit programlar),
`VirdGorunum.kt` (adım adım sayan ekran), `VirdlerGorunum.kt` (program
listesi) baştan yazılmalı. Bkz. madde 6 aşağıda.

---

## Çalışma kuralları (iOS'takiyle aynı + Android'e özgü olanlar)

1. **Bu ortamda da derleyici yok.** Android SDK indirilemiyor (ağ izin
   listesinde Maven/Google depoları kapalı). Değişiklikler elle
   doğrulanıyor: ayraç/söz dizimi taraması + `depo.*`/`palet.*` gibi
   çağrıların tanımlı olduğunun çapraz kontrolü. İlk derlemede küçük bir
   hata çıkarsa şaşırma, hatayı yapıştır düzeltirim.
2. **İçerik iOS'tan üretiliyor, elle yazılmıyor.** `arac/icerik_uret.py`
   `../zikir-uygulamasi/Zikir/Veri/*.swift` dosyalarını okuyup
   `app/src/main/assets/zikirler.json` üretiyor. Yeni içerik eklerken
   (esmâ âyetleri, vird programları gibi) betik genişletilmeli, JSON elle
   düzenlenmemeli.
3. **Titreşimde iOS'la birebir eşleşme yok**, kasıtlı: Android'de tek bir
   Taptic Engine garantisi olmadığından yetenek tespitiyle üç kademeli bir
   yola düşülüyor (bkz. `README.md` → "Titreşim — iOS'tan farkı"). Ağırlık
   ilkesi aynı: güç değil keskinlik düşürülerek elde ediliyor.
4. Dil ve üslup Türkçe; adlandırma mevcut düzeni izler (`gorunum`, `veri`,
   `model`, `haptik`).
5. Yeni bir ekran/dosya eklerken Gradle'ın kendi paket taraması (Xcode'un
   `project.pbxproj`'unun aksine) otomatik — dosya `app/src/main/java/...`
   altına doğru pakete konulduğu sürece elle bir kayıt gerekmiyor.

## Tuzaklar

- Android Studio proje açılışında Gradle/AGP yükseltmesi önerebilir (README
  bunu öngörüyor) — kabul etmek güvenli, proje yapısını etkilemiyor. Bu tur
  bir tanesi geldi ve commit'lendi (`b05b7ef`).
- Bildirim (hatırlatıcılar) API 33+'te çalışma zamanı izni ister
  (`POST_NOTIFICATIONS`) — iOS'un aksine izin ekranı Android'de ayrı bir
  runtime-permission akışı gerektirir, sadece `UNUserNotificationCenter`
  isteği yetmiyor.
- Ses motoru iOS'ta `AVAudioEngine`/`AVAudioPlayerNode` kullanıyor; Android
  karşılığı `AudioTrack` (ham PCM buffer yazma) olacak — API'ler farklı ama
  DSP mantığı (Kip/rotating-decaying oscillator, RBJ band-pass, sekme) aynen
  taşınabilir.
- **iOS'taki "hoşgörülü çözümleyici" kuralı burada elle tekrarlanmıyor —
  kotlinx.serialization zaten güvenli.** `DiskVerisi`'teki her alanın bir
  varsayılanı var ve `Json { ignoreUnknownKeys = true }` kurulu; bu ikisi
  birlikte olduğu sürece JSON'da eksik ya da fazla bir alan sessizce
  varsayılana düşer, `Ayarlar.init(from:)` gibi elle yazılan bir şey
  gerekmez. Tek kural: **yeni alan eklerken mutlaka bir varsayılan ver**
  (`val yeniAlan: Tip = varsayilan`); vermezsen eski kayıtlar decode
  hatasıyla düşer. `yukle()`'ye ayrıca bir kurtarma ağı eklendi: decode
  başarısız olursa dosya üzerine yazılmadan önce `zikir_verisi-kurtarma.json`
  olarak bir kenara alınıyor (bkz. madde 2 — yedekleme).

---

## Sıradaki işler (kolaydan zora)

### 1. İsim: Zikirmatik → Tesbih — bitti (8 Eylül 2026)

`app_name` (strings.xml), sayaç sekmesi etiketi, sayaç ekranı başlığı,
"Zikirmatikte aç" metni Tesbih'e çevrildi. "Günün Virdi" etiketi bilerek
değiştirilmedi — madde 6'daki restructure'a kadar hâlâ doğru açıklama.

### 2. Yedekleme (dışa aktarma / içe aktarma) — bitti (9 Eylül 2026)

`ZikirDepo.kt`: `yedekJsonUret()` (tarih damgalı JSON), `yedekOzetiCikar()`
(geri yükleme onayı için özet — kaç zikir, kaç gün, favori, kendi zikir),
`yedegiUygula(json, birlestir)`. Birleştirmede hiçbir şey silinmez: sayaç ve
gün kayıtlarında büyük olan alınır, oturumlar kimliğe göre tekilleştirilir,
favoriler ve kendi zikirler birleştirilir, gün virdi atamaları toplanır.
Ayarlar/seçili zikir/özel hedefler cihazınki kalır (iOS'taki gerekçenin
aynısı: birleştirme geçmişi kurtarmak içindir, tercihleri devralmak için
değil).

Ayarlar → Veri'ye iki düğme eklendi: **Yedeği dışa aktar** (`FileProvider` ile
content:// URI üretip `Intent.ACTION_SEND` paylaşım sayfasını açıyor — yeni
`<provider>` kaydı `AndroidManifest.xml`'de, yol tanımı
`res/xml/dosya_yollari.xml`'de) ve **Yedekten geri yükle**
(`ActivityResultContracts.OpenDocument` ile dosya seçici → özet + birleştir/
üzerine yaz seçimi içeren onay diyaloğu). Yeni izin gerekmedi.

Yol üstünde `yukle()`'ye kurtarma ağı da eklendi — bkz. Tuzaklar.

### 3. Hedeflerim sekmesi — bitti (9 Eylül 2026)

`model/Hedef.kt` (`HedefDuzeni`, `Hedef`, `HedefKlasoru`) +
`gorunum/HedeflerGorunum.kt`. Ayrı sayaç yok — iOS'taki gibi
`ZikirDepo.donemToplami(zikirID, duzen)` mevcut `gunlukler`'den dönem
sınırları içinde topluyor; hafta ISO-8601'e göre (Pazartesi başlangıçlı,
`java.time.temporal.WeekFields.ISO`). Klasör + hedef CRUD'u
`ZikirDepo.kt`'ye eklendi (`klasorEkle/klasorSil/klasorAdiDegistir/
hedefEkle/hedefSil`), yedekleme sistemine de bağlandı (DiskVerisi alanı,
uygula/anlikGoruntu/birlestirilen — bkz. madde 2).

Ekranda: klasör kartları, her hedefte ilerleme çubuğu + "X / Y · dönem"
metni, hedefe dokununca o zikri seçip sayaç sekmesine atlıyor (GunGorunum'un
"Çek" düğmesiyle aynı desen), klasör başına "+" ile hedef ekleme sayfası
(zikir seçici + dönem segmentli seçim + adet stepper/hazır değerler),
üstteki "+" menüsünden hem yeni klasör hem de hızlı "yeni zikir" erişimi
(mevcut `YeniZikirSayfasi` doğrudan kullanıldı).

**Yol üstünde Ebced sekmeden çıkarıldı**, iOS'taki gerekçenin aynısı: alt
çubuk beşi geçmesin diye. `Sekme` enum'undan kaldırıldı, "ebced" rotası
NavHost'ta kayıtlı kalıyor, Zikirler ekranının araç çubuğuna bir simge
eklendi. `EbcedGorunum`'a geri oku eklendi (artık kök sekme değil, üstüne
itilen bir ekran).

### 4. Esmâ detay sayfaları — bitti (9 Eylül 2026)

`arac/icerik_uret.py`'ye `esma_bilgi_uret()` eklendi:
`Veri/EsmaBilgi.swift`'teki `gecisSayisi` ve `ayetler` sözlüklerini
ayrıştırıp `zikirler.json`'a `esmaBilgi` (99 kayıt: `sira`, `gecisSayisi`,
`ayetler[]`) olarak yazıyor. Ayrıştırma regex ile ama Swift'i çalıştırmadan:
sınırlar tırnak karakterlerine göre çiziliyor, parantez sayarak değil —
meal metinlerinin içindeki kaçışlı tırnaklar (`\"..\"`) ve literal
parantezler ("(size nikahlıyabilirim!)" gibi) doğru ayrıştırılıyor. Betik
kendi içinde çapraz kontrol yapıyor (Er-Rahmân #1→57, El-Kayyûm #63→3,
Es-Sabûr #99→0) ve tutmazsa durur. Bu ortamda çalıştırılıp doğrulandı:
99 esmâ, 162 âyet kaydı üretti, bütün kontroller geçti.

`model/EsmaBilgi.kt` (`EsmaAyetiVeri`, `EsmaBilgisi`) eklendi,
`Icerik.esmaBilgi` + `Icerik.esmaBilgisi(sira)` yardımcı fonksiyonuyla
bağlandı. `ZikirDetayGorunum`'a (`gorunum/ZikirListesiGorunum.kt`)
`zikir.esmaSirasi` doluysa görünen iki bölüm eklendi: **Kur'ân'da** (geçiş
sayısı + örnek âyetler + meal, 0 ise "bu kalıpla geçmez" notu) ve **Gün**
(hangi gün virdinde — sabit değil, `depo.gunVirdleri`'nden okunuyor).

### 5. Hatırlatıcılar — bitti (9 Eylül 2026)

`Model/Hatirlatici.swift` + `Depo/Hatirlatmalar.swift` +
`Gorunum/HatirlaticilarGorunum.swift`'in Android karşılığı. `model/Hatirlatici.kt`
iOS'la birebir aynı alanlarla taşındı. Bildirim tarafı iOS'takinden mimari
olarak farklı — `bildirim/Hatirlatmalar.kt`:

- **Kendini yeniden kuran alarm zinciri.** `AlarmManager`'ın
  `UNCalendarNotificationTrigger` karşılığı yok (`setRepeating` artık kesin
  değil, tek bir alarm kimliğiyle "bu tetiği iptal et" de kurulamıyor). Bunun
  yerine her (hatırlatıcı, gün) çifti kendi alarmını kurar; `HatirlaticiAlici`
  çaldığında diskten güncel durumu okur, hatırlatıcı hâlâ açık ve bu alarmın
  günü hâlâ geçerliyse bildirimi gösterip **kendini bir sonraki tetiğe
  yeniden kurar** (`sonrakiTetik` "şimdi"den hesapladığı için bu otomatik
  +1 gün/+7 gün olur). Silinen/değiştirilen bir hatırlatıcının eski alarmı
  böylece kendiliğinden söner — Android'de "bekleyen alarmların hepsini
  iptal et" gibi bir API yok, bu yüzden iptal API'sine ihtiyaç duymayan bir
  tasarım seçildi.
- **İnexact alarm bilerek seçildi** (`setAndAllowWhileIdle`,
  `setExactAndAllowWhileIdle` değil): ikincisi API 31+'te
  `SCHEDULE_EXACT_ALARM` özel iznini (ayrı bir Ayarlar akışı) ister, bu da
  uygulamanın "neredeyse hiç izin istemez" felsefesine aykırı düşerdi.
- **`BroadcastReceiver`'ın `ZikirDepo`'ya erişimi yok** — `hatirlaticilariOku`/
  `zikirAdiBul` `zikir_verisi.json`'u (ve gerekirse `assets/zikirler.json`'u)
  bağımsız, küçük bir okumayla parçalıyor.
- `OnyukleyiciAlici` `BOOT_COMPLETED`'te her şeyi baştan kurar (alarmlar
  yeniden başlatmayı atlatmaz); `AnaEtkinlik.onResume()` da her ön plana
  gelişte tazeler (iOS'un `scenePhase == .active` dalıyla aynı gerekçe:
  bildirim izni değişmiş ya da uygulama hiç açılmadan geçen sürede eskimiş
  bir alarm kalmış olabilir).

API 33+'te `POST_NOTIFICATIONS` runtime izni gerekiyor — bu, uygulamanın
*ilk* gerçek izin isteği; `RECEIVE_BOOT_COMPLETED` de eklendi (normal izin,
sessizce verilir). README'deki "tek izni VIBRATE" satırı güncellendi.

### 6. Vird sistemi (yeniden yapılanma)

En büyük yapısal iş. `Model/Vird.swift` (`VirdAdimi`, `VirdDurumu`,
`Vird`), `Veri/Virdler.swift` (tesbihat + sabah/akşam ezkârı — Arapça
metinleri `HazirZikirler`'den referans alıyor, elle yazılmıyor),
`Gorunum/VirdGorunum.swift` (adım adım sayan, dokunma/sürükleme seçicili
ekran) ve `Gorunum/VirdlerGorunum.swift` (program listesi, `GunGorunum`
altına nested) Kotlin'e taşınmalı. `icerik_uret.py` genişletilip vird
programlarını da JSON'a almalı. Mevcut `GunGorunum.kt` (gün bazlı bağımsız
liste) korunabilir — iOS'ta da "günün virdi" alt bölüm olarak duruyor.

### 7. Tesbih sesi motoru

`Depo/TespihSesi.swift`'in Android karşılığı: `AudioTrack` ile ham PCM
üretimi. DSP mantığı (kip/rotating-decaying oscillator, RBJ band-pass,
sekme/yankı, stereo detuning, normalize + kapanış rampası) aynen taşınır;
API farklı (`AVAudioPCMBuffer` yerine `ShortArray`/`FloatArray` +
`AudioTrack.write`). 2D pad + kaydırıcılar Ayarlar ekranına eklenmeli.

### 8. Zen modu + Otomatik zikir (metronom)

İkisi de `Depo/Ritim.swift` (sürükleme yerine `Handler`/coroutine ile
zamanlama, kaymayı önlemek için her vuruşun bir öncekine eklenmesi) ve ortak
dalga motoruna (`Gorunum/DalgaAlani.swift` → Compose `Canvas`, yansımalar
yansıma-görüntüsü yöntemiyle) bağımlı. Tesbih sesinden sonra yapılmalı
çünkü ikisi de ses+titreşimi aynı anda tetikliyor. Sürekli titreşim
(zen dalgalarına bağlı) Android'de `VibrationEffect.compose` ile amplitude
kademeleri üzerinden taklit edilebilir; iOS'taki `hapticIntensityControl`
gibi ânlık parametre sürme yok, bu yüzden kısa aralıklarla yeni
`VibrationEffect` göndermek gerekecek.

### 9. Hakkında sayfası

İçerik iOS'takiyle birebir aynı olmalı (bkz. `zikir-uygulamasi/Zikir/Gorunum/HakkindaGorunum.swift`)
— metin zaten yazıldı, sadece Compose'a taşınıyor. En kolay iş, ama madde
1-8 bitmeden acele yok; en sona bırakıldı çünkü metin sabit ve bekleyebilir.

---

## Şimdilik yapılmayacaklar

iOS'takiyle aynı gerekçeyle: namaz vakti ve kıble yok. Ayrıntı için
`zikir-uygulamasi/YAPILACAKLAR.md` → "Şimdilik yapılmayacaklar".
