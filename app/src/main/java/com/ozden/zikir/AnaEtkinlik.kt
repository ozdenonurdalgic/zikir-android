package com.ozden.zikir

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import com.ozden.zikir.bildirim.Hatirlatmalar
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

    override fun onResume() {
        super.onResume()
        // Hatırlatmalar burada tazelenir: kullanıcı Android ayarlarından bildirim
        // iznini değiştirmiş olabilir, ya da uygulama hiç açılmadan geçen sürede
        // düzenlenmiş/silinmiş bir hatırlatıcının eski alarmı hâlâ bekliyor olabilir.
        Hatirlatmalar.kanalOlustur(this)
        Hatirlatmalar.tumunuKur(this, depo.hatirlaticilar)
    }

    override fun onStop() {
        super.onStop()
        depo.acikOturumlariKapat()
        depo.kaydetHemen()
    }
}
