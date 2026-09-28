package com.ozden.zikir.ses

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.ozden.zikir.model.VurusSesi

/**
 * Taş çarkın sesi: dişten dişe geçerken çalan kayıt.
 *
 * [StokSes] tek bir örnek tutuyor (kullanıcının genel vuruş sesi) ve genel
 * ses anahtarına bağlı. Çarkın sesi ondan bağımsız olmalı — varsayılan olarak
 * açık ve kendi seçimi var — bu yüzden ayrı küçük bir havuz.
 */
object CarkSesi {

    private var havuz: SoundPool? = null
    private var yuklenen: VurusSesi? = null
    private var ornekID = 0
    private var hazir = false
    /** Yüklenince bir kez çalınsın mı (önizleme). */
    private var bekleyenSeviye: Float? = null

    private fun havuzuKur(): SoundPool {
        havuz?.let { return it }
        val nitelikler = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val yeni = SoundPool.Builder().setMaxStreams(4).setAudioAttributes(nitelikler).build()
        yeni.setOnLoadCompleteListener { h, id, durum ->
            if (id != ornekID) return@setOnLoadCompleteListener
            hazir = durum == 0
            val s = bekleyenSeviye
            bekleyenSeviye = null
            if (hazir && s != null) h.play(id, s, s, 1, 0, 1f)
        }
        havuz = yeni
        return yeni
    }

    fun hazirla(baglam: Context, ses: VurusSesi?) {
        if (ses == null || (ses == yuklenen && ornekID != 0)) return
        val h = havuzuKur()
        if (ornekID != 0) h.unload(ornekID)
        hazir = false
        yuklenen = ses
        ornekID = h.load(baglam, StokSes.kaynak(ses), 1)
    }

    fun cal(ses: VurusSesi?, seviye: Float) {
        if (ses == null || ses != yuklenen || !hazir) return
        val s = seviye.coerceIn(0f, 1f)
        havuz?.play(ornekID, s, s, 1, 0, 1f)
    }

    /** Seçim yapılırken bir kez dinlet; henüz yüklenmediyse yüklenince çalar. */
    fun onizle(baglam: Context, ses: VurusSesi?, seviye: Float) {
        if (ses == null) return
        if (ses == yuklenen && hazir) { cal(ses, seviye); return }
        bekleyenSeviye = seviye.coerceIn(0f, 1f)
        hazirla(baglam, ses)
    }
}
