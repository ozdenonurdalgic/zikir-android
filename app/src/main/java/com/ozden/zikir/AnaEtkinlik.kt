package com.ozden.zikir

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import com.ozden.zikir.gorunum.KokGorunum
import com.ozden.zikir.model.ZikirTemasi
import com.ozden.zikir.veri.ZikirDepo

class AnaEtkinlik : ComponentActivity() {

    private val depo: ZikirDepo by viewModels()

    override fun onCreate(durum: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(durum)
        setContent {
            val tema = depo.ayarlar.tema
            ZikirTemasi(tema) {
                KokGorunum(depo)
            }
        }
    }

    override fun onStop() {
        super.onStop()
        depo.acikOturumlariKapat()
        depo.kaydetHemen()
    }
}
