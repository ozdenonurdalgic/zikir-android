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
| Sayaç (dokunma / sürükleme) | (roadmap tamamlandı — aşağıya bakın) |
| Ebced (kebîr + sagîr, artık kendi ekranı — sekmede değil) | |
| 7 tema | |
| Titreşim (3 kademeli yetenek tespiti, bkz. README) | |
| Günün virdi (gün bazlı, bağımsız zikir listesi) | |
| İstatistik | |
| İsim: Zikirmatik → **Tesbih** | |
| Yedekleme (dışa aktarma / içe aktarma) | |
| Hedeflerim sekmesi | |
| Esmâ detay sayfaları (Kur'ân'da geçtiği yer) | |
| Hatırlatıcılar (bildirim) | |
| Vird programları (tesbihat, sabah–akşam ezkârı) — adım adım, otomatik ilerleyen | |
| Tesbih sesi (sentezlenen tık sesi, `AudioTrack` tabanlı) | |
| Zen modu (dalga, uzun basışla çıkış) | |
| Otomatik zikir (metronom) | |
| Hakkında sayfası | |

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

### 6. Vird sistemi (yeniden yapılanma) — bitti (9 Eylül 2026)

`arac/icerik_uret.py`'ye `virdler_uret()` eklendi. `Veri/Virdler.swift`
3 seviye iç içe (`Vird` → `VirdBolumu` → `VirdAdimi`), önceki maddelerin
tırnak-sınırlı regex'i bunu ayrıştıramıyordu; bunun yerine derinlik
gözetmeyen, tırnak/kaçış farkında genel bir dengeli-parantez tarayıcısı
yazıldı (`_dengeyi_bul`/`_cagrilari_bul`). Çalıştırılıp doğrulandı: 5 vird
(tesbihat, sabah ezkârı, akşam ezkârı, üç kapı, sade ikili), 8 vird-özel
zikir, çapraz kontroller (zikirID referansları, bölüm/adım sayıları) geçti.

`model/Vird.kt` (`VirdAdimi`, `VirdBolumu`, `Vird`, `VirdDurumu`) iOS'la
birebir aynı alan/hesaplanan-özellik kümesiyle eklendi. `ZikirDepo.kt`'ye
tam vird bölümü taşındı — `aktifVird`, `virdListesi`, `virdSec`,
`virdiHazirla`, `virdArtir`/`virdAzalt` (aynı `VurusSonucu` deseni sayaç
ekranındaki gibi), `virdSonraki`/`virdOnceki`/`virdAdimaGit`, `virdSerisi`
(üst üste gün sayısı), `virdSonGunler` (30 günlük şerit). Yedekleme
sistemine de bağlandı: `virdDurumu` (bugünkü ilerleme) birleştirmede
**dokunulmadan** cihazdakiyle kalıyor, `virdTamamlananGunler` (tarihsel
seri kaydı) `formUnion` mantığıyla birleştiriliyor — iOS'un
`ZikirDepo.swift`'teki `birlestirilen(_:)`'i satır satır izlendi.

**Navigasyon yeniden yapılandırıldı** iOS'un gerçek hiyerarşisini yansıtacak
şekilde: `Sekme.GUN` artık `VirdlerGorunum` (program listesi + "Günün
Virdi" satırı) açıyor; eski `GunGorunum` sekme kökü olmaktan çıkıp
`"gunun-virdi"` rotasına taşındı (artık üstüne itilen bir ekran olduğu için
`EbcedGorunum`'daki gibi bir geri oku eklendi); adım-sayma ekranı
`VirdGorunum` yeni `"vird"` rotasında. Sekme etiketi "Günün Virdi" → "Vird",
simge `Icons.Filled.FormatListNumbered` (Hatırlatıcılar'daki VIRD türüyle
aynı simge, tutarlılık için).

`VirdGorunum.kt`'nin sayma bölgesi `SayacGorunum.kt`'deki dokunma/sürükleme
jestini, doruk titreşim desenini ve nabız/halka animasyonunu neredeyse
birebir yeniden kullanıyor — `depo.artir/azalt` yerine `depo.virdArtir/
virdAzalt`'a bağlanıyor. Metronom ve zen modu düğmeleri **bilerek eklenmedi**
— madde 7/8 bunları getirecek (iOS'ta da bu sırayla yapıldı, ikisi de aynı
ses+titreşim boru hattını tetikliyor); dosyada bunu açıklayan bir yorum var.

### 7. Tesbih sesi motoru — bitti (9 Eylül 2026)

`ses/TespihSesi.kt`: `Depo/TespihSesi.swift`'in DSP algoritması (kip
kümeleri + uydu kipleri + vuruş gürültüsü (RBJ band-pass × 2) + sekme/oda
yansımaları + tepe normalizasyonu + `tanh` doygunlaşma + kapanış rampası)
satır satır taşındı — sayısal rezonatör (karmaşık düzlemde dönen/sönen
durum) dahil. Dahili hesap iOS'taki gibi `Double`; çıktı `AudioTrack`'in
beklediği interleaved stereo `FloatArray`'e son adımda çevriliyor.

**Mimari fark (`AVAudioEngine` yerine `AudioTrack`):** iOS tek bir tampon
üretip sekiz `AVAudioPlayerNode`'a aynı tamponu çaldırıyor (üst üste binen
vuruşlar için). `AudioTrack`'in `MODE_STATIC`'i tampon boyutunu inşa anında
istediğinden (bizim tamponumuz uzunluk parametresine göre ~256 örnekten
~132K'ya değişiyor), sekiz `AudioTrack`'in hepsi parametre değiştikçe yeni
tamponla yeniden kuruluyor; `cal()` yalnızca `stop()+reloadStaticData()+play()`
ile sıradaki düğümü tetikliyor — ucuz, veri yeniden yazılmıyor. Üretim
sıralaması da iOS'taki "sadece en son istek" mantığıyla aynı: parametre
hızla değişirken (pad sürüklenirken) her değişim bir sürüm numarası alır,
arka plandaki üretim periyodik olarak sürümünü yoklar, eskidiyse `null`
dönüp bırakır — coroutine `cancel()`'a güvenmek yerine (tamamlanma bloğunun
her koşulda çalışmasını garantilemek için) elle sürüm karşılaştırması
tercih edildi.

