package com.ozden.zikir.gorunum

import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.navigation.NavHostController
import com.ozden.zikir.model.Ayarlar
import com.ozden.zikir.model.LocalPalet
import com.ozden.zikir.model.Palet
import com.ozden.zikir.model.VirdAdimi
import com.ozden.zikir.ses.TespihSesi
import com.ozden.zikir.veri.Ritim
import com.ozden.zikir.veri.VurusSonucu
import com.ozden.zikir.veri.ZikirDepo
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.roundToInt

private const val OTOMATIK_CIKIS_SURESI_SN = 0.9f

/**
 * Otomatik zikir — kişi elle çekmez; ritim motoru belirlenen tempoda sesi ve
 * titreşimi verir, sayaç kendiliğinden ilerler. `Gorunum/OtomatikGorunum.swift`'in
 * Android karşılığı.
 *
 * Zen ekranıyla aynı havayı taşır: sade zemin, her vuruşta ortadan yayılan su
 * halkaları, görünürde düğme yok. Kontroller ekrana dokununca açılan bir
 * panelde durur, çıkmak için basılı tutulur.
 *
 * **İki kaynaktan biriyle çalışır** ([ZenKaynagi], Zen ekranıyla paylaşılır):
 * [ZenKaynagi.ZIKIR] seçili zikri kendi hedefine kadar sürer; [ZenKaynagi.VIRD]
 * aktif virdin bulunulan adımını sürer, adım dolunca kendiliğinden bir
 * sonrakine geçer ve yalnızca vird bitince durur.
 */
