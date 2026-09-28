package com.ozden.zikir.gorunum

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min

/**
 * Zikri belirlenen tempoda kendiliğinden süren ritim motoru —
 * `Depo/Ritim.swift`'in Android karşılığı.
 *
 * ## Zamanlama neden sabit bir `delay` döngüsüyle yapılmıyor
 *
 * Her turda sabit bir süre beklemek, ateşleme gecikmesini bir sonraki
 * vuruşun başlangıcına ekler; hata birikir. Burada her vuruşun vakti
 * **bir önceki vuruşun planlanmış vaktine** eklenerek bulunur (mutlak
 * çapa, nanosaniye cinsinden): tek tek vuruşlarda birkaç milisaniyelik
 * sapma olsa bile toplamda kayma olmaz.
 *
 * ## Arka plan
 *
 * Kendi eşyordam kapsamında çalıştığı için ekran görünmezken de vurur;
 * sürecin ölmemesini ve işlemcinin uyumamasını `bildirim/MetronomHizmeti`
 * sağlıyor. Durduğunda [durdu] haber verir ki hizmet de kapansın.
 */
class Ritim {

    companion object {
        /** Vuruş/dakika sınırları. */
        const val enDusukTempo = 20.0
        const val enYuksekTempo = 200.0

        /** Güvenlik freni: kimse durdurmazsa bu süre dolunca kendiliğinden durur. */
        private const val enFazlaSure = 45.0 * 60

        private fun kirp(tempo: Double) = tempo.coerceIn(enDusukTempo, enYuksekTempo)
    }

    var calisiyor by mutableStateOf(false)
        private set
    var vurusSayisi by mutableStateOf(0)
        private set
    /** O anki tempo (vuruş/dakika); hızlanma açıkken her vuruşta değişir. */
    var anlikTempo by mutableStateOf(60.0)
        private set

    /** Her vuruşta çağrılır. `false` dönerse ritim durur (hedefe varmak gibi). */
    var vurus: (() -> Boolean)? = null

    /** Ritim durunca çağrılır (kullanıcı, hedef, güvenlik süresi — hangisi olursa). */
    var durdu: (() -> Unit)? = null

    private val kapsam = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())
    private var gorev: Job? = null
    private var sonrakiVakitNano = 0L
    private var baslangicTempo = 60.0
    private var varisTempo = 60.0
    private var hizlanmaSuresi = 0.0
    private var gecenSure = 0.0

    /**
     * @param tempo başlangıç temposu (vuruş/dakika).
     * @param varis hızlanmanın ulaşacağı tempo. `null` ise tempo sabit kalır.
     * @param hizlanmaSuresi varış temposuna kaç saniyede çıkılacağı.
     */
    fun baslat(tempo: Double, varis: Double? = null, hizlanmaSuresi: Double = 0.0) {
        durdur()

        baslangicTempo = kirp(tempo)
        varisTempo = kirp(varis ?: tempo)
        this.hizlanmaSuresi = max(0.0, hizlanmaSuresi)
        anlikTempo = baslangicTempo
        gecenSure = 0.0
        vurusSayisi = 0
        calisiyor = true

        // İlk vuruş için kısa bir nefes payı: parmak düğmeden kalkmadan başlamasın.
        sonrakiVakitNano = System.nanoTime() + 250_000_000L

        gorev = kapsam.launch {
            while (isActive && calisiyor) {
                val kalanMs = (sonrakiVakitNano - System.nanoTime()) / 1_000_000
                if (kalanMs > 0) delay(kalanMs)
                if (!isActive || !calisiyor) break
                vurusZamani()
            }
        }
    }

    fun durdur() {
        gorev?.cancel()
        gorev = null
        val calisiyordu = calisiyor
        calisiyor = false
        if (calisiyordu) durdu?.invoke()
    }

    /** Tempoyu çalışırken değiştirir; ritim kesilmez, sıradaki vuruştan itibaren yeni aralık geçerli olur. */
    fun tempoDegistir(tempo: Double) {
        baslangicTempo = kirp(tempo)
        if (hizlanmaSuresi == 0.0) varisTempo = baslangicTempo
        if (!calisiyor) anlikTempo = baslangicTempo
    }

    private fun vurusZamani() {
        vurusSayisi += 1
        val devam = vurus?.invoke() ?: true

        gecenSure += 60.0 / max(1.0, anlikTempo)

        if (!devam || gecenSure >= enFazlaSure) {
            durdur()
            return
        }

        // Hızlanma: geçen süreye göre başlangıç temposundan varış temposuna
        // doğrusal geçiş.
        anlikTempo = if (hizlanmaSuresi > 0) {
            val oran = min(1.0, gecenSure / hizlanmaSuresi)
            baslangicTempo + (varisTempo - baslangicTempo) * oran
        } else {
            baslangicTempo
        }

        // Mutlak çapa: bir sonraki vuruşun vakti "şimdi"ye değil, bu vuruşun
        // planlanmış vaktine eklenir. Kayma böylece birikmez.
        sonrakiVakitNano += (60.0 / anlikTempo * 1_000_000_000L).toLong()
    }
}
