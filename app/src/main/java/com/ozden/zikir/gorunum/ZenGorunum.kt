package com.ozden.zikir.gorunum

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.navigation.NavHostController
import com.ozden.zikir.model.LocalPalet
import com.ozden.zikir.model.SaymaModu
import com.ozden.zikir.model.TitresimSiddeti
import com.ozden.zikir.model.VirdAdimi
import com.ozden.zikir.ses.StokSes
import com.ozden.zikir.veri.VurusSonucu
import com.ozden.zikir.veri.ZikirDepo
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.max

/** Zen ve Otomatik zikir ekranlarının neyi saydığı. */
enum class ZenKaynagi {
    /** Seçili zikir, kendi hedefiyle. */
    ZIKIR,
    /** Aktif virdin bulunulan adımı; adım dolunca kendiliğinden bir sonrakine geçer. */
    VIRD
}

private const val CIKIS_SURESI_SN = 0.9f

/**
 * Zikir ve vird ekranlarının sade hâli — `Gorunum/ZenGorunum.swift`'in
 * Android karşılığı.
 *
 * Ekranda yalnızca Arapça metin, okunuş, anlam ve kaçıncı çekildiği durur;
 * başlık çubuğu, sekmeler, düğmeler yoktur. Dokunulan yerden su halkaları
 * yayılır, kenara çarpınca geri döner ve sönene kadar devam eder. Çıkmak
 * için ekrana basılı tutulur.
 *
 * **Sayma yöntemi dalganın biçimini de belirler.** Dokunma modunda her
 * dokunuş her yöne aynı açılan tek bir halka üretir. Sürükleme modunda
 * parmak ardında iz halkaları bırakır.
 *
 * Tek dokunuş, sürükleme VE uzun-basışla-çıkış — SwiftUI'de üç ayrı jest
 * (`DragGesture` + `simultaneousGesture(LongPressGesture)`) aynı dokunuşu
 * paylaşabiliyor; Compose'da bunun karşılığı `awaitEachGesture` ile elle
 * yazılmış tek bir düşük seviyeli işaretçi döngüsü — süre ve hareket mesafesi
 * burada elle yoklanıyor.
 */
