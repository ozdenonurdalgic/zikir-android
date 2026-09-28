package com.ozden.zikir.gorunum

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.ozden.zikir.model.*
import com.ozden.zikir.ses.StokSes
import com.ozden.zikir.veri.VurusSonucu
import com.ozden.zikir.veri.ZikirDepo
import kotlinx.coroutines.launch

private val HAZIR_HEDEFLER = setOf(0, 33, 99, 100, 313, 500, 1000)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SayacGorunum(depo: ZikirDepo, nav: NavHostController) {
    val baglam = LocalContext.current
    val palet = LocalPalet.current
    val ayarlar = depo.ayarlar
    val zikir = depo.seciliZikir
    val sayi = depo.sayac(zikir.id)

    var seciciAcik by remember { mutableStateOf(false) }
    var sifirlaSorusu by remember { mutableStateOf(false) }
    var hedefMenusu by remember { mutableStateOf(false) }
    var manuelHedefAcik by remember { mutableStateOf(false) }
    var sonradanEkleAcik by remember { mutableStateOf(false) }
    var manuelHedefMetni by remember { mutableStateOf("") }
    var suruklemeAktif by remember { mutableStateOf(false) }
    var nabizHedef by remember { mutableFloatStateOf(1f) }

    val kapsam = rememberCoroutineScope()
    val nabiz by animateFloatAsState(nabizHedef, tween(90), label = "nabiz")

    // Zikir çekerken ekran kapanmasın.
    EkraniUyanikTut(ayarlar.ekranAcikKalsin)

    // Ses açıksa tamponu hazırda tut — ilk vuruşta gecikme olmasın diye.
    // Ayarlar ekranından ses parametreleri değişirse de burada yakalanır.
    LaunchedEffect(ayarlar) { StokSes.hazirla(baglam, ayarlar) }

    // Halka her devirde baştan dolar (tespih çeker gibi); "devir tamam" yalnızca
    // devrin tam bittiği çekişte.
    val hedefTamam = zikir.devirBitti(sayi)
    val ilerleme = zikir.devirIlerlemesi(sayi)
    val ilerlemeCanli by animateFloatAsState(ilerleme, tween(180), label = "ilerleme")
    val gosterilenSayi = if (ayarlar.kalaniGoster && zikir.hedef > 0) zikir.devirKalani(sayi) else sayi

    fun nabizAt(kucult: Boolean = false) {
        nabizHedef = if (kucult) 0.975f else 1.03f
        kapsam.launch { kotlinx.coroutines.delay(90); nabizHedef = 1f }
    }

    fun ileri() {
        when (depo.artir(zikir)) {
            is VurusSonucu.Normal -> depo.haptik.vurus(ayarlar.vurusTitresimi)
            is VurusSonucu.Doruk  -> depo.haptik.doruk(ayarlar.dorukDeseni)
            is VurusSonucu.Hedef  ->
                if (ayarlar.hedefteTitresim) depo.haptik.hedefTamamlandi()
                else depo.haptik.doruk(ayarlar.dorukDeseni)
        }
        StokSes.cal(ayarlar)
        nabizAt()
    }

    fun geri() {
        if (!depo.azalt(zikir)) return
        if (ayarlar.geriSayimTitresimi) depo.haptik.geriVurus(ayarlar.vurusTitresimi)
        StokSes.cal(ayarlar)
        nabizAt(kucult = true)
    }

    /** Yukarı kaydırma ve dokunma. "Ters çevir" yalnızca sürükleme modunda geçerli. */
    fun yukariHareket() {
        if (ayarlar.saymaModu == SaymaModu.SURUKLEME && ayarlar.suruklemeTersCevir) geri() else ileri()
    }
    fun asagiHareket() {
        if (ayarlar.suruklemeTersCevir) ileri() else geri()
    }

    FonSesiIstegi(depo)

    Scaffold(
        containerColor = palet.zemin,
        topBar = {
            TopAppBar(
                title = { Text("Tesbih", color = palet.metin) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = palet.zemin),
                navigationIcon = {
                    IconButton(onClick = { depo.favoriDegistir(zikir); depo.haptik.secim() }) {
                        Icon(
                            if (zikir.id in depo.favoriler) Icons.Filled.Star else Icons.Filled.StarBorder,
                            "Favori",
                            tint = if (zikir.id in depo.favoriler) palet.vurgu else palet.ikincilMetin
                        )
                    }
                },
                actions = {
                    FonSesiDugmesi(depo)
                    // Sonradan ekleme: istatistikteki "+" ile aynı sayfa;
                    // kapanınca bu ekrana dönülür.
                    IconButton(onClick = { sonradanEkleAcik = true; depo.haptik.secim() }) {
                        Icon(Icons.Filled.Add, "Sonradan ekle", tint = palet.ikincilMetin)
                    }
                    IconButton(onClick = { nav.navigate("otomatik-zikir") }) {
                        Icon(Icons.Filled.Timer, "Otomatik zikir (metronom)", tint = palet.ikincilMetin)
                    }
                    IconButton(onClick = { nav.navigate("cark-zikir") }) {
                        Icon(Icons.Filled.Settings, "Çark modu", tint = palet.ikincilMetin)
                    }
                    // Boş (metinsiz) sayaç. Listede "Serbest sayaç" olarak da
                    // duruyor ama orada aranması gerekiyordu; tek dokunuşla
                    // geçilebilsin diye buraya da kondu.
                    IconButton(onClick = {
                        depo.seciliyiDegistir(
                            if (zikir.id == "temel-serbest") "temel-subhanallah" else "temel-serbest"
                        )
                        depo.haptik.secim()
                    }) {
                        Icon(
                            if (zikir.id == "temel-serbest") Icons.Filled.RadioButtonChecked
                            else Icons.Filled.RadioButtonUnchecked,
                            "Boş sayaç",
                            tint = if (zikir.id == "temel-serbest") palet.vurgu else palet.ikincilMetin
                        )
                    }
                    IconButton(onClick = { nav.navigate("zen-zikir") }) {
                        Icon(Icons.Filled.WaterDrop, "Zen modu", tint = palet.ikincilMetin)
                    }
                    IconButton(onClick = { nav.navigate("ayarlar") }) {
                        Icon(Icons.Filled.Tune, "Ayarlar", tint = palet.ikincilMetin)
                    }
                }
            )
        }
    ) { icBosluk ->
        Column(
            Modifier.fillMaxSize().padding(icBosluk),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // ---------------------------------------------------------- başlık
            Surface(
                onClick = { seciciAcik = true },
                shape = CircleShape,
                color = palet.kart,
                modifier = Modifier.padding(top = 4.dp)
            ) {
                Row(
                    Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(zikir.baslik, fontWeight = FontWeight.SemiBold, color = palet.metin, maxLines = 1)
                    Icon(Icons.Filled.ExpandMore, null, tint = palet.ikincilMetin, modifier = Modifier.size(16.dp))
                }
            }

            // Arapça, okunuş ve meal tek blok hâlinde birlikte kayar.
            ZikirMetni(
                arapca = zikir.arapca,
                okunus = zikir.gosterilecekOkunus,
                meal = zikir.gosterilecekAnlam,
                arapcaGoster = ayarlar.arapcaGoster,
                mealGoster = ayarlar.anlamGoster,
                enFazlaYukseklik = 200.dp
            )

            if (zikir.etiket.isNotBlank() || zikir.kaynak.isNotBlank()) {
                Row(
                    Modifier.padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (zikir.etiket.isNotBlank()) {
                        Text(zikir.etiket, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = palet.vurgu)
                    }
                    KaynakEtiketi(zikir.kaynak)
                }
            }

            // ---------------------------------------------------- sayma bölgesi
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(palet.zemin)
                    .then(
                        if (ayarlar.saymaModu == SaymaModu.DOKUNMA) {
                            Modifier.pointerInput(zikir.id, ayarlar.saymaModu) {
                                detectTapGestures { yukariHareket() }
                            }
                        } else {
                            Modifier.pointerInput(
                                zikir.id, ayarlar.saymaModu, ayarlar.suruklemeEsigi,
                                ayarlar.suruklemeCoklu, ayarlar.suruklemeTersCevir
                            ) {
                                val esikPx = ayarlar.suruklemeEsigi.dp.toPx().coerceAtLeast(12f)
                                var toplam = 0f
                                var taban = 0f
                                var sayildi = false
                                detectVerticalDragGestures(
                                    onDragStart = {
                                        toplam = 0f; taban = 0f; sayildi = false; suruklemeAktif = true
                                    },
                                    onDragEnd = { suruklemeAktif = false },
                                    onDragCancel = { suruklemeAktif = false }
                                ) { _, miktar ->
                                    toplam += miktar
                                    if (!ayarlar.suruklemeCoklu) {
                                        // Varsayılan: her dokunuş+kaydırma yalnızca bir sayar.
                                        // Parmak kalkana kadar kilitli kalır.
                                        if (!sayildi) {
                                            if (toplam <= -esikPx) { sayildi = true; yukariHareket() }
                                            else if (toplam >= esikPx) { sayildi = true; asagiHareket() }
                                        }
                                    } else {
                                        // Çoklu mod: parmak kalkmadan her eşikte bir sayar.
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
                Box(Modifier.size(250.dp).scale(nabiz), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val kalinlik = 14.dp.toPx()
                        val ic = kalinlik / 2
                        val olcu = Size(size.width - kalinlik, size.height - kalinlik)
                        drawArc(
                            color = palet.dolgu, startAngle = 0f, sweepAngle = 360f, useCenter = false,
                            topLeft = Offset(ic, ic), size = olcu,
                            style = Stroke(kalinlik, cap = StrokeCap.Round)
                        )
                        if (ilerlemeCanli > 0f) {
                            drawArc(
                                color = if (hedefTamam) Color(0xFF4CAF50) else palet.vurgu,
                                startAngle = -90f, sweepAngle = 360f * ilerlemeCanli, useCenter = false,
                                topLeft = Offset(ic, ic), size = olcu,
                                style = Stroke(kalinlik, cap = StrokeCap.Round)
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "$gosterilenSayi",
                            fontSize = 62.sp,
                            fontWeight = FontWeight.Light,
                            color = palet.metin,
                            maxLines = 1
                        )
                        if (zikir.hedef > 0 && ayarlar.devirGoster) {
                            Text(
                                if (ayarlar.kalaniGoster) "kalan · ${zikir.devirSatiri(sayi)}" else zikir.devirSatiri(sayi),
                                fontSize = 12.sp, color = palet.ikincilMetin
                            )
                        }
                        val bugun = depo.bugunToplami(zikir.id)
                        if (bugun > 0) {
                            Text("bugün $bugun", fontSize = 11.sp, color = palet.ucuncuMetin)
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
                            null, tint = palet.vurgu.copy(alpha = 0.5f), modifier = Modifier.size(34.dp)
                        )
                        Icon(
                            if (ayarlar.suruklemeTersCevir) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                            null, tint = palet.ucuncuMetin, modifier = Modifier.size(34.dp)
                        )
                    }
                }

                if (hedefTamam) {
                    Text(
                        "devir tamam",
                        fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Color(0xFF4CAF50),
                        modifier = Modifier.align(Alignment.Center).offset(y = 152.dp)
                    )
                }
            }

            // ------------------------------------------------------- alt çubuk
            Text(
                ayarlar.saymaModu.aciklama,
                fontSize = 11.sp, color = palet.ucuncuMetin, textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            Row(
                Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { sifirlaSorusu = true },
                    enabled = sayi > 0,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Refresh, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Sıfırla")
                }

                SingleChoiceSegmentedButtonRow {
                    SaymaModu.entries.forEachIndexed { indeks, mod ->
                        SegmentedButton(
                            selected = ayarlar.saymaModu == mod,
                            onClick = {
                                depo.ayarlariGuncelle { it.copy(saymaModu = mod) }
                            },
                            shape = SegmentedButtonDefaults.itemShape(indeks, SaymaModu.entries.size)
                        ) {
                            Icon(
                                if (mod == SaymaModu.DOKUNMA) Icons.Filled.TouchApp else Icons.Filled.Gesture,
                                mod.baslik, Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Box(Modifier.weight(1f)) {
                    OutlinedButton(onClick = { hedefMenusu = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.Loop, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (zikir.hedef > 0) "${zikir.hedef}" else "∞", maxLines = 1)
                    }
                    DropdownMenu(expanded = hedefMenusu, onDismissRequest = { hedefMenusu = false }) {
                        val secenekler = buildList {
                            if (zikir.hedef > 0 && zikir.hedef !in HAZIR_HEDEFLER && zikir.hedef != zikir.ebced) {
                                add(zikir.hedef to "Şu an · ${zikir.hedef}")
                            }
                            addAll(listOf(33, 99, 100, 313, 500, 1000).map { it to "$it" })
                            if (zikir.ebced > 0) add(zikir.ebced to "Ebced · ${zikir.ebced}")
                            add(0 to "Serbest")
                        }
                        secenekler.forEach { (deger, etiket) ->
                            DropdownMenuItem(
                                text = { Text(etiket) },
                                trailingIcon = {
                                    if (zikir.hedef == deger) Icon(Icons.Filled.Check, null, tint = palet.vurgu)
                                },
                                onClick = {
                                    depo.hedefBelirle(zikir, deger); hedefMenusu = false
                                }
                            )
                        }
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("Manuel gir…") },
                            onClick = {
                                manuelHedefMetni = if (zikir.hedef > 0) "${zikir.hedef}" else ""
                                manuelHedefAcik = true
                                hedefMenusu = false
                            }
                        )
                        if (!zikir.kullaniciZikri) {
                            DropdownMenuItem(
                                text = { Text("Varsayılan devre dön") },
                                onClick = { depo.hedefiVarsayilanaDondur(zikir); hedefMenusu = false }
                            )
                        }
                    }
                }
            }
        }
    }

    if (seciciAcik) {
        ZikirSecici(depo, onKapat = { seciciAcik = false }) { secilen ->
            depo.seciliyiDegistir(secilen.id); depo.haptik.secim(); seciciAcik = false
        }
    }

    if (sifirlaSorusu) {
        AlertDialog(
            onDismissRequest = { sifirlaSorusu = false },
            title = { Text("Sayacı sıfırla") },
            text = { Text("Çekilen $sayi zikir istatistiklerde kalır, sayaç sıfırdan başlar.") },
            confirmButton = {
                TextButton(onClick = {
                    depo.sifirla(zikir); sifirlaSorusu = false
                }) { Text("Sıfırla") }
            },
            dismissButton = { TextButton(onClick = { sifirlaSorusu = false }) { Text("Vazgeç") } }
        )
    }

    if (sonradanEkleAcik) {
        SonradanEkleSayfasi(depo, zikir.id, onKapat = { sonradanEkleAcik = false })
    }

    if (manuelHedefAcik) {
        AlertDialog(
            onDismissRequest = { manuelHedefAcik = false },
            title = { Text("Devir gir") },
            text = {
                Column {
                    OutlinedTextField(
                        value = manuelHedefMetni,
                        onValueChange = { manuelHedefMetni = it.filter(Char::isDigit) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    Text(
                        "Bir devrin kaç zikir olduğu. 0 girersen devirsiz (serbest) sayar.",
                        fontSize = 12.sp, color = palet.ikincilMetin,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    depo.hedefBelirle(zikir, manuelHedefMetni.toIntOrNull() ?: 0)
                    depo.haptik.secim()
                    manuelHedefAcik = false
                }) { Text("Tamam") }
            },
            dismissButton = { TextButton(onClick = { manuelHedefAcik = false }) { Text("Vazgeç") } }
        )
    }
}

/** Uzun metinlerde yazıyı küçültür ki ekrana sığsın. */
internal fun arapcaBoyutu(metin: String): Int = when (metin.length) {
    in 0..18 -> 36
    in 19..45 -> 28
    in 46..110 -> 21
    else -> 17
}
