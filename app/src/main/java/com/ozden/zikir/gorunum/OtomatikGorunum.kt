package com.ozden.zikir.gorunum

import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.navigation.NavHostController
import com.ozden.zikir.bildirim.MetronomHizmeti
import com.ozden.zikir.model.LocalPalet
import com.ozden.zikir.model.VirdAdimi
import com.ozden.zikir.model.devirSatiri
import com.ozden.zikir.ses.StokSes
import com.ozden.zikir.veri.VurusSonucu
import com.ozden.zikir.veri.ZikirDepo
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

private const val CIKIS_SURESI_SN = 0.9f

/**
 * Otomatik zikir — kişi elle çekmez; ritim motoru belirlenen tempoda sesi ve
 * titreşimi verir, sayaç kendiliğinden ilerler. `Gorunum/OtomatikGorunum.swift`'in
 * Android karşılığı.
 *
 * Zen ekranıyla aynı havayı taşır: sade zemin, her vuruşta ortadan yayılan su
 * halkaları, görünürde düğme yok. Kontroller ekrana dokununca açılan bir
 * panelde durur, çıkmak için basılı tutulur.
 *
 * **İki kaynaktan biriyle çalışır** (Zen ekranıyla aynı [ZenKaynagi]): `ZIKIR`
 * seçili zikri kendi hedefine kadar sürer; `VIRD` aktif virdin bulunulan
 * adımını sürer, adım dolunca kendiliğinden bir sonrakine geçer ve yalnızca
 * vird bitince durur.
 */
