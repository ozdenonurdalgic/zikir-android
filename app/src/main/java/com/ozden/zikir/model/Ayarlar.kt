package com.ozden.zikir.model

import kotlinx.serialization.Serializable

// MARK: - Sayma modu

@Serializable
enum class SaymaModu {
    DOKUNMA, SURUKLEME;

    val baslik: String get() = when (this) {
        DOKUNMA -> "Dokunma"; SURUKLEME -> "Sürükleme"
    }

    val aciklama: String get() = when (this) {
        DOKUNMA   -> "Ekranın herhangi bir yerine dokun, sayaç bir artar."
        SURUKLEME -> "Parmağını yukarı at ileri, aşağı at geri sayar. Her hamle bir sayar."
    }
}

// MARK: - Titreşim şiddeti

/**
 * Vuruş profili — iOS sürümüyle aynı altı kademe.
 *
 * Android'de bu kademelerin ne kadarının ayırt edilebildiği **cihaza bağlıdır**:
 * LRA motorlu ve `VibrationEffect.Composition` destekleyen telefonlarda altısı da
 * hissedilir; ucuz ERM motorlu cihazlarda üç seviyeye kadar çöker. [Haptik] sınıfı
 * çalışma anında yeteneği yoklayıp uygun yola düşer.
 *
 * iOS'taki kural burada da geçerli: ağırlık, gücü artırmakla değil **keskinliği
 * düşürmekle** elde edilir. Android tarafında bunun karşılığı, üst kademelerde
 * `PRIMITIVE_THUD` / `PRIMITIVE_LOW_TICK` gibi tok ilkellere geçmek ve uzun
 * süreli düşük frekanslı bir gövde eklemektir.
 */
@Serializable
enum class TitresimSiddeti {
    KAPALI, COK_HAFIF, HAFIF, ORTA, GUCLU, AGIR, SARSICI;

    val baslik: String get() = when (this) {
        KAPALI -> "Kapalı"; COK_HAFIF -> "Çok hafif"; HAFIF -> "Hafif"
        ORTA -> "Orta"; GUCLU -> "Güçlü"; AGIR -> "Ağır"; SARSICI -> "Sarsıcı"
    }

    val aciklama: String get() = when (this) {
        KAPALI    -> "Vuruşlarda titreşim yok."
        COK_HAFIF -> "Küçük, keskin bir tık."
        HAFIF     -> "Hafif ama net."
        ORTA      -> "Dolgun, dengeli vuruş."
        GUCLU     -> "Kalın ve tok."
        AGIR      -> "Derin, ağırlığı hissedilen vuruş — tespih tanesi gibi."
        SARSICI   -> "Cihazın verebildiği en güçlü vuruş: tam genlik, uzun gövde, arka arkaya pekiştirme. Varsayılan budur."
    }

    /** Vuruş gücü (0..1) — ilkel ölçeği ve genlik hesabı bundan türer. */
    val yogunluk: Float get() = when (this) {
        KAPALI -> 0f; COK_HAFIF -> 0.30f; HAFIF -> 0.52f
        ORTA -> 0.74f; GUCLU -> 0.92f; AGIR -> 1f; SARSICI -> 1f
    }

    /** Genlikli dalga yolunda kullanılacak süre (ms). Ağırlaştıkça uzar. */
    val sureMs: Long get() = when (this) {
        KAPALI -> 0L; COK_HAFIF -> 8L; HAFIF -> 12L
        ORTA -> 18L; GUCLU -> 26L; AGIR -> 38L; SARSICI -> 55L
    }

    /** 0..255 genlik karşılığı. */
    val genlik: Int get() = (yogunluk * 255).toInt().coerceIn(0, 255)
}

// MARK: - Doruk deseni

@Serializable
enum class DorukDeseni {
    KAPALI, CIFT_VURUS, YUKSELEN, DALGA, CEKIC, SISTEM;

    val baslik: String get() = when (this) {
        KAPALI -> "Kapalı"; CIFT_VURUS -> "Çift vuruş"; YUKSELEN -> "Yükselen"
        DALGA -> "Dalga"; CEKIC -> "Çekiç"; SISTEM -> "Sistem geri bildirimi"
    }

