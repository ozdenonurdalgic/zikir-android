package com.ozden.zikir.ses

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.ui.graphics.vector.ImageVector
import com.ozden.zikir.model.Ayarlar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Zikir çekerken duyulan "tespih tanesi" tıklaması.
 *
 * `Depo/TespihSesi.swift`'in Android karşılığı. Hiçbir ses dosyası kullanmaz;
 * her tık beş parametreden (perde, tokluk, ton, doku, uzunluk) ve genel ses
 * seviyesinden anlık olarak sentezlenir — algoritma (kip kümeleri + uydu
 * kipleri + vuruş gürültüsü + sekme yansımaları + tepe normalizasyonu)
 * iOS'takiyle satır satır aynıdır, bkz. o dosyadaki uzun açıklama.
 *
 * ## iOS'tan mimari fark
 *
 * iOS `AVAudioEngine` + sekiz `AVAudioPlayerNode`'luk bir havuz kullanır: tek
 * bir tampon üretilir, düğümler yalnızca **aynı** tamponu üst üste
 * çalabilsin diye vardır (art arda vuruşlar binişsin diye). Android'in
 * `AudioTrack`'i `MODE_STATIC`'te tampon boyutunu inşa anında ister — bizim
 * tamponumuzun boyutu (uzunluk parametresine göre ~256 örnekten ~132K
 * örneğe) her parametre değişiminde farklı olduğundan tek bir havuzu yeniden
 * kullanmak yerine, parametre değiştikçe **sekiz `AudioTrack`'in hepsi**
 * yeni tamponla yeniden kurulur; `cal()` yalnızca `stop()` + `reloadStaticData()`
 * + `play()` ile sıradaki düğümü baştan tetikler — bu üçü ucuzdur, veri
 * yeniden yazılmaz.
 *
 * iOS'un `.ambient` ses oturumu kategorisinin (sessiz anahtarıyla kısılır,
 * diğer uygulamalarla karışır) Android'de birebir karşılığı yok — donanım
 * sessiz anahtarı yalnızca zil/bildirim akışını kısar, medya akışını değil.
 * En yakın anlamsal eşleşme `USAGE_ASSISTANCE_SONIFICATION` +
 * `CONTENT_TYPE_SONIFICATION`: dokunuşa karşılık çalınan arayüz sesleri için
 * resmî kullanım amacı budur; birçok cihazda Rahatsız Etmeyin/sessiz
 * profillerinde de kısılır, ama bu OEM'e bağlıdır — iOS'taki garanti yoktur.
 *
 * Motor kurulumu (iOS'taki `hazirla()`/`motorHazir`) burada gerekmiyor:
 * `AVAudioEngine`'i başlatmanın aksine `AudioTrack` oluşturmak ilk kareyi
 * geciktirecek kadar pahalı değil, üstelik tampon boyutu bilinmeden zaten
 * kurulamıyor. Bu yüzden gerçek kurulum ilk `guncelle()` çağrısında,
 * tamponla birlikte tembel olarak yapılır.
 */
object TespihSesi {

    private const val ORNEK_ORANI = 44100.0
    private const val KANAL_SAYISI = 2
    private const val HAVUZ_BUYUKLUGU = 8

    private val kapsam = CoroutineScope(Dispatchers.Default + SupervisorJob())

    @Volatile private var mevcutParametreler: SesParametreleri? = null
    @Volatile private var calisiyor = false
    @Volatile private var surum = 0
    private var bekleyen: Bekleme? = null

    private var havuz: Array<AudioTrack?> = emptyArray()
    private var havuzIndeksi = 0

    private data class Bekleme(val parametre: SesParametreleri, val cal: Boolean, val surum: Int)

    // ------------------------------------------------------------- güncelleme

    /** Parametreler değiştiğinde tamponu yeniden üretir (arka planda). */
    @Synchronized
    fun guncelle(p: SesParametreleri, sonraCal: Boolean = false) {
        if (p == mevcutParametreler && havuz.isNotEmpty()) {
            if (sonraCal) cal()
            return
        }
        mevcutParametreler = p
        surum++
        bekleyen = Bekleme(p, sonraCal, surum)
        if (!calisiyor) baslatSiradaki()
    }

    /** Ayarlar ekranındaki pad, kaydırıcı ve hazır seslerden gelen önizleme. */
    fun onizle(p: SesParametreleri) = guncelle(p, sonraCal = true)

    /**
     * Ekranlar açılırken (ve ayarlar değiştikçe) çağrılır. Ses kapalıysa hiçbir
     * şey yapmaz — kullanmayan birinin sentez bedelini ödemesi için sebep yok.
     */
    fun gerekirseHazirla(ayarlar: Ayarlar, zorla: Boolean = false) {
        if (zorla || ayarlar.sesAcik) guncelle(SesParametreleri(ayarlar))
    }

    @Synchronized
    private fun baslatSiradaki() {
        val istek = bekleyen
        if (istek == null) {
            calisiyor = false
            return
        }
        bekleyen = null
        calisiyor = true
        kapsam.launch {
            val sonuc = ornekleriUret(istek.parametre) { istek.surum != surum }
            if (sonuc != null && istek.surum == surum) {
                tamponuUygula(sonuc.first, sonuc.second)
                if (istek.cal) cal()
            }
            baslatSiradaki()
        }
    }

    // ---------------------------------------------------------------- çalma

    /** Her zikir vuruşunda çağrılır. Uzun sesler üst üste binebilsin diye
     *  çalıcılar arasında sırayla geçilir. */
    @Synchronized
    fun cal() {
        if (havuz.isEmpty()) return
        val dugum = havuz[havuzIndeksi] ?: return
        havuzIndeksi = (havuzIndeksi + 1) % havuz.size
        try {
            dugum.stop()
            dugum.reloadStaticData()
            dugum.play()
        } catch (_: Exception) {
            // Düğüm beklenmedik bir durumda olabilir (ör. sistem sesi kesti) —
            // bir sonraki vuruşta yeni bir düğüm sırası gelir, sessizce geç.
        }
    }

    private fun tamponuUygula(interleaved: FloatArray, kareSayisi: Int) {
        val eskiHavuz = havuz
        val boyutBayt = kareSayisi * KANAL_SAYISI * 4
        val bicim = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_FLOAT)
            .setSampleRate(ORNEK_ORANI.toInt())
            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
            .build()
        val nitelikler = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val yeniHavuz = Array(HAVUZ_BUYUKLUGU) {
            try {
                AudioTrack.Builder()
                    .setAudioAttributes(nitelikler)
                    .setAudioFormat(bicim)
                    .setBufferSizeInBytes(boyutBayt)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                    .also { parca -> parca.write(interleaved, 0, interleaved.size, AudioTrack.WRITE_BLOCKING) }
            } catch (_: Exception) {
                null
            }
        }

        synchronized(this) {
            havuz = yeniHavuz
            havuzIndeksi = 0
        }
        eskiHavuz.forEach { it?.release() }
    }

    // -------------------------------------------------------------- sentez

    /**
     * Kanal başına (interleaved, stereo) örnekleri üretir. Ana iş
     * parçacığından bağımsız çağrılmalıdır. `iptalEdildiMi` periyodik olarak
     * yoklanır; daha yeni bir istek geldiyse üretim yarıda bırakılır ve
     * `null` döner.
     */
    private fun ornekleriUret(p: SesParametreleri, iptalEdildiMi: () -> Boolean): Pair<FloatArray, Int>? {
        val sr = ORNEK_ORANI
        val perdeHz = 150.0 * (2500.0 / 150.0).pow(kirp(p.perde.toDouble()))
        val tokluk = kirp(p.tokluk.toDouble())
        val ton = kirp(p.ton.toDouble())
        val doku = kirp(p.doku.toDouble())
        val uzunluk = kirp(p.uzunluk.toDouble())

        // Gövdenin sönüm zaman sabiti ve tanenin sekme gecikmesi.
        val tau = 0.02 + uzunluk * uzunluk * 0.9            // 0,02 … 0,92 sn
        val sekme = 0.018 + (1 - tokluk) * 0.020

        // Tampon sesin sönmesine yetecek kadar uzun olmalı: yedi zaman sabiti
        // sonunda genlik binde bire iner.
        val toplamSure = min(3.0, tau * 7 + sekme + 0.08)
        val adet = max(256, (toplamSure * sr).toInt())

        // Kısmi ton oranları: ton 0'da uyumlu (sıcak, ahşap/taş gibi yuvarlak),
        // 1'de uyumsuz (çan/metal gibi parlak).
        val uyumlu = doubleArrayOf(1.0, 2.00, 3.00, 4.00, 5.00, 6.30, 7.55)
        val uyumsuz = doubleArrayOf(1.0, 2.41, 3.86, 5.43, 6.79, 8.72, 10.40)
        val genlikler = doubleArrayOf(1.0, 0.62, 0.42, 0.27, 0.18, 0.12, 0.08)
        val govdeKarisimi = 0.15 + 0.85 * tokluk

        // Uydu kipleri: cismin biçiminden gelen, tam sayı katı olmayan
        // titreşimler. Yalnızca doku ile ortaya çıkarlar.
        val uyduOranlari = doubleArrayOf(1.37, 2.13, 3.29, 4.71, 6.11)
        val uyduGenlikleri = doubleArrayOf(0.50, 0.38, 0.28, 0.20, 0.14)

        // Akort kayması: doku 1'de yaklaşık %4,5 — yarım sese yakın bir küme.
        val kayma = doku * 0.045

        // Vuruş gürültüsü: parlak "tık" bandı + alttan gelen gövde bandı.
        val vurusTau = 0.0035 + (1 - tokluk) * 0.004
        val vurusGenligi = 0.55 + (1 - tokluk) * 0.45
        val parlak = bandGecirenKatsayilar(min(perdeHz * 2.4, sr * 0.45), 0.9 + ton * 1.6, sr)
        val govde = bandGecirenKatsayilar(min(perdeHz * 0.85, sr * 0.45), 0.7, sr)
        val parlakAgirlik = 0.45 + 0.55 * ton
        val govdeAgirlik = 0.35 + 0.50 * (1 - ton)

        val kanallar = Array(KANAL_SAYISI) { DoubleArray(adet) }
        val rasgele = Random.Default

        for (kanal in 0 until KANAL_SAYISI) {
            // Kayma kanallarda ters yöne verilir: kulak bunu genişlik olarak duyar.
            val yon = if (kanal == 0) -1.0 else 1.0

            // Kip durumları tek bir düz dizide tutulur: [re, im, cr, ci, ...].
            // Her örnekte sin() çağırmak yerine karmaşık düzlemde tek bir çarpma
            // yapılır (sayısal rezonatör); sönüm de bu çarpmanın içinden gelir.
            val durumListe = ArrayList<Double>((uyumlu.size * 3 + uyduOranlari.size) * 4)

            fun kipEkle(genlik: Double, frekans: Double, kipTau: Double, faz: Double) {
                if (genlik <= 0.0005 || frekans <= 20 || frekans >= sr * 0.45) return
                val sonum = exp(-1.0 / (kipTau * sr))
                val aci = 2 * PI * frekans / sr
                durumListe.add(genlik * cos(faz))     // re
                durumListe.add(genlik * sin(faz))     // im
                durumListe.add(sonum * cos(aci))      // cr
                durumListe.add(sonum * sin(aci))      // ci
            }

            for (i in uyumlu.indices) {
                val oran = uyumlu[i] + (uyumsuz[i] - uyumlu[i]) * ton
                val frekans = perdeHz * oran
                val kipTau = tau / (1 + i * 0.32)     // üst kipler daha çabuk söner
                val genlik = genlikler[i] * govdeKarisimi
                val genislik = kayma * (0.6 + i * 0.12)

                // Bir darbe bütün kipleri aynı fazda uyarır; ana bileşen bu
                // yüzden sıfır fazla başlar, vuruş toplu ve tok gelir. Yan
                // bileşenlere küçük faz farkları verilir ki daha ilk andan
                // birbirleriyle vuruşsunlar.
                kipEkle(genlik * 0.52, frekans, kipTau, 0.0)
                kipEkle(genlik * 0.30, frekans * (1 + yon * genislik), kipTau * 0.80, rasgele.nextDouble(-0.6, 0.6))
                kipEkle(genlik * 0.22, frekans * (1 - yon * genislik * 0.6), kipTau * 1.15, rasgele.nextDouble(-0.6, 0.6))
            }

            for (i in uyduOranlari.indices) {
                val frekans = perdeHz * uyduOranlari[i] * (1 + yon * kayma * 0.5)
                val genlik = uyduGenlikleri[i] * doku * 0.55 * govdeKarisimi
                kipEkle(genlik, frekans, tau * 0.55 / (1 + i * 0.25), rasgele.nextDouble(-1.2, 1.2))
            }

            val durum = durumListe.toDoubleArray()
            var px1 = 0.0; var px2 = 0.0; var py1 = 0.0; var py2 = 0.0
            var gx1 = 0.0; var gx2 = 0.0; var gy1 = 0.0; var gy2 = 0.0
            var iptal = false
            val cikisKanal = kanallar[kanal]

            var n = 0
            while (n < adet) {
                // Uzun sesler yüz binlerce örnek sürüyor; iptal edilen üretim
                // burada bırakılmazsa istekler yığılır.
                if (n and 0x0FFF == 0 && iptalEdildiMi()) { iptal = true; break }

                val t = n / sr

                // Gürültü darbesi
                var vurus = 0.0
                val zarf = exp(-t / vurusTau)
                if (zarf > 0.0005) {
                    val x0 = rasgele.nextDouble(-1.0, 1.0)

                    val py0 = parlak[0] * x0 + parlak[1] * px1 + parlak[2] * px2 -
                        parlak[3] * py1 - parlak[4] * py2
                    px2 = px1; px1 = x0; py2 = py1; py1 = py0

                    val gy0 = govde[0] * x0 + govde[1] * gx1 + govde[2] * gx2 -
                        govde[3] * gy1 - govde[4] * gy2
                    gx2 = gx1; gx1 = x0; gy2 = gy1; gy1 = gy0

                    vurus = (py0 * parlakAgirlik + gy0 * govdeAgirlik) * zarf * vurusGenligi
                }

                // Kipler: her biri bir adım döner ve küçülür.
                var toplam = 0.0
                var j = 0
                while (j < durum.size) {
                    val re = durum[j]; val im = durum[j + 1]; val cr = durum[j + 2]; val ci = durum[j + 3]
                    val yeniRe = re * cr - im * ci
                    val yeniIm = re * ci + im * cr
                    durum[j] = yeniRe
                    durum[j + 1] = yeniIm
                    toplam += yeniIm
                    j += 4
                }

                cikisKanal[n] = vurus + toplam
                n++
            }

            if (iptal) return null
        }

        if (iptalEdildiMi()) return null

        // Sekme ve oda yansımaları: kuru sinyalin geciktirilmiş, kısılmış
        // kopyaları. Geriye doğru yazılır ki kopya kendi kendini beslemesin.
        val yansimalar = listOf(
            Pair(sekme, 0.34),   // tanenin ikinci değmesi
            Pair(0.011, 0.10),   // yakın yansıma
            Pair(0.023, 0.06)
        )

        for (kanal in 0 until KANAL_SAYISI) {
            val kanalFarki = if (kanal == 0) 1.0 else 1.18   // iki kanal aynı olmasın
            val veri = kanallar[kanal]
            for ((gecikme, kazancY) in yansimalar) {
                val adim = (gecikme * kanalFarki * sr).toInt()
                if (adim <= 0 || adim >= adet) continue
                for (n in (adet - 1) downTo adim) {
                    veri[n] += veri[n - adim] * kazancY
                }
            }
        }

        // Tepe normalizasyonu — hiçbir parametre bileşimi diğerinden orantısız
        // yüksek çalmasın diye.
        var enBuyuk = 0.000001
        for (kanal in 0 until KANAL_SAYISI) {
            for (n in 0 until adet) enBuyuk = max(enBuyuk, abs(kanallar[kanal][n]))
        }
        val kazanc = (0.06 + 0.94 * kirp(p.sesSeviyesi.toDouble())) / enBuyuk

        // Kapanış rampası: tampon biterken genlik yumuşakça sıfıra iner.
        // Olmazsa ses duyulur seviyedeyken kesilir ve "tık" diye kırpılır.
        val kapanis = max(1, min(adet / 8, (0.030 * sr).toInt()))

        // AudioTrack stereo PCM_FLOAT arabelleği interleaved bekler (L,R,L,R,…).
        val interleaved = FloatArray(adet * KANAL_SAYISI)
        for (n in 0 until adet) {
            for (kanal in 0 until KANAL_SAYISI) {
                var deger = tanh(kanallar[kanal][n] * kazanc * 1.12)
                if (n >= adet - kapanis) {
                    val oran = (adet - n).toDouble() / kapanis
                    deger *= 0.5 - 0.5 * cos(PI * oran)
                }
                interleaved[n * KANAL_SAYISI + kanal] = deger.toFloat()
            }
        }
        return Pair(interleaved, adet)
    }

    /** RBJ bant geçiren filtre katsayıları (sabit tepe kazancı): [b0, b1, b2, a1, a2]. */
    private fun bandGecirenKatsayilar(merkez: Double, q: Double, ornekOrani: Double): DoubleArray {
        val w0 = 2 * PI * merkez / ornekOrani
        val alpha = sin(w0) / (2 * q)
        val a0 = 1 + alpha
        return doubleArrayOf(
            alpha / a0,
            0.0,
            -alpha / a0,
            (-2 * cos(w0)) / a0,
            (1 - alpha) / a0
        )
    }

    private fun kirp(deger: Double): Double = deger.coerceIn(0.0, 1.0)
}

