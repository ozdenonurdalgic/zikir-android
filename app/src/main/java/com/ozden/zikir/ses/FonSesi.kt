package com.ozden.zikir.ses

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import com.ozden.zikir.R
import com.ozden.zikir.model.ArkaSes

/**
 * Bütün modlarda fonda dönen ses (yağmur, kuş) — iOS'taki
 * `StokSesCalar.fonIste/fonBirak`ın karşılığı.
 *
 * Her ekran görünürken sesi **ister**, kaybolurken **bırakır**; ses son istek
 * kalkınca susar. Gezinmede yeni ekran eskisi kapanmadan açıldığı için
 * sayaçtan zen'e geçerken ses kesilmez, dönünce de sürer.
 *
 * Kayıtlar dikişsiz döngü olacak şekilde üretildi; `MediaPlayer` sonsuz
 * tekrarda çalar.
 */
object FonSesi {

    private var calar: MediaPlayer? = null
    private var calan: ArkaSes? = null
    private var istekler = 0
    private var duraklatildi = false

    fun iste(baglam: Context, ses: ArkaSes, seviye: Float) {
        istekler += 1
        degistir(baglam, ses, seviye)
    }

    fun birak() {
        istekler = (istekler - 1).coerceAtLeast(0)
        if (istekler == 0) durdur()
    }

    /** Seçim sayfasından: sesi değiştirir (ya da kapatır), istek sayısına dokunmaz. */
    fun degistir(baglam: Context, ses: ArkaSes, seviye: Float) {
        val kaynak = kaynak(ses)
        if (kaynak == null) { durdur(); return }
        if (calan != ses || calar == null) {
            durdur()
            calar = runCatching {
                MediaPlayer.create(
                    baglam.applicationContext, kaynak,
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                    0
                )
            }.getOrNull()?.apply { isLooping = true }
            calan = ses
        }
        seviye(seviye)
        if (!duraklatildi) calar?.let { if (!it.isPlaying) it.start() }
    }

    fun seviye(seviye: Float) {
        val s = seviye.coerceIn(0f, 1f)
        calar?.setVolume(s, s)
    }

    /** Uygulama arka plana geçti (metronom sürmüyorsa): sustur, kaldığı yerde dursun. */
    fun duraklat() {
        duraklatildi = true
        calar?.let { if (it.isPlaying) it.pause() }
    }

    /** Uygulama öne geldi. */
    fun surdur() {
        duraklatildi = false
        if (istekler > 0) calar?.let { if (!it.isPlaying) it.start() }
    }

    private fun durdur() {
        calar?.release()
        calar = null
        calan = null
    }

    private fun kaynak(ses: ArkaSes): Int? = when (ses) {
        ArkaSes.KAPALI -> null
        ArkaSes.YAGMUR -> R.raw.fon_yagmur
        ArkaSes.KUS -> R.raw.fon_kus
    }
}
