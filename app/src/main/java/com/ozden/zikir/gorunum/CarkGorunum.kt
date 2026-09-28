package com.ozden.zikir.gorunum

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Scale
import androidx.compose.material.icons.filled.TextSnippet
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.navigation.NavHostController
import com.ozden.zikir.model.LocalPalet
import com.ozden.zikir.model.Palet
import com.ozden.zikir.model.TitresimSiddeti
import com.ozden.zikir.model.VurusSesi
import com.ozden.zikir.model.devirSatiri
import com.ozden.zikir.ses.CarkSesi
import com.ozden.zikir.veri.VurusSonucu
import com.ozden.zikir.veri.ZikirDepo
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin

private const val CIKIS_SURESI_MS = 900L

/**
 * Çark modu — `Gorunum/CarkGorunum.swift`'in Android karşılığı. Fare
 * tekerleğine çok yakından bakılıyor: silindir ekranı boydan boya kaplar,
 * kaburgalar yatay çizgiler hâlinde görünür ve çark döndükçe yukarı-aşağı
 * akar.
 *
 * Çark ağır bir taş: 11 kalın diş, her diş bir zikir, her hamlede en fazla
 * bir diş. Fizik [CarkMotoru]'nde; sürükleme [BasincliAlan]'daki ham
 * `MotionEvent`den okunuyor. Dişten dişe geçerken [CarkSesi] çalar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CarkGorunum(depo: ZikirDepo, nav: NavHostController, kaynak: ZenKaynagi = ZenKaynagi.ZIKIR) {
    val palet = LocalPalet.current
    val ayarlar = depo.ayarlar
    val cark = remember { CarkMotoru() }
    val yogunluk = androidx.compose.ui.platform.LocalDensity.current
    val surukleYaricapiPx = with(yogunluk) { 150.dp.toPx() }

    var cikiliyor by remember { mutableStateOf(false) }
    var basiliTutuluyor by remember { mutableStateOf(false) }
    var basmaBaslangicNano by remember { mutableStateOf<Long?>(null) }
    var ipucuGoster by remember { mutableStateOf(true) }
    var zikirSeciciAcik by remember { mutableStateOf(false) }
    var metinSayfasiAcik by remember { mutableStateOf(false) }
    var tasAyarAcik by remember { mutableStateOf(false) }
    var sonTitresimNano by remember { mutableStateOf(0L) }
    /** Geçilen dişin sonucu; titreşimi taş yerine oturunca çalınır. */
    var bekleyenVurus by remember { mutableStateOf<Pair<VurusSonucu?, Boolean>?>(null) }
    var sonSesNano by remember { mutableStateOf(0L) }

    val zikir = depo.seciliZikir
    val adim = depo.virdAdimi
    val adimZikri = adim?.zikirID?.let { depo.zikir(it) }

    val sayi = if (kaynak == ZenKaynagi.VIRD) depo.virdDurumu.adimSayaci else depo.sayac(zikir.id)
    val hedef = if (kaynak == ZenKaynagi.VIRD) (adim?.adet ?: 0) else zikir.hedef
    /** Sayının altındaki satır: zikirde devir (ayardan kapatılabilir), virdde adımın adedi. */
    val devirSatiri = when {
        hedef <= 0 -> null
        kaynak == ZenKaynagi.VIRD -> "/ $hedef"
        ayarlar.devirGoster -> zikir.devirSatiri(sayi)
        else -> null
    }
    val arapca = if (kaynak == ZenKaynagi.VIRD) (adim?.arapca ?: "") else zikir.arapca
    val okunus = if (kaynak == ZenKaynagi.VIRD)
        (adimZikri?.okunusTam?.ifEmpty { adim?.okunus ?: "" } ?: (adim?.okunus ?: ""))
    else zikir.gosterilecekOkunus
    val anlam = if (kaynak == ZenKaynagi.VIRD)
        (adimZikri?.meal?.ifEmpty { adim?.anlam ?: "" } ?: (adim?.anlam ?: ""))
    else zikir.gosterilecekAnlam

    val metinUzun = (if (ayarlar.arapcaGoster) arapca.length else 0) +
        okunus.length + (if (ayarlar.anlamGoster) anlam.length else 0) > 320

    // Titreşim üç anda gelir (iOS ile aynı):
    // 1. İtmeye başlandığı an (taş yerinden koptu) — orta bir vuruş.
    // 2. Taş dönerken — hafif, sık darbeler; dönme hızına göre sıklaşıp
    //    güçlenir. (iOS'ta sürekli bir uğultu; Android'in titreşim API'sinde
    //    çalarken şiddeti değişen sürekli titreşim olmadığı için kısa
    //    darbelerle aynı his veriliyor.)
    // 3. Taş yeni dişin yerine oturduğu an — en güçlü vuruş (ya da doruk /
    //    devir sonu deseni). Sayı dişin ortasını geçerken artar, ağırlığı
    //    veren darbe taş yerine oturunca gelir.
    // Bu fonksiyonlar taşın geri çağrılarından çalışıyor; ayarlar her seferinde
    // depo'dan güncel okunuyor (ekran açılırken donmuş kopya değil).
    fun titresimAcik() = depo.ayarlar.vurusTitresimi != TitresimSiddeti.KAPALI

    fun kalkisTitresimi() {
        if (!titresimAcik()) return
        sonTitresimNano = System.nanoTime()
        depo.haptik.vurus(TitresimSiddeti.ORTA)
    }

    fun surtunmeTitresimi(hiz: Double) {
        if (!titresimAcik()) return
        depo.haptik.dalgaCarpmasi((0.15f + 0.2f * hiz.toFloat()).coerceAtMost(0.6f))
    }

    fun oturmaTitresimi() {
        val bekleyen = bekleyenVurus ?: return
        bekleyenVurus = null
        if (!titresimAcik()) return
        sonTitresimNano = System.nanoTime()
        when (bekleyen.first) {
            is VurusSonucu.Doruk -> depo.haptik.doruk(depo.ayarlar.dorukDeseni)
            is VurusSonucu.Hedef -> depo.haptik.hedefTamamlandi()
            else -> if (bekleyen.second) depo.haptik.vurus(TitresimSiddeti.SARSICI)
                    else depo.haptik.geriVurus(TitresimSiddeti.SARSICI)
        }
    }

    /** Sayılan dişin geri bildirimi: titreşim taş yerine oturunca
     *  ([oturmaTitresimi]), ses hemen — dişten dişe kayarken çıkan sürtünme. */
    fun geriBildirim(sonuc: VurusSonucu?, ileri: Boolean) {
        val ayarlar = depo.ayarlar
        val simdi = System.nanoTime()
        bekleyenVurus = sonuc to ileri

        // Taş sesi: dişten dişe kayarken çıkan sürtünme. Yavaş itişte kısık,
        // hızlandıkça dolgun.
        if (simdi - sonSesNano > 60_000_000L) {
            sonSesNano = simdi
            val guc = 0.55f + 0.45f * minOf(abs(cark.hiz).toFloat() / 3f, 1f)
            CarkSesi.cal(ayarlar.carkSesi, ayarlar.sesSeviyesi * guc)
        }
    }

    fun say(yon: Int) {
        var sonuc: VurusSonucu? = null
        if (yon > 0) {
            sonuc = when (kaynak) {
                ZenKaynagi.ZIKIR -> depo.artir(zikir)
                ZenKaynagi.VIRD -> {
                    val a = depo.virdAdimi
                    if (depo.virdDurumu.tamamlandi || a == null || depo.virdDurumu.adimSayaci >= a.adet) {
                        return
                    }
                    depo.virdArtir()
                }
            }
        } else {
            when (kaynak) {
                ZenKaynagi.ZIKIR -> depo.azalt(zikir)
                ZenKaynagi.VIRD -> depo.virdAzalt()
            }
        }
        if (kaynak == ZenKaynagi.VIRD && sonuc is VurusSonucu.Hedef) depo.virdSonraki()
        geriBildirim(sonuc, yon > 0)
    }

    fun cik() {
        if (cikiliyor) return
        cikiliyor = true
        cark.sifirla()
        depo.haptik.secim()
        depo.kaydetHemen()
        nav.popBackStack()
    }

    // ------------------------------------------------------------ yaşam döngüsü

    val baglam = LocalContext.current
    EkraniUyanikTut()
    FonSesiIstegi(depo)
    DisposableEffect(Unit) {
        if (kaynak == ZenKaynagi.VIRD) depo.virdiHazirla()
        CarkSesi.hazirla(baglam, ayarlar.carkSesi)
        cark.disGecti = { yon -> say(yon) }
        cark.kalkti = { kalkisTitresimi() }
        cark.surtundu = { hiz -> surtunmeTitresimi(hiz) }
        cark.oturdu = { oturmaTitresimi() }
        cark.baslangicDisiniHizala()
        onDispose {
            depo.kaydetHemen()
        }
    }

    LaunchedEffect(ayarlar.carkAgirligi) { cark.agirlik = ayarlar.carkAgirligi.toDouble() }

    // Fizik döngüsü: iOS'taki 90 Hz zamanlayıcı yerine Compose'un kare
    // döngüsüne bağlı — ekran 60 ya da 120 Hz olsun, fizik ikisinde de akıcı.
    LaunchedEffect(Unit) {
        var onceki: Long? = null
        while (isActive) {
            withFrameNanos { simdi ->
                val onc = onceki
                onceki = simdi
                if (onc != null) {
                    val dt = ((simdi - onc) / 1_000_000_000.0).coerceAtMost(1.0 / 20.0)
                    cark.ilerle(dt)
                }
            }
        }
    }

    val yasamDongusu = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(yasamDongusu) {
        val gozlemci = LifecycleEventObserver { _, olay ->
            if (olay == Lifecycle.Event.ON_STOP) cark.sifirla()
        }
        yasamDongusu.addObserver(gozlemci)
        onDispose { yasamDongusu.removeObserver(gozlemci) }
    }

    LaunchedEffect(Unit) {
        delay(5000)
        ipucuGoster = false
    }

    // ------------------------------------------------------------------- gövde

    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) { carkCizimi(cark, palet) }

        BasincliAlan(
            modifier = Modifier.fillMaxSize(),
            basti = { cark.kavra(); basmaBaslangicNano = System.nanoTime() },
            hareket = { fark, _, _ -> cark.surukle(-fark.toDouble() / surukleYaricapiPx.toDouble()) },
            birakti = { _, _ -> cark.birak() },
            uzunBasti = { cik() },
            basmaDurumu = { acik -> basiliTutuluyor = acik; if (!acik) basmaBaslangicNano = null },
            uzunBasmaSuresiMs = CIKIS_SURESI_MS
        )

        // ---------------------------------------------------------------- metin
        Column(
            Modifier.fillMaxSize().padding(top = 44.dp, bottom = 52.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.weight(1f, fill = false))

            ZikirMetni(
                arapca = arapca,
                okunus = okunus,
                meal = anlam,
                arapcaGoster = ayarlar.arapcaGoster,
                mealGoster = ayarlar.anlamGoster,
                enFazlaYukseklik = 250.dp,
                iriOkunus = true,
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            Spacer(Modifier.height(8.dp))

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "$sayi", fontSize = 58.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Light,
                    color = palet.metin, maxLines = 1
                )
                devirSatiri?.let { Text(it, fontSize = 11.sp, color = palet.ikincilMetin) }
            }
        }

        // ------------------------------------------------------------ üst çubuk
        Row(Modifier.align(Alignment.TopStart).padding(top = 6.dp, start = 4.dp)) {
            IconButton(onClick = { tasAyarAcik = true }) {
                Icon(Icons.Filled.Scale, "Taşın ağırlığı ve sesi", tint = palet.ikincilMetin)
            }
            FonSesiDugmesi(depo)
        }
        Row(
            Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 4.dp)
        ) {
            if (metinUzun) {
                IconButton(onClick = { metinSayfasiAcik = true }) {
                    Icon(Icons.Filled.TextSnippet, "Metnin tamamı", tint = palet.ikincilMetin)
                }
            }
            if (kaynak == ZenKaynagi.ZIKIR) {
                IconButton(onClick = { zikirSeciciAcik = true }) {
                    Icon(Icons.AutoMirrored.Filled.List, "Zikir seç", tint = palet.ikincilMetin)
                }
            }
        }

        // --------------------------------------------------------- çıkış halkası
        // Basılı tutarken dolan halka. Geri bildirim olmadan çıkış hareketi
        // "çalışmıyor" gibi duruyordu; halka dolunca ekran kapanır.
        if (basiliTutuluyor && basmaBaslangicNano != null) {
            var oran by remember { mutableFloatStateOf(0f) }
            LaunchedEffect(basmaBaslangicNano) {
                val baslangic = basmaBaslangicNano ?: return@LaunchedEffect
                while (isActive && basmaBaslangicNano == baslangic) {
                    oran = ((System.nanoTime() - baslangic) / 1_000_000f / CIKIS_SURESI_MS).coerceIn(0f, 1f)
                    withFrameNanos { }
                }
            }
            Canvas(Modifier.align(Alignment.Center).size(84.dp)) {
                drawArc(
                    color = palet.vurgu.copy(alpha = 0.85f),
                    startAngle = -90f,
                    sweepAngle = 360f * oran,
                    useCenter = false,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }

        // -------------------------------------------------------------- ipucu
        if (ipucuGoster) {
            Text(
                "ağır ağır çevir · her diş bir zikir · çıkmak için basılı tut",
                fontSize = 11.sp, color = palet.ucuncuMetin,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 28.dp)
            )
        }
    }

    if (zikirSeciciAcik) {
        ZikirSecici(depo, onKapat = { zikirSeciciAcik = false }) { secilen ->
            depo.seciliyiDegistir(secilen.id)
            depo.haptik.secim()
            zikirSeciciAcik = false
        }
    }

    if (tasAyarAcik) {
        TasAyarSayfasi(depo, onKapat = { tasAyarAcik = false })
    }

    if (metinSayfasiAcik) {
        CarkMetinSayfasi(
            arapca = arapca, okunus = okunus, anlam = anlam,
            arapcaGoster = ayarlar.arapcaGoster, anlamGoster = ayarlar.anlamGoster,
            onKapat = { metinSayfasiAcik = false }
        )
    }
}

