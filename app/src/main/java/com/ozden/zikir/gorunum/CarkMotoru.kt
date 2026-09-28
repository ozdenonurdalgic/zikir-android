package com.ozden.zikir.gorunum

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Ağır taş çarkın fiziği — `Gorunum/CarkGorunum.swift`'teki `CarkMotoru`nun
 * Android karşılığı; katsayılar ve adım birebir aynı.
 *
 * Çark hafif bir volan değil, **ağır bir taş**: döndürmek çaba istesin, zikir
 * savurup geçilen bir şey değil, ağır ağır itilen bir hareket olsun. Çevresi
 * 11 kalın dişe bölünmüş; her diş bir zikir.
 *
 * * **Parmak taşı doğrudan sürüklemez.** Parmakla taş arasında görünmez bir
 *   yay var: taş parmağı gecikerek izler. Parmak çok önüne geçerse kayar.
 * * **Kalkış direnci.** Duran taş yay belli bir gerilmeyi aşana kadar
 *   kıpırdamaz, sonra yerinden kopar.
 * * **Yüksek sürtünme.** Parmak kalkınca savrulma yok.
 * * **Diş kuyuları.** Taş her zaman bir dişin ortasına oturur.
 * * **Bir hamle, bir diş.** Parmak değdiği andan itibaren taş en fazla bir
 *   diş ilerleyebilir; diş geçildiği anda o dişin ortasına kilitlenir.
 *   İkinci diş için parmağın kalkıp yeniden değmesi gerekir.
 *
 * Katsayılar kullanıcının seçtiği [agirlik]tan (0 hafif … 1 ağır) türetiliyor;
 * iOS deposundaki `arac/tas_sim.py` aynı adımı çalıştırıp ölçer.
 *
 * Fizik `ilerle(dt)` ile dışarıdan (Compose'un `withFrameNanos` kare
 * döngüsünden) beslenir — bkz. [CarkGorunum]'daki `LaunchedEffect`.
 */
class CarkMotoru {

    companion object {
        /** Çevredeki diş sayısı — her diş bir zikir. */
        const val disSayisi = 11
        val adim: Double get() = 2 * PI / disSayisi
        const val enYuksekHiz = 9.0
        private const val oturmaSonumu = 20.0
        private const val SURTUNME_ADIMI = 0.05
    }

    /** 0 hafif … 1 ağır. */
    var agirlik = 0.6

    private val yay get() = 60 - 42 * agirlik
    private val yaySonumu get() = (1.0 + 0.8 * agirlik) * sqrt(yay)
    private val kopmaGerilmesi get() = 0.06 + 0.30 * agirlik
    private val kaymaPayi get() = kopmaGerilmesi + 0.7
    private val kuru get() = 1.2 + 2.8 * agirlik
    private val viskoz get() = 1.0 + 2.0 * agirlik
    private val kuyu get() = 5 + 3 * agirlik
    /** Taşın bir kuyuya yakalandığı hız. */
    private val yakalanmaHizi get() = 2 * sqrt(kuyu / disSayisi)

    var aci by mutableStateOf(0.0)
        private set
    var hiz by mutableStateOf(0.0)
        private set
    var parmakta by mutableStateOf(false)
        private set

    /** Bir diş geçtiğinde çağrılır: `+1` ileri, `-1` geri. */
    var disGecti: ((Int) -> Unit)? = null
    /** Duran taş parmakla yerinden koptu — itmeye başlandığı an. */
    var kalkti: (() -> Unit)? = null
    /** Taş kayarken her [SURTUNME_ADIMI] radyanda bir: avuçta sürtünme dokusu. */
    var surtundu: ((Double) -> Unit)? = null
    /** Diş geçildikten sonra taş yeni dişin ortasına oturdu. */
    var oturdu: (() -> Unit)? = null

    private var surtunmeBirikimi = 0.0
    private var oturmaBekleniyor = false

    private var hedef = 0.0
    private var durgunSure = 1.0
    private var altSinir = Double.NEGATIVE_INFINITY
    private var ustSinir = Double.POSITIVE_INFINITY
    private var sonDis = 0

    /** Sayım sınırları kuyuların **arasında**: taş bir kuyunun dibinde
     *  sallanarak otururken aynı dişi ileri-geri saymasın. */
    private val disIndeksi get() = floor(aci / adim + 0.5).toInt()

    // MARK: Parmak

