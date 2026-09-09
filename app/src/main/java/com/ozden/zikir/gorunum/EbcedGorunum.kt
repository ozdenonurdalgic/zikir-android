package com.ozden.zikir.gorunum

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.ozden.zikir.model.Ebced
import com.ozden.zikir.model.LocalPalet
import com.ozden.zikir.veri.ZikirDepo

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EbcedGorunum(depo: ZikirDepo, nav: NavHostController) {
    val palet = LocalPalet.current
    var metin by remember { mutableStateOf("") }
    var harfiTarifsiz by remember { mutableStateOf(true) }
    var klavyeAcik by remember { mutableStateOf(true) }
    var yeniZikirAcik by remember { mutableStateOf(false) }

    val kebir = if (harfiTarifsiz) Ebced.kokKebir(metin) else Ebced.kebir(metin)
    val sagir = (kebir % 12).let { if (it == 0) 12 else it }
    val dokum = Ebced.dokum(metin, harfiTarifsiz)
    val gecerli = Ebced.gecerliMi(metin)

    val esdeger = remember(kebir, metin) {
        if (kebir <= 0) emptyList()
        else depo.icerik.esma.filter {
            it.ebced == kebir && Ebced.normalize(it.arapca) != Ebced.normalize(metin)
        }
    }

    Scaffold(
        containerColor = palet.listeZemini,
        topBar = {
            TopAppBar(
                title = { Text("Ebced Hesabı", color = palet.metin) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = palet.listeZemini),
                navigationIcon = {
                    IconButton(onClick = { nav.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri", tint = palet.metin)
                    }
                },
                actions = {
                    IconButton(onClick = { klavyeAcik = !klavyeAcik; depo.haptik.secim() }) {
                        Icon(Icons.Filled.Keyboard, "Klavye",
                            tint = if (klavyeAcik) palet.vurgu else palet.ikincilMetin)
                    }
                }
            )
        },
        bottomBar = { if (klavyeAcik) ArapcaKlavye(depo, metin) { metin = it } }
    ) { icBosluk ->
        LazyColumn(
            Modifier.padding(icBosluk).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                OutlinedTextField(
                    value = metin, onValueChange = { metin = it },
                    placeholder = { Text("Arapça kelime veya isim") },
                    textStyle = TextStyle(fontFamily = ArapcaFont, fontSize = 26.sp,
                        textAlign = TextAlign.Center, color = palet.metin),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                Row(
                    Modifier.fillMaxWidth().background(palet.satirZemini, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Harf-i tarifi (ال) sayma", color = palet.metin, fontSize = 15.sp)
                        Text("Esmâ değerleri gelenekte tarifsiz köke göre verilir.",
                            fontSize = 12.sp, color = palet.ikincilMetin)
                    }
                    Switch(checked = harfiTarifsiz, onCheckedChange = { harfiTarifsiz = it })
                }
            }

            if (gecerli) {
                item {
                    Column(
                        Modifier.fillMaxWidth().background(palet.satirZemini, RoundedCornerShape(14.dp))
                            .padding(vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("$kebir", fontSize = 52.sp, fontWeight = FontWeight.Light, color = palet.metin)
                        Text("ebced-i kebîr", fontSize = 12.sp, color = palet.ikincilMetin)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            EbcedRozeti(sagir, "sagîr")
                            EbcedRozeti(dokum.size, "harf")
                            if (Ebced.harfiTarifVar(metin)) {
                                EbcedRozeti(
                                    if (harfiTarifsiz) Ebced.kebir(metin) else Ebced.kokKebir(metin),
                                    if (harfiTarifsiz) "ال ile" else "ال hariç"
                                )
                            }
                        }
                    }
                }

                item {
                    Button(onClick = { yeniZikirAcik = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.Add, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Bu sayıyı hedef alan zikir oluştur")
                    }
                }

                item {
                    Text("HARF DÖKÜMÜ", fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                        color = palet.ikincilMetin)
                }
                item {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        dokum.forEach { h -> HarfKutusu(h, Modifier.width(54.dp)) }
                    }
                }
                item {
                    Text(
                        dokum.joinToString(" + ") { "${it.deger}" } + " = $kebir",
                        fontSize = 12.sp, color = palet.ikincilMetin
                    )
                }

                if (esdeger.isNotEmpty()) {
                    item {
                        Text("AYNI EBCED DEĞERİNE SAHİP ESMÂLAR", fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold, color = palet.ikincilMetin)
                    }
                    items(esdeger, key = { "e-${it.id}" }) { z ->
                        Box(
                            Modifier.fillMaxWidth().background(palet.satirZemini, RoundedCornerShape(12.dp))
                                .clickable { nav.navigate("detay/${z.id}") }
                        ) { ZikirSatiri(z, ebcedGoster = true) }
                    }
                }
            } else if (metin.isNotBlank()) {
                item {
                    Text("Metinde ebcede giren Arapça harf bulunamadı.",
                        fontSize = 13.sp, color = MaterialTheme.colorScheme.error)
                }
            }

            item {
                Text("EBCED-İ KEBÎR TABLOSU", fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                    color = palet.ikincilMetin, modifier = Modifier.padding(top = 8.dp))
            }
            item {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Ebced.tabloSirasi.forEachIndexed { i, h ->
                        HarfKutusu(Ebced.HarfDegeri(i, h, Ebced.kebirTablosu[h] ?: 0), Modifier.width(58.dp))
                    }
                }
            }

            item {
                BilgiKarti(
                    "Meşrikî tertip: أبجد هوز حطي كلمن سعفص قرشت ثخذ ضظغ\n\n" +
                        "Harekeler ve şedde sayılmaz; hemzeli biçimler taşıyıcı harfine iner " +
                        "(أ إ آ → ا, ؤ → و, ئ → ي), müstakil hemze ء elif sayılır; tâ-i merbûta ة hâ gibi 5, " +
                        "elif-i maksûre ى elif gibi 1 kabul edilir. Lafza-i celâlde (الله) baştaki lâmlar " +
                        "ismin kendisinden sayılır: 66."
                )
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (yeniZikirAcik) {
        YeniZikirSayfasi(
            depo, hazirArapca = metin, hazirHedef = kebir,
            onKapat = { yeniZikirAcik = false }
        )
    }
}

/** Gömülü Arapça klavye — sistem klavyesinde Arapça yüklü olmasa da yazılabilsin. */
@Composable
private fun ArapcaKlavye(depo: ZikirDepo, metin: String, onDegisim: (String) -> Unit) {
    val palet = LocalPalet.current
    Column(
        Modifier.fillMaxWidth().background(palet.kart).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Ebced.klavyeSirasi.forEach { satir ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                satir.forEach { harf ->
                    Box(
                        Modifier.weight(1f).heightIn(min = 40.dp)
                            .background(palet.satirZemini, RoundedCornerShape(7.dp))
                            .clickable {
                                onDegisim(metin + harf)
                                depo.haptik.vurus(com.ozden.zikir.model.TitresimSiddeti.COK_HAFIF)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(harf.toString(), fontFamily = ArapcaFont, fontSize = 20.sp, color = palet.metin)
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                Modifier.weight(1f).heightIn(min = 40.dp)
                    .background(palet.satirZemini, RoundedCornerShape(7.dp))
                    .clickable { onDegisim("$metin ") },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Filled.SpaceBar, "Boşluk", tint = palet.metin) }

            Box(
                Modifier.weight(1f).heightIn(min = 40.dp)
                    .background(palet.satirZemini, RoundedCornerShape(7.dp))
                    .clickable { if (metin.isNotEmpty()) onDegisim(metin.dropLast(1)) },
                contentAlignment = Alignment.Center
            ) { Icon(Icons.AutoMirrored.Filled.Backspace, "Sil", tint = palet.metin) }

            Box(
                Modifier.weight(1f).heightIn(min = 40.dp)
                    .background(palet.satirZemini, RoundedCornerShape(7.dp))
                    .clickable { onDegisim(""); depo.haptik.sifirlandi() },
                contentAlignment = Alignment.Center
            ) { Text("Temizle", fontSize = 13.sp, color = palet.metin) }
        }
    }
}