@Composable
fun OtomatikGorunum(depo: ZikirDepo, nav: NavHostController, kaynak: ZenKaynagi = ZenKaynagi.ZIKIR) {
    val palet = LocalPalet.current
    val ayarlar = depo.ayarlar
    val ritim = remember { Ritim() }
    val dalgalar = remember { DalgaMotoru() }
    val kapsam = rememberCoroutineScope()

    var panelAcik by remember { mutableStateOf(true) }
    var vurusVakitleri by remember { mutableStateOf(listOf<Long>()) }
    val nabiz = remember { Animatable(1f) }
    var basmaBaslangicNano by remember { mutableStateOf<Long?>(null) }
    var basmaNoktasi by remember { mutableStateOf(Offset.Zero) }
    var cikiliyor by remember { mutableStateOf(false) }
    var ipucuGoster by remember { mutableStateOf(true) }

    val zikir = depo.seciliZikir
    val adim: VirdAdimi? = depo.virdAdimi

    val arapca = if (kaynak == ZenKaynagi.VIRD) (adim?.arapca ?: "") else zikir.arapca
    val okunus = if (kaynak == ZenKaynagi.VIRD) (adim?.okunus ?: "") else zikir.okunus
    val sayi = if (kaynak == ZenKaynagi.VIRD) depo.virdDurumu.adimSayaci else depo.sayac(zikir.id)
    val hedef = if (kaynak == ZenKaynagi.VIRD) (adim?.adet ?: 0) else zikir.hedef
    val adimSirasi: String? =
        if (kaynak == ZenKaynagi.VIRD) "adım ${depo.virdDurumu.adimIndeksi + 1}/${depo.aktifVird.adimSayisi}" else null

    fun cik() {
        if (cikiliyor) return
        cikiliyor = true
        basmaBaslangicNano = null
        ritim.durdur()
        depo.haptik.secim()
        nav.popBackStack()
    }

    fun baslatDurdur() {
        depo.haptik.secim()
        if (ritim.calisiyor) {
            ritim.durdur()
            return
        }
        val hizlanma = ayarlar.otomatikHizlanma
        ritim.baslat(
            tempo = ayarlar.otomatikTempo.toDouble(),
            varis = if (hizlanma) ayarlar.otomatikVarisTempo.toDouble() else null,
            hizlanmaSuresi = if (hizlanma) ayarlar.otomatikHizlanmaDakika.toDouble() * 60 else 0.0
        )
        // Başlayınca panel çekilsin, ekran sadeleşsin.
        kapsam.launch {
            delay(600)
            panelAcik = false
        }
    }

    fun ritmiVur() {
        val simdi = System.currentTimeMillis()
        var liste = vurusVakitleri
        val son = liste.lastOrNull()
        if (son != null && simdi - son > 3000) liste = emptyList()
        liste = liste + simdi
        if (liste.size > 5) liste = liste.drop(1)
        vurusVakitleri = liste
        depo.haptik.vurus(ayarlar.vurusTitresimi)

        if (liste.size < 2) return
        var toplamMs = 0L
        for (i in 1 until liste.size) toplamMs += liste[i] - liste[i - 1]
        val ortalamaMs = toplamMs.toDouble() / (liste.size - 1)
        if (ortalamaMs <= 200.0) return

        val tempo = (60_000.0 / ortalamaMs).coerceIn(Ritim.EN_DUSUK_TEMPO, Ritim.EN_YUKSEK_TEMPO)
        depo.ayarlariGuncelle { it.copy(otomatikTempo = tempo.roundToInt().toFloat()) }
        ritim.tempoDegistir(tempo)
    }

    fun dokunuldu(nokta: Offset) {
        panelAcik = !panelAcik
    }

    // ------------------------------------------------------------ yaşam döngüsü

    val gorunum = LocalView.current
    val baglam = LocalContext.current
    DisposableEffect(Unit) {
        if (kaynak == ZenKaynagi.VIRD) depo.virdiHazirla()
        TespihSesi.gerekirseHazirla(ayarlar, zorla = ayarlar.otomatikSes)
        gorunum.keepScreenOn = true
        ritim.vurus = { vurusIsle(depo, dalgalar, kaynak) }

        val pencere = (baglam as? Activity)?.window
        val denetleyici = pencere?.let { WindowInsetsControllerCompat(it, gorunum) }
        denetleyici?.let {
            it.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            it.hide(WindowInsetsCompat.Type.systemBars())
        }

        onDispose {
            ritim.durdur()
            ritim.serbestBirak()
            dalgalar.bosalt()
            dalgalar.serbestBirak()
            gorunum.keepScreenOn = ayarlar.ekranAcikKalsin
            denetleyici?.show(WindowInsetsCompat.Type.systemBars())
            depo.acikOturumlariKapat()
            depo.kaydetHemen()
        }
    }

    // Ekran arka plana düşünce ritmi durdur — titreşim zaten arkada çalmaz,
    // sessizce kaymak yerine durmak daha dürüst.
    val yasamDongusuSahibi = LocalLifecycleOwner.current
    DisposableEffect(yasamDongusuSahibi) {
        val gozlemci = LifecycleEventObserver { _, olay ->
            if (olay == Lifecycle.Event.ON_PAUSE) ritim.durdur()
        }
        yasamDongusuSahibi.lifecycle.addObserver(gozlemci)
        onDispose { yasamDongusuSahibi.lifecycle.removeObserver(gozlemci) }
    }

    LaunchedEffect(ayarlar.otomatikSes) {
        TespihSesi.gerekirseHazirla(ayarlar, zorla = ayarlar.otomatikSes)
    }

    LaunchedEffect(Unit) {
        delay(6000)
        ipucuGoster = false
    }

    LaunchedEffect(ritim.vurusSayisi) {
        if (ritim.vurusSayisi <= 0) return@LaunchedEffect
        nabiz.animateTo(1.05f, tween(70))
        nabiz.animateTo(1f, tween(180))
    }

    // Basılı tutma sürüyorken çıkış halkasını yeniden çizmek için kare döngüsü.
    var cikisOrani by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(basmaBaslangicNano) {
        val baslangic = basmaBaslangicNano ?: run { cikisOrani = 0f; return@LaunchedEffect }
        while (isActive && basmaBaslangicNano == baslangic) {
            val oran = ((System.nanoTime() - baslangic) / 1_000_000_000f / OTOMATIK_CIKIS_SURESI_SN).coerceIn(0f, 1f)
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
            .pointerInput(Unit) {
                awaitEachGesture {
                    val ilkDown = awaitFirstDown(requireUnconsumed = false)
                    val baslangicZamani = System.nanoTime()
                    val baslangicNoktasi = ilkDown.position
                    basmaBaslangicNano = baslangicZamani
                    basmaNoktasi = baslangicNoktasi
                    var cikisTetiklendi = false
                    var enBuyukHareket = 0f

                    while (true) {
                        val olay = awaitPointerEvent()
                        val degisim = olay.changes.firstOrNull { it.id == ilkDown.id } ?: break

                        if (!degisim.pressed) {
                            val sureSn = (System.nanoTime() - baslangicZamani) / 1_000_000_000f
                            basmaBaslangicNano = null
                            if (!cikiliyor && !cikisTetiklendi &&
                                sureSn < OTOMATIK_CIKIS_SURESI_SN && enBuyukHareket < 28f
                            ) {
                                dokunuldu(degisim.position)
                            }
                            break
                        }

                        val hareketMesafesi = mesafeOtomatik(degisim.position, baslangicNoktasi)
                        enBuyukHareket = maxOf(enBuyukHareket, hareketMesafesi)

                        val gecenSn = (System.nanoTime() - baslangicZamani) / 1_000_000_000f
                        if (!cikisTetiklendi && gecenSn >= OTOMATIK_CIKIS_SURESI_SN && hareketMesafesi < 40f) {
                            cikisTetiklendi = true
                            cik()
                        }
                        degisim.consume()
                    }
                }
            }
    ) {
        DalgaAlani(motor = dalgalar, renk = palet.vurgu, modifier = Modifier.fillMaxSize())

        OtomatikMetinKatmani(
            arapcaGoster = ayarlar.arapcaGoster, arapca = arapca, okunus = okunus,
            sayi = sayi, hedef = hedef, adimSirasi = adimSirasi,
            ritimCalisiyor = ritim.calisiyor, anlikTempo = ritim.anlikTempo,
            nabiz = nabiz.value, palet = palet
        )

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

        AnimatedVisibility(
            visible = panelAcik,
            enter = slideInVertically(animationSpec = tween(300)) { it } + fadeIn(tween(300)),
            exit = slideOutVertically(animationSpec = tween(400)) { it } + fadeOut(tween(400)),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            OtomatikKontrolPaneli(
                depo = depo, ayarlar = ayarlar, ritim = ritim, palet = palet,
                onBaslatDurdur = { baslatDurdur() }, onRitmiVur = { ritmiVur() }
            )
        }

        if (!panelAcik && ipucuGoster) {
            Text(
                if (ritim.calisiyor) "ayar için dokun · çıkmak için basılı tut"
                else "başlatmak için dokun · çıkmak için basılı tut",
                fontSize = 11.sp, color = palet.ucuncuMetin,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 46.dp)
            )
        }
    }
}

