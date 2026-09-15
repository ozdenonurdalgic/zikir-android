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

    /** Kaç zikirde bir doruk sayılsın (0 = kapalı). Sayımın kendi kavramı;
     *  titreşim motoru çıkarıldı ama doruk hâlâ ses için kullanılıyor. */
    val dorukAraligi: Int = 33,

    // Sayaç ekranı
    val kalaniGoster: Boolean = false,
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