@Composable
fun OtomatikGorunum(depo: ZikirDepo, nav: NavHostController, kaynak: ZenKaynagi = ZenKaynagi.ZIKIR) {
    val palet = LocalPalet.current
    val ayarlar = depo.ayarlar
    val ritim = remember { Ritim() }
    val dalgalar = remember { DalgaMotoru() }

    var panelAcik by remember { mutableStateOf(true) }
    var vurusVakitleriNano by remember { mutableStateOf(listOf<Long>()) }
    var nabiz by remember { mutableFloatStateOf(1f) }
    var basmaBaslangicNano by remember { mutableStateOf<Long?>(null) }
    var basmaNoktasi by remember { mutableStateOf(Offset.Zero) }
    var cikiliyor by remember { mutableStateOf(false) }
    var ipucuGoster by remember { mutableStateOf(true) }
    var dalgaAyarAcik by remember { mutableStateOf(false) }

    val nabizCanli by animateFloatAsState(nabiz, tween(90), label = "nabiz")

    val zikir = depo.seciliZikir
    val adim: VirdAdimi? = depo.virdAdimi
    val adimZikri = adim?.zikirID?.let { depo.zikir(it) }

    val arapca = if (kaynak == ZenKaynagi.VIRD) (adim?.arapca ?: "") else zikir.arapca
    val okunus = if (kaynak == ZenKaynagi.VIRD)
        (adimZikri?.okunusTam?.ifEmpty { adim?.okunus ?: "" } ?: (adim?.okunus ?: ""))
    else zikir.gosterilecekOkunus
    val sayi = if (kaynak == ZenKaynagi.VIRD) depo.virdDurumu.adimSayaci else depo.sayac(zikir.id)
    /** Bu zikri çekerken zihinde neye odaklanılabileceğine dair kısa öneri. */
    val icsellestirme = if (kaynak == ZenKaynagi.VIRD) (adimZikri?.icsellestirme ?: "") else zikir.icsellestirme
    val hedef = if (kaynak == ZenKaynagi.VIRD) (adim?.adet ?: 0) else zikir.hedef
    /** Sayının altındaki satır: zikirde devir (ayardan kapatılabilir), virdde adımın adedi. */
    val devirSatiri = when {
        hedef <= 0 -> null
        kaynak == ZenKaynagi.VIRD -> "/ $hedef"
        ayarlar.devirGoster -> zikir.devirSatiri(sayi)
        else -> null
    }
    val adimSirasi = if (kaynak == ZenKaynagi.VIRD)
        "adım ${depo.virdDurumu.adimIndeksi + 1}/${depo.aktifVird.adimSayisi}"
    else null

    val hizmetBaglami = LocalContext.current

    /** Bildirimde ve arka planda görünen başlık ile alt satır. */
    fun bildirimMetni(): Pair<String, String> = bildirimMetniOlustur(depo, kaynak)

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
            tempo = ayarlar.otomatikTempo,
            varis = if (hizlanma) ayarlar.otomatikVarisTempo else null,
            hizlanmaSuresi = if (hizlanma) ayarlar.otomatikHizlanmaDakika * 60 else 0.0
        )
        // Ses ya da titreşim açıksa metronom arka planda da sürsün.
        if (ayarlar.otomatikSes || ayarlar.otomatikTitresim) {
            val (b, a) = bildirimMetni()
            MetronomHizmeti.baslat(hizmetBaglami, b, a)
        }
        panelAcik = false
    }

    /** Ekrana vurulan ritmi tempoya çevirir. */
    fun ritmiVur() {
        val simdi = System.nanoTime()
        var vakitler = vurusVakitleriNano
        val son = vakitler.lastOrNull()
        if (son != null && (simdi - son) / 1_000_000_000.0 > 3) vakitler = emptyList()
        vakitler = (vakitler + simdi).let { if (it.size > 5) it.drop(1) else it }
        vurusVakitleriNano = vakitler
        depo.haptik.vurus(ayarlar.vurusTitresimi)

        if (vakitler.size < 2) return
        var toplamNano = 0L
        for (i in 1 until vakitler.size) toplamNano += vakitler[i] - vakitler[i - 1]
        val ortalamaSn = (toplamNano.toDouble() / (vakitler.size - 1)) / 1_000_000_000.0
        if (ortalamaSn <= 0.2) return

        val tempo = (60.0 / ortalamaSn).coerceIn(Ritim.enDusukTempo, Ritim.enYuksekTempo)
        depo.ayarlariGuncelle { it.copy(otomatikTempo = tempo.roundToInt().toDouble()) }
        ritim.tempoDegistir(tempo)
    }

    // ------------------------------------------------------------ yaşam döngüsü

    val gorunum = LocalView.current
    val baglam = LocalContext.current
    EkraniUyanikTut()
    FonSesiIstegi(depo)
    DisposableEffect(Unit) {
        if (kaynak == ZenKaynagi.VIRD) depo.virdiHazirla()
        StokSes.hazirla(baglam, if (ayarlar.otomatikSes) ayarlar.copy(sesAcik = true) else ayarlar)

        val pencere = (baglam as? Activity)?.window
        val denetleyici = pencere?.let { WindowInsetsControllerCompat(it, gorunum) }
        denetleyici?.let {
            it.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            it.hide(WindowInsetsCompat.Type.systemBars())
        }

        ritim.vurus = { vurusIsle(depo, dalgalar, kaynak) }
        // Ritim durunca (ekrandan, bildirimden, hedefte, süre dolunca) hizmet de kapanır.
        ritim.durdu = { MetronomHizmeti.durdur(baglam) }
        MetronomHizmeti.durdurIstegi = { ritim.durdur() }

        onDispose {
            ritim.durdur()
            MetronomHizmeti.durdurIstegi = null
            MetronomHizmeti.durdur(baglam)
            dalgalar.serbestBirak()
            denetleyici?.show(WindowInsetsCompat.Type.systemBars())
            depo.acikOturumlariKapat()
            depo.kaydetHemen()
        }
    }

    // Ses ya da titreşim açıksa ritim arka planda sürer (MetronomHizmeti).
    // İkisi de kapalıysa arka planda duyulacak ya da hissedilecek bir şey
    // kalmıyor; sessizce saymak yerine dur.
    val yasamDongusu = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(yasamDongusu) {
        val gozlemci = LifecycleEventObserver { _, olay ->
            if (olay == Lifecycle.Event.ON_STOP &&
                !depo.ayarlar.otomatikSes && !depo.ayarlar.otomatikTitresim
            ) ritim.durdur()
        }
        yasamDongusu.addObserver(gozlemci)
        onDispose { yasamDongusu.removeObserver(gozlemci) }
    }

    LaunchedEffect(ritim.vurusSayisi) {
        if (ritim.vurusSayisi == 0) return@LaunchedEffect
        nabiz = 1.05f
        delay(70)
        nabiz = 1f
    }

    LaunchedEffect(Unit) {
        delay(6000)
        ipucuGoster = false
    }

    // ------------------------------------------------------------------- gövde

    Box(Modifier.fillMaxSize()) {
        // **Dokunma alanı.** Yalnızca zemin + dalgalar buraya bağlı; kontrol
        // paneli (özellikle tempo kaydırıcısı) bütün Box'a bağlı bir
        // pointerInput'un altındayken sürüklemesi çakışıyordu — bkz.
        // `ZenGorunum`'daki aynı gerekçe (iOS'ta da aynı hata vardı).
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
                                if (!cikiliyor && !cikisTetiklendi && !degisim.isConsumed &&
                                    sureSn < CIKIS_SURESI_SN && enBuyukHareket < 28f
                                ) {
                                    panelAcik = !panelAcik
                                }
                                break
                            }

                            val hareketMesafesi = mesafeOtomatik(degisim.position, baslangicNoktasi)
                            enBuyukHareket = max(enBuyukHareket, hareketMesafesi)

                            val gecenSn = (System.nanoTime() - baslangicZamani) / 1_000_000_000f
                            if (!cikisTetiklendi && gecenSn >= CIKIS_SURESI_SN && hareketMesafesi < 40f) {
                                cikisTetiklendi = true
                                cik()
                            }
                            degisim.consume()
                        }
                    }
                }
        ) {
            // Her vuruşta sayı artar; yüzey tempoyla birlikte nefes alır.
            IsikDalgalari(
                tetik = sayi, siddet = ayarlar.zenDalgaSiddeti, hiz = ayarlar.zenDalgaHizi,
                modifier = Modifier.fillMaxSize()
            )
            DalgaAlani(motor = dalgalar, renk = palet.vurgu, modifier = Modifier.fillMaxSize())
        }

        // Zen'deki gibi: köşede soluk bir düğme, ekranın sadeliğini bozmadan.
        Row(Modifier.align(Alignment.TopStart).padding(top = 6.dp, start = 4.dp)) {
            FonSesiDugmesi(depo, soluk = true)
            DalgaAyarDugmesi(onClick = { dalgaAyarAcik = true })
        }

        // ---------------------------------------------------------------- metin
        Column(
            Modifier.fillMaxSize().padding(top = 70.dp, bottom = 150.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(12.dp))

            // Zen'deki gibi: meal yok, uzun metin sığana kadar küçülür.
            ZenMetni(
                arapca = if (ayarlar.arapcaGoster) arapca else "",
                okunus = okunus,
                modifier = Modifier.weight(1f).fillMaxWidth()
            )

            Spacer(Modifier.height(20.dp))

            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.scale(nabizCanli)) {
                Text(
                    "$sayi", fontSize = 88.sp, fontWeight = FontWeight.Light,
                    color = palet.metin.copy(alpha = 0.9f), maxLines = 1
                )
                devirSatiri?.let { Text(it, fontSize = 13.sp, color = palet.ikincilMetin) }
                if (adimSirasi != null) {
                    Text(adimSirasi, fontSize = 11.sp, color = palet.ucuncuMetin)
                }
                if (ritim.calisiyor) {
                    Text(
                        "${ritim.anlikTempo.roundToInt()} / dk",
                        fontSize = 11.sp, color = palet.vurgu,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }

            IcsellestirmeSatiri(icsellestirme)

            Spacer(Modifier.height(24.dp))
        }

        // -------------------------------------------------------------- ipucu
        AnimatedVisibility(
            visible = !panelAcik && ipucuGoster,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 46.dp),
            enter = fadeIn(), exit = fadeOut()
        ) {
            Text(
                if (ritim.calisiyor) "ayar için dokun · çıkmak için basılı tut"
                else "başlatmak için dokun · çıkmak için basılı tut",
                fontSize = 11.sp, color = palet.ucuncuMetin
            )
        }

        // ------------------------------------------------------- kontrol paneli
        AnimatedVisibility(
            visible = panelAcik,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
        ) {
            KontrolPaneli(
                depo = depo,
                ritim = ritim,
                onBaslatDurdur = { baslatDurdur() },
                onRitmiVur = { ritmiVur() }
            )
        }

        // --------------------------------------------------------- çıkış halkası
        if (basmaBaslangicNano != null) {
            var cikisOrani by remember { mutableFloatStateOf(0f) }
            LaunchedEffect(basmaBaslangicNano) {
                val baslangic = basmaBaslangicNano ?: return@LaunchedEffect
                while (isActive && basmaBaslangicNano == baslangic) {
                    cikisOrani = ((System.nanoTime() - baslangic) / 1_000_000_000f / CIKIS_SURESI_SN).coerceIn(0f, 1f)
                    withFrameNanos { }
                }
            }
            if (cikisOrani > 0.15f) {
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
    }

    if (dalgaAyarAcik) {
        DalgaAyarSayfasi(depo, onKapat = { dalgaAyarAcik = false })
    }
}

