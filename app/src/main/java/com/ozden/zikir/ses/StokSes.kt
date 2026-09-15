package com.ozden.zikir.ses

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.ozden.zikir.R
import com.ozden.zikir.model.Ayarlar
import com.ozden.zikir.model.VurusSesi

/**
 * Hazır ses kayıtlarını çalar.
 *
 * ## Neden [SoundPool], [android.media.MediaPlayer] değil
 *
 * Zikir çekerken ses, parmağın değdiği anda duyulmalı. `MediaPlayer` her çalma
 * için dosyayı açıp çözer; ilk vuruşta gözle görülür bir gecikme olur ve hızlı
 * çekilirken üst üste binen sesler için ayrı ayrı örnek gerekir. `SoundPool`
 * ise kısa örnekleri **önceden çözüp bellekte tutar** ve aynı örneği birden çok
 * kez, üst üste çalabilir — tam olarak bu işin gerektirdiği şey.
 *
 * ## Yükleme neden peşin yapılıyor
 *
 * `SoundPool.load` eşzamansızdır: dosya çözülmeden `play` çağrılırsa ses hiç
 * çıkmaz, hata da vermez. Bu yüzden seçili ses değişir değişmez yüklenir ve
 * `setOnLoadCompleteListener` ile hazır olduğu işaretlenir; hazır değilken
 * çalma isteği sessizce yutulur (ilk bir iki vuruş sessiz kalabilir, ama
 * ses hiç gelmemesinden iyidir).
 *
 * Ses dosyaları `res/raw` altında sıkıştırılmamış WAV olarak duruyor: kısa
 * örneklerde çözme gecikmesi istenmiyor.
 */
object StokSes {

    /** Aynı anda üst üste binebilecek en fazla ses. */
    private const val AKIS_SAYISI = 8

    private var havuz: SoundPool? = null
    private var yuklenenSes: VurusSesi? = null
    private var ornekID: Int = 0
    private var hazir = false

    private fun havuzuKur(): SoundPool {
        havuz?.let { return it }
        val nitelikler = AudioAttributes.Builder()
            // GAME: kısa, gecikmesiz efektler için uygun yol. MUSIC olsaydı
            // sistem uzun çalma varsayıp tamponu büyütebilirdi.
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val yeni = SoundPool.Builder()
            .setMaxStreams(AKIS_SAYISI)
            .setAudioAttributes(nitelikler)
            .build()
        yeni.setOnLoadCompleteListener { _, _, durum -> hazir = (durum == 0) }
        havuz = yeni
        return yeni
    }

    /** Seçili sesi belleğe alır. Ayar değiştiğinde ve ekran açılırken çağrılır. */
    fun hazirla(baglam: Context, ayarlar: Ayarlar) {
        if (!ayarlar.sesAcik) return
        val ses = ayarlar.vurusSesi
        if (ses == yuklenenSes && hazir) return

        val h = havuzuKur()
        if (ornekID != 0) h.unload(ornekID)
        hazir = false
        yuklenenSes = ses
        ornekID = h.load(baglam, kaynak(ses), 1)
    }

    /** Bir vuruş çalar. Ses kapalıysa ya da örnek henüz yüklenmediyse sessizdir. */
    fun cal(ayarlar: Ayarlar) {
        if (!ayarlar.sesAcik) return
        val h = havuz ?: return
        if (!hazir || ornekID == 0) return
        val seviye = ayarlar.sesSeviyesi.coerceIn(0f, 1f)
        h.play(ornekID, seviye, seviye, 1, 0, 1f)
    }

    /** Ayarlar ekranındaki önizleme: ses kapalıyken de duyulur. */
    fun onizle(baglam: Context, ayarlar: Ayarlar) {
        val zorla = ayarlar.copy(sesAcik = true)
        hazirla(baglam, zorla)
        // Yükleme eşzamansız olduğu için, hazır olunca çalması adına
        // dinleyiciye bir kerelik çalma bağlanır.
        val h = havuzuKur()
        h.setOnLoadCompleteListener { havuz2, id, durum ->
            hazir = (durum == 0)
            if (durum == 0 && id == ornekID) {
                val seviye = zorla.sesSeviyesi.coerceIn(0f, 1f)
                havuz2.play(id, seviye, seviye, 1, 0, 1f)
            }
        }
        if (hazir) cal(zorla)
    }

    /** Ekranlar kapanırken. Havuz bırakılmaz: sekmeler arasında dolaşırken
     *  her seferinde yeniden yüklemek gereksiz gecikme yaratır. */
    fun birak() {
        havuz?.release()
        havuz = null
        yuklenenSes = null
        ornekID = 0
        hazir = false
    }

    private fun kaynak(ses: VurusSesi): Int = when (ses) {
        VurusSesi.KAYIT_TESPIH     -> R.raw.kayit_tespih
        VurusSesi.KAYIT_TESPIH2    -> R.raw.kayit_tespih2
        VurusSesi.KAYIT_ZIPPO      -> R.raw.kayit_zippo
        VurusSesi.KAYIT_ZIPPO2     -> R.raw.kayit_zippo2
        VurusSesi.KAYIT_ZIPPO3     -> R.raw.kayit_zippo3
        VurusSesi.KAYIT_ZIPPO4     -> R.raw.kayit_zippo4
        VurusSesi.KAYIT_CAKMAK     -> R.raw.kayit_cakmak
        VurusSesi.KAYIT_TAS        -> R.raw.kayit_tas
        VurusSesi.KAYIT_TAS2       -> R.raw.kayit_tas2
        VurusSesi.KAYIT_TAS_KAYMA  -> R.raw.kayit_tas_kayma
        VurusSesi.KAYIT_TAS_KAYMA2 -> R.raw.kayit_tas_kayma2
        VurusSesi.KAYIT_DISLI      -> R.raw.kayit_disli
        VurusSesi.KAYIT_DISLI2     -> R.raw.kayit_disli2
        VurusSesi.KAYIT_DISLI3     -> R.raw.kayit_disli3
        VurusSesi.KAYIT_DISLI4     -> R.raw.kayit_disli4
        VurusSesi.KAYIT_CARK       -> R.raw.kayit_cark
        VurusSesi.KAYIT_CARK2      -> R.raw.kayit_cark2
        VurusSesi.KAYIT_KANAT      -> R.raw.kayit_kanat
        VurusSesi.KAYIT_KANAT2     -> R.raw.kayit_kanat2
        VurusSesi.KAYIT_POP        -> R.raw.kayit_pop
        VurusSesi.KAYIT_POP2       -> R.raw.kayit_pop2
        VurusSesi.TESPIH           -> R.raw.tespih_tanesi
        VurusSesi.OLTU             -> R.raw.oltu_tasi
        VurusSesi.ZIPPO            -> R.raw.zippo
        VurusSesi.DARBUKA_TEK      -> R.raw.darbuka_tek
        VurusSesi.DARBUKA_DUM      -> R.raw.darbuka_dum
        VurusSesi.BENDIR           -> R.raw.bendir
        VurusSesi.DAVUL            -> R.raw.ramazan_davulu
        VurusSesi.UD               -> R.raw.ud
        VurusSesi.KANUN            -> R.raw.kanun
    }
}