@Composable
private fun OtomatikMetinKatmani(
    arapcaGoster: Boolean, arapca: String, okunus: String, sayi: Int, hedef: Int,
    adimSirasi: String?, ritimCalisiyor: Boolean, anlikTempo: Float, nabiz: Float, palet: Palet
) {
    Column(
        Modifier.fillMaxSize().padding(top = 70.dp, bottom = 150.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.weight(1f, fill = false))

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (arapcaGoster && arapca.isNotBlank()) {
                ArapcaMetin(arapca, boyut = otomatikArapcaBoyutu(arapca), modifier = Modifier.padding(horizontal = 26.dp))
            }
            if (okunus.isNotBlank()) {
                Text(
                    okunus, fontSize = 20.sp, color = palet.metin.copy(alpha = 0.9f),
                    modifier = Modifier.padding(horizontal = 30.dp)
                )
            }
        }

        Spacer(Modifier.weight(1f, fill = false).padding(top = 20.dp))

        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                "$sayi", fontSize = 88.sp, fontWeight = FontWeight.Light,
                color = palet.metin.copy(alpha = 0.9f), maxLines = 1,
                modifier = Modifier.scale(nabiz)
            )
            if (hedef > 0) {
                Text("hedef $hedef", fontSize = 12.sp, color = palet.ikincilMetin)
            }
            if (adimSirasi != null) {
                Text(adimSirasi, fontSize = 11.sp, color = palet.ucuncuMetin)
            }
            if (ritimCalisiyor) {
                Text(
                    "${anlikTempo.roundToInt()} / dk", fontSize = 11.sp, color = palet.vurgu,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }

        Spacer(Modifier.weight(1f, fill = false).padding(top = 40.dp))
    }
}

