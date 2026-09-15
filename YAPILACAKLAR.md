# Android — yol haritası

Güncelleme: 15 Eylül 2026.

## Bu sürümün kapsamı

iOS sürümüyle **içerik olarak birebir**, ama üç şey bilerek **dışarıda**:

| Çıkarılan | Neden |
|---|---|
| Zen modu, otomatik zikir (metronom), dalga motoru | Adım adım geri eklenecek |
| Titreşim motoru (`Haptik`) | Adım adım geri eklenecek |
| Çalışma anında ses sentezi ("kendi sesini kur") | Hazır kayıtlar yeterli; motor sonra |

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
| Stok sesler (30 kayıt) | `ses/StokSes.kt`, `res/raw/` | Bitti |
| Titreşim | — | **Yok** |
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

`res/raw` altında 30 kısa WAV: 21'i gerçek kayıttan ayrılmış vuruş, 9'u
çevrimdışı sentezlenmiş. Çalar `SoundPool` kullanır — `MediaPlayer` her
çalmada dosyayı çözdüğü için ilk vuruşta gecikme yaratır ve üst üste binen
sesleri kaldıramaz.

Dikkat: `SoundPool.load` eşzamansızdır. Dosya çözülmeden `play` çağrılırsa
ses **hiç çıkmaz ve hata da vermez**; bu yüzden hazır olma durumu ayrıca
tutulur ve hazır değilken çalma isteği sessizce yutulur.

## Sırada

1. Titreşim motoru (`Haptik`) — iOS'taki kademelerin Android karşılığı;
   `VibrationEffect.Composition` olan cihazlarda altı kademe, olmayanlarda
   genlik, o da yoksa süre. Cihaz yeteneği çalışma anında yoklanmalı.
2. Zen modu (dalga motoru + su halkaları).
3. Otomatik zikir (metronom) — zamanlama `Timer` ile değil, her vuruşun
   vaktini bir öncekine ekleyerek; yoksa kayma birikir.
4. Çark modu — basınç için `MotionEvent.getPressure()` ve `getSize()`.
5. Zen fon sesi (yağmur, kuş) — dosyalar iOS tarafında hazır, `.m4a`.
