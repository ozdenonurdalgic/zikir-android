package com.ozden.zikir.bildirim

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Bir hatırlatıcı alarmı çaldığında sistemin çağırdığı alıcı. */
class HatirlaticiAlici : BroadcastReceiver() {
    override fun onReceive(baglam: Context, niyet: Intent) {
        val hatirlaticiID = niyet.getStringExtra("hatirlaticiID") ?: return
        val gun = niyet.getIntExtra("gun", 0)
        Hatirlatmalar.atesle(baglam, hatirlaticiID, gun)
    }
}
