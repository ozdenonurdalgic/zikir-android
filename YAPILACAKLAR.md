# Android — yol haritası

Güncelleme: 15 Eylül 2026.

## Bu sürümün kapsamı

iOS sürümüyle **içerik olarak birebir**, ama iki şey hâlâ **dışarıda**:

| Çıkarılan | Neden |
|---|---|
| Otomatik zikir (metronom) | Adım adım geri eklenecek |
| Çark modu | Zen'den sonra sıraya girecek |
| Ses sentezi — hem motor hem **önceden sentezlenmiş dosyalar** | Uygulamada yalnızca gerçek kayıtlar var |

Geri konanlar: titreşim motoru (15 Eylül), **zen modu + dalga motoru**
(15 Eylül).

Çıkarılanlar kodda yorum olarak bırakılmadı, dosyalar tamamen silindi —
geri eklenirken iOS'taki karşılıklarından yeniden yazmak, yarım kalmış kodu
canlandırmaktan temiz olur. iOS karşılıkları duruyor:
`OtomatikGorunum.swift`, `Ritim.swift`, `TespihSesi.swift`, `CarkGorunum.swift`.

## Şu anki durum

Beş sekme: Tesbih, Zikirler, Vird, Hedeflerim, İstatistik.

| Alan | Dosya | Durum |
|---|---|---|
| Sayaç (dokunma / sürükleme) | `gorunum/SayacGorunum.kt` | Bitti |
| Vird programları | `gorunum/VirdGorunum.kt`, `VirdlerGorunum.kt` | Bitti |
| Birlikte kayan metin (Arapça+okunuş+meal) | `gorunum/Bilesenler.kt` → `ZikirMetni` | Bitti |
| Esmâ detayları (âyet + gün) | `model/EsmaBilgi.kt` | Bitti |
| Kısa sureler (27) | `assets/zikirler.json` | Bitti |
| Hedefler (düz liste, dönem hedefi) | `gorunum/HedeflerGorunum.kt` | Bitti |
| Hatırlatmalar | `bildirim/` | Bitti |
| Yedekleme | `gorunum/AyarlarGorunum.kt` | Bitti |
| Sesler (21 gerçek kayıt) | `ses/StokSes.kt`, `res/raw/` | Bitti |
| Titreşim | `haptik/Haptik.kt` | Bitti |
| Zen modu (dalga + su halkaları) | `gorunum/ZenGorunum.kt`, `DalgaAlani.kt` | Bitti |
| Metronom / çark | — | **Yok** |

## İçerik tek kaynaktan üretiliyor

`arac/icerik_uret.py`, iOS Swift kaynaklarını ayrıştırıp
`app/src/main/assets/zikirler.json` üretir. iOS tarafında içerik değişirse
betiği yeniden çalıştırmak yeterli; elle düzenlenmemeli.

Betik ayrıca kendi kendini denetler: ebced değerlerini bilinen sonuçlarla
(Rahmân 298, Fettâh 489, Zü'l-Celâl 1100), esmâ geçiş sayılarını klasik
sayılarla (Rahmân 57, Kayyûm 3, Sabûr 0) karşılaştırır ve gün virdlerindeki
her zikir kimliğinin gerçekten var olduğunu doğrular; tutmazsa hata verip durur.

## Ses

`res/raw` altında 21 kısa WAV; **hepsi gerçek kayıt**. Kullanıcının verdiği
uzun ve çok vuruşlu dosyalardan `arac/ses_bol.py` ile tek tek darbeler
ayrıldı. Çevrimdışı sentezlenmiş dosyalar da kaldırıldı: uygulamada hiçbir
biçimde sentezlenmiş ses yok. Çalar `SoundPool` kullanır — `MediaPlayer` her
çalmada dosyayı çözdüğü için ilk vuruşta gecikme yaratır ve üst üste binen
sesleri kaldıramaz.

Dikkat: `SoundPool.load` eşzamansızdır. Dosya çözülmeden `play` çağrılırsa
ses **hiç çıkmaz ve hata da vermez**; bu yüzden hazır olma durumu ayrıca
tutulur ve hazır değilken çalma isteği sessizce yutulur.

## Hedefler

Hedeflerim artık **düz bir liste**; klasör katmanı kaldırıldı. Buradaki hedef,
zikrin kendi `hedef` alanından farklıdır ve karıştırılmamalı:

| | Zikrin kendi hedefi | Hedeflerim |
|---|---|---|
| Neyin hedefi | Bir **oturum** | Bir **dönem** |
| Örnek | "33 çek, sayaç başa dönsün" | "günde 100", "haftada 500" |
| Nerede | `Zikir.hedef` | `Hedef(zikirID, adet, duzen)` |

İlerleme için ayrı sayaç tutulmaz: zaten kaydedilen günlük toplamlar dönemin
takvim sınırları içinde toplanır (`ZikirDepo.donemToplami`). Böylece zikri
nereden çekersen çek — sayaç, vird, zen — hedefe işler.

Eski klasörlü kayıtlar yüklenirken düzleştirilir; `HedefKlasoru` yalnızca bu
göç için duruyor, yeni kayıtlarda yazılmıyor. Yedek birleştirmede de aynı
birleştirme uygulanır, yoksa eski bir yedek klasörleri geri getirirdi.

**iOS'ta bu değişiklik henüz yapılmadı** — klasör katmanı orada duruyor.

## Titreşim

Varsayılan kademe `SARSICI`: cihazın verebildiği tavan. Tek bir darbede
yoğunluğun tavanı 1,0'dır — "daha güçlü" istendiğinde artırılacak başka bir
sayı yoktur; gücü asıl veren, motoru birkaç on milisaniye arayla arka arkaya
sürmektir (`THUD` + `LOW_TICK` çifti, 14/28/44 ms gecikmeyle).

### Dalgaların çarpması neden iOS'takinden farklı kuruldu

iOS'ta CoreHaptics'in sürekli bir oynatıcısı var: dalga yükseldikçe genliği
canlı canlı değiştirebiliyorsun. Android'de böyle bir şey yok. `vibrate()`
her çağrıldığında **çalmakta olanı iptal edip yeniden başlatır**; 40 ms'de bir
seviye güncellemek, motoru sürekli sıfırlamak demek — ilk sürümde titreşimin
hiç hissedilmemesinin sebebi buydu.

Bu yüzden sürekli genlik yerine **ayrık çarpma olayları** var:
`DalgaAlani.carpmalar()` her dalganın her kenara değdiği anı yakalar ve o
(dalga, kenar) çiftini bir kümeye yazar; aynı çarpma ikinci kez tetiklenmez.
İkinci tur yansımalar 0,55 ile ölçeklenir, art arda çarpmalar 45 ms'den sık
olamaz.

## Sırada

1. Otomatik zikir (metronom) — zamanlama `Timer` ile değil, her vuruşun
   vaktini bir öncekine ekleyerek; yoksa kayma birikir.
2. Çark modu — basınç için `MotionEvent.getPressure()` ve `getSize()`.
3. Zen fon sesi (yağmur, kuş) — iOS'taki dosyalar sentezlenmiş olduğu için
   bunlar da kullanılmayacak; gerçek kayıt gerekiyor.