// ------------------------------------------------------------------ parametreler

/**
 * Tespih sesini tanımlayan değerler. Hepsi 0…1 aralığında normalize tutulur;
 * gerçek Hz / saniye karşılıklarına sentez sırasında çevrilir — böylece
 * ayarlar ekranındaki pad ve kaydırıcılar birim bilmeden çalışır.
 */
data class SesParametreleri(
    /** 0 pes … 1 tiz. */
    val perde: Float,
    /** 0 kuru/tık … 1 dolgun/çınlayan. Gövdenin miktarı. */
    val tokluk: Float,
    /** 0 sıcak/ahşap … 1 parlak/metalik. Gövdenin rengi. */
    val ton: Float,
    /** 0 tek nota … 1 geniş, kümelenmiş kipler. Gövdenin dokusu. */
    val doku: Float,
    /** 0 çok kısa … 1 uzun çınlama. */
    val uzunluk: Float,
    /** 0 sessiz … 1 tam seviye. */
    val sesSeviyesi: Float
) {
    constructor(ayarlar: Ayarlar) : this(
        perde = ayarlar.sesPerde,
        tokluk = ayarlar.sesTokluk,
        ton = ayarlar.sesTon,
        doku = ayarlar.sesDoku,
        uzunluk = ayarlar.sesUzunluk,
        sesSeviyesi = ayarlar.sesSeviyesi
    )
}