@Composable
private fun OtomatikKontrolPaneli(
    depo: ZikirDepo, ayarlar: Ayarlar, ritim: Ritim, palet: Palet,
    onBaslatDurdur: () -> Unit, onRitmiVur: () -> Unit
) {
    val tempoSteps = (Ritim.EN_YUKSEK_TEMPO - Ritim.EN_DUSUK_TEMPO).toInt() - 1
    val dakikaSteps = 18

    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .padding(horizontal = 16.dp)
            .padding(bottom = 42.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(palet.kart.copy(alpha = 0.96f))
            .padding(18.dp)
    ) {
        Button(
            onClick = onBaslatDurdur,
            colors = ButtonDefaults.buttonColors(containerColor = if (ritim.calisiyor) Color(0xFFD32F2F) else palet.vurgu),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(if (ritim.calisiyor) Icons.Filled.Stop else Icons.Filled.PlayArrow, null)
            Spacer(Modifier.width(8.dp))
            Text(if (ritim.calisiyor) "Durdur" else "Başlat", fontWeight = FontWeight.SemiBold)
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Tempo", fontSize = 14.sp, color = palet.ikincilMetin)
                Text(
                    "${ayarlar.otomatikTempo.roundToInt()} / dk", fontSize = 14.sp,
                    fontWeight = FontWeight.Medium, color = palet.vurgu
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Slider(
                    value = ayarlar.otomatikTempo,
                    onValueChange = { v -> depo.ayarlariGuncelle { it.copy(otomatikTempo = v) } },
                    onValueChangeFinished = { ritim.tempoDegistir(ayarlar.otomatikTempo.toDouble()) },
                    valueRange = Ritim.EN_DUSUK_TEMPO.toFloat()..Ritim.EN_YUKSEK_TEMPO.toFloat(),
                    steps = tempoSteps,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onRitmiVur,
                    modifier = Modifier.size(44.dp).clip(CircleShape).background(palet.dolgu)
                ) {
                    Icon(Icons.Filled.TouchApp, null, tint = palet.vurgu)
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OtomatikAnahtar(Icons.Filled.VolumeUp, "Ses", ayarlar.otomatikSes, palet, Modifier.weight(1f)) {
                depo.haptik.secim(); depo.ayarlariGuncelle { it.copy(otomatikSes = !it.otomatikSes) }
            }
            OtomatikAnahtar(Icons.Filled.GraphicEq, "Titreşim", ayarlar.otomatikTitresim, palet, Modifier.weight(1f)) {
                depo.haptik.secim(); depo.ayarlariGuncelle { it.copy(otomatikTitresim = !it.otomatikTitresim) }
            }
            OtomatikAnahtar(Icons.Filled.Speed, "Hızlanma", ayarlar.otomatikHizlanma, palet, Modifier.weight(1f)) {
                depo.haptik.secim(); depo.ayarlariGuncelle { it.copy(otomatikHizlanma = !it.otomatikHizlanma) }
            }
        }

        if (ayarlar.otomatikHizlanma) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        "Varış ${ayarlar.otomatikVarisTempo.roundToInt()} / dk",
                        fontSize = 12.sp, color = palet.ucuncuMetin
                    )
                    Text(
                        "${ayarlar.otomatikHizlanmaDakika.roundToInt()} dk'da",
                        fontSize = 12.sp, color = palet.ucuncuMetin
                    )
                }
                Slider(
                    value = ayarlar.otomatikVarisTempo,
                    onValueChange = { v -> depo.ayarlariGuncelle { it.copy(otomatikVarisTempo = v) } },
                    valueRange = Ritim.EN_DUSUK_TEMPO.toFloat()..Ritim.EN_YUKSEK_TEMPO.toFloat(),
                    steps = tempoSteps
                )
                Slider(
                    value = ayarlar.otomatikHizlanmaDakika,
                    onValueChange = { v -> depo.ayarlariGuncelle { it.copy(otomatikHizlanmaDakika = v) } },
                    valueRange = 1f..20f,
                    steps = dakikaSteps
                )
            }
        }
    }
}

