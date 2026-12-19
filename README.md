# Zikir (Android)

The native Android version of the [Zikir iOS app](https://github.com/ozdenonurdalgic/zikir-uygulamasi), rebuilt in Kotlin and Jetpack Compose rather than with a cross-platform framework.

- Offline, no network permission; amplitude-controlled vibration and reminder notifications (rescheduled after reboot).
- **One source of content:** a Python script generates the app's JSON content directly from the iOS Swift sources, so both apps always show the same text.

**Tech:** Kotlin 2.1, Jetpack Compose, Gradle · Android 8.0+ (API 26), target API 35

---
*Türkçe açıklama aşağıda.*

# Zikir — Android

iOS sürümünün Kotlin + Jetpack Compose çevirisi. Çevrimdışı çalışır, ağ izni yoktur.
İzinleri: titreşim için `VIBRATE`, hatırlatıcı bildirimleri için `POST_NOTIFICATIONS`
(API 33+'te çalışma zamanı izni ister, kurulmazsa hiç sorulmaz) ve cihaz yeniden
başladığında hatırlatıcı alarmlarını kurabilmek için `RECEIVE_BOOT_COMPLETED`.

## Açmak ve APK almak

```
Android Studio → Open → zikir-android
```

Gradle senkronu bittikten sonra:

- **Cihazda çalıştır:** yeşil ▶ düğmesi
- **APK üret:** `Build ▸ Build Bundle(s) / APK(s) ▸ Build APK(s)`
  → `app/build/outputs/apk/debug/app-debug.apk`

Bu APK debug anahtarıyla imzalıdır; birine gönderip yükletmek için yeterli. Alıcının
telefonunda **Bilinmeyen kaynaklardan yükleme** izni gerekir (Android sorduğunda tek
dokunuşla verilir). Play Store'a çıkmak istersen release imzası ve geliştirici hesabı
gerekir — o ayrı bir iş.

Terminalden de alınabilir: `./gradlew assembleDebug`

- Minimum Android: **8.0 (API 26)** — genlik kontrollü titreşimin geldiği sürüm
- Hedef: API 35 · Java 17 · Kotlin 2.1 · Compose BOM 2024.12

> Android Studio sürüm uyuşmazlığı bildirirse (AGP/Gradle), önerdiği tek tıklık
> yükseltmeyi kabul et — proje yapısı bundan etkilenmiyor.

## İçerik nereden geliyor

99 esmâ, tesbihat, sabah–akşam me'sûrâtı ve gün virdleri **iOS kaynaklarından üretilir**:

```
python3 arac/icerik_uret.py
```

Bu betik `../zikir-uygulamasi/Zikir/Veri/*.swift` dosyalarını okuyup
`app/src/main/assets/zikirler.json` üretir. **İçerik burada elle düzenlenmez** — bir
esmânın anlamını düzeltmek gerekiyorsa Swift kaynağında düzeltilir ve betik yeniden
çalıştırılır. Böylece iki uygulama aynı metni gösterir.

Betik ebced değerlerini de yeniden hesaplar ve gün virdlerindeki kimlikleri doğrular;
tutmazsa hata verip durur.

## Titreşim — iOS'tan farkı

Bu, iki platform arasındaki tek gerçek fark ve baştan bilinmesi gerekiyor.

iPhone'da tek bir Taptic Engine var; yoğunluk ve keskinlik ayrı ayrı verilebiliyor ve
her cihazda aynı hissediliyor. Android'de böyle bir garanti yok. `Haptik.kt` açılışta
cihazın yeteneğini yoklayıp üç kademeli bir yola düşüyor:

| Yetenek | Koşul | Sonuç |
|---|---|---|
| **Kompozisyon** | API 30+ ve ilkel desteği | Altı kademe de ayırt edilir; API 31+'te `THUD` ve `LOW_TICK` ile iOS'a yakın ağırlık |
| **Genlik** | `hasAmplitudeControl()` | Kademeler kısmen ayırt edilir |
| **Temel** | yalnızca süre | Kademeler birbirine yakın hissedilir |

Pratikte: Pixel ve Samsung amiral gemilerinde (LRA motor) güzel çıkıyor; ucuz ERM
motorlu cihazlarda kademeler birbirine yaklaşıyor. Ayarlar ekranındaki tanılama satırı
cihazın hangi kademede olduğunu söylüyor.

iOS'taki kural burada da korunuyor: **ağırlık, gücü artırmakla değil keskinliği
düşürmekle** elde ediliyor. Karşılığı, üst kademelerde keskin `TICK`/`CLICK` yerine tok
`THUD`/`LOW_TICK` ilkellerine geçmek ve arkasına alçak frekanslı bir gövde eklemek.

Hiç titreşim gelmiyorsa: *Ayarlar → Ses ve titreşim → Titreşim ve dokunsal geri bildirim*.
Emülatörde haptik yoktur.

## Arapça yazı tipi

**Amiri Quran** (OFL, `ucuncu-taraf/AmiriQuran-OFL.txt`) uygulamaya gömülü. Kur'ân
metinleri Uthmânî imlâda ve `ٱ` (elif vasl), `ۚ` durak işaretleri, `ۡ` küçük sükûn gibi
U+06D6–06ED aralığı karakterler içeriyor; Android sistem fontları bunları cihazdan
cihaza farklı basıyor. Gömülü font her telefonda aynı görünmesini sağlıyor.

## Zikir çekmenin iki yolu

| Mod | Nasıl |
|---|---|
| **Dokunma** | Ekranın ortasına dokun, sayaç bir artar. |
| **Sürükleme** | Parmağını yukarı at ileri, aşağı at geri. **Her hamle bir sayar.** |

Sürüklemede parmak kalkana kadar sayaç kilitlenir. *Tek hamlede çoklu sayım* ayarını
açarsan parmağını kaldırmadan kaydırdıkça her eşikte bir sayar — tespih çevirir gibi.

## Temalar

Sistem · Açık · Koyu · Gece · Kâğıt · Zümrüt · Lacivert. iOS'taki paletin aynısı.
`model/Tema.kt` içinde tanımlı; `LocalPalet` ile bütün ekranlara dağıtılıyor ve her tema
kendi renk şemasını zorladığı için Material bileşenleri de uyumlu çıkıyor.

## Dosya düzeni

```
app/src/main/
├── assets/zikirler.json        iOS'tan üretilen ortak içerik
├── res/font/amiri_quran.ttf    gömülü Arapça font
└── java/com/ozden/zikir/
    ├── AnaEtkinlik.kt          giriş
    ├── model/
    │   ├── Ebced.kt            ebced motoru (kebîr + sagîr)
    │   ├── Zikir.kt            Zikir, Oturum, GunVirdi, Icerik
    │   ├── Ayarlar.kt          sayma modu, titreşim kademeleri
    │   └── Tema.kt             7 tema, palet, LocalPalet
    ├── haptik/Haptik.kt        yetenek tespiti + titreşim desenleri
    ├── veri/ZikirDepo.kt       ViewModel, JSON kalıcılık, istatistik
    └── gorunum/                Compose ekranları
```

Veriler cihazda `files/zikir_verisi.json` içinde tutulur.

## Doğrulama durumu

Kod bu ortamda **derlenmedi** — Android SDK'sı indirilemediği için (ağ izin listesinde
Maven ve Google depoları kapalı). Şunlardan geçti:

- Ayraç ve sözdizimi taraması (16 Kotlin dosyası)
- Sembol çapraz kontrolü: `depo.*`, `palet.*`, `Ebced.*`, `haptik.*`, `ayarlar.*`
  çağrılarının hepsi tanımlı
- **Ebced portu doğrulaması:** Kotlin motorunun mantığı birebir taklit edilip
  99 esmânın hepsinde iOS değerleriyle karşılaştırıldı — tamamı aynı
- Gradle katalog alias'ları, manifest, kaynak (`R.font`, `R.string`) atıfları
- İçerik bütünlüğü: gün virdlerindeki bütün zikir kimlikleri tanımlı

İlk derlemede uyarı veya küçük bir hata çıkarsa şaşırma; hatayı yapıştır, düzeltirim.