@Composable
private fun KontrolPaneli(
    depo: ZikirDepo,
    ritim: Ritim,
    onBaslatDurdur: () -> Unit,
    onRitmiVur: () -> Unit
) {
    val palet = LocalPalet.current
    val ayarlar = depo.ayarlar

    Column(
        Modifier
            .padding(horizontal = 16.dp)
            .padding(bottom = 42.dp)
            .background(palet.kart.copy(alpha = 0.96f), RoundedCornerShape(22.dp))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Button(
            onClick = onBaslatDurdur,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (ritim.calisiyor) Color(0xFFD32F2F) else palet.vurgu
            )
        ) {
            Icon(if (ritim.calisiyor) Icons.Filled.Stop else Icons.Filled.PlayArrow, null)
            Spacer(Modifier.width(8.dp))
            Text(if (ritim.calisiyor) "Durdur" else "Başlat", fontWeight = FontWeight.SemiBold)
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Tempo", fontSize = 14.sp, color = palet.ikincilMetin)
                Text(
                    "${ayarlar.otomatikTempo.roundToInt()} / dk",
                    fontSize = 14.sp, fontWeight = FontWeight.Medium, color = palet.vurgu
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Slider(
                    value = ayarlar.otomatikTempo.toFloat(),
                    onValueChange = { yeni ->
                        depo.ayarlariGuncelle { it.copy(otomatikTempo = yeni.toDouble()) }
                    },
                    onValueChangeFinished = { ritim.tempoDegistir(depo.ayarlar.otomatikTempo) },
                    valueRange = Ritim.enDusukTempo.toFloat()..Ritim.enYuksekTempo.toFloat(),
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(onClick = onRitmiVur, contentPadding = PaddingValues(horizontal = 12.dp)) {
                    Icon(Icons.Filled.PanTool, "Ritmi vur", Modifier.size(18.dp))
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Anahtar(Icons.Filled.VolumeUp, "Ses", ayarlar.otomatikSes, Modifier.weight(1f)) {
                depo.haptik.secim()
                depo.ayarlariGuncelle { it.copy(otomatikSes = !it.otomatikSes) }
            }
            Anahtar(Icons.Filled.Waves, "Titreşim", ayarlar.otomatikTitresim, Modifier.weight(1f)) {
                depo.haptik.secim()
                depo.ayarlariGuncelle { it.copy(otomatikTitresim = !it.otomatikTitresim) }
            }
            Anahtar(Icons.Filled.Speed, "Hızlanma", ayarlar.otomatikHizlanma, Modifier.weight(1f)) {
                depo.haptik.secim()
                depo.ayarlariGuncelle { it.copy(otomatikHizlanma = !it.otomatikHizlanma) }
            }
        }

        if (ayarlar.otomatikHizlanma) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                    value = ayarlar.otomatikVarisTempo.toFloat(),
                    onValueChange = { yeni ->
                        depo.ayarlariGuncelle { it.copy(otomatikVarisTempo = yeni.toDouble()) }
                    },
                    valueRange = Ritim.enDusukTempo.toFloat()..Ritim.enYuksekTempo.toFloat()
                )
                Slider(
                    value = ayarlar.otomatikHizlanmaDakika.toFloat(),
                    onValueChange = { yeni ->
                        depo.ayarlariGuncelle { it.copy(otomatikHizlanmaDakika = yeni.toDouble()) }
                    },
                    valueRange = 1f..20f
                )
            }
        }
    }
}

