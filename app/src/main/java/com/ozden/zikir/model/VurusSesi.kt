package com.ozden.zikir.model

import kotlinx.serialization.Serializable

/**
 * Zikir çekerken duyulan ses.
 *
 * İki aile var ve ikisi de **hazır dosya**dır; uygulama çalışma anında ses
 * sentezlemez (iOS'taki "kendi sesini kur" seçeneği bu sürümde yok).
 *
 * * **Kayıtlar** — gerçek kayıtlardan ayrılmış tek tek vuruşlar. Ham dosyalar
 *   uzun ve çok vuruşluydu (bir zippo kaydı açma, çakma ve kapamayı birden
 *   içeriyordu); `arac/ses_bol.py` enerji zarfından darbeleri bulup ayırdı.
 * * **Sentezlenmiş** — `arac/ses_uret.py` ile çevrimdışı üretilip dosyaya
 *   yazıldı: davullarda dairesel membranın Bessel kip oranları ve vuruş
 *   anındaki perde düşüşü, tel çalgılarda Karplus-Strong, tespih tanesinde
 *   kip sentezi.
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
    KAYIT_POP, KAYIT_POP2,
    // Çevrimdışı sentezlenmiş
    TESPIH, OLTU, ZIPPO, DARBUKA_TEK, DARBUKA_DUM, BENDIR, DAVUL, UD, KANUN;

    val kayitMi: Boolean get() = name.startsWith("KAYIT_")

    val baslik: String get() = when (this) {
        KAYIT_TESPIH     -> "Tespih (kayıt)"
        KAYIT_TESPIH2    -> "Tespih 2 (kayıt)"
        KAYIT_ZIPPO      -> "Zippo (kayıt)"
        KAYIT_ZIPPO2     -> "Zippo kapak (kayıt)"
        KAYIT_ZIPPO3     -> "Zippo 3 (kayıt)"
        KAYIT_ZIPPO4     -> "Zippo 4 (kayıt)"
        KAYIT_CAKMAK     -> "Çakmak (kayıt)"
        KAYIT_TAS        -> "Taş (kayıt)"
        KAYIT_TAS2       -> "Taş 2 (kayıt)"
        KAYIT_TAS_KAYMA  -> "Taş kayması (kayıt)"
        KAYIT_TAS_KAYMA2 -> "Taş kayması 2 (kayıt)"
        KAYIT_DISLI      -> "Dişli (kayıt)"
        KAYIT_DISLI2     -> "Dişli 2 (kayıt)"
        KAYIT_DISLI3     -> "Dişli 3 (kayıt)"
        KAYIT_DISLI4     -> "Dişli 4 (kayıt)"
        KAYIT_CARK       -> "Çark (kayıt)"
        KAYIT_CARK2      -> "Çark 2 (kayıt)"
        KAYIT_KANAT      -> "Kanat (kayıt)"
        KAYIT_KANAT2     -> "Kanat 2 (kayıt)"
        KAYIT_POP        -> "Pop (kayıt)"
        KAYIT_POP2       -> "Pop 2 (kayıt)"
        TESPIH           -> "Tespih tanesi (sentez)"
        OLTU             -> "Oltu taşı (sentez)"
        ZIPPO            -> "Zippo (sentez)"
        DARBUKA_TEK      -> "Darbuka — tek (sentez)"
        DARBUKA_DUM      -> "Darbuka — düm (sentez)"
        BENDIR           -> "Bendir (sentez)"
        DAVUL            -> "Ramazan davulu (sentez)"
        UD               -> "Ud (sentez)"
        KANUN            -> "Kanun (sentez)"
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
        TESPIH           -> "Sıkıştırılmış tane; kısa, orta tiz."
        OLTU             -> "Siyah kehribar; daha tok ve biraz uzun."
        ZIPPO            -> "İnce çelik kapak; parlak ve çınlayan."
        DARBUKA_TEK      -> "Kenara vuruş; keskin ve kısa."
        DARBUKA_DUM      -> "Ortaya vuruş; derin ve tok."
        BENDIR           -> "Çerçeve davul; altındaki telin vızıltısıyla."
        DAVUL            -> "Büyük davul, keçe tokmak; derin."
        UD               -> "Naylon tel, geniş ahşap gövde; sıcak."
        KANUN            -> "Üç telli koro; metalik parıltılı."
    }

    companion object {
        val kayitlar: List<VurusSesi> get() = entries.filter { it.kayitMi }
        val sentezler: List<VurusSesi> get() = entries.filter { !it.kayitMi }
    }
}