// ------------------------------------------------------------------ hazır sesler

/**
 * Pad ve kaydırıcıları tek dokunuşla belli bir noktaya taşıyan hazır
 * bileşimler. Ses seviyesini değiştirmezler — o, kullanıcının ayarladığı
 * genel seviyede kalır.
 */
data class SesOnAyari(
    val isim: String,
    val simge: ImageVector,
    val perde: Float,
    val tokluk: Float,
    val ton: Float,
    val doku: Float,
    val uzunluk: Float
) {
    companion object {
        val hepsi: List<SesOnAyari> = listOf(
            SesOnAyari("Zippo çakmağı", Icons.Filled.LocalFireDepartment, 0.70f, 0.50f, 0.75f, 0.35f, 0.16f),
            SesOnAyari("İki taş", Icons.Filled.Terrain, 0.25f, 0.12f, 0.20f, 0.65f, 0.10f),
            SesOnAyari("Ahşap tespih", Icons.Filled.Eco, 0.40f, 0.28f, 0.12f, 0.45f, 0.14f),
            SesOnAyari("Cam bilye", Icons.Filled.WaterDrop, 0.82f, 0.65f, 0.88f, 0.20f, 0.34f),
            SesOnAyari("Deri / yumuşak", Icons.Filled.RadioButtonUnchecked, 0.30f, 0.05f, 0.05f, 0.40f, 0.06f),
            SesOnAyari("Metal halka", Icons.Filled.NotificationsActive, 0.78f, 0.92f, 1.00f, 0.75f, 0.62f)
        )
    }
}