    /** Parmak değdi. Dönen taşı durdurmaz; yay onu parmağa doğru frenler.
     *  Yeni hamle: bulunulan dişten bir ileri ya da bir geri gidilebilir. */
    fun kavra() {
        parmakta = true
        hedef = aci
        val orta = disIndeksi * adim
        altSinir = orta - adim
        ustSinir = orta + adim
    }

    /** Parmak sürüklendi. `deltaAci` radyan, ileri yönü pozitif. */
    fun surukle(deltaAci: Double) {
        hedef = (hedef + deltaAci).coerceIn(aci - kaymaPayi, aci + kaymaPayi)
    }

    /** Parmak kalktı; taş kendi hızıyla devam edip sürtünmeyle durur. */
    fun birak() {
        parmakta = false
    }

    fun sifirla() {
        hiz = 0.0
        parmakta = false
        hedef = aci
    }

    /** Fizik döngüsü başlarken çağrılır: mevcut açıya göre diş sayacını hizalar. */
    fun baslangicDisiniHizala() {
        sonDis = disIndeksi
        hedef = aci
    }

    // MARK: Adım

    /** Bir kare ilerlet. `dt` saniye cinsindendir ve çağıran tarafından kırpılmalıdır. */
    fun ilerle(dt: Double) {
        if (dt <= 0) return

        var ivme = 0.0
        if (parmakta) {
            val gerilme = hedef - aci
            if (durgunSure > 0.15) {
                // Duran taş yerinden kopmadı: hiçbir şey kıpırdamaz.
                if (abs(gerilme) < kopmaGerilmesi) return
                kalkti?.invoke()
            }
            ivme += yay * gerilme - yaySonumu * hiz
        }
        ivme -= kuyu * sin(disSayisi * aci)
        ivme -= viskoz * hiz
        var h = hiz + ivme * dt

        // Kuru sürtünme. Parmaksızken yavaşladıkça söner ki taş bir tümseğin
        // üstünde asılı kalmasın, kuyusuna kadar yuvarlansın.
        val kuruAzalma = kuru * dt * (if (parmakta) 1.0 else minOf(1.0, abs(h) / 0.6))
        h = if (abs(h) <= kuruAzalma) 0.0 else h - kuruAzalma * (if (h > 0) 1.0 else -1.0)

        // Gres: kuyuya yakalandıktan sonra salınımı bir iki sallanışta oturtur.
        val esik = 1.2 * yakalanmaHizi
        if (!parmakta && abs(h) < esik) {
            h -= oturmaSonumu * (1 - abs(h) / esik) * h * dt
        }

        h = h.coerceIn(-enYuksekHiz, enYuksekHiz)
        durgunSure = if (abs(h) < 0.05) durgunSure + dt else 0.0
        hiz = h
        oturduMu()
        if (h == 0.0) return
        surtunmeBirikimi += abs(h * dt)
        if (surtunmeBirikimi >= SURTUNME_ADIMI) {
            surtunmeBirikimi = 0.0
            surtundu?.invoke(abs(h))
        }

        var yeniAci = aci + h * dt
        // Hamle sınırına dayanan taş orada durur.
        if (yeniAci > ustSinir) { yeniAci = ustSinir; if (hiz > 0) hiz = 0.0 }
        if (yeniAci < altSinir) { yeniAci = altSinir; if (hiz < 0) hiz = 0.0 }
        aci = yeniAci
        disleriIsle()
    }

    /** Diş geçildikten sonra taş dişin ortasına vardı ve durdu mu. */
    private fun oturduMu() {
        if (!oturmaBekleniyor || abs(hiz) >= 0.3 || abs(aci - disIndeksi * adim) >= 0.03) return
        oturmaBekleniyor = false
        oturdu?.invoke()
    }

    /** Geçilen dişi haber verir; sonra taşı o dişin ortasına kilitler
     *  (bir sonraki [kavra]ya kadar geri dönemez, ileri de gidemez). */
    private fun disleriIsle() {
        val yeniDis = disIndeksi
        if (yeniDis == sonDis) return
        val yon = if (yeniDis > sonDis) 1 else -1
        while (sonDis != yeniDis) {
            sonDis += yon
            disGecti?.invoke(yon)
        }
        oturmaBekleniyor = true
        val orta = yeniDis * adim
        val ara = orta - yon * adim / 2 + yon * 0.001
        altSinir = minOf(orta, ara)
        ustSinir = maxOf(orta, ara)
    }
}
