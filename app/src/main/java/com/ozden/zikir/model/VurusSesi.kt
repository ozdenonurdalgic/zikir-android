package com.ozden.zikir.model

import kotlinx.serialization.Serializable

/**
 * Zikir çekerken duyulan ses.
 *
 * Hepsi **gerçek kayıt**tır; uygulamada ses sentezi yoktur. Ham dosyalar uzun
 * ve çok vuruşluydu (bir zippo kaydı açma, çakma ve kapamayı birden
 * içeriyordu); `arac/ses_bol.py` enerji zarfından tek tek darbeleri bulup
 * ayırdı, her kayıttan en temizlerini seçti ve hepsini aynı tepe seviyesine
 * getirdi.
 */
@Serializable
enum class VurusSesi {
    // Gerçek kayıtlardan ayrılmış vuruşlar
    KAYIT_TESPIH, KAYIT_TESPIH2,
    KAYIT_ZIPPO, KAYIT_ZIPPO2, KAYIT_ZIPPO3, KAYIT_ZIPPO4,
    KAYIT_CAKMAK,
    KAYIT_TAS, KAYIT_TAS2, KAYIT_TAS_KAYMA, KAYIT_TAS_KAYMA2,
    KAYIT_DISLI, KAYIT_DISLI2, KAYIT_DISLI3, KAYIT_DISLI4,
    KAYIT_CARK, KAYIT_CARK2,
    KAYIT_KANAT, KAYIT_KANAT2,
    KAYIT_POP, KAYIT_POP2;

    val baslik: String get() = when (this) {
        KAYIT_TESPIH     -> "Tespih"
        KAYIT_TESPIH2    -> "Tespih 2"
        KAYIT_ZIPPO      -> "Zippo"
        KAYIT_ZIPPO2     -> "Zippo kapak"
        KAYIT_ZIPPO3     -> "Zippo 3"
        KAYIT_ZIPPO4     -> "Zippo 4"
        KAYIT_CAKMAK     -> "Çakmak"
        KAYIT_TAS        -> "Taş"
        KAYIT_TAS2       -> "Taş 2"
        KAYIT_TAS_KAYMA  -> "Taş kayması"
        KAYIT_TAS_KAYMA2 -> "Taş kayması 2"
        KAYIT_DISLI      -> "Dişli"
        KAYIT_DISLI2     -> "Dişli 2"
        KAYIT_DISLI3     -> "Dişli 3"
        KAYIT_DISLI4     -> "Dişli 4"
        KAYIT_CARK       -> "Çark"
        KAYIT_CARK2      -> "Çark 2"
        KAYIT_KANAT      -> "Kanat"
        KAYIT_KANAT2     -> "Kanat 2"
        KAYIT_POP        -> "Pop"
        KAYIT_POP2       -> "Pop 2"
    }

    val aciklama: String get() = when (this) {
        KAYIT_TESPIH, KAYIT_TESPIH2 -> "Gerçek tespih kaydından ayrılmış tek tane."
        KAYIT_ZIPPO, KAYIT_ZIPPO3, KAYIT_ZIPPO4 -> "Gerçek zippo kaydından; çelik kapak."
        KAYIT_ZIPPO2     -> "Zippo kapağının kapanışı."
        KAYIT_CAKMAK     -> "Çakmak taşı; kısa ve kuru."
        KAYIT_TAS, KAYIT_TAS2 -> "Taş düşmesi kaydından tek darbe."
        KAYIT_TAS_KAYMA, KAYIT_TAS_KAYMA2 -> "Taşın taşa sürtmesi; biraz daha uzun."
        KAYIT_DISLI, KAYIT_DISLI2, KAYIT_DISLI3, KAYIT_DISLI4 -> "Mekanik dişli tıkı; net ve kısa."
        KAYIT_CARK, KAYIT_CARK2 -> "Bisiklet çarkı; tırtıllı ve kuru."
        KAYIT_KANAT, KAYIT_KANAT2 -> "Kanat çırpışı; yumuşak ve havalı."
        KAYIT_POP, KAYIT_POP2 -> "Yuvarlak, yumuşak pop."
    }

}