@Composable
fun ZenGorunum(depo: ZikirDepo, nav: NavHostController, kaynak: ZenKaynagi = ZenKaynagi.ZIKIR) {
    val palet = LocalPalet.current
    val ayarlar = depo.ayarlar
    val dalgalar = remember { DalgaMotoru() }
    val kapsam = rememberCoroutineScope()

    var cikiliyor by remember { mutableStateOf(false) }
    var basmaBaslangicNano by remember { mutableStateOf<Long?>(null) }
    var basmaNoktasi by remember { mutableStateOf(Offset.Zero) }
    var ipucuGoster by remember { mutableStateOf(true) }
    var haptikGorevAktif by remember { mutableStateOf(false) }

    val zikir = depo.seciliZikir
    val adim: VirdAdimi? = depo.virdAdimi

    val arapca = if (kaynak == ZenKaynagi.VIRD) (adim?.arapca ?: "") else zikir.arapca
    // Sûre adımlarında tam okunuş ve meal, adımın bağlı olduğu zikirden gelir.
    val adimZikri = adim?.zikirID?.let { depo.zikir(it) }
    val okunus = if (kaynak == ZenKaynagi.VIRD)
        (adimZikri?.okunusTam?.ifEmpty { adim?.okunus ?: "" } ?: (adim?.okunus ?: ""))
    else zikir.gosterilecekOkunus
    val anlam = if (kaynak == ZenKaynagi.VIRD)
        (adimZikri?.meal?.ifEmpty { adim?.anlam ?: "" } ?: (adim?.anlam ?: ""))
    else zikir.gosterilecekAnlam
    val sayi = if (kaynak == ZenKaynagi.VIRD) depo.virdDurumu.adimSayaci else depo.sayac(zikir.id)
    val hedef = if (kaynak == ZenKaynagi.VIRD) (adim?.adet ?: 0) else zikir.hedef
    val virdBitti = kaynak == ZenKaynagi.VIRD && depo.virdDurumu.tamamlandi
    // Klasik bir usul iddiası değil, kısa bir öneri: bu zikri çekerken zihinde
    // neye odaklanılabileceğine dair. Boşsa üst çubukta düğme çıkmaz.
    val icsellestirme = if (kaynak == ZenKaynagi.VIRD) (adimZikri?.icsellestirme ?: "") else zikir.icsellestirme
    var icsellestirmeAcik by remember { mutableStateOf(false) }

    fun zenCik() {
        if (cikiliyor) return
        cikiliyor = true
        basmaBaslangicNano = null
        depo.haptik.secim()
        nav.popBackStack()
    }

    /**
     * Dalga titreşimi. Döngü her karede dalga motoruna "son çağrıdan bu yana
     * hangi çarpmalar oldu" diye sorar ve her çarpma için **bir** darbe çalar.
     *
     * Önceki hâl sürekli şiddet sürmeye çalışıyordu ve Android'de hiç
     * hissedilmiyordu: her karede yapılan `vibrate()` çağrısı çalmakta olanı
     * kesip yeniden başlatıyordu. Ayrık çarpma darbesi hem çalışıyor hem de
     * aslında istenen şey — dalganın kenara vurduğu anın hissedilmesi.
     */
    fun haptikDonguBaslat() {
        if (ayarlar.vurusTitresimi == TitresimSiddeti.KAPALI || haptikGorevAktif) return
        haptikGorevAktif = true
        kapsam.launch {
            try {
                while (isActive) {
                    val carpan = ayarlar.vurusTitresimi.yogunluk
                    for (guc in dalgalar.carpmalar(System.nanoTime())) {
                        depo.haptik.dalgaCarpmasi((guc * carpan).toFloat())
                    }
                    if (!dalgalar.canliVar) break
                    delay(16)
                }
            } finally {
                haptikGorevAktif = false
            }
        }
    }

    fun dalgaGucu(sonuc: VurusSonucu): Double = when (sonuc) {
        is VurusSonucu.Normal -> 1.0
        is VurusSonucu.Doruk -> 1.7
        is VurusSonucu.Hedef -> 2.3
    }

    fun sesVeTitresim(sonuc: VurusSonucu) {
        StokSes.cal(ayarlar)
        when (sonuc) {
            is VurusSonucu.Normal -> depo.haptik.vurus(ayarlar.vurusTitresimi)
            is VurusSonucu.Doruk -> depo.haptik.doruk(ayarlar.dorukDeseni)
            is VurusSonucu.Hedef ->
                if (ayarlar.hedefteTitresim) depo.haptik.hedefTamamlandi()
                else depo.haptik.doruk(ayarlar.dorukDeseni)
        }
    }

    fun ileri(nokta: Offset) {
        val sonuc: VurusSonucu = when (kaynak) {
            ZenKaynagi.ZIKIR -> depo.artir(zikir)
            ZenKaynagi.VIRD -> {
                val guncelAdim = depo.virdAdimi
                if (depo.virdDurumu.tamamlandi || guncelAdim == null ||
                    depo.virdDurumu.adimSayaci >= guncelAdim.adet
                ) return
                depo.virdArtir()
            }
        }
        sesVeTitresim(sonuc)
        dalgalar.ekle(nokta, dalgaGucu(sonuc))
        haptikDonguBaslat()
        // Zende düğme yok: adım dolunca bir sonrakine kendiliğinden geçilir.
        if (kaynak == ZenKaynagi.VIRD && sonuc is VurusSonucu.Hedef) depo.virdSonraki()
    }

    fun geri(nokta: Offset) {
        val oldu = when (kaynak) {
            ZenKaynagi.ZIKIR -> depo.azalt(zikir)
            ZenKaynagi.VIRD -> depo.virdAzalt()
        }
        if (!oldu) return
        StokSes.cal(ayarlar)
        if (ayarlar.geriSayimTitresimi) depo.haptik.geriVurus(ayarlar.vurusTitresimi)
        dalgalar.ekle(nokta, 0.7)
        haptikDonguBaslat()
    }

    fun yukariHareket(nokta: Offset) {
        if (ayarlar.saymaModu == SaymaModu.SURUKLEME && ayarlar.suruklemeTersCevir) geri(nokta) else ileri(nokta)
    }
    fun asagiHareket(nokta: Offset) {
        if (ayarlar.suruklemeTersCevir) ileri(nokta) else geri(nokta)
    }

    // ------------------------------------------------------------ yaşam döngüsü

    val gorunum = LocalView.current
    val baglam = LocalContext.current
    DisposableEffect(Unit) {
        if (kaynak == ZenKaynagi.VIRD) depo.virdiHazirla()
        StokSes.hazirla(baglam, ayarlar)
        gorunum.keepScreenOn = true

        val pencere = (baglam as? Activity)?.window
        val denetleyici = pencere?.let { WindowInsetsControllerCompat(it, gorunum) }
        denetleyici?.let {
            it.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            it.hide(WindowInsetsCompat.Type.systemBars())
        }

        onDispose {
            dalgalar.serbestBirak()
            gorunum.keepScreenOn = ayarlar.ekranAcikKalsin
            denetleyici?.show(WindowInsetsCompat.Type.systemBars())
            depo.kaydetHemen()
        }
    }

    LaunchedEffect(Unit) {
        delay(5000)
        ipucuGoster = false
    }

    // Basılı tutma sürüyorken çıkış halkasını yeniden çizmek için kare döngüsü.
    var cikisOrani by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(basmaBaslangicNano) {
        val baslangic = basmaBaslangicNano ?: run { cikisOrani = 0f; return@LaunchedEffect }
        while (isActive && basmaBaslangicNano == baslangic) {
            val oran = ((System.nanoTime() - baslangic) / 1_000_000_000f / CIKIS_SURESI_SN).coerceIn(0f, 1f)
            cikisOrani = oran
            withFrameNanos { }
        }
    }

    // ------------------------------------------------------------------- gövde

    Box(
        Modifier
            .fillMaxSize()
            .background(palet.zemin)
            .onSizeChanged { dalgalar.ekranBoyutu = Size(it.width.toFloat(), it.height.toFloat()) }
            .pointerInput(kaynak, ayarlar.saymaModu) {
                var sonIzNoktasi: Offset? = null
                var suruklemeTabani = 0f
                var flickSayildi = false

                awaitEachGesture {
                    val ilkDown = awaitFirstDown(requireUnconsumed = false)
                    val baslangicZamani = System.nanoTime()
                    val baslangicNoktasi = ilkDown.position
                    basmaBaslangicNano = baslangicZamani
                    basmaNoktasi = baslangicNoktasi
                    sonIzNoktasi = baslangicNoktasi
                    suruklemeTabani = 0f
                    flickSayildi = false
                    var cikisTetiklendi = false
                    var enBuyukHareket = 0f

                    while (true) {
                        val olay = awaitPointerEvent()
                        val degisim = olay.changes.firstOrNull { it.id == ilkDown.id } ?: break

                        if (!degisim.pressed) {
                            val sureSn = (System.nanoTime() - baslangicZamani) / 1_000_000_000f
                            basmaBaslangicNano = null
                            sonIzNoktasi = null
                            suruklemeTabani = 0f
                            flickSayildi = false
                            if (!cikiliyor && !cikisTetiklendi && !degisim.isConsumed &&
                                ayarlar.saymaModu == SaymaModu.DOKUNMA &&
                                sureSn < CIKIS_SURESI_SN && enBuyukHareket < 28f
                            ) {
                                ileri(degisim.position)
                            }
                            break
                        }

                        val hareketMesafesi = mesafe(degisim.position, baslangicNoktasi)
                        enBuyukHareket = max(enBuyukHareket, hareketMesafesi)

                        val gecenSn = (System.nanoTime() - baslangicZamani) / 1_000_000_000f
                        if (!cikisTetiklendi && gecenSn >= CIKIS_SURESI_SN && hareketMesafesi < 40f) {
                            cikisTetiklendi = true
                            zenCik()
                        }

                        if (ayarlar.saymaModu == SaymaModu.SURUKLEME) {
                            val onceki = sonIzNoktasi ?: degisim.position
                            if (mesafe(degisim.position, onceki) >= 15f) {
                                sonIzNoktasi = degisim.position
                                dalgalar.ekle(degisim.position, DalgaMotoru.IZ_GUCU, iz = true)
                                haptikDonguBaslat()
                            }

                            val esik = max(12f, ayarlar.suruklemeEsigi)
                            val dikeyFark = degisim.position.y - baslangicNoktasi.y
                            if (!ayarlar.suruklemeCoklu) {
                                if (!flickSayildi) {
                                    if (dikeyFark <= -esik) { flickSayildi = true; yukariHareket(degisim.position) }
                                    else if (dikeyFark >= esik) { flickSayildi = true; asagiHareket(degisim.position) }
                                }
                            } else {
                                var yer = dikeyFark - suruklemeTabani
                                var guvenlik = 0
                                while (yer <= -esik && guvenlik < 40) {
                                    yukariHareket(degisim.position); suruklemeTabani -= esik; yer += esik; guvenlik++
                                }
                                while (yer >= esik && guvenlik < 40) {
                                    asagiHareket(degisim.position); suruklemeTabani += esik; yer -= esik; guvenlik++
                                }
                            }
                        }
                        degisim.consume()
                    }
                }
            }
    ) {
        DalgaAlani(motor = dalgalar, renk = palet.vurgu, modifier = Modifier.fillMaxSize())

        // ------------------------------------------------------------ üst çubuk
        if (icsellestirme.isNotBlank()) {
            IconButton(
                onClick = { icsellestirmeAcik = true },
                modifier = Modifier.align(Alignment.TopStart).padding(top = 6.dp, start = 4.dp)
            ) {
                Icon(Icons.Filled.Lightbulb, "Nasıl içselleştirebilirsin", tint = palet.ucuncuMetin)
            }
        }

        // ---------------------------------------------------------------- metin
        Column(
            Modifier.fillMaxSize().padding(top = 56.dp, bottom = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (kaynak == ZenKaynagi.VIRD && !virdBitti) {
                Text(
                    "adım ${depo.virdDurumu.adimIndeksi + 1} / ${depo.aktifVird.adimSayisi}",
                    fontSize = 12.sp, color = palet.ucuncuMetin,
                    modifier = Modifier.padding(bottom = 14.dp)
                )
            }

            Spacer(Modifier.weight(1f, fill = false).heightIn(min = 12.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                if (arapca.isNotBlank()) {
                    ArapcaMetin(arapca, boyut = zenArapcaBoyutu(arapca), modifier = Modifier.padding(horizontal = 26.dp))
                }
                if (okunus.isNotBlank()) {
                    Text(
                        okunus, fontSize = 20.sp, color = palet.metin.copy(alpha = 0.9f),
                        textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 30.dp)
                    )
                }
                if (anlam.isNotBlank()) {
                    Text(
                        anlam, fontSize = 13.sp, color = palet.ikincilMetin,
                        textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 36.dp)
                    )
                }
            }

            Spacer(Modifier.weight(1f, fill = false).heightIn(min = 24.dp))

            if (virdBitti) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(
                        Icons.Filled.TaskAlt, null,
                        tint = Color(0xFF4CAF50),
                        modifier = Modifier.size(44.dp)
                    )
                    Text("Vird tamam", fontSize = 20.sp, fontWeight = FontWeight.Medium, color = palet.metin)
                }
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "$sayi", fontSize = 88.sp, fontWeight = FontWeight.Light,
                        color = palet.metin.copy(alpha = 0.9f), maxLines = 1
                    )
                    if (kaynak == ZenKaynagi.VIRD && hedef > 0) {
                        Text("/ $hedef", fontSize = 16.sp, color = palet.ikincilMetin)
                    }
                }
            }

            Spacer(Modifier.weight(1f, fill = false).heightIn(min = 30.dp))
        }

        // -------------------------------------------------------------- ipucu
        if (ipucuGoster) {
            Text(
                "çıkmak için basılı tut",
                fontSize = 11.sp, color = palet.ucuncuMetin,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 46.dp)
            )
        }

        // --------------------------------------------------------- çıkış halkası
        if (basmaBaslangicNano != null && cikisOrani > 0.15f) {
            Canvas(Modifier.fillMaxSize()) {
                drawArc(
                    color = palet.vurgu.copy(alpha = 0.45f),
                    startAngle = -90f,
                    sweepAngle = 360f * cikisOrani,
                    useCenter = false,
                    topLeft = Offset(basmaNoktasi.x - 32.dp.toPx(), basmaNoktasi.y - 32.dp.toPx()),
                    size = Size(64.dp.toPx(), 64.dp.toPx()),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }
    }

    if (icsellestirmeAcik) {
        AlertDialog(
            onDismissRequest = { icsellestirmeAcik = false },
            title = { Text("Bir öneri") },
            text = { Text(icsellestirme) },
            confirmButton = {
                TextButton(onClick = { icsellestirmeAcik = false }) { Text("Kapat") }
            }
        )
    }
}

private fun mesafe(a: Offset, b: Offset): Float =
    hypot((a.x - b.x).toDouble(), (a.y - b.y).toDouble()).toFloat()

/** Zen ekranında biraz daha büyük Arapça yazı tipi — sayaç ekranından farklı ölçekte. */
private fun zenArapcaBoyutu(metin: String): Int = when (metin.length) {
    in 0..18 -> 44
    in 19..45 -> 33
    in 46..110 -> 25
    else -> 20
}
