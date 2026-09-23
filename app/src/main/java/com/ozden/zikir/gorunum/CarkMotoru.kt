package com.ozden.zikir.gorunum

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sin

/**
 * Serbest dönen çarkın fiziği — `Gorunum/CarkGorunum.swift`'teki `CarkMotoru`nun
 * Android karşılığı.
 *
 * Model, ağırlığı olan bir volan: parmak bırakınca hemen durmaz, sürtünmeyle
 * yavaşlar. İki ayrı sürtünme var, çünkü tek başına ikisi de yanlış hissettirir:
 *
 * * **Viskoz** (`viskoz · ω`) hıza orantılıdır; hızlıyken çok, yavaşken az
 *   frenler. Tek başına bırakılırsa çark matematiksel olarak hiç durmaz.
 * * **Kuru sürtünme** (`kuru · sign(ω)`) hızdan bağımsız sabit bir frendir;
 *   çarkı gerçekten durduran budur.
 *
 * Yavaşlayınca **diş oturması** devreye girer: çark en yakın dişin ortasına
 * bir yay gibi çekilir ve orada durur. Parmak değdiği anda çark **kavranır**:
 * hız bir anda kırılır — dönen bir çarkı avuçla tutmak gibi.
 *
 * Fizik `ilerle(dt)` ile dışarıdan (Compose'un `withFrameNanos` kare
 * döngüsünden) beslenir; iOS'taki gibi kendi zamanlayıcısını tutmaz — bkz.
 * [CarkGorunum]'daki `LaunchedEffect`.
 */
class CarkMotoru {

    companion object {
        /** Çevredeki diş (kaburga) sayısı. */
        const val disSayisi = 33
        val adim: Double get() = 2 * PI / disSayisi

        /** Hıza orantılı sürtünme (1/sn) ve hızdan bağımsız kuru sürtünme (rad/sn²). */
        const val viskoz = 0.7
        const val kuru = 0.5

        /** Diş kuyusunun derinliği. */
        const val kuyuDerinligi = 9.0

        /** Kuyuya düştükten sonra devreye giren sönüm ve hissedilmeye başladığı hız. */
        const val oturmaSonumu = 20.0
        const val oturmaEsigi = 1.25

        /** Parmak değince hızın kaçta kaçı kalır. */
        const val kavramaOrani = 0.18
        const val enYuksekHiz = 20.0
    }

    var aci by mutableStateOf(0.0)
        private set
    var hiz by mutableStateOf(0.0)
        private set
    var parmakta by mutableStateOf(false)
        private set

    /** Bir diş geçtiğinde çağrılır: `+1` ileri, `-1` geri. */
    var disGecti: ((Int) -> Unit)? = null

    private var sonDis = 0

    // MARK: Parmak

    fun kavra() {
        parmakta = true
        hiz *= kavramaOrani
        if (abs(hiz) < 0.35) hiz = 0.0
    }

    /** Parmak sürüklendi. `deltaAci` radyan, ileri yönü pozitif. */
    fun surukle(deltaAci: Double) {
        aci += deltaAci
        disleriIsle()
    }

    /** Parmak kalktı; çark bu hızla serbest kalır. */
    fun birak(yeniHiz: Double) {
        parmakta = false
        hiz = yeniHiz.coerceIn(-enYuksekHiz, enYuksekHiz)
    }

    fun sifirla() {
        hiz = 0.0
        parmakta = false
    }

    /** Fizik döngüsü başlarken çağrılır: mevcut açıya göre diş sayacını hizalar. */
    fun baslangicDisiniHizala() {
        sonDis = floor(aci / adim).toInt()
    }

    // MARK: Adım

    /** Bir kare ilerlet. `dt` saniye cinsindendir ve çağıran tarafından kırpılmalıdır. */
    fun ilerle(dt: Double) {
        if (dt <= 0 || parmakta) return

        hiz -= viskoz * hiz * dt
        val kuruAzalma = kuru * dt
        hiz = if (abs(hiz) <= kuruAzalma) 0.0 else hiz - kuruAzalma * (if (hiz > 0) 1.0 else -1.0)

        // Diş kuyusu: her zaman iter. Hızlıyken tümsek aşılır (ortalama etkisi
        // sıfırdır, yalnızca dişten dişe hafif bir nabız verir), yavaşlayınca
        // çark bir kuyuya düşer.
        hiz -= kuyuDerinligi * sin(disSayisi * aci) * dt

        // Gres: yalnızca çark kuyuya yakalandıktan sonra. Eşik, yakalanma
        // hızının hemen üstünde olduğu için serbest dönüşe karışmaz.
        if (abs(hiz) < oturmaEsigi) {
            val oran = 1 - abs(hiz) / oturmaEsigi
            hiz -= oturmaSonumu * oran * hiz * dt
        }

        if (hiz == 0.0) return
        aci += hiz * dt
        disleriIsle()
    }

    /** Geçilen her dişi tek tek haber verir. Hızlı dönüşte bir karede birden
     *  çok diş geçebilir; döngü hepsini sayar, hiçbiri atlanmaz. */
    private fun disleriIsle() {
        val yeniDis = floor(aci / adim).toInt()
        if (yeniDis == sonDis) return
        val yon = if (yeniDis > sonDis) 1 else -1
        while (sonDis != yeniDis) {
            sonDis += yon
            disGecti?.invoke(yon)
        }
    }
}
