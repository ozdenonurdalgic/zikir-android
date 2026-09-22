package com.ozden.zikir.gorunum

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.min

/**
 * `Gorunum/DalgaAlani.swift`'in Android karşılığı. Zen ve Otomatik zikir
 * ekranlarının ortak su-halkası motoru: dokunuşta/vuruşta doğan halkalar
 * genişler, söner, kenarlara çarpıp yansır (görüntü kaynağı yöntemiyle —
 * bkz. [DalgaAlani] composable'ının belge yorumu) ve enerjileri sürekli
 * titreşim şiddetine dönüşür.
 *
 * **iOS'tan birim farkı:** iOS "punto" (points) biriminde çalışır; burada
 * sadelik için bütün geometri doğrudan piksel (px) üzerinden yürütülüyor —
 * yoğunluk çevrimi yapılmıyor. Sonuç, iOS'la santim santim aynı değil ama
 * görsel karakter (hız, sönüm, yansıma) birebir aynı; bu ekranlarda önemli
 * olan fiziksel doğruluk değil, hissedilen doku.
 */
data class Dalga(
    val merkez: Offset,
    val dogumNano: Long,
    val guc: Double,
    val iz: Boolean = false
)

class DalgaMotoru {
    companion object {
        const val HIZ = 330.0            // px/saniye
        const val SONUM_TAU = 1.8        // sönüm zaman sabiti (saniye)
        const val OMUR = 5.5             // bir dalganın ömrü (saniye)
        const val HALKA_ARALIGI = 26f    // peş peşe gelen halkaların arası (px)
        const val KENAR_YANSIMASI = 0.60
        const val KOSE_YANSIMASI = 0.36
        const val EN_FAZLA_DALGA = 34

        const val IZ_HIZI = 215.0
        const val IZ_SONUMU = 0.85
        const val IZ_OMRU = 2.4
        const val IZ_GUCU = 0.34

        fun hiz(d: Dalga) = if (d.iz) IZ_HIZI else HIZ
        fun omur(d: Dalga) = if (d.iz) IZ_OMRU else OMUR
        fun tau(d: Dalga) = if (d.iz) IZ_SONUMU else SONUM_TAU
    }

    var dalgalar by mutableStateOf<List<Dalga>>(emptyList())
        private set

    /** Kenar yansımalarının hesaplanabilmesi için ekranın ölçüsü (px). */
    var ekranBoyutu: Size = Size.Zero

