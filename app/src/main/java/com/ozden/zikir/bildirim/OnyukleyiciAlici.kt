package com.ozden.zikir.bildirim

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Cihaz yeniden başladığında bütün alarmları söker — `AlarmManager`'ın
 * kurduğu alarmlar yeniden başlatmayı atlatmaz. Bildirim kanalını da burada
 * yeniden oluşturuyoruz: kanal zaten varsa [Hatirlatmalar.kanalOlustur]
 * sessizce hiçbir şey yapmaz, uygulama hiç açılmadan da hatırlatmalar
 * çalışabilsin diye.
 */
class OnyukleyiciAlici : BroadcastReceiver() {
    override fun onReceive(baglam: Context, niyet: Intent) {
        if (niyet.action != Intent.ACTION_BOOT_COMPLETED) return
        Hatirlatmalar.kanalOlustur(baglam)
        val hatirlaticilar = Hatirlatmalar.hatirlaticilariOku(baglam)
        Hatirlatmalar.tumunuKur(baglam, hatirlaticilar)
    }
}
