package com.ozden.zikir.haptik

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.annotation.RequiresApi
import com.ozden.zikir.model.DorukDeseni
import com.ozden.zikir.model.TitresimSiddeti

/**
 * Titreşim motoru — iOS'taki CoreHaptics katmanının Android karşılığı.
 *
 * ## Neden bu kadar uğraş gerekiyor
 *
 * iPhone'da tek bir Taptic Engine var; yoğunluk ve keskinliği ayrı ayrı verip
 * her cihazda aynı hissi alabiliyorsun. Android'de böyle bir garanti yok:
 *
 * - **LRA motorlu** telefonlarda (Pixel, Samsung amiral gemileri) `VibrationEffect.Composition`
 *   ile `PRIMITIVE_THUD` / `PRIMITIVE_LOW_TICK` gibi tok ilkeller kullanılabiliyor;
 *   burada iOS'a yakın bir ağırlık hissi çıkarılabiliyor.
 * - **ERM motorlu** ucuz cihazlarda `hasAmplitudeControl()` bile false dönebiliyor;
 *   o zaman elde kalan tek şey "şu kadar milisaniye titre" oluyor ve kademeler
 *   birbirine yaklaşıyor.
 *
 * Bu yüzden sınıf açılışta yeteneği yokluyor ve üç kademeli bir yola düşüyor:
 * [Yetenek.KOMPOZISYON] → [Yetenek.GENLIK] → [Yetenek.TEMEL].
 *
 * iOS'taki kural burada da korunuyor: **ağırlık, gücü artırmakla değil keskinliği
 * düşürmekle** elde ediliyor. Karşılığı, üst kademelerde keskin `TICK`/`CLICK` yerine
 * tok `THUD`/`LOW_TICK` ilkellerine geçmek ve arkasına uzun, düşük genlikli bir gövde
 * eklemek.
 */
class Haptik(baglam: Context) {

    enum class Yetenek {
        /** API 30+ ve ilkel desteği var — tam çözünürlük. */
        KOMPOZISYON,
        /** Genlik kontrolü var, ilkel yok — kademeler kısmen ayırt edilir. */
        GENLIK,
        /** Yalnızca süre kontrolü — kademeler büyük ölçüde birbirine benzer. */
        TEMEL,
        /** Cihazda titreşim motoru yok. */
        YOK;

        val metin: String get() = when (this) {
            KOMPOZISYON -> "Tam çözünürlüklü titreşim — bütün kademeler ayırt edilir"
            GENLIK      -> "Genlik kontrolü var — kademeler kısmen ayırt edilir"
            TEMEL       -> "Yalnızca süre kontrolü — kademeler birbirine yakın hissedilir"
            YOK         -> "Bu cihazda titreşim motoru yok"
        }

        val iyiMi: Boolean get() = this == KOMPOZISYON
    }