iOS'un `.ambient` ses oturumu kategorisinin birebir karşılığı yok — Android'de
donanım sessiz anahtarı yalnızca zil/bildirim akışını kısar, medya akışını
değil. En yakın anlamsal eşleşme olarak `USAGE_ASSISTANCE_SONIFICATION` +
`CONTENT_TYPE_SONIFICATION` seçildi (dokunuşa karşılık çalınan arayüz
sesleri için resmî kullanım amacı budur); OEM'e göre DND/sessiz profillerinde
kısılabilir ama iOS'taki garanti yok.

`model/Ayarlar.kt`'ye `sesAcik/sesSeviyesi/sesPerde/sesTokluk/sesTon/
sesDoku/sesUzunluk` eklendi (hepsinin varsayılanı var, eski kayıtlar
etkilenmez). `gorunum/Bilesenler.kt`'ye `XYPed` (2D sürüklenebilir pad,
`Bilesenler.swift`'teki aynı adlı bileşenin Compose karşılığı — Canvas
üzerine çizilmiş nokta + `pointerInput`/`detectDragGestures`) eklendi.
`AyarlarGorunum.kt`'ye Titreşim'den sonra bir **Ses** bölümü eklendi: açma
anahtarı, perde×tokluk pad'i, seviye/uzunluk/ton/doku kaydırıcıları, altı
hazır ses (Zippo çakmağı, iki taş, ahşap tespih, cam bilye, deri, metal
halka — iOS'la aynı isim ve parametreler), "Sesi dene" düğmesi. Önizleme
iOS'taki gibi 130 ms'de bir kısılıyor (pad sürüklenirken saniyede onlarca
ses üst üste binmesin diye).

`SayacGorunum.kt` ve `VirdGorunum.kt`'nin `ileri()`/`geri()`'sine, titreşimden
bağımsız olarak `if (ayarlar.sesAcik) TespihSesi.cal()` eklendi; her iki
ekrana da `LaunchedEffect(ayarlar) { TespihSesi.gerekirseHazirla(ayarlar) }`
eklendi — iOS'taki `onAppear` + `onChange(of: depo.ayarlar)` çiftinin tek
bir Compose effect'e sadeleşmiş hâli (anahtar olarak bütün `ayarlar`
kullanılınca hem ilk açılışta hem her ayar değişiminde tetikleniyor).

### 8. Zen modu + Otomatik zikir (metronom) — bitti (9 Eylül 2026)

`veri/Ritim.kt`: `Depo/Ritim.swift`'in birebir çevirisi. `DispatchSourceTimer`
yerine bir coroutine döngüsü + `delay()`, ama zamanlama mantığı aynı: her
vuruşun vakti bir sonraki `delay` süresine değil, **bir önceki vuruşun
planlanmış mutlak vaktine** (`System.nanoTime()` tabanlı `sonrakiVakitNano`)
eklenir — tek tek vuruşlarda küçük gecikmeler olsa da yarım saatlik bir
oturumda kayma birikmez. Hızlanma (`baslat(tempo, varis, hizlanmaSuresi)`)
geçen süreye göre başlangıç→varış temposu arası doğrusal geçiş.

`gorunum/DalgaAlani.kt`: `Gorunum/DalgaAlani.swift`'in çevirisi — "aynaların
yöntemi" ile kenar/köşe yansımaları (gerçek dalga denklemi çözülmeden,
kenara göre simetrik kaynak noktaları azaltılmış genlikle çizilir). SwiftUI'nin
`TimelineView(.animation(paused:))`'ına karşılık, yalnızca dalga varken çalışan
bir `LaunchedEffect { while(...) { withFrameNanos{}; ... } }` kare döngüsü
kullanıldı. **Bilinçli sadeleştirme:** iOS'un birörnek "point" birimi yerine
burada ham piksel kullanılıyor (dp'ye çevrilmiyor) — fizik/yerleşim
hesaplarını basitleştiriyor, gözle fark edilir bir sapma yaratmıyor.

`gorunum/ZenGorunum.kt`: sade tam ekran — yalnızca Arapça/okunuş/anlam ve
sayaç; başlık çubuğu yok. Dokunma tek halka, sürükleme iz halkaları üretiyor.
SwiftUI'de `DragGesture(minimumDistance:0)` + `simultaneousGesture
(LongPressGesture)` aynı dokunuşu paylaşabiliyor; Compose karşılığı yok,
bu yüzden `awaitEachGesture`/`awaitPointerEvent` ile elle yazılmış tek bir
düşük seviyeli işaretçi döngüsü kullanıldı — süre ve hareket mesafesi buradan
tap/sürükleme/uzun-basışla-çıkışı ayırt ediyor. Basılı tutunca dolan çıkış
halkası aynı kare-döngüsü desenini kullanıyor.

`gorunum/OtomatikGorunum.kt`: metronomla kendiliğinden ilerleyen ekran.
Kontroller dokununca açılan/kapanan bir panelde (Başlat/Durdur, tempo
kaydırıcısı + "vur" düğmesiyle elle tempo ayarlama — son 5 vuruşun ortalama
aralığından hesaplanıyor —, ses/titreşim/hızlanma anahtarları, hızlanma
açıkken varış temposu + süre kaydırıcıları). `ritim.vurus` işleyicisi
(`vurusIsle`) her vuruşta sesi/titreşimi/dalgayı tetikliyor; vird kaynağında
adım dolunca **durmaz**, sıradaki adıma geçip sürüyor, yalnızca virdin tamamı
bitince durur — zikir kaynağında ise hedefe varınca durur.

**İki kaynak** (`ZenKaynagi.ZIKIR` / `ZenKaynagi.VIRD`) Zen ve Otomatik
ekranları arasında paylaşılıyor — `ZenGorunum.kt`'de tanımlı. `KokGorunum.kt`'ye
dört sabit rota eklendi (`zen-zikir`, `zen-vird`, `otomatik-zikir`,
`otomatik-vird` — madde 6'daki `gunun-virdi`/`vird` ayrımıyla aynı desen,
parametreli tek rota yerine). `SayacGorunum.kt` ve `VirdGorunum.kt`'nin araç
çubuklarına metronom (→ otomatik) ve dalga (→ zen) düğmeleri eklendi.

Sürekli, şiddeti değişen titreşim (`haptik/Haptik.kt`'ye eklenen
`dalgaBasla/dalgaSeviyesi/dalgaBitir`) Android'de gerçek bir "canlı genlik
sürmeli sürekli çalar" API'si olmadığından (iOS CoreHaptics'in aksine), 40 ms
aralıklarla yeniden tetiklenen kısa `VibrationEffect.createOneShot` darbeleri
ile taklit ediliyor — bu, ZenGorunum'un kendi çektiği bir döngüde yapılıyor.

### 9. Hakkında sayfası — bitti (9 Eylül 2026)

`gorunum/HakkindaGorunum.kt`: `Gorunum/HakkindaGorunum.swift`'in içerik
olarak birebir çevirisi — selam, "Ücretsiz", "Bağış yok", "Açık kaynak"
(kaynak adresi boş olduğu sürece "yakında" yazısı — iOS'takiyle aynı
`kaynakKoduAdresi` boş-string tuzağı), "Teşekkür", "İletişim" (mailto
niyeti) ve kapanış âyeti. Geliştiricinin adı iOS'ta olduğu gibi bilerek
yazılmadı. `AyarlarGorunum.kt`'nin "Hakkında" bölümüne, iOS'taki
`NavigationLink { HakkindaGorunum() }` karşılığı olarak en üste "Tesbih
hakkında" satırı eklendi; `KokGorunum.kt`'ye `hakkinda` rotası kaydedildi.

Roadmap'teki dokuz maddenin tamamı bitti — Android sürümü artık iOS'un
7.1'lik sürümüyle özellik bazında eşit (bkz. `Durum` tablosu).

---

## Şimdilik yapılmayacaklar

iOS'takiyle aynı gerekçeyle: namaz vakti ve kıble yok. Ayrıntı için
`zikir-uygulamasi/YAPILACAKLAR.md` → "Şimdilik yapılmayacaklar".