// ------------------------------------------------------------------- çizim

/**
 * Metalin **ışığı**: saf beyaz değil, tema vurgusuna çalan bir ak. Saf beyaz
 * parlama çarkı temadan koparıyordu — yeşil bir temada bile gri bir makine
 * parçası gibi duruyordu.
 *
 * **Kaburgalar neden üstte ve altta sıklaşıyor.** Yüzeydeki kaburgalar
 * silindirin çevresine eşit açılarla dizilidir; yandan bakınca her biri
 * ekranda `y = R · sin(açı)` noktasına düşer. Ortada sinüsün eğimi en
 * büyüktür, aralar açılır; kenara doğru eğim sıfıra iner ve çizgiler
 * birbirine yaklaşıp kaybolur.
 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.carkCizimi(cark: CarkMotoru, palet: Palet) {
    val w = size.width
    val h = size.height
    val merkezY = h / 2
    val r = h * 0.46f
    val govdeTop = merkezY - r
    val govdeBottom = merkezY + r
    val govdeYukseklik = r * 2

    val parlakY = merkezY - r * 0.28f
    val bulanik = (abs(cark.hiz) / 18.0).coerceAtMost(1.0)
    val netlik = (1 - 0.55 * bulanik).toFloat()

    fun dikeyDegrade(renkler: List<Pair<Float, Color>>, ustY: Float, altY: Float): Brush =
        Brush.verticalGradient(
            colorStops = renkler.toTypedArray(),
            startY = ustY, endY = altY
        )

    // 1) Gövde: temadan türeyen metalik geçiş.
    drawRect(
        brush = dikeyDegrade(
            listOf(
                0.00f to palet.zemin,
                0.09f to palet.dolgu.copy(alpha = 0.45f),
                0.22f to palet.dolgu,
                0.36f to palet.kart,
                0.54f to palet.kart,
                0.72f to palet.dolgu,
                0.90f to palet.dolgu.copy(alpha = 0.45f),
                1.00f to palet.zemin
            ),
            govdeTop, govdeBottom
        ),
        topLeft = Offset(0f, govdeTop),
        size = Size(w, govdeYukseklik)
    )

    // 2) Metalin cilası: vurgu renginden bir kat.
    val metalIsik = palet.vurgu
    drawRect(
        brush = dikeyDegrade(
            listOf(
                0.00f to metalIsik.copy(alpha = 0.00f),
                0.18f to metalIsik.copy(alpha = 0.10f),
                0.36f to metalIsik.copy(alpha = 0.26f),
                0.58f to metalIsik.copy(alpha = 0.14f),
                0.80f to metalIsik.copy(alpha = 0.05f),
                1.00f to metalIsik.copy(alpha = 0.00f)
            ),
            govdeTop, govdeBottom
        ),
        topLeft = Offset(0f, govdeTop),
        size = Size(w, govdeYukseklik)
    )

    // 3) Parlama: geniş yumuşak hale + üstünde ince sert çekirdek — mat
    //    yüzeyden ayıran şey parlamanın keskinliği.
    val haleTop = parlakY - r * 0.50f
    drawRect(
        brush = dikeyDegrade(
            listOf(
                0.0f to metalIsik.copy(alpha = 0.00f),
                0.5f to metalIsik.copy(alpha = 0.16f),
                1.0f to metalIsik.copy(alpha = 0.00f)
            ),
            haleTop, haleTop + r * 1.00f
        ),
        topLeft = Offset(0f, haleTop),
        size = Size(w, r * 1.00f)
    )

    val cekirdekTop = parlakY - r * 0.11f
    drawRect(
        brush = dikeyDegrade(
            listOf(
                0.00f to Color.White.copy(alpha = 0.00f),
                0.45f to Color.White.copy(alpha = 0.26f),
                0.52f to Color.White.copy(alpha = 0.30f),
                1.00f to Color.White.copy(alpha = 0.00f)
            ),
            cekirdekTop, cekirdekTop + r * 0.22f
        ),
        topLeft = Offset(0f, cekirdekTop),
        size = Size(w, r * 0.22f)
    )

    // 4) Kaçış kenarı (Fresnel): metal, ufka kaçarken tam kararmadan önce
    //    ince bir hat hâlinde parlar.
    for (ust in listOf(true, false)) {
        val y = if (ust) govdeTop + r * 0.10f else govdeBottom - r * 0.13f
        val kalinlik = r * 0.05f
        drawRect(
            brush = dikeyDegrade(
                listOf(
                    0.0f to metalIsik.copy(alpha = 0.00f),
                    0.5f to metalIsik.copy(alpha = if (ust) 0.30f else 0.18f),
                    1.0f to metalIsik.copy(alpha = 0.00f)
                ),
                y - kalinlik / 2, y + kalinlik / 2
            ),
            topLeft = Offset(0f, y - kalinlik / 2),
            size = Size(w, kalinlik)
        )
    }

    // 5) Dişler. Önce bütün silindir karartılır (diş araları), sonra diş
    //    yüzeyleri üstüne aydınlık çizilir.
    drawRect(color = palet.zemin.copy(alpha = 0.62f), topLeft = Offset(0f, govdeTop), size = Size(w, govdeYukseklik))

    val adimAci = CarkMotoru.adim
    val ilk = floor((cark.aci - PI / 2) / adimAci).toInt() - 1
    val son = ceil((cark.aci + PI / 2) / adimAci).toInt() + 1
    // Dişin kapladığı pay: kalanı boşluktur.
    // Taş çarkta dişler kalın, aralar dar — 11 iri blok, ağırlığı gözle de hissettirsin.
    val disPayi = 0.70

    for (i in ilk..son) {
        val orta = i * adimAci - cark.aci
        if (abs(orta) >= PI / 2) continue
        val egim = cos(orta)
        if (egim <= 0.015) continue

        val yariAcik = adimAci * 0.5 * disPayi
        val a1 = max(orta - yariAcik, -PI / 2 + 0.0005)
        val a2 = (orta + yariAcik).coerceAtMost(PI / 2 - 0.0005)
        val y1 = (merkezY + r * sin(a1)).toFloat()
        val y2 = (merkezY + r * sin(a2)).toFloat()
        val yukseklik = max(y2 - y1, 0.6f)

        // Parlama şeridine yakın diş daha aydınlık.
        val uzaklik = abs((y1 + y2) / 2 - parlakY) / max(r, 1f)
        val parlama = exp(-(uzaklik * uzaklik) * 9)
        val aydinlik = ((0.26 + 0.62 * parlama) * egim * netlik).toFloat()

        drawRect(
            brush = dikeyDegrade(
                listOf(
                    0.00f to palet.metin.copy(alpha = aydinlik * 0.34f),
                    0.30f to metalIsik.copy(alpha = aydinlik * 0.42f),
                    0.62f to palet.metin.copy(alpha = aydinlik * 0.12f),
                    1.00f to palet.zemin.copy(alpha = (0.30f * egim).toFloat())
                ),
                y1, y2
            ),
            topLeft = Offset(0f, y1),
            size = Size(w, yukseklik)
        )

        // Üst pah: dişin kenarındaki keskin ışık.
        val pah = yukseklik.coerceIn(0.6f, 2.4f) * 0.17f
        drawRect(
            color = Color.White.copy(alpha = ((0.12 + 0.42 * parlama) * egim * netlik).toFloat()),
            topLeft = Offset(0f, y1), size = Size(w, pah)
        )
        drawRect(
            color = metalIsik.copy(alpha = ((0.10 + 0.28 * parlama) * egim * netlik).toFloat()),
            topLeft = Offset(0f, y1 + pah), size = Size(w, pah * 0.8f)
        )
        // Dişin dibindeki gölge.
        drawRect(
            color = palet.zemin.copy(alpha = (0.55 * egim).toFloat()),
            topLeft = Offset(0f, y2 - pah * 0.8f), size = Size(w, pah * 0.8f)
        )

        // Yıpranma izleri: kaynakları dişin kendi indeksinden türetildiği için
        // çarkla birlikte dönerler, ekranda sabit durmazlar.
        if (yukseklik > 6f && netlik > 0.5f) {
            val tohum = abs(i * 2654435761L.toInt())
            for (c in 0 until 3) {
                val k = (tohum shr (c * 5)) and 0xFF
                val oran = k / 255f
                val cx = w * oran
                val genislik = w * (0.06f + 0.12f * (k % 7) / 7f)
                val cy = y1 + yukseklik * (0.25f + 0.5f * (k % 5) / 5f)
                drawRect(
                    color = Color.White.copy(alpha = (0.07 * parlama * egim * netlik).toFloat()),
                    topLeft = Offset(cx - genislik / 2, cy),
                    size = Size(genislik, max(0.5f, pah * 0.35f))
                )
            }
        }
    }

    // 6) Kenarlar: silindirin ufka kaçtığı yer iyice kararsın.
    for (ust in listOf(true, false)) {
        val yukseklik = r * 0.40f
        val y = if (ust) govdeTop else govdeBottom - yukseklik
        drawRect(
            brush = dikeyDegrade(
                if (ust) listOf(0f to palet.zemin, 1f to palet.zemin.copy(alpha = 0f))
                else listOf(0f to palet.zemin.copy(alpha = 0f), 1f to palet.zemin),
                y, y + yukseklik
            ),
            topLeft = Offset(0f, y), size = Size(w, yukseklik)
        )
    }

    // 7) Tekerleğin yan yanakları: en solda ve en sağda koyu şerit —
    //    tekerleğin bir genişliği olduğunu söyleyen tek ipucu bu.
    val yanak = w * 0.05f
    for (x in listOf(0f, w - yanak)) {
        drawRect(
            brush = Brush.horizontalGradient(
                colorStops = (if (x == 0f)
                    listOf(0f to palet.zemin.copy(alpha = 0.6f), 1f to palet.zemin.copy(alpha = 0f))
                else
                    listOf(0f to palet.zemin.copy(alpha = 0f), 1f to palet.zemin.copy(alpha = 0.6f))
                ).toTypedArray(),
                startX = x, endX = x + yanak
            ),
            topLeft = Offset(x, govdeTop), size = Size(yanak, govdeYukseklik)
        )
    }
}

// -------------------------------------------------------------- metin sayfası

/** Çarkın kendi ekranında blok parmakla kaydırılamaz (her dokunuş çarka
 *  ait olmalı); bu yüzden uzun sûreler burada, serbestçe kaydırılabilen bir
 *  sayfada okunur. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CarkMetinSayfasi(
    arapca: String,
    okunus: String,
    anlam: String,
    arapcaGoster: Boolean,
    anlamGoster: Boolean,
    onKapat: () -> Unit
) {
    val palet = LocalPalet.current
    ModalBottomSheet(onDismissRequest = onKapat, containerColor = palet.zemin) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp).padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Text("Metin", fontSize = 13.sp, color = palet.ucuncuMetin)
            if (arapcaGoster && arapca.isNotBlank()) {
                ArapcaMetin(arapca, boyut = 26)
            }
            if (okunus.isNotBlank()) {
                Text(okunus, fontSize = 16.sp, color = palet.metin, textAlign = TextAlign.Center)
            }
            if (anlamGoster && anlam.isNotBlank()) {
                Text(anlam, fontSize = 14.sp, color = palet.ikincilMetin, textAlign = TextAlign.Center)
            }
            TextButton(onClick = onKapat) { Text("Kapat") }
        }
    }
}

/** Taş çarkın ağırlığı ve sesi. Köşedeki soluk düğmeden açılır; sayfa alçak,
 *  yarı saydam ve arkayı karartmıyor, taş görünür kalır. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TasAyarSayfasi(depo: ZikirDepo, onKapat: () -> Unit) {
    val palet = LocalPalet.current
    val baglam = LocalContext.current
    val ayarlar = depo.ayarlar
    val sesler: List<VurusSesi?> = listOf(
        VurusSesi.KAYIT_TAS_KAYMA, VurusSesi.KAYIT_TAS_KAYMA2, VurusSesi.KAYIT_TAS, VurusSesi.KAYIT_TAS2, null
    )
    ModalBottomSheet(
        onDismissRequest = onKapat,
        containerColor = palet.kart.copy(alpha = 0.82f),
        scrimColor = Color.Transparent
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Taş", fontSize = 17.sp, color = palet.metin)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onKapat) { Text("Kapat", color = palet.vurgu) }
            }
            Column {
                Text("Ağırlık", fontSize = 14.sp, color = palet.ikincilMetin)
                Slider(
                    value = ayarlar.carkAgirligi,
                    onValueChange = { v -> depo.ayarlariGuncelle { it.copy(carkAgirligi = v) } },
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = palet.vurgu, activeTrackColor = palet.vurgu,
                        inactiveTrackColor = palet.dolgu
                    )
                )
            }
            Text("Ses", fontSize = 14.sp, color = palet.ikincilMetin)
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                sesler.forEach { ses ->
                    val secili = ayarlar.carkSesi == ses
                    Text(
                        ses?.baslik ?: "Kapalı",
                        fontSize = 13.sp,
                        color = if (secili) palet.zemin else palet.metin,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (secili) palet.vurgu else palet.dolgu)
                            .clickable {
                                depo.ayarlariGuncelle { it.copy(carkSesi = ses) }
                                CarkSesi.onizle(baglam, ses, ayarlar.sesSeviyesi)
                                depo.haptik.secim()
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
        }
    }
}
