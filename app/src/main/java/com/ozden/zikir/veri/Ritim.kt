package com.ozden.zikir.veri

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Zikri belirlenen tempoda kendiliğinden süren ritim motoru —
 * `Depo/Ritim.swift`'in Android karşılığı. Otomatik zikir ekranı kullanır.
 *
 * ## Zamanlama neden sabit aralıklı `delay()` ile yapılmıyor
 *
 * Her turda "60/tempo saniye bekle" demek, o turun kendi işleme süresini
 * (durum güncellemesi, titreşim/ses tetikleme) bir sonraki aralığa ekler;
 * hata birikir. Dakikada 60 vuruşta birkaç milisaniyelik gecikme bile yarım
 * saatte duyulur bir kaymaya döner — metronomun affetmediği tek şey budur.
 *
 * Burada her vuruşun vakti **bir önceki vuruşun planlanmış vaktine**
 * eklenerek bulunur (mutlak çapa, `System.nanoTime()` tabanlı): tek tek
 * vuruşlarda sapma olsa bile toplamda kayma birikmez.
 *
 * ## Sınır
 *
 * Motor yalnızca ekran önplandayken (composition canlıyken) çalışır — arkaya
 * atılan bir coroutine scope'unda `delay()` sistem tarafından geciktirilebilir
 * ama Android bunu Doze/arka plan kısıtlamalarıyla zaten sınırlıyor; ekranın
 * kapanmaması `ekranAcikKalsin`'i true tutan görünüm tarafında ayarlanıyor.
 */
class Ritim {
    companion object {
        /** Vuruş/dakika sınırları. Alt uç tefekkürle çekilen ağır zikir, üst uç
         *  hızlı tesbihat içindir. */
        const val EN_DUSUK_TEMPO = 20.0
        const val EN_YUKSEK_TEMPO = 200.0

        /** Güvenlik freni: kimse durdurmazsa bu süre dolunca kendiliğinden durur. */
        private const val EN_FAZLA_SURE_SANIYE = 45.0 * 60

        private fun kirp(tempo: Double): Double = tempo.coerceIn(EN_DUSUK_TEMPO, EN_YUKSEK_TEMPO)
    }

    var calisiyor by mutableStateOf(false)
        private set
    var vurusSayisi by mutableIntStateOf(0)
        private set

    /** O anki tempo (vuruş/dakika); hızlanma açıkken her vuruşta değişir. */
    var anlikTempo by mutableFloatStateOf(60f)
        private set

    /** Her vuruşta çağrılır. `false` dönerse ritim durur (hedefe varmak gibi). */
    var vurus: (() -> Boolean)? = null

    private val kapsam = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())
    private var gorev: Job? = null

    private var sonrakiVakitNano: Long = 0
    private var baslangicTempo = 60.0
    private var varisTempo = 60.0
    private var hizlanmaSuresi = 0.0
    private var gecenSure = 0.0

    // ------------------------------------------------------------ başlat/durdur

    /**
     * @param tempo başlangıç temposu (vuruş/dakika).
     * @param varis hızlanmanın ulaşacağı tempo. `null` ise tempo sabit kalır.
     * @param hizlanmaSuresi varış temposuna kaç saniyede çıkılacağı.
     */
    fun baslat(tempo: Double, varis: Double? = null, hizlanmaSuresi: Double = 0.0) {
        durdur()

        baslangicTempo = kirp(tempo)
        varisTempo = kirp(varis ?: tempo)
        this.hizlanmaSuresi = hizlanmaSuresi.coerceAtLeast(0.0)
        anlikTempo = baslangicTempo.toFloat()
        gecenSure = 0.0
        vurusSayisi = 0
        calisiyor = true

        gorev = kapsam.launch {
            // İlk vuruş için kısa bir nefes payı: parmak düğmeden kalkmadan başlamasın.
            sonrakiVakitNano = System.nanoTime() + 250_000_000L
            while (isActive && calisiyor) {
                val bekleMs = (sonrakiVakitNano - System.nanoTime()) / 1_000_000L
                if (bekleMs > 0) delay(bekleMs)
                if (!calisiyor) break
                vurusZamani()
            }
        }
    }

    fun durdur() {
        gorev?.cancel()
        gorev = null
        calisiyor = false
    }

    /** Ekran kapanırken çağrılır — arka plan görevini de bitirir. */
    fun serbestBirak() {
        durdur()
        kapsam.cancel()
    }

    /** Tempoyu çalışırken değiştirir; ritim kesilmez, sıradaki vuruştan
     *  itibaren yeni aralık geçerli olur. */
    fun tempoDegistir(tempo: Double) {
        baslangicTempo = kirp(tempo)
        if (hizlanmaSuresi == 0.0) varisTempo = baslangicTempo
        if (!calisiyor) anlikTempo = baslangicTempo.toFloat()
    }

    // ------------------------------------------------------------------ vuruş

    private fun vurusZamani() {
        if (!calisiyor) return

        vurusSayisi++
        val devam = vurus?.invoke() ?: true

        gecenSure += 60.0 / anlikTempo.coerceAtLeast(1f)

        if (!devam || gecenSure >= EN_FAZLA_SURE_SANIYE) {
            durdur()
            return
        }

        // Hızlanma: geçen süreye göre başlangıç temposundan varış temposuna
        // doğrusal geçiş. Tekkede zikrin yavaştan başlayıp açılması gibi.
        anlikTempo = if (hizlanmaSuresi > 0) {
            val oran = (gecenSure / hizlanmaSuresi).coerceAtMost(1.0)
            (baslangicTempo + (varisTempo - baslangicTempo) * oran).toFloat()
        } else {
            baslangicTempo.toFloat()
        }

        // Mutlak çapa: bir sonraki vuruşun vakti "şimdi"ye değil, bu vuruşun
        // planlanmış vaktine eklenir. Kayma böylece birikmez.
        sonrakiVakitNano += (60.0 / anlikTempo * 1_000_000_000L).toLong()
    }
}