    private val titresim: Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val yonetici = baglam.getSystemService(VibratorManager::class.java)
            yonetici?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            baglam.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }.getOrNull()

    /** API 31'de gelen tok ilkeller (THUD, LOW_TICK) destekleniyor mu? */
    private val tokIlkellerVar: Boolean = run {
        val v = titresim ?: return@run false
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return@run false
        runCatching {
            v.areAllPrimitivesSupported(
                VibrationEffect.Composition.PRIMITIVE_THUD,
                VibrationEffect.Composition.PRIMITIVE_LOW_TICK
            )
        }.getOrDefault(false)
    }

    val yetenek: Yetenek = run {
        val v = titresim
        when {
            v == null || !v.hasVibrator() -> Yetenek.YOK
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                runCatching {
                    v.areAllPrimitivesSupported(
                        VibrationEffect.Composition.PRIMITIVE_CLICK,
                        VibrationEffect.Composition.PRIMITIVE_TICK
                    )
                }.getOrDefault(false) -> Yetenek.KOMPOZISYON
            v.hasAmplitudeControl() -> Yetenek.GENLIK
            else -> Yetenek.TEMEL
        }
    }

    /** Dokunsal geri bildirim olarak işaretlenir; sistemin dokunma titreşimi ayarına uyar. */
    private val nitelikler: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    // ---------------------------------------------------------------- vuruş

    /** Her zikir vuruşunda hissedilen titreşim. */
    fun vurus(siddet: TitresimSiddeti) {
        if (siddet == TitresimSiddeti.KAPALI) return
        val v = titresim ?: return

        when (yetenek) {
            Yetenek.KOMPOZISYON ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cal(v, vurusKompozisyonu(siddet))
                } else {
                    cal(v, VibrationEffect.createWaveform(
                        longArrayOf(0, siddet.sureMs), intArrayOf(0, siddet.genlik), -1
                    ))
                }
            Yetenek.GENLIK -> cal(v, VibrationEffect.createWaveform(
                longArrayOf(0, siddet.sureMs), intArrayOf(0, siddet.genlik), -1
            ))
            Yetenek.TEMEL -> cal(v, VibrationEffect.createOneShot(
                siddet.sureMs.coerceAtLeast(10), VibrationEffect.DEFAULT_AMPLITUDE
            ))
            Yetenek.YOK -> Unit
        }
    }

    /** Geri sayarken — aynı şiddetin daha donuk, kısa hâli. */
    fun geriVurus(siddet: TitresimSiddeti) {
        if (siddet == TitresimSiddeti.KAPALI) return
        val v = titresim ?: return
        val yumusak = (siddet.yogunluk * 0.55f).coerceAtLeast(0.18f)

        when (yetenek) {
            Yetenek.KOMPOZISYON -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                cal(v, VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, yumusak)
                    .compose())
            }
            Yetenek.GENLIK -> cal(v, VibrationEffect.createWaveform(
                longArrayOf(0, 10), intArrayOf(0, (yumusak * 255).toInt().coerceIn(1, 255)), -1
            ))
            Yetenek.TEMEL -> cal(v, VibrationEffect.createOneShot(10, VibrationEffect.DEFAULT_AMPLITUDE))
            Yetenek.YOK -> Unit
        }
    }

    // ---------------------------------------------------------------- doruk

    fun doruk(desen: DorukDeseni) {
        if (desen == DorukDeseni.KAPALI) return
        val v = titresim ?: return

        if (desen == DorukDeseni.SISTEM) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                cal(v, VibrationEffect.createPredefined(VibrationEffect.EFFECT_DOUBLE_CLICK))
            } else {
                cal(v, VibrationEffect.createWaveform(longArrayOf(0, 20, 70, 20), -1))
            }
            return
        }

        if (yetenek == Yetenek.KOMPOZISYON && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            cal(v, dorukKompozisyonu(desen))
            return
        }

        // Genlik / temel yol: desenleri dalga biçiminde taklit et.
        val (sureler, genlikler) = when (desen) {
            DorukDeseni.CIFT_VURUS -> longArrayOf(0, 18, 70, 26) to intArrayOf(0, 190, 0, 255)
            DorukDeseni.YUKSELEN   -> longArrayOf(0, 14, 60, 18, 60, 28) to intArrayOf(0, 110, 0, 180, 0, 255)
            DorukDeseni.DALGA      -> longArrayOf(0, 40, 0, 60, 0, 80, 0, 120) to intArrayOf(0, 90, 0, 150, 0, 200, 0, 120)
            DorukDeseni.CEKIC      -> longArrayOf(0, 70) to intArrayOf(0, 255)
            else                   -> longArrayOf(0, 20) to intArrayOf(0, 200)
        }
        if (yetenek == Yetenek.GENLIK) {
            cal(v, VibrationEffect.createWaveform(sureler, genlikler, -1))
        } else {
            cal(v, VibrationEffect.createWaveform(sureler, -1))
        }
    }

    /** Hedefe ulaşıldığında — en belirgin geri bildirim. */
    fun hedefTamamlandi() {
        val v = titresim ?: return
        if (yetenek == Yetenek.KOMPOZISYON && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val k = VibrationEffect.startComposition()
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.55f)
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.8f, 90)
            if (tokIlkellerVar && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                hedefGovdesi(k)
            } else {
                k.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1f, 100)
            }
            cal(v, k.compose())
            return
        }
        val sureler = longArrayOf(0, 20, 70, 26, 80, 90)
        if (yetenek == Yetenek.GENLIK) {
            cal(v, VibrationEffect.createWaveform(sureler, intArrayOf(0, 140, 0, 200, 0, 255), -1))
        } else {
            cal(v, VibrationEffect.createWaveform(sureler, -1))
        }
    }

    fun sifirlandi() {
        val v = titresim ?: return
        if (yetenek == Yetenek.GENLIK || yetenek == Yetenek.KOMPOZISYON) {
            cal(v, VibrationEffect.createWaveform(longArrayOf(0, 30, 60, 14), intArrayOf(0, 255, 0, 110), -1))
        } else {
            cal(v, VibrationEffect.createWaveform(longArrayOf(0, 30, 60, 14), -1))
        }
    }

    /** Sekme geçişi, ayar değişimi gibi hafif etkileşimler. */
    fun secim() {
        val v = titresim ?: return
        if (yetenek == Yetenek.KOMPOZISYON && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            cal(v, VibrationEffect.startComposition()
                .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.4f)
                .compose())
        } else {
            cal(v, VibrationEffect.createOneShot(8, 80))
        }
    }

    // ---------------------------------------------------------------- desenler

    /**
     * Şiddet kademesinin ilkel karşılığı.
     *
     * Ağırlaşma yönü: keskin `TICK` → `CLICK` → tok `THUD` + arkasından `LOW_TICK` gövdesi.
     */
    @RequiresApi(Build.VERSION_CODES.R)
    private fun vurusKompozisyonu(siddet: TitresimSiddeti): VibrationEffect {
        val k = VibrationEffect.startComposition()

        when (siddet) {
            TitresimSiddeti.COK_HAFIF ->
                k.addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.45f)
            TitresimSiddeti.HAFIF ->
                k.addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.9f)
            TitresimSiddeti.ORTA ->
                k.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.7f)
            TitresimSiddeti.GUCLU -> {
                k.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1f)
                if (tokIlkellerVar && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    gucluGovdesi(k)
                }
            }
            TitresimSiddeti.AGIR -> {
                if (tokIlkellerVar && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    // Tok darbe + arkasından alçak frekanslı gövde: ağırlığı veren şey bu.
                    agirGovdesi(k)
                } else {
                    k.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1f)
                    k.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.8f, 18)
                }
            }
            TitresimSiddeti.SARSICI -> {
                // Cihazın verebildiği tavan: tok gövde + arka arkaya tam güç
                // pekiştirme. Tek bir darbede yoğunluğun tavanı 1,0'dır;
                // "daha güçlü" istendiğinde artırılacak başka bir sayı yoktur.
                // Gücü asıl veren, motoru birkaç on milisaniye arayla arka
                // arkaya sürmektir: kulak tek vuruş duyar, el ağırlığı belirgin
                // biçimde daha fazla hisseder.
                if (tokIlkellerVar && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    sarsiciGovdesi(k)
                } else {
                    k.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1f)
                    k.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1f, 16)
                    k.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1f, 32)
                }
            }
            TitresimSiddeti.KAPALI -> Unit
        }
        return k.compose()
    }

    /** SARSICI'nın tok ilkelli gövdesi. API 31'e özgü ilkeller ayrı
     *  fonksiyonda tutuluyor ki Lint'in NewApi denetimi tatmin olsun. */
    @RequiresApi(Build.VERSION_CODES.S)
    private fun sarsiciGovdesi(k: VibrationEffect.Composition) {
        k.addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 1f)
        k.addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 1f, 14)
        k.addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 1f, 28)
        k.addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 1f, 44)
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun dorukKompozisyonu(desen: DorukDeseni): VibrationEffect {
        val k = VibrationEffect.startComposition()

        when (desen) {
            DorukDeseni.CIFT_VURUS -> {
                k.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.8f)
                k.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1f, 90)
            }
            DorukDeseni.YUKSELEN -> {
                k.addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.5f)
                k.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.75f, 80)
                k.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1f, 80)
            }
            DorukDeseni.DALGA -> {
                k.addPrimitive(VibrationEffect.Composition.PRIMITIVE_SLOW_RISE, 0.8f)
                k.addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_FALL, 0.6f, 60)
            }
            DorukDeseni.CEKIC -> {
                if (tokIlkellerVar && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    cekicGovdesi(k)
                } else {
                    k.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1f)
                    k.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.9f, 20)
                }
            }
            else -> k.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.8f)
        }
        return k.compose()
    }

    // API 31'e özgü tok ilkeller yalnızca bu yardımcılarda geçiyor; @RequiresApi
    // sayesinde Android Lint sürüm korumasını görebiliyor.

    @RequiresApi(Build.VERSION_CODES.S)
    private fun gucluGovdesi(k: VibrationEffect.Composition) {
        k.addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.7f, 12)
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun agirGovdesi(k: VibrationEffect.Composition) {
        k.addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 1f)
        k.addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 1f, 10)
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun cekicGovdesi(k: VibrationEffect.Composition) {
        k.addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 1f)
        k.addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.9f, 14)
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private fun hedefGovdesi(k: VibrationEffect.Composition) {
        k.addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 1f, 100)
    }

    // -------------------------------------------------------------- dalga

    /**
     * Zen ekranındaki sürekli, şiddeti anlık değişen dalga titreşimi.
     *
     * iOS CoreHaptics'te gerçek bir "sürekli oynatıcı" var: bir kez başlatılıp
     * şiddeti akıcı biçimde sürülebiliyor (`dalgaSeviyesi` çağrıları arasında
     * motor kendiliğinden titreşmeye devam ediyor). Android'in `VibrationEffect`
     * API'sinde bunun birebir karşılığı yok; en yakın taklit, [dalgaSeviyesi]'nin
     * çağrıldığı her karede (bkz. `ZenGorunum.kt`, ~40 ms'de bir) o anki
     * şiddette **kısa bir titreşim tetiklemesi** — aralık, tek darbenin
     * süresinden kısa tutulduğu için darbeler görünürde kesintisiz bir uğultuya
     * birleşiyor. Genlik kontrolü olmayan cihazlarda (bkz. [Yetenek.TEMEL])
     * dereceli şiddet zaten anlamsız olduğundan hiçbir şey çalınmıyor.
     */
    /**
     * Bir dalga kenara çarptı — tek, ayrık bir darbe.
     *
     * @param guc 0…1; dalganın o andaki enerjisi. Zayıf çarpmalar hiç
     *   çalınmaz, güçlüler motoru tam sürer.
     *
     * Önceki hâl sürekli şiddet sürmeye çalışıyordu: her karede (~40 ms)
     * `vibrate()` çağrılıyordu. Her çağrı çalmakta olan titreşimi kesip
     * yeniden başlattığı için motor kurulamıyor, üstelik sistem bu sıklıktaki
     * istekleri kısabiliyordu — sonuçta hiç hissedilmiyordu. Ayrık darbe
     * Android'in iyi yaptığı şey.
     */
    fun dalgaCarpmasi(guc: Float) {
        val v = titresim ?: return
        val g = guc.coerceIn(0f, 1f)
        if (g < 0.12f) return

        val simdi = System.currentTimeMillis()
        // Aynı anda birkaç dalga birden çarpabiliyor; hepsini çalmak motoru
        // boğar ve tek bir bulanık uğultuya dönüşür.
        if (simdi - sonDalgaCarpmasi < 45) return
        sonDalgaCarpmasi = simdi

        val genlik = (60 + 195 * g).toInt().coerceIn(1, 255)
        val sure = (14 + 26 * g).toLong()
        when (yetenek) {
            Yetenek.KOMPOZISYON, Yetenek.GENLIK ->
                cal(v, VibrationEffect.createOneShot(sure, genlik))
            Yetenek.TEMEL ->
                cal(v, VibrationEffect.createOneShot(sure, VibrationEffect.DEFAULT_AMPLITUDE))
            Yetenek.YOK -> {}
        }
    }

    private var sonDalgaCarpmasi = 0L

    private fun cal(v: Vibrator, etki: VibrationEffect) {
        runCatching { v.vibrate(etki, nitelikler) }
    }
}
