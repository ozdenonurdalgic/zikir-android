# Android — yol haritası

Güncelleme: 15 Eylül 2026.

## Bu sürümün kapsamı

iOS sürümüyle **içerik olarak birebir**, ama üç şey bilerek **dışarıda**:

| Çıkarılan | Neden |
|---|---|
| Zen modu, otomatik zikir (metronom), dalga motoru | Adım adım geri eklenecek |
| Çark modu | Titreşime yaslanıyor; zen ile birlikte gelecek |
| Ses sentezi — hem motor hem **önceden sentezlenmiş dosyalar** | Uygulamada yalnızca gerçek kayıtlar var |

Titreşim motoru 15 Eylül'de geri kondu.

Çıkarılanlar kodda yorum olarak bırakılmadı, dosyalar tamamen silindi —
geri eklenirken iOS'taki karşılıklarından yeniden yazmak, yarım kalmış kodu
canlandırmaktan temiz olur. iOS karşılıkları duruyor:
`ZenGorunum.swift`, `OtomatikGorunum.swift`, `DalgaAlani.swift`,
`Ritim.swift`, `Haptik.swift`, `TespihSesi.swift`, `CarkGorunum.swift`.

## Şu anki durum

Beş sekme: Tesbih, Zikirler, Vird, Hedeflerim, İstatistik.

| Alan | Dosya | Durum |
|---|---|---|
| Sayaç (dokunma / sürükleme) | `gorunum/SayacGorunum.kt` | Bitti |
| Vird programları | `gorunum/VirdGorunum.kt`, `VirdlerGorunum.kt` | Bitti |
| Birlikte kayan metin (Arapça+okunuş+meal) | `gorunum/Bilesenler.kt` → `ZikirMetni` | Bitti |
| Esmâ detayları (âyet + gün) | `model/EsmaBilgi.kt` | Bitti |
| Kısa sureler (27) | `assets/zikirler.json` | Bitti |
| Hedefler | `gorunum/HedeflerGorunum.kt` | Bitti |
| Hatırlatmalar | `bildirim/` | Bitti |
| Yedekleme | `gorunum/AyarlarGorunum.kt` | Bitti |
| Sesler (21 gerçek kayıt) | `ses/StokSes.kt`, `res/raw/` | Bitti |
| Titreşim | `haptik/Haptik.kt` | Bitti |
| Zen / metronom / çark | — | **Yok** |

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

## Sırada

1. Zen modu (dalga motoru + su halkaları).
2. Otomatik zikir (metronom) — zamanlama `Timer` ile değil, her vuruşun
   vaktini bir öncekine ekleyerek; yoksa kayma birikir.
3. Çark modu — basınç için `MotionEvent.getPressure()` ve `getSize()`.
4. Zen fon sesi (yağmur, kuş) — iOS'taki dosyalar sentezlenmiş olduğu için
   bunlar da kullanılmayacak; gerçek kayıt gerekiyor.
