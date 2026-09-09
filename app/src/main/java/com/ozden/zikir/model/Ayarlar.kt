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
    KAPALI, COK_HAFIF, HAFIF, ORTA, GUCLU, AGIR;

    val baslik: String get() = when (this) {
        KAPALI -> "Kapalı"; COK_HAFIF -> "Çok hafif"; HAFIF -> "Hafif"
        ORTA -> "Orta"; GUCLU -> "Güçlü"; AGIR -> "Ağır"
    }

    val aciklama: String get() = when (this) {
        KAPALI    -> "Vuruşlarda titreşim yok."
        COK_HAFIF -> "Küçük, keskin bir tık."
        HAFIF     -> "Hafif ama net."
        ORTA      -> "Dolgun, dengeli vuruş."
        GUCLU     -> "Kalın ve tok."
        AGIR      -> "Derin, ağırlığı hissedilen vuruş — tespih tanesi gibi."
    }

    /** Vuruş gücü (0..1) — ilkel ölçeği ve genlik hesabı bundan türer. */
    val yogunluk: Float get() = when (this) {
        KAPALI -> 0f; COK_HAFIF -> 0.30f; HAFIF -> 0.52f
        ORTA -> 0.74f; GUCLU -> 0.92f; AGIR -> 1f
    }

    /** Genlikli dalga yolunda kullanılacak süre (ms). Ağırlaştıkça uzar. */
    val sureMs: Long get() = when (this) {
        KAPALI -> 0L; COK_HAFIF -> 8L; HAFIF -> 12L
        ORTA -> 18L; GUCLU -> 26L; AGIR -> 38L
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
    val vurusTitresimi: TitresimSiddeti = TitresimSiddeti.ORTA,
    val dorukDeseni: DorukDeseni = DorukDeseni.CIFT_VURUS,
    /** Kaç zikirde bir doruk sayılsın (0 = kapalı). */
    val dorukAraligi: Int = 33,
    val hedefteTitresim: Boolean = true,
    val geriSayimTitresimi: Boolean = true,

    // Sayaç ekranı
    val kalaniGoster: Boolean = false,
    val ekranAcikKalsin: Boolean = true,
    val hedefteOtomatikSifirla: Boolean = false,
    val arapcaGoster: Boolean = true,
    val anlamGoster: Boolean = true,
    val ebcedGoster: Boolean = true,

    // Ses (bkz. ses/TespihSesi.kt) — titreşimden bağımsız, sentezlenmiş "tık" sesi
    /** Her vuruşta sentezlenmiş bir tık sesi çalınsın mı. */
    val sesAcik: Boolean = false,
    /** Genel ses seviyesi (0…1). */
    val sesSeviyesi: Float = 0.75f,
    /** 0 pes … 1 tiz. */
    val sesPerde: Float = 0.55f,
    /** 0 kuru/tık … 1 dolgun/çınlayan — gövdenin miktarı. */
    val sesTokluk: Float = 0.40f,
    /** 0 sıcak/ahşap … 1 parlak/metalik — gövdenin rengi. */
    val sesTon: Float = 0.5f,
    /** 0 tek nota … 1 geniş, kümelenmiş kipler — gövdenin dokusu. */
    val sesDoku: Float = 0.6f,
    /** 0 çok kısa … 1 uzun çınlama. */
    val sesUzunluk: Float = 0.18f,

    // Zen modu (bkz. gorunum/ZenGorunum.kt)
    /** Zen ekranında dalgalar sürerken sürekli, şiddeti değişen titreşim olsun mu. */
    val zenDalgaTitresimi: Boolean = true,

    // Otomatik zikir / metronom (bkz. gorunum/OtomatikGorunum.kt, veri/Ritim.kt)
    val otomatikTempo: Float = 60f,
    val otomatikHizlanma: Boolean = false,
    val otomatikVarisTempo: Float = 110f,
    /** Hızlanmanın varış temposuna kaç dakikada ulaşacağı. */
    val otomatikHizlanmaDakika: Float = 5f,
    /** Otomatik modda ses çalsın mı. Elle çekerken kullanılan `sesAcik`tan ayrıdır:
     *  camide yalnız titreşim, araçta yalnız ses istenebilir. */
    val otomatikSes: Boolean = true,
    /** Otomatik modda titreşim olsun mu. */
    val otomatikTitresim: Boolean = true
)
