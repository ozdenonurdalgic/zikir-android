package com.ozden.zikir.gorunum

import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import java.util.WeakHashMap

/**
 * Bu ekran görünürken telefon uyku moduna geçmesin.
 *
 * ## Neden doğrudan `keepScreenOn = true/false` değil
 *
 * Bütün ekranlar aynı `View`'ı paylaşıyor. Gezinme animasyonu sırasında yeni
 * ekran önce açılıyor, eskisi animasyon bitince kapanıyor. Her ekran kapanırken
 * `keepScreenOn = false` yazarsa, sayaçtan zen/çark/otomatik moda geçişte sayacın
 * geç gelen kapanışı yeni ekranın isteğini siliyor ve ekran birkaç saniye sonra
 * sönüyordu. Bu yüzden istekler sayılıyor: son istek kalkana kadar ekran açık.
 */
@Composable
fun EkraniUyanikTut(acik: Boolean = true) {
    val gorunum = LocalView.current
    DisposableEffect(gorunum, acik) {
        if (!acik) return@DisposableEffect onDispose {}
        UyanikIstekleri.ekle(gorunum)
        onDispose { UyanikIstekleri.cikar(gorunum) }
    }
}

private object UyanikIstekleri {
    private val sayilar = WeakHashMap<View, Int>()

    fun ekle(gorunum: View) {
        sayilar[gorunum] = (sayilar[gorunum] ?: 0) + 1
        gorunum.keepScreenOn = true
    }

    fun cikar(gorunum: View) {
        val kalan = ((sayilar[gorunum] ?: 1) - 1).coerceAtLeast(0)
        sayilar[gorunum] = kalan
        gorunum.keepScreenOn = kalan > 0
    }
}