@Composable
private fun Anahtar(
    simge: ImageVector,
    ad: String,
    acik: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palet = LocalPalet.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (acik) palet.vurgu.copy(alpha = 0.18f) else palet.dolgu,
        modifier = modifier
    ) {
        Column(
            Modifier.padding(vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(simge, ad, tint = if (acik) palet.vurgu else palet.ucuncuMetin, modifier = Modifier.size(18.dp))
            Text(ad, fontSize = 11.sp, color = if (acik) palet.vurgu else palet.ucuncuMetin)
        }
    }
}

/** Bir vuruş: sayacı artırır, sesi ve titreşimi verir, ortadan bir dalga başlatır.
 *  `false` dönerse ritim durur.
 *
 *  Zikir kaynağında devir bitince **durmaz**: özel titreşim ve dalga devri
 *  belli eder, bir sonraki devre akar (binlerce çekerken her 100'de durması
 *  istenmez). Vird kaynağında adım dolunca bir sonraki adıma geçip devam eder;
 *  yalnızca virdin tamamı bitince durur. */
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

    if (depo.ayarlar.otomatikSes) {
        StokSes.cal(depo.ayarlar.copy(sesAcik = true))
    }

    if (depo.ayarlar.otomatikTitresim) {
        when (sonuc) {
            is VurusSonucu.Normal -> depo.haptik.vurus(depo.ayarlar.vurusTitresimi)
            is VurusSonucu.Doruk -> depo.haptik.doruk(depo.ayarlar.dorukDeseni)
            is VurusSonucu.Hedef -> depo.haptik.hedefTamamlandi()
        }
    }

    val (baslik, altSatir) = bildirimMetniOlustur(depo, kaynak)
    MetronomHizmeti.guncelle(baslik, altSatir)

    when (sonuc) {
        is VurusSonucu.Normal -> dalgalar.merkezdenEkle(0.9)
        is VurusSonucu.Doruk -> dalgalar.merkezdenEkle(1.7)
        is VurusSonucu.Hedef -> dalgalar.merkezdenEkle(2.3)
    }

    if (sonuc !is VurusSonucu.Hedef) return true

    return when (kaynak) {
        ZenKaynagi.ZIKIR -> true
        ZenKaynagi.VIRD -> {
            depo.virdSonraki()
            !depo.virdDurumu.tamamlandi
        }
    }
}

/** Bildirim çubuğunda: zikrin adı, altında sayı ve (açıksa) devir. */
private fun bildirimMetniOlustur(depo: ZikirDepo, kaynak: ZenKaynagi): Pair<String, String> =
    when (kaynak) {
        ZenKaynagi.VIRD -> {
            val adim = depo.virdAdimi
            val s = depo.virdDurumu.adimSayaci
            val adet = adim?.adet ?: 0
            (adim?.okunus ?: depo.aktifVird.baslik) to (if (adet > 0) "$s / $adet" else "$s")
        }
        ZenKaynagi.ZIKIR -> {
            val z = depo.seciliZikir
            val s = depo.sayac(z.id)
            z.baslik to (if (z.hedef > 0 && depo.ayarlar.devirGoster) "$s · ${z.devirSatiri(s)}" else "$s")
        }
    }

private fun mesafeOtomatik(a: Offset, b: Offset): Float =
    hypot((a.x - b.x).toDouble(), (a.y - b.y).toDouble()).toFloat()