    private val kapsam = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())
    private var temizlikGorevi: Job? = null

    fun ekle(nokta: Offset, guc: Double, iz: Boolean = false) {
        val yeni = dalgalar + Dalga(nokta, System.nanoTime(), guc, iz)
        dalgalar = if (yeni.size > EN_FAZLA_DALGA) yeni.takeLast(EN_FAZLA_DALGA) else yeni
        temizlikPlanla()
    }

    /** Ekranın ortasından dalga başlatır — otomatik zikirde vuruşlar buradan doğar. */
    fun merkezdenEkle(guc: Double) {
        if (ekranBoyutu.width <= 1f) return
        ekle(Offset(ekranBoyutu.width / 2, ekranBoyutu.height / 2), guc)
    }

    fun bosalt() {
        temizlikGorevi?.cancel()
        temizlikGorevi = null
        dalgalar = emptyList()
    }

    /** Ekran kapanırken çağrılır — arka plan görevini de bitirir. */
    fun serbestBirak() {
        bosalt()
        kapsam.cancel()
    }

    val canliVar: Boolean
        get() {
            val simdi = System.nanoTime()
            return dalgalar.any { yasSaniye(it, simdi) < omur(it) }
        }

    /** Sönen dalgaları listeden düşürür. Liste boşalınca çizim duraklar. */
    private fun temizlikPlanla() {
        temizlikGorevi?.cancel()
        temizlikGorevi = kapsam.launch {
            delay(((OMUR + 0.3) * 1000).toLong())
            val simdi = System.nanoTime()
            dalgalar = dalgalar.filter { yasSaniye(it, simdi) <= omur(it) }
        }
    }

    // ------------------------------------------------------------- titreşim

    /**
     * O anki titreşim şiddeti (0…1). İki bileşenin toplamıdır: yaşayan
     * dalgaların toplam enerjisi (zemin uğultusu) + dalga önü ekran kenarına
     * vardığında oluşan kısa kabarmalar (çarpma).
     */
    /**
     * Son çağrıdan bu yana **yeni gerçekleşen çarpmaların** gücü (0…1).
     *
     * ## Neden sürekli şiddet yerine ayrık çarpma
     *
     * iOS'ta CoreHaptics'in gerçek bir sürekli oynatıcısı var: bir kez başlatıp
     * şiddetini akıcı biçimde sürebiliyorsun. Android'de bunun karşılığı yok.
     * Önceki hâlde her karede (~40 ms) `vibrate()` çağrılıyordu; her çağrı
     * çalmakta olanı kesip yeniden başlattığı için motor bir türlü kurulamıyor,
     * üstelik sistem bu sıklıktaki istekleri kısabiliyordu. Sonuç: hiç
     * hissedilmiyordu.
     *
     * Bunun yerine **olay** üretiliyor: bir dalganın halkası bir kenara ya da
     * yansıyıp karşı kenara **tam vardığı an** bir kez haber veriliyor. Ayrık,
     * seyrek ve güçlü darbeler Android'in iyi yaptığı şey. Ayrıca kullanıcının
     * hissetmek istediği şey de tam olarak buydu: dalganın çarpması.
     */
    fun carpmalar(anNano: Long): List<Double> {
        if (ekranBoyutu.width <= 1f || ekranBoyutu.height <= 1f) return emptyList()

        val cikti = mutableListOf<Double>()
        for (dalga in dalgalar) {
            val yas = yasSaniye(dalga, anNano)
            if (yas < 0 || yas >= omur(dalga)) continue

            val enerji = exp(-yas / tau(dalga)) * dalga.guc * (if (dalga.iz) 0.22 else 1.0)
            if (enerji <= 0.05) continue

            val yaricap = yas * hiz(dalga)
            kenarUzakliklari(dalga.merkez).forEachIndexed { indeks, uzaklik ->
                if (yaricap < uzaklik) return@forEachIndexed
                val anahtar = dalga.dogumNano to indeks
                if (!carpilanlar.add(anahtar)) return@forEachIndexed
                // İkinci tur yansımalar (indeks 4…7) daha sönük vurur.
                cikti += enerji * (if (indeks < 4) 1.0 else 0.55)
            }
        }

        // Ölen dalgaların kayıtları birikmesin.
        if (carpilanlar.size > 400) {
            val yasayan = dalgalar.map { it.dogumNano }.toSet()
            carpilanlar.retainAll { it.first in yasayan }
        }
        return cikti
    }

    /** Hangi dalganın hangi kenarına çarpıldığı — aynı çarpma iki kez
     *  bildirilmesin diye. */
    private val carpilanlar = mutableSetOf<Pair<Long, Int>>()

    /** Dalganın kenarlara varana kadar kat ettiği yollar: önce dört kenar,
     *  sonra yansıyıp karşı kenara ulaştığı ikinci tur. */
    private fun kenarUzakliklari(p: Offset): List<Double> {
        val sol = p.x.toDouble()
        val sag = (ekranBoyutu.width - p.x).toDouble()
        val ust = p.y.toDouble()
        val alt = (ekranBoyutu.height - p.y).toDouble()
        val genislik = ekranBoyutu.width.toDouble()
        val yukseklik = ekranBoyutu.height.toDouble()

        return listOf(
            sol, sag, ust, alt,
            genislik + sol, 2 * genislik - sol,
            yukseklik + ust, 2 * yukseklik - ust
        )
    }
}

private fun yasSaniye(d: Dalga, simdiNano: Long): Double = (simdiNano - d.dogumNano) / 1_000_000_000.0

// ------------------------------------------------------------------ çizim

/**
 * Dalgaları çizen katman.
 *
 * **Yansıma nasıl çiziliyor:** dalga denklemi çözülmüyor; "görüntü kaynağı"
 * (method of images) yöntemi kullanılıyor. Bir dalganın kenardan yansıması,
 * kenarın öteki tarafındaki aynalanmış bir noktadan aynı anda çıkmış dalgayla
 * birebir aynıdır. Dört kenar + dört köşe için aynalanmış merkezler aynı
 * yarıçapla, azaltılmış genlikle çizilince yansıma bedavaya gelir. Ekranı
 * kesmeyen halkalar hiç çizilmez.
 */
@Composable
fun DalgaAlani(motor: DalgaMotoru, renk: Color, modifier: Modifier = Modifier) {
    var suankiZaman by remember { mutableStateOf(System.nanoTime()) }

    // TimelineView(.animation(paused:))'un karşılığı: dalgalar var oldukça
    // her kare yeniden çizim tetikler, boşalınca döngü kendini durdurur.
    LaunchedEffect(motor.dalgalar.isEmpty()) {
        while (isActive && motor.dalgalar.isNotEmpty()) {
            withFrameNanos { }
            suankiZaman = System.nanoTime()
        }
    }

    Canvas(modifier.fillMaxSize()) {
        cizim(motor, renk, suankiZaman)
    }
}

