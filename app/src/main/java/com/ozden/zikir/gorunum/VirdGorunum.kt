package com.ozden.zikir.gorunum

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.ozden.zikir.model.*
import com.ozden.zikir.ses.TespihSesi
import com.ozden.zikir.veri.VurusSonucu
import com.ozden.zikir.veri.ZikirDepo
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Virdi baştan sona sırayla götüren ekran.
 *
 * Sayaç ekranından farkı: burada hedef sabittir (adımın adedi) ve hedefe
 * varınca bir sonraki adıma geçilir. Sayma etkileşimi [SayacGorunum]'daki ile
 * aynı desen — dokunma/sürükleme, doruk deseni, ayarlar aynı yerden okunur.
 *
 * Araç çubuğundaki metronom düğmesi otomatik zikre (`otomatik-vird`), dalga
 * düğmesi zen moduna (`zen-vird`) götürür — ikisi de bu virdin adımını
 * `ZenKaynagi.VIRD` kaynağıyla sürdürür.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VirdGorunum(depo: ZikirDepo, nav: NavHostController) {
    val palet = LocalPalet.current
    val ayarlar = depo.ayarlar

    var notlarAcik by remember { mutableStateOf(false) }
    var sifirlaSorusu by remember { mutableStateOf(false) }
    var adimListesiAcik by remember { mutableStateOf(false) }
    var virdSeciciAcik by remember { mutableStateOf(false) }
    var suruklemeAktif by remember { mutableStateOf(false) }
    var nabizHedef by remember { mutableFloatStateOf(1f) }

    val kapsam = rememberCoroutineScope()
    val nabiz by animateFloatAsState(nabizHedef, tween(90), label = "nabiz")

    val vird = depo.aktifVird
    val adim = depo.virdAdimi
    val sayi = depo.virdDurumu.adimSayaci
    val bolum = vird.bolum(depo.virdDurumu.adimIndeksi)
    val adimTamam = sayi >= (adim?.adet ?: 0)
    val sonAdimMi = depo.virdDurumu.adimIndeksi >= vird.adimSayisi - 1
    val ilerlemeCanli by animateFloatAsState(depo.virdIlerlemeOrani, tween(180), label = "vird-ilerleme")

    val gorunum = LocalView.current
    DisposableEffect(ayarlar.ekranAcikKalsin) {
        gorunum.keepScreenOn = ayarlar.ekranAcikKalsin
        onDispose { gorunum.keepScreenOn = false }
    }

    LaunchedEffect(Unit) { depo.virdiHazirla() }
    DisposableEffect(Unit) { onDispose { depo.kaydetHemen() } }

    // Ses açıksa tamponu hazırda tut — ilk vuruşta gecikme olmasın diye.
    // Ayarlar ekranından ses parametreleri değişirse de burada yakalanır.
    LaunchedEffect(ayarlar) { TespihSesi.gerekirseHazirla(ayarlar) }

    fun nabizAt(kucult: Boolean = false) {
        nabizHedef = if (kucult) 0.975f else 1.03f
        kapsam.launch { delay(90); nabizHedef = 1f }
    }

    fun ileri() {
        val guncelAdim = depo.virdAdimi ?: return
        if (depo.virdDurumu.adimSayaci >= guncelAdim.adet) return
        when (depo.virdArtir()) {
            is VurusSonucu.Normal -> depo.haptik.vurus(ayarlar.vurusTitresimi)
            is VurusSonucu.Doruk -> depo.haptik.doruk(ayarlar.dorukDeseni)
            is VurusSonucu.Hedef ->
                if (ayarlar.hedefteTitresim) depo.haptik.hedefTamamlandi()
                else depo.haptik.doruk(ayarlar.dorukDeseni)
        }
        if (ayarlar.sesAcik) TespihSesi.cal()
        nabizAt()
    }

    fun geri() {
        if (!depo.virdAzalt()) return
        if (ayarlar.geriSayimTitresimi) depo.haptik.geriVurus(ayarlar.vurusTitresimi)
        if (ayarlar.sesAcik) TespihSesi.cal()
        nabizAt(kucult = true)
    }

    fun yukariHareket() {
        if (ayarlar.saymaModu == SaymaModu.SURUKLEME && ayarlar.suruklemeTersCevir) geri() else ileri()
    }
    fun asagiHareket() {
        if (ayarlar.suruklemeTersCevir) ileri() else geri()
    }

    fun sonrakiAdim() {
        depo.virdSonraki()
        if (sonAdimMi) depo.haptik.hedefTamamlandi() else depo.haptik.doruk(ayarlar.dorukDeseni)
    }

    Scaffold(
        containerColor = palet.zemin,
        topBar = {
            TopAppBar(
                title = { Text(vird.baslik, color = palet.metin, maxLines = 1) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = palet.zemin),
                navigationIcon = {
                    IconButton(onClick = { nav.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri", tint = palet.metin)
                    }
                },
                actions = {
                    IconButton(onClick = { nav.navigate("otomatik-vird") }) {
                        Icon(Icons.Filled.Timer, "Otomatik zikir", tint = palet.ikincilMetin)
                    }
                    IconButton(onClick = { nav.navigate("zen-vird") }) {
                        Icon(Icons.Filled.WaterDrop, "Zen modu", tint = palet.ikincilMetin)
                    }
                    IconButton(onClick = { adimListesiAcik = true }) {
                        Icon(Icons.AutoMirrored.Filled.List, "Adımlar", tint = palet.ikincilMetin)
                    }
                    IconButton(onClick = { notlarAcik = true }) {
                        Icon(Icons.Filled.Info, "Ölçü ve vakit", tint = palet.ikincilMetin)
                    }
                }
            )
        }
    ) { icBosluk ->
        if (depo.virdDurumu.tamamlandi) {
            TamamlandiEkrani(depo, vird, Modifier.padding(icBosluk))
        } else {
            Column(Modifier.padding(icBosluk).fillMaxSize()) {
                // ------------------------------------------------------- başlık
                Column(Modifier.padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (bolum != null) {
                            Text(
                                bolum.baslik, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                                color = palet.vurgu
                            )
                        }
                        Text(
                            "adım ${depo.virdDurumu.adimIndeksi + 1}/${vird.adimSayisi}",
                            fontSize = 12.sp, color = palet.ucuncuMetin
                        )
                        if (depo.virdListesi.size > 1) {
                            Text(
                                "değiştir", fontSize = 12.sp, color = palet.vurgu,
                                modifier = Modifier.clickable { virdSeciciAcik = true }
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { ilerlemeCanli },
                        color = palet.vurgu, trackColor = palet.dolgu,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp)
                            .height(4.dp).clip(RoundedCornerShape(2.dp))
                    )

                    if (adim != null) {
                        Column(
                            Modifier.heightIn(max = 200.dp).verticalScroll(rememberScrollState())
                                .padding(horizontal = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (ayarlar.arapcaGoster && adim.arapca.isNotBlank()) {
                                ArapcaMetin(adim.arapca, boyut = arapcaBoyutu(adim.arapca), hizala = TextAlign.Center)
                            }
                            Text(
                                adim.okunus, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                                color = palet.metin, textAlign = TextAlign.Center
                            )
                            if (ayarlar.anlamGoster && adim.anlam.isNotBlank()) {
                                Text(
                                    adim.anlam, fontSize = 13.sp, color = palet.ikincilMetin,
                                    textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 8.dp)
                                )
                            }
                        }
                        KaynakEtiketi(adim.kaynak)
                    }
                }

                // ------------------------------------------------------ sayma bölgesi
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(palet.zemin)
                        .then(
                            if (ayarlar.saymaModu == SaymaModu.DOKUNMA) {
                                Modifier.pointerInput(vird.id, depo.virdDurumu.adimIndeksi, ayarlar.saymaModu) {
                                    detectTapGestures { yukariHareket() }
                                }
                            } else {
                                Modifier.pointerInput(
                                    vird.id, depo.virdDurumu.adimIndeksi, ayarlar.saymaModu,
                                    ayarlar.suruklemeEsigi, ayarlar.suruklemeCoklu, ayarlar.suruklemeTersCevir
                                ) {
                                    val esikPx = ayarlar.suruklemeEsigi.dp.toPx().coerceAtLeast(12f)
                                    var toplam = 0f
                                    var taban = 0f
                                    var sayildi = false
                                    detectVerticalDragGestures(
                                        onDragStart = { toplam = 0f; taban = 0f; sayildi = false; suruklemeAktif = true },
                                        onDragEnd = { suruklemeAktif = false },
                                        onDragCancel = { suruklemeAktif = false }
                                    ) { _, miktar ->
                                        toplam += miktar
                                        if (!ayarlar.suruklemeCoklu) {
                                            if (!sayildi) {
                                                if (toplam <= -esikPx) { sayildi = true; yukariHareket() }
                                                else if (toplam >= esikPx) { sayildi = true; asagiHareket() }
                                            }
                                        } else {
                                            var yer = toplam - taban
                                            var guvenlik = 0
                                            while (yer <= -esikPx && guvenlik < 40) {
                                                yukariHareket(); taban -= esikPx; yer += esikPx; guvenlik++
                                            }
                                            while (yer >= esikPx && guvenlik < 40) {
                                                asagiHareket(); taban += esikPx; yer -= esikPx; guvenlik++
                                            }
                                        }
                                    }
                                }
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Box(Modifier.size(220.dp).scale(nabiz), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.fillMaxSize()) {
                            val kalinlik = 14.dp.toPx()
                            val ic = kalinlik / 2
                            val olcu = Size(size.width - kalinlik, size.height - kalinlik)
                            drawArc(
                                color = palet.dolgu, startAngle = 0f, sweepAngle = 360f, useCenter = false,
                                topLeft = Offset(ic, ic), size = olcu,
                                style = Stroke(kalinlik, cap = StrokeCap.Round)
                            )
                            val hedef = maxOf(1, adim?.adet ?: 1)
                            val oran = (sayi.toFloat() / hedef).coerceIn(0f, 1f)
                            if (oran > 0f) {
                                drawArc(
                                    color = if (adimTamam) Color(0xFF4CAF50) else palet.vurgu,
                                    startAngle = -90f, sweepAngle = 360f * oran, useCenter = false,
                                    topLeft = Offset(ic, ic), size = olcu,
                                    style = Stroke(kalinlik, cap = StrokeCap.Round)
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "$sayi", fontSize = 58.sp, fontWeight = FontWeight.Light,
                                color = palet.metin, maxLines = 1
                            )
                            Text("/ ${adim?.adet ?: 0}", fontSize = 14.sp, color = palet.ikincilMetin)
                        }
                        if (adimTamam) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.align(Alignment.BottomCenter).offset(y = 18.dp)
                            ) {
                                Icon(
                                    Icons.Filled.TaskAlt, null, tint = Color(0xFF4CAF50),
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    "adım tamam", fontSize = 12.sp, fontWeight = FontWeight.Medium,
                                    color = Color(0xFF4CAF50)
                                )
                            }
                        }
                    }

                    if (suruklemeAktif) {
                        Column(
                            Modifier.fillMaxSize().padding(vertical = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Icon(
                                if (ayarlar.suruklemeTersCevir) Icons.Filled.KeyboardArrowDown else Icons.Filled.KeyboardArrowUp,
                                null, tint = palet.vurgu.copy(alpha = 0.5f), modifier = Modifier.size(30.dp)
                            )
                            Icon(
                                if (ayarlar.suruklemeTersCevir) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                                null, tint = palet.ucuncuMetin, modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                }

                // ---------------------------------------------------------- alt çubuk
                Column {
                    if (adim != null && adim.not.isNotBlank()) {
                        Text(
                            adim.not, fontSize = 12.sp, color = palet.ikincilMetin,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 4.dp)
                        )
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedIconButton(
                            onClick = { depo.virdOnceki(); depo.haptik.secim() },
                            enabled = depo.virdDurumu.adimIndeksi > 0
                        ) {
                            Icon(Icons.Filled.ChevronLeft, "Önceki adım")
                        }

                        SingleChoiceSegmentedButtonRow(modifier = Modifier.width(96.dp)) {
                            SaymaModu.entries.forEachIndexed { indeks, mod ->
                                SegmentedButton(
                                    selected = ayarlar.saymaModu == mod,
                                    onClick = { depo.ayarlariGuncelle { it.copy(saymaModu = mod) }; depo.haptik.secim() },
                                    shape = SegmentedButtonDefaults.itemShape(indeks, SaymaModu.entries.size)
                                ) {
                                    Icon(
                                        if (mod == SaymaModu.DOKUNMA) Icons.Filled.TouchApp else Icons.Filled.Gesture,
                                        mod.baslik, Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = ::sonrakiAdim,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (adimTamam) Color(0xFF4CAF50) else palet.vurgu
                            )
                        ) {
                            Text(if (sonAdimMi) "Virdi bitir" else "Sonraki adım", fontWeight = FontWeight.Medium)
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                if (sonAdimMi) Icons.Filled.Check else Icons.Filled.ChevronRight, null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (sifirlaSorusu) {
        AlertDialog(
            onDismissRequest = { sifirlaSorusu = false },
            title = { Text("Bugünü baştan al") },
            text = { Text("Bugünkü ilerleme sıfırlanır. Çekilen zikirler istatistiklerde kalır.") },
            confirmButton = {
                TextButton(onClick = {
                    depo.virdSifirla(); depo.haptik.sifirlandi(); sifirlaSorusu = false
                }) { Text("Baştan al") }
            },
            dismissButton = { TextButton(onClick = { sifirlaSorusu = false }) { Text("Vazgeç") } }
        )
    }

    if (notlarAcik) {
        NotlarSayfasi(vird, onKapat = { notlarAcik = false })
    }
    if (adimListesiAcik) {
        AdimListesiSayfasi(depo, vird, onKapat = { adimListesiAcik = false })
    }
    if (virdSeciciAcik) {
        VirdSeciciSayfasi(depo, vird, onKapat = { virdSeciciAcik = false })
    }
}

// ------------------------------------------------------------------ tamamlandı

@Composable
private fun TamamlandiEkrani(depo: ZikirDepo, vird: Vird, modifier: Modifier = Modifier) {
    val palet = LocalPalet.current
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            Icons.Filled.TaskAlt, null, tint = Color(0xFF4CAF50),
            modifier = Modifier.size(54.dp).padding(top = 32.dp)
        )
        Text(
            "Vird tamam", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = palet.metin,
            modifier = Modifier.padding(top = 12.dp)
        )
        Text(
            "${vird.toplamAdet} zikir, ${vird.adimSayisi} adım.",
            fontSize = 14.sp, color = palet.ikincilMetin, modifier = Modifier.padding(top = 4.dp)
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 16.dp)
        ) {
            Text(
                "${depo.virdSerisi}", fontSize = 38.sp, fontWeight = FontWeight.Light, color = palet.vurgu
            )
            Text(
                if (depo.virdSerisi == 1) "gün" else "gün üst üste",
                fontSize = 12.sp, color = palet.ikincilMetin
            )
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            depo.virdSonGunler().forEach { (_, tamam) ->
                Box(
                    Modifier.weight(1f).height(22.dp).clip(RoundedCornerShape(2.dp))
                        .background(if (tamam) palet.vurgu else palet.dolgu)
                )
            }
        }

        Text(
            vird.devamNotu, fontSize = 12.sp, color = palet.ikincilMetin, textAlign = TextAlign.Center,
            modifier = Modifier.padding(16.dp).background(palet.kart, RoundedCornerShape(12.dp)).padding(16.dp)
        )

        OutlinedButton(
            onClick = { depo.virdSifirla(); depo.haptik.secim() },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Icon(Icons.Filled.Refresh, null, Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Baştan başla")
        }
        Spacer(Modifier.height(24.dp))
    }
}

// ------------------------------------------------------------------ sayfalar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NotlarSayfasi(vird: Vird, onKapat: () -> Unit) {
    val palet = LocalPalet.current
    ModalBottomSheet(onDismissRequest = onKapat, containerColor = palet.zemin) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("Ölçü ve vakit", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = palet.metin)
            NotBolumu("Ölçü", vird.olcuNotu)
            NotBolumu("Vakit", vird.vakitNotu)
            NotBolumu("Devam", vird.devamNotu)
            vird.bolumler.forEach { b -> NotBolumu(b.baslik, b.aciklama) }
        }
    }
}

@Composable
private fun NotBolumu(baslik: String, metin: String) {
    val palet = LocalPalet.current
    if (metin.isBlank()) return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(baslik.uppercase(), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = palet.ikincilMetin)
        Text(metin, fontSize = 13.sp, color = palet.ikincilMetin)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AdimListesiSayfasi(depo: ZikirDepo, vird: Vird, onKapat: () -> Unit) {
    val palet = LocalPalet.current
    ModalBottomSheet(onDismissRequest = onKapat, containerColor = palet.zemin) {
        Column(Modifier.fillMaxWidth().heightIn(max = 620.dp)) {
            Text(
                "Adımlar", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = palet.metin,
                modifier = Modifier.padding(start = 20.dp, bottom = 8.dp)
            )
            Column(Modifier.verticalScroll(rememberScrollState())) {
                var duzIndeks = 0
                vird.bolumler.forEach { b ->
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            b.baslik.uppercase(), fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                            color = palet.ikincilMetin
                        )
                        Text("${b.toplamAdet}", fontSize = 11.sp, color = palet.ikincilMetin)
                    }
                    b.adimlar.forEach { a ->
                        val indeks = duzIndeks
                        duzIndeks++
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable {
                                    depo.virdAdimaGit(indeks)
                                    depo.haptik.secim()
                                    onKapat()
                                }
                                .padding(horizontal = 20.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(a.okunus, fontSize = 14.sp, color = palet.metin, maxLines = 1)
                                if (a.anlam.isNotBlank()) {
                                    Text(a.anlam, fontSize = 11.sp, color = palet.ikincilMetin, maxLines = 1)
                                }
                            }
                            Text(
                                "${a.adet}", fontSize = 14.sp,
                                color = if (indeks < depo.virdDurumu.adimIndeksi) Color(0xFF4CAF50) else palet.ikincilMetin
                            )
                            if (indeks == depo.virdDurumu.adimIndeksi) {
                                Icon(Icons.Filled.PlayArrow, null, tint = palet.vurgu, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VirdSeciciSayfasi(depo: ZikirDepo, aktifVird: Vird, onKapat: () -> Unit) {
    val palet = LocalPalet.current
    ModalBottomSheet(onDismissRequest = onKapat, containerColor = palet.zemin) {
        Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Text(
                "Vird değiştir", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = palet.metin,
                modifier = Modifier.padding(start = 20.dp, bottom = 8.dp)
            )
            depo.virdListesi.forEach { v ->
                Row(
                    Modifier.fillMaxWidth()
                        .clickable {
                            depo.virdSec(v.id)
                            depo.haptik.secim()
                            onKapat()
                        }
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(v.baslik, fontSize = 15.sp, color = palet.metin)
                    if (v.id == aktifVird.id) Icon(Icons.Filled.Check, null, tint = palet.vurgu)
                }
            }
        }
    }
}
