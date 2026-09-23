package com.ozden.zikir.gorunum

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.abs

/**
 * Parmağın **bastırma gücünü** de bildiren dokunma alanı —
 * `Gorunum/CarkGorunum.swift`'teki `BasincliAlan` (`UIViewRepresentable`)
 * karşılığı. Compose'un yüksek seviyeli `pointerInput`/drag jestleri basınç
 * değeri vermiyor; ham `MotionEvent`e inmek gerekiyor.
 *
 * ## Basınç nasıl ölçülür
 *
 * Android'de iOS'un 3D Touch'ına denk gerçek bir kuvvet sensörü neredeyse
 * hiçbir cihazda yok; [MotionEvent.getPressure] çoğu ekranda sabit `1.0`
 * döner. Asıl işe yarayan sinyal **temas alanı** ([MotionEvent.getSize] —
 * cihazın algılayabildiği azami alana göre 0..1 normalize edilmiş): parmak
 * bastırıldıkça deri yayılır, temas elipsi büyür. Bu yüzden birincil sinyal
 * `getSize()`; o hep sıfırsa `getPressure()`e düşülür, o da yoksa 0,5 kabul
 * edilir. (iOS'ta majorRadius'a karşılık gelen bu yol — cihazlar arası
 * tutarlılığı gerçek donanımda ayrıca sınamak gerekir.)
 */
@Composable
fun BasincliAlan(
    modifier: Modifier = Modifier,
    basti: (basinc: Float) -> Unit,
    hareket: (fark: Float, toplam: Float, basinc: Float) -> Unit,
    birakti: (hiz: Float, basinc: Float) -> Unit,
    uzunBasti: () -> Unit,
    basmaDurumu: (acik: Boolean) -> Unit,
    uzunBasmaSuresiMs: Long = 900
) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            BasincliView(context).also { view ->
                view.basti = basti
                view.hareket = hareket
                view.birakti = birakti
                view.uzunBasti = uzunBasti
                view.basmaDurumu = basmaDurumu
                view.uzunBasmaSuresiMs = uzunBasmaSuresiMs
            }
        },
        update = { view ->
            view.basti = basti
            view.hareket = hareket
            view.birakti = birakti
            view.uzunBasti = uzunBasti
            view.basmaDurumu = basmaDurumu
            view.uzunBasmaSuresiMs = uzunBasmaSuresiMs
        }
    )
}

private class BasincliView(context: Context) : View(context) {
    var basti: ((Float) -> Unit)? = null
    var hareket: ((Float, Float, Float) -> Unit)? = null
    var birakti: ((Float, Float) -> Unit)? = null
    var uzunBasti: (() -> Unit)? = null
    var basmaDurumu: ((Boolean) -> Unit)? = null
    var uzunBasmaSuresiMs: Long = 900

    private data class Ornek(val y: Float, val zamanNano: Long)

    private var baslangicX = 0f
    private var baslangicY = 0f
    private var sonY = 0f
    /** Hız için son birkaç örnek; tek fark üzerinden hesaplamak gürültülü olur. */
    private val ornekler = mutableListOf<Ornek>()
    private var kaydi = false
    private val isleyici = Handler(Looper.getMainLooper())
    private var uzunBasmaGorevi: Runnable? = null

    private fun basinc(event: MotionEvent): Float {
        val boyut = event.getSize(0)
        if (boyut > 0f) return boyut.coerceIn(0f, 1f)
        val basinc = event.getPressure(0)
        if (basinc > 0f && basinc < 1f) return basinc
        return 0.5f
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                baslangicX = event.x
                baslangicY = event.y
                sonY = event.y
                ornekler.clear()
                ornekler.add(Ornek(event.y, System.nanoTime()))
                kaydi = false
                basti?.invoke(basinc(event))
                basmaDurumu?.invoke(true)

                uzunBasmaGorevi?.let { isleyici.removeCallbacks(it) }
                val gorev = Runnable { if (!kaydi) uzunBasti?.invoke() }
                uzunBasmaGorevi = gorev
                isleyici.postDelayed(gorev, uzunBasmaSuresiMs)
            }

            MotionEvent.ACTION_MOVE -> {
                val fark = event.y - sonY
                sonY = event.y

                ornekler.add(Ornek(event.y, System.nanoTime()))
                if (ornekler.size > 6) ornekler.removeAt(0)

                // Tolerans bilerek geniş: parmak basılı tutulurken azıcık oynar,
                // dar olursa çıkış hareketi çoğu zaman iptal olur.
                if (abs(event.y - baslangicY) > 30 || abs(event.x - baslangicX) > 30) {
                    if (!kaydi) basmaDurumu?.invoke(false)
                    kaydi = true
                    uzunBasmaGorevi?.let { isleyici.removeCallbacks(it) }
                }
                hareket?.invoke(fark, event.y - baslangicY, basinc(event))
            }

            MotionEvent.ACTION_UP -> {
                uzunBasmaGorevi?.let { isleyici.removeCallbacks(it) }
                basmaDurumu?.invoke(false)
                var hiz = 0f
                val ilk = ornekler.firstOrNull()
                val son = ornekler.lastOrNull()
                if (ilk != null && son != null) {
                    val sureSn = (son.zamanNano - ilk.zamanNano) / 1_000_000_000f
                    if (sureSn > 0.004f) hiz = (son.y - ilk.y) / sureSn
                }
                birakti?.invoke(hiz, basinc(event))
                ornekler.clear()
            }

            MotionEvent.ACTION_CANCEL -> {
                uzunBasmaGorevi?.let { isleyici.removeCallbacks(it) }
                basmaDurumu?.invoke(false)
                birakti?.invoke(0f, 0.5f)
                ornekler.clear()
            }
        }
        return true
    }
}