    val aciklama: String get() = when (this) {
        KAPALI     -> "Doruklarda ayrı bir titreşim olmaz."
        CIFT_VURUS -> "İki kısa, net vuruş."
        YUKSELEN   -> "Gücü artan üç vuruş."
        DALGA      -> "Yumuşak, uzayan bir dalga."
        CEKIC      -> "Tek, derin ve ağır bir darbe."
        SISTEM     -> "Android'in standart onay titreşimi."
    }
}

// MARK: - Ayarlar

@Serializable
data class Ayarlar(
    // Görünüm
    val tema: Tema = Tema.SISTEM,

    // Sayma
    val saymaModu: SaymaModu = SaymaModu.DOKUNMA,
    val suruklemeTersCevir: Boolean = false,
    /** Sürüklemenin sayması için gereken en az dikey mesafe (dp). */
    val suruklemeEsigi: Float = 26f,
    /**
     * Açıkken parmak kalkmadan da her eşikte bir sayar (tespih çevirir gibi).
     * Kapalıyken her dokunuş+kaydırma yalnızca bir sayar — varsayılan.
     */
    val suruklemeCoklu: Boolean = false,

    // Titreşim
    /** Varsayılan en üst kademe: cihaz ne veriyorsa o kullanılsın. */
    val vurusTitresimi: TitresimSiddeti = TitresimSiddeti.SARSICI,
    val dorukDeseni: DorukDeseni = DorukDeseni.CIFT_VURUS,
    /** Kaç zikirde bir doruk sayılsın (0 = kapalı). */
    val dorukAraligi: Int = 33,
    val hedefteTitresim: Boolean = true,
    val geriSayimTitresimi: Boolean = true,

    // Otomatik zikir (metronom)
    /** Başlangıç temposu — vuruş/dakika. */
    val otomatikTempo: Double = 60.0,
    /** Tempo zamanla artsın mı (tekkede zikrin yavaştan açılması gibi). */
    val otomatikHizlanma: Boolean = false,
    /** Hızlanmanın ulaşacağı tempo. */
    val otomatikVarisTempo: Double = 110.0,
    /** Varış temposuna kaç dakikada çıkılacağı. */
    val otomatikHizlanmaDakika: Double = 5.0,
    /**
     * Otomatik modda ses çalsın mı. Elle çekerken kullanılan [sesAcik]'tan
     * ayrıdır: camide yalnız titreşim, araçta yalnız ses istenebilir.
     */
    val otomatikSes: Boolean = true,
    /** Otomatik modda titreşim olsun mu. */
    val otomatikTitresim: Boolean = true,

    // Zen ve metronom zemini (bkz. gorunum/ZenOrtak.kt)
    /** Işık dalgalarının şiddeti (0 kapalı … 2). */
    val zenDalgaSiddeti: Float = 1f,
    /** Bütün modlarda fonda dönen ses (bkz. gorunum/FonSesi.kt). */
    val fonSesi: ArkaSes = ArkaSes.KAPALI,
    /** Fon sesinin seviyesi (0…1). */
    val fonSeviyesi: Float = 0.35f,
    /** Işık dalgalarının akış hızı (0,25 çok yavaş … 2,5). */
    val zenDalgaHizi: Float = 1f,

    // Taş çark (bkz. gorunum/CarkMotoru.kt)
    /** Taşın ağırlığı (0 hafif … 1 ağır). */
    val carkAgirligi: Float = 0.6f,
    /** Dişten dişe geçerken çalan ses; `null` kapalı. Genel ses anahtarından bağımsız. */
    val carkSesi: VurusSesi? = VurusSesi.KAYIT_TAS_KAYMA,

    // Sayaç ekranı
    val kalaniGoster: Boolean = false,
    /** Sayının altında devir satırı ("devir 100 · 12. devir") görünsün mü. */
    val devirGoster: Boolean = true,
    val ekranAcikKalsin: Boolean = true,
    val hedefteOtomatikSifirla: Boolean = false,
    val arapcaGoster: Boolean = true,
    val anlamGoster: Boolean = true,
    val ebcedGoster: Boolean = true,

    // Ses — hazır kayıtlar (bkz. ses/StokSes.kt)
    /** Her vuruşta ses çalınsın mı. */
    val sesAcik: Boolean = false,
    /** Hangi kayıt çalınsın. */
    val vurusSesi: VurusSesi = VurusSesi.KAYIT_TESPIH,
    /** Genel ses seviyesi (0…1). */
    val sesSeviyesi: Float = 0.75f
)
