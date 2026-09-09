package com.ozden.zikir.gorunum

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.navigation.NavHostController
import com.ozden.zikir.haptik.Haptik
import com.ozden.zikir.model.*
import com.ozden.zikir.ses.SesOnAyari
import com.ozden.zikir.ses.SesParametreleri
import com.ozden.zikir.ses.TespihSesi
import com.ozden.zikir.veri.YedekOzeti
import com.ozden.zikir.veri.ZikirDepo
import java.io.File
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AyarlarGorunum(depo: ZikirDepo, nav: NavHostController) {
    val palet = LocalPalet.current
    val ayarlar = depo.ayarlar
    val sistemKoyu = isSystemInDarkTheme()
    val baglam = LocalContext.current
    var sifirlaSorusu by remember { mutableStateOf(false) }
    var istatistikSorusu by remember { mutableStateOf(false) }
    var sonSesOnizleme by remember { mutableLongStateOf(0L) }

    /** Pad sürüklenirken veya kaydırıcı bırakıldığında anlık önizleme çalar.
     *  `zorla` verilmezse art arda gelen çağrılar kısılır (aksi hâlde pad
     *  sürüklenirken saniyede onlarca ses üst üste biner). */
    fun sesOnizlemesiTetikle(zorla: Boolean = false) {
        val simdi = System.currentTimeMillis()
        if (!zorla && simdi - sonSesOnizleme < 130) return
        sonSesOnizleme = simdi
        TespihSesi.onizle(SesParametreleri(ayarlar))
    }

    // ---------------------------------------------------------------- yedekleme
    var geriYuklemeJson by remember { mutableStateOf<String?>(null) }
    var geriYuklemeOzeti by remember { mutableStateOf<YedekOzeti?>(null) }
    var geriYuklemeHata by remember { mutableStateOf(false) }
    val geriYukleSecici = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val metin = runCatching {
            baglam.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        }.getOrNull()
        val ozet = metin?.let { depo.yedekOzetiCikar(it) }
        if (metin == null || ozet == null) {
            geriYuklemeHata = true
        } else {
            geriYuklemeJson = metin
            geriYuklemeOzeti = ozet
        }
    }

    fun yedegiPaylas() {
        val klasor = File(baglam.cacheDir, "yedekler").apply { mkdirs() }
        val dosya = File(klasor, "Tesbih-yedek-${LocalDate.now()}.json")
        dosya.writeText(depo.yedekJsonUret())
        val uri = FileProvider.getUriForFile(baglam, "${baglam.packageName}.fileprovider", dosya)
        val gonder = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        baglam.startActivity(Intent.createChooser(gonder, "Yedeği paylaş"))
    }

    Scaffold(
        containerColor = palet.listeZemini,
        topBar = {
            TopAppBar(
                title = { Text("Ayarlar", color = palet.metin) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = palet.listeZemini),
                navigationIcon = {
                    IconButton(onClick = { nav.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri", tint = palet.metin)
                    }
                }
            )
        }
    ) { icBosluk ->
        Column(
            Modifier.padding(icBosluk).fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // ------------------------------------------------------------ tema
            Bolum("Görünüm") {
                Text("Tema", color = palet.metin, fontSize = 15.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Tema.entries.forEach { t ->
                        val secili = ayarlar.tema == t
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable {
                                depo.ayarlariGuncelle { it.copy(tema = t) }
                                depo.haptik.secim()
                            }
                        ) {
                            Box(
                                Modifier.size(44.dp)
                                    .border(
                                        width = if (secili) 3.dp else 0.dp,
                                        color = if (secili) t.palet(sistemKoyu).vurgu else Color.Transparent,
                                        shape = CircleShape
                                    )
                                    .padding(4.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(t.onizleme(sistemKoyu))),
                                contentAlignment = Alignment.Center
                            ) {
                                if (secili) {
                                    Icon(Icons.Filled.Check, null, tint = Color.White,
                                        modifier = Modifier.size(18.dp))
                                }
                            }
                            Text(
                                t.baslik, fontSize = 11.sp,
                                color = if (secili) palet.metin else palet.ikincilMetin,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }
                Text(ayarlar.tema.aciklama, fontSize = 12.sp, color = palet.ikincilMetin,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))

                HorizontalDivider(color = palet.dolgu)
                AnahtarSatiri("Sayaçta Arapça metni göster", ayarlar.arapcaGoster) { v ->
                    depo.ayarlariGuncelle { it.copy(arapcaGoster = v) }
                }
                AnahtarSatiri("Sayaçta anlamı göster", ayarlar.anlamGoster) { v ->
                    depo.ayarlariGuncelle { it.copy(anlamGoster = v) }
                }
                AnahtarSatiri("Listelerde ebced değerini göster", ayarlar.ebcedGoster) { v ->
                    depo.ayarlariGuncelle { it.copy(ebcedGoster = v) }
                }
                AnahtarSatiri("Çekilen yerine kalanı göster", ayarlar.kalaniGoster) { v ->
                    depo.ayarlariGuncelle { it.copy(kalaniGoster = v) }
                }
                AnahtarSatiri("Hedefte sayacı sıfırla", ayarlar.hedefteOtomatikSifirla) { v ->
                    depo.ayarlariGuncelle { it.copy(hedefteOtomatikSifirla = v) }
                }
                AnahtarSatiri("Zikir çekerken ekran kapanmasın", ayarlar.ekranAcikKalsin) { v ->
                    depo.ayarlariGuncelle { it.copy(ekranAcikKalsin = v) }
                }
            }

            // ------------------------------------------------------- zikir çekme
            Bolum("Zikir Çekme") {
                SecimSatiri("Sayma yöntemi", ayarlar.saymaModu.baslik) { kapat ->
                    SaymaModu.entries.forEach { mod ->
                        DropdownMenuItem(
                            text = { Text(mod.baslik) },
                            trailingIcon = { if (ayarlar.saymaModu == mod) Icon(Icons.Filled.Check, null, tint = palet.vurgu) },
                            onClick = { depo.ayarlariGuncelle { it.copy(saymaModu = mod) }; kapat() }
                        )
                    }
                }
                Text(ayarlar.saymaModu.aciklama, fontSize = 12.sp, color = palet.ikincilMetin,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))

                if (ayarlar.saymaModu == SaymaModu.SURUKLEME) {
                    HorizontalDivider(color = palet.dolgu)
                    AnahtarSatiri("Yönleri ters çevir", ayarlar.suruklemeTersCevir) { v ->
                        depo.ayarlariGuncelle { it.copy(suruklemeTersCevir = v) }
                    }
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Kaydırma hassasiyeti", color = palet.metin, fontSize = 15.sp)
                            Text("${ayarlar.suruklemeEsigi.toInt()} dp", fontSize = 13.sp, color = palet.ikincilMetin)
                        }
                        Slider(
                            value = ayarlar.suruklemeEsigi,
                            onValueChange = { v -> depo.ayarlariGuncelle { it.copy(suruklemeEsigi = v) } },
                            valueRange = 12f..70f, steps = 28
                        )
                        Text(
                            if (ayarlar.suruklemeCoklu)
                                "Parmağını kaldırmadan kaydırdıkça her ${ayarlar.suruklemeEsigi.toInt()} dp'de bir sayar."
                            else
                                "Kaydırmanın sayması için gereken en az mesafe: ${ayarlar.suruklemeEsigi.toInt()} dp.",
                            fontSize = 12.sp, color = palet.ikincilMetin
                        )
                    }
                    AnahtarSatiri(
                        "Tek hamlede çoklu sayım", ayarlar.suruklemeCoklu,
                        "Kapalıyken her dokunuş+kaydırma yalnızca bir sayar. Açıkken tespih çevirir gibi."
                    ) { v -> depo.ayarlariGuncelle { it.copy(suruklemeCoklu = v) } }
                }
            }

            // ---------------------------------------------------------- titreşim
            Bolum("Titreşim") {
                SecimSatiri("Her vuruşta", ayarlar.vurusTitresimi.baslik) { kapat ->
                    TitresimSiddeti.entries.forEach { s ->
                        DropdownMenuItem(
                            text = { Text(s.baslik) },
                            trailingIcon = { if (ayarlar.vurusTitresimi == s) Icon(Icons.Filled.Check, null, tint = palet.vurgu) },
                            onClick = {
                                depo.ayarlariGuncelle { it.copy(vurusTitresimi = s) }
                                depo.haptik.vurus(s); kapat()
                            }
                        )
                    }
                }
                Text(ayarlar.vurusTitresimi.aciklama, fontSize = 12.sp, color = palet.ikincilMetin,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))

                HorizontalDivider(color = palet.dolgu)
                SecimSatiri("Doruk deseni", ayarlar.dorukDeseni.baslik) { kapat ->
                    DorukDeseni.entries.forEach { d ->
                        DropdownMenuItem(
                            text = { Text(d.baslik) },
                            trailingIcon = { if (ayarlar.dorukDeseni == d) Icon(Icons.Filled.Check, null, tint = palet.vurgu) },
                            onClick = {
                                depo.ayarlariGuncelle { it.copy(dorukDeseni = d) }
                                depo.haptik.doruk(d); kapat()
                            }
                        )
                    }
                }
                Text(ayarlar.dorukDeseni.aciklama, fontSize = 12.sp, color = palet.ikincilMetin,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))

                HorizontalDivider(color = palet.dolgu)
                SecimSatiri(
                    "Doruk aralığı",
                    if (ayarlar.dorukAraligi == 0) "Kapalı" else "${ayarlar.dorukAraligi}'de bir"
                ) { kapat ->
                    listOf(0, 10, 33, 50, 99, 100).forEach { aralik ->
                        DropdownMenuItem(
                            text = { Text(if (aralik == 0) "Kapalı" else "$aralik'de bir") },
                            trailingIcon = { if (ayarlar.dorukAraligi == aralik) Icon(Icons.Filled.Check, null, tint = palet.vurgu) },
                            onClick = { depo.ayarlariGuncelle { it.copy(dorukAraligi = aralik) }; kapat() }
                        )
                    }
                }

                HorizontalDivider(color = palet.dolgu)
                AnahtarSatiri("Hedefte özel titreşim", ayarlar.hedefteTitresim) { v ->
                    depo.ayarlariGuncelle { it.copy(hedefteTitresim = v) }
                }
                AnahtarSatiri("Geri sayarken titreşim", ayarlar.geriSayimTitresimi) { v ->
                    depo.ayarlariGuncelle { it.copy(geriSayimTitresimi = v) }
                }

                HorizontalDivider(color = palet.dolgu)
                DugmeSatiri("Vuruş titreşimini dene", Icons.Filled.TouchApp) {
                    depo.haptik.vurus(ayarlar.vurusTitresimi)
                }
                DugmeSatiri("Hedef titreşimini dene", Icons.Filled.GraphicEq) {
                    depo.haptik.hedefTamamlandi()
                }

                // Android'de haptik yeteneği cihazdan cihaza değiştiği için
                // durumu açıkça göstermek gerekiyor.
                Row(
                    Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        if (depo.haptik.yetenek.iyiMi) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                        null,
                        tint = if (depo.haptik.yetenek.iyiMi) Color(0xFF4CAF50) else Color(0xFFFF9800),
                        modifier = Modifier.size(18.dp)
                    )
                    Text(depo.haptik.yetenek.metin, fontSize = 12.sp, color = palet.ikincilMetin)
                }
                Text(
                    "Şiddet arttıkça vuruş sertleşmez, ağırlaşır: üst kademelerde keskin ilkeller yerine " +
                        "tok THUD/LOW_TICK ilkellerine geçilir. Hiç titreşim gelmiyorsa cihazın " +
                        "Ayarlar → Ses ve titreşim → Titreşim ve dokunsal geri bildirim bölümünü kontrol et.",
                    fontSize = 11.sp, color = palet.ucuncuMetin,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }

            // -------------------------------------------------------------- ses
            Bolum("Ses") {
                AnahtarSatiri("Sesli tespih", ayarlar.sesAcik) { acik ->
                    depo.ayarlariGuncelle { it.copy(sesAcik = acik) }
                    if (acik) sesOnizlemesiTetikle(zorla = true)
                }

                if (ayarlar.sesAcik) {
                    HorizontalDivider(color = palet.dolgu)

                    Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        XYPed(
                            x = ayarlar.sesPerde,
                            y = ayarlar.sesTokluk,
                            xEtiketleri = "pes" to "tiz",
                            yEtiketleri = "kuru / tık" to "dolgun / çınlayan"
                        ) { yeniX, yeniY ->
                            depo.ayarlariGuncelle { it.copy(sesPerde = yeniX, sesTokluk = yeniY) }
                            sesOnizlemesiTetikle()
                        }
                    }

                    Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Ses seviyesi", color = palet.metin, fontSize = 15.sp)
                            Text("%${(ayarlar.sesSeviyesi * 100).toInt()}", fontSize = 13.sp, color = palet.ikincilMetin)
                        }
                        Slider(
                            value = ayarlar.sesSeviyesi,
                            onValueChange = { v -> depo.ayarlariGuncelle { it.copy(sesSeviyesi = v) } },
                            onValueChangeFinished = { sesOnizlemesiTetikle(zorla = true) },
                            valueRange = 0f..1f
                        )
                    }

                    Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Uzunluk", color = palet.metin, fontSize = 15.sp)
                            Text("%${(ayarlar.sesUzunluk * 100).toInt()}", fontSize = 13.sp, color = palet.ikincilMetin)
                        }
                        Slider(
                            value = ayarlar.sesUzunluk,
                            onValueChange = { v -> depo.ayarlariGuncelle { it.copy(sesUzunluk = v) } },
                            onValueChangeFinished = { sesOnizlemesiTetikle(zorla = true) },
                            valueRange = 0f..1f
                        )
                    }

                    Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Ton", color = palet.metin, fontSize = 15.sp)
                            Text("%${(ayarlar.sesTon * 100).toInt()}", fontSize = 13.sp, color = palet.ikincilMetin)
                        }
                        Slider(
                            value = ayarlar.sesTon,
                            onValueChange = { v -> depo.ayarlariGuncelle { it.copy(sesTon = v) } },
                            onValueChangeFinished = { sesOnizlemesiTetikle(zorla = true) },
                            valueRange = 0f..1f
                        )
                        Text(
                            "Düşükte sıcak/ahşap, yüksekte parlak/metalik bir karaktere kayar.",
                            fontSize = 11.sp, color = palet.ucuncuMetin
                        )
                    }

                    Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Doku", color = palet.metin, fontSize = 15.sp)
                            Text("%${(ayarlar.sesDoku * 100).toInt()}", fontSize = 13.sp, color = palet.ikincilMetin)
                        }
                        Slider(
                            value = ayarlar.sesDoku,
                            onValueChange = { v -> depo.ayarlariGuncelle { it.copy(sesDoku = v) } },
                            onValueChangeFinished = { sesOnizlemesiTetikle(zorla = true) },
                            valueRange = 0f..1f
                        )
                        Text(
                            "Sıfırda tek nota. Arttıkça sesin içinde birbirine yakın birkaç kip birden " +
                                "titreşir; tane tek perdeli olmaktan çıkar, dolgunlaşır ve genişler.",
                            fontSize = 11.sp, color = palet.ucuncuMetin
                        )
                    }

                    Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Hazır sesler", color = palet.metin, fontSize = 15.sp)
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SesOnAyari.hepsi.forEach { onAyar ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.width(64.dp).clickable {
                                        depo.ayarlariGuncelle {
                                            it.copy(
                                                sesPerde = onAyar.perde, sesTokluk = onAyar.tokluk,
                                                sesTon = onAyar.ton, sesDoku = onAyar.doku, sesUzunluk = onAyar.uzunluk
                                            )
                                        }
                                        sesOnizlemesiTetikle(zorla = true)
                                        depo.haptik.secim()
                                    }
                                ) {
                                    Box(
                                        Modifier.size(44.dp).clip(CircleShape).background(palet.dolgu),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(onAyar.simge, null, tint = palet.vurgu, modifier = Modifier.size(20.dp))
                                    }
                                    Text(
                                        onAyar.isim, fontSize = 10.sp, color = palet.ikincilMetin,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = palet.dolgu)
                    DugmeSatiri("Sesi dene", Icons.Filled.VolumeUp) {
                        sesOnizlemesiTetikle(zorla = true)
                    }
                }
                Text(
                    "Titreşimden bağımsızdır; ikisi birlikte açık kalabilir.",
                    fontSize = 11.sp, color = palet.ucuncuMetin,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }

            // --------------------------------------------------------- hatırlatmalar
            Bolum("Hatırlatmalar") {
                Row(
                    Modifier.fillMaxWidth().clickable { nav.navigate("hatirlaticilar") }
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Filled.Notifications, null, tint = palet.vurgu, modifier = Modifier.size(20.dp))
                    Text("Hatırlatmalar", color = palet.metin, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    val acikSayisi = depo.hatirlaticilar.count { it.acik }
                    if (acikSayisi > 0) {
                        Text("$acikSayisi", fontSize = 13.sp, color = palet.ikincilMetin)
                    }
                    Icon(Icons.Filled.ChevronRight, null, tint = palet.ucuncuMetin, modifier = Modifier.size(18.dp))
                }
                Text(
                    "Kendi seçtiğin saatlerde vird ya da zikir hatırlatması. Uygulamanın istediği tek " +
                        "çalışma zamanı izni budur; kurmazsan hiç sorulmaz.",
                    fontSize = 11.sp, color = palet.ucuncuMetin,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }

            // -------------------------------------------------------------- veri
            Bolum("Veri") {
                DugmeSatiri("Yedeği dışa aktar", Icons.Filled.Upload) {
                    yedegiPaylas(); depo.haptik.secim()
                }
                DugmeSatiri("Yedekten geri yükle", Icons.Filled.Download) {
                    geriYukleSecici.launch(arrayOf("application/json", "application/octet-stream", "text/*", "*/*"))
                }
                Text(
                    "Yedek, sayaçları, istatistikleri, favorileri ve kendi zikirlerini tek bir dosyaya yazar. " +
                        "Geri yüklerken birleştirmek (hiçbir şey silinmez) ya da cihazdakinin üzerine yazmak arasında seçim yaparsın.",
                    fontSize = 11.sp, color = palet.ucuncuMetin,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
                HorizontalDivider(color = palet.dolgu)
                DugmeSatiri("Bütün sayaçları sıfırla", Icons.Filled.Refresh) { sifirlaSorusu = true }
                DugmeSatiri("Gün virdlerini varsayılana döndür", Icons.Filled.CalendarMonth) {
                    depo.virdiVarsayilanaDondur(); depo.haptik.secim()
                }
                DugmeSatiri("İstatistikleri sil", Icons.Filled.Delete, tehlikeli = true) {
                    istatistikSorusu = true
                }
            }

            Bolum("Hakkında") {
                DugmeSatiri("Tesbih hakkında", Icons.Filled.Info) { nav.navigate("hakkinda") }
                HorizontalDivider(color = palet.dolgu)
                BilgiSatiri("Zikir sayısı", "${depo.tumZikirler.size}")
                BilgiSatiri("Esmâü'l-Hüsnâ", "${depo.icerik.esma.size}")
                BilgiSatiri("Kendi zikirlerin", "${depo.zikirler(ZikirKategori.KENDI).size}")
                Text(
                    "Kur'ân âyetlerinin Arapça metni Uthmânî imlâdır ve Amiri Quran fontuyla (OFL) gösterilir. " +
                        "Günlere göre esmâ tertibi tasavvuf geleneğinde nakledilen bir uygulamadır; kaynak birliği " +
                        "yoktur ve düzenlenebilir. Ebced, Meşrikî tertibe göre hesaplanır.",
                    fontSize = 11.sp, color = palet.ucuncuMetin, modifier = Modifier.padding(12.dp)
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (sifirlaSorusu) {
        AlertDialog(
            onDismissRequest = { sifirlaSorusu = false },
            title = { Text("Bütün sayaçları sıfırla") },
            text = { Text("Sayaçlar sıfırlanır, istatistikler korunur.") },
            confirmButton = {
                TextButton(onClick = {
                    depo.tumSayaclariSifirla(); depo.haptik.sifirlandi(); sifirlaSorusu = false
                }) { Text("Sıfırla") }
            },
            dismissButton = { TextButton(onClick = { sifirlaSorusu = false }) { Text("Vazgeç") } }
        )
    }

    if (istatistikSorusu) {
        AlertDialog(
            onDismissRequest = { istatistikSorusu = false },
            title = { Text("İstatistikleri sil") },
            text = { Text("Bütün gün kayıtları, oturum geçmişi ve sayaçlar silinir. Bu işlem geri alınamaz.") },
            confirmButton = {
                TextButton(onClick = {
                    depo.istatistikleriSil(); depo.haptik.sifirlandi(); istatistikSorusu = false
                }) { Text("Sil") }
            },
            dismissButton = { TextButton(onClick = { istatistikSorusu = false }) { Text("Vazgeç") } }
        )
    }

    geriYuklemeOzeti?.let { ozet ->
        var birlestir by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { geriYuklemeJson = null; geriYuklemeOzeti = null },
            title = { Text("Yedeği geri yükle") },
            text = {
                Column {
                    Text(
                        (ozet.alinmaTarihi?.let { "Bu yedek $it tarihinde alınmış.\n\n" } ?: "") +
                            "${ozet.genelToplam} zikir, ${ozet.gunSayisi} gün kaydı, " +
                            "${ozet.favoriSayisi} favori, ${ozet.kendiZikirSayisi} kendi zikrin var."
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clickable { birlestir = true }
                    ) {
                        RadioButton(selected = birlestir, onClick = { birlestir = true })
                        Column(Modifier.padding(start = 4.dp)) {
                            Text("Birleştir")
                            Text("Hiçbir şey silinmez, veriler toplanır.", fontSize = 12.sp, color = palet.ikincilMetin)
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clickable { birlestir = false }
                    ) {
                        RadioButton(selected = !birlestir, onClick = { birlestir = false })
                        Column(Modifier.padding(start = 4.dp)) {
                            Text("Üzerine yaz")
                            Text("Cihazdaki her şey yedekteki hâliyle değişir.", fontSize = 12.sp, color = palet.ikincilMetin)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    geriYuklemeJson?.let { depo.yedegiUygula(it, birlestir) }
                    depo.haptik.secim()
                    geriYuklemeJson = null; geriYuklemeOzeti = null
                }) { Text("Geri yükle") }
            },
            dismissButton = {
                TextButton(onClick = { geriYuklemeJson = null; geriYuklemeOzeti = null }) { Text("Vazgeç") }
            }
        )
    }

    if (geriYuklemeHata) {
        AlertDialog(
            onDismissRequest = { geriYuklemeHata = false },
            title = { Text("Yedek okunamadı") },
            text = { Text("Seçilen dosya geçerli bir Tesbih yedeği değil.") },
            confirmButton = { TextButton(onClick = { geriYuklemeHata = false }) { Text("Tamam") } }
        )
    }
}

// ------------------------------------------------------------------ parçalar

@Composable
private fun Bolum(baslik: String, icerik: @Composable ColumnScope.() -> Unit) {
    val palet = LocalPalet.current
    Column {
        Text(
            baslik.uppercase(), fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            color = palet.ikincilMetin, modifier = Modifier.padding(start = 4.dp, top = 12.dp, bottom = 6.dp)
        )
        Column(
            Modifier.fillMaxWidth().background(palet.satirZemini, RoundedCornerShape(14.dp)).padding(vertical = 4.dp),
            content = icerik
        )
    }
}

@Composable
private fun AnahtarSatiri(
    baslik: String,
    secili: Boolean,
    altBaslik: String? = null,
    onDegisim: (Boolean) -> Unit
) {
    val palet = LocalPalet.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(baslik, color = palet.metin, fontSize = 15.sp)
            if (altBaslik != null) Text(altBaslik, fontSize = 12.sp, color = palet.ikincilMetin)
        }
        Switch(checked = secili, onCheckedChange = onDegisim)
    }
}

@Composable
private fun SecimSatiri(
    baslik: String,
    deger: String,
    secenekler: @Composable ((() -> Unit)) -> Unit
) {
    val palet = LocalPalet.current
    var acik by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier.fillMaxWidth().clickable { acik = true }.padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(baslik, color = palet.metin, fontSize = 15.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(deger, color = palet.ikincilMetin, fontSize = 14.sp)
                Icon(Icons.Filled.ExpandMore, null, tint = palet.ucuncuMetin, modifier = Modifier.size(18.dp))
            }
        }
        DropdownMenu(expanded = acik, onDismissRequest = { acik = false }) {
            secenekler { acik = false }
        }
    }
}

@Composable
private fun DugmeSatiri(
    baslik: String,
    simge: androidx.compose.ui.graphics.vector.ImageVector,
    tehlikeli: Boolean = false,
    onTikla: () -> Unit
) {
    val palet = LocalPalet.current
    val renk = if (tehlikeli) MaterialTheme.colorScheme.error else palet.vurgu
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onTikla).padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(simge, null, tint = renk, modifier = Modifier.size(20.dp))
        Text(baslik, color = renk, fontSize = 15.sp)
    }
}

@Composable
private fun BilgiSatiri(baslik: String, deger: String) {
    val palet = LocalPalet.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(baslik, color = palet.metin, fontSize = 15.sp)
        Text(deger, color = palet.ikincilMetin, fontSize = 14.sp)
    }
}