private fun DrawScope.cizim(
    motor: DalgaMotoru,
    renk: Color,
    anNano: Long
) {
    for (dalga in motor.dalgalar) {
        val yas = yasSaniye(dalga, anNano)
        if (yas < 0 || yas >= DalgaMotoru.omur(dalga)) continue

        val sonum = exp(-yas / DalgaMotoru.tau(dalga)) * dalga.guc
        if (sonum <= 0.02) continue

        // Suya düşen damlanın (izlerde köpüğün) ilk parlaması.
        val parlamaSuresi = if (dalga.iz) 0.35 else 0.55
        if (yas < parlamaSuresi) {
            val kalan = 1 - yas / parlamaSuresi
            val r = (26 + 90 * (1 - kalan)).toFloat() * min(1.6, dalga.guc).toFloat()
            if (r > 0f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(renk.copy(alpha = (0.20 * kalan).toFloat()), renk.copy(alpha = 0f)),
                        center = dalga.merkez,
                        radius = r
                    ),
                    radius = r,
                    center = dalga.merkez
                )
            }
        }

        val yaricap = (yas * DalgaMotoru.hiz(dalga)).toFloat()
        val halkaSayisi = if (dalga.iz) 1 else 3
        for ((kaynak, katsayi) in kaynaklar(dalga.merkez, size, koseler = !dalga.iz)) {
            halkaCiz(
                merkez = kaynak, yaricap = yaricap, guc = sonum * katsayi,
                halkaSayisi = halkaSayisi, renk = renk
            )
        }
    }
}

/** Dalganın gerçek merkezi + kenar (ve istenirse köşe) yansımalarının aynalanmış merkezleri. */
private fun kaynaklar(p: Offset, boyut: Size, koseler: Boolean): List<Pair<Offset, Double>> {
    val ke = DalgaMotoru.KENAR_YANSIMASI
    val ko = DalgaMotoru.KOSE_YANSIMASI
    val solX = -p.x
    val sagX = 2 * boyut.width - p.x
    val ustY = -p.y
    val altY = 2 * boyut.height - p.y

    val liste = mutableListOf(
        p to 1.0,
        Offset(solX, p.y) to ke,
        Offset(sagX, p.y) to ke,
        Offset(p.x, ustY) to ke,
        Offset(p.x, altY) to ke
    )
    if (koseler) {
        liste += listOf(
            Offset(solX, ustY) to ko,
            Offset(sagX, ustY) to ko,
            Offset(solX, altY) to ko,
            Offset(sagX, altY) to ko
        )
    }
    return liste
}

private fun DrawScope.halkaCiz(
    merkez: Offset,
    yaricap: Float,
    guc: Double,
    halkaSayisi: Int,
    renk: Color
) {
    if (guc <= 0.02) return

    for (i in 0 until halkaSayisi) {
        val r = yaricap - i * DalgaMotoru.HALKA_ARALIGI
        if (r <= 3f || !halkaGorunur(merkez, r, size)) continue

        // Halka büyüdükçe enerji çevreye yayılır, genlik düşer.
        val yayilma = 1 / (1 + r / 240.0)
        val opaklik = min(0.85, guc * yayilma * (1 - i * 0.32))
        if (opaklik <= 0.015) continue

        drawCircle(
            color = renk.copy(alpha = opaklik.toFloat()),
            radius = r,
            center = merkez,
            style = Stroke(width = kotlin.math.max(0.8f, 2.6f - i * 0.7f))
        )
    }
}

/** Halka ekranı kesiyor mu? Kesmiyorsa hiç çizilmez. */
private fun halkaGorunur(merkez: Offset, yaricap: Float, boyut: Size): Boolean {
    val yakinX = merkez.x.coerceIn(0f, boyut.width)
    val yakinY = merkez.y.coerceIn(0f, boyut.height)
    val enYakin = hypot((merkez.x - yakinX).toDouble(), (merkez.y - yakinY).toDouble())
    val enUzak = hypot(
        kotlin.math.max(abs(merkez.x), abs(boyut.width - merkez.x)).toDouble(),
        kotlin.math.max(abs(merkez.y), abs(boyut.height - merkez.y)).toDouble()
    )
    return yaricap + 6 >= enYakin && yaricap - 6 <= enUzak
}