@Composable
private fun OtomatikAnahtar(
    simge: ImageVector, ad: String, acik: Boolean, palet: Palet, modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (acik) palet.vurgu.copy(alpha = 0.18f) else palet.dolgu)
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp)
    ) {
        Icon(simge, null, tint = if (acik) palet.vurgu else palet.ucuncuMetin, modifier = Modifier.size(20.dp))
        Text(ad, fontSize = 11.sp, color = if (acik) palet.vurgu else palet.ucuncuMetin)
    }
}

/**
 * Ritim motorunun her vuruşta çağırdığı işleyici. `false` dönerse ritim durur.
 *
 * Vird kaynağında adım dolunca **durmaz**: bir sonraki adıma geçip devam eder.
 * Yalnızca virdin tamamı bitince durur. Zikir kaynağında ise hedefe varınca
 * durur — orada devam edecek bir sonraki adım yok.
 *
 * Üst seviye (composable'ın dışında) bilerek: ritmin tuttuğu kapanış, bir
 * composition'ın durumunu değil yalnızca `depo`/`dalgalar` referanslarını
 * yakalasın.
 */
private fun vurusIsle(depo: ZikirDepo, dalgalar: DalgaMotoru, kaynak: ZenKaynagi): Boolean {
    val sonuc: VurusSonucu = when (kaynak) {
        ZenKaynagi.ZIKIR -> depo.artir(depo.seciliZikir)
        ZenKaynagi.VIRD -> {
            val adim = depo.virdAdimi
            if (depo.virdDurumu.tamamlandi || adim == null || depo.virdDurumu.adimSayaci >= adim.adet) {
                return false
            }
            depo.virdArtir()
        }
    }

    if (depo.ayarlar.otomatikSes) TespihSesi.cal()

    if (depo.ayarlar.otomatikTitresim) {
        when (sonuc) {
            is VurusSonucu.Normal -> depo.haptik.vurus(depo.ayarlar.vurusTitresimi)
            is VurusSonucu.Doruk -> depo.haptik.doruk(depo.ayarlar.dorukDeseni)
            is VurusSonucu.Hedef -> depo.haptik.hedefTamamlandi()
        }
    }

    when (sonuc) {
        is VurusSonucu.Normal -> dalgalar.merkezdenEkle(0.9)
        is VurusSonucu.Doruk -> dalgalar.merkezdenEkle(1.7)
        is VurusSonucu.Hedef -> dalgalar.merkezdenEkle(2.3)
    }

    if (sonuc !is VurusSonucu.Hedef) return true

    return when (kaynak) {
        ZenKaynagi.ZIKIR -> false
        ZenKaynagi.VIRD -> {
            depo.virdSonraki()
            !depo.virdDurumu.tamamlandi
        }
    }
}

private fun mesafeOtomatik(a: Offset, b: Offset): Float =
    hypot((a.x - b.x).toDouble(), (a.y - b.y).toDouble()).toFloat()

/** Otomatik ekranında Arapça yazı tipi boyutu — Zen ekranıyla aynı ölçek. */
private fun otomatikArapcaBoyutu(metin: String): Int = when (metin.length) {
    in 0..18 -> 40
    in 19..45 -> 30
    in 46..110 -> 23
    else -> 19
}
