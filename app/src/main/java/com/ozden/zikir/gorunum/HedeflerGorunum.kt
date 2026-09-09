package com.ozden.zikir.gorunum

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.ozden.zikir.model.*
import com.ozden.zikir.veri.ZikirDepo

/**
 * Klasör simgeleri sabit küçük bir anahtar kümesi ("hedef", "ay" …) olarak
 * saklanıyor — iOS'taki SF Symbol adı yaklaşımının Android karşılığı. Yeni
 * bir simge eklemek burada tek satır.
 */
private val simgeSecenekleri = listOf(
    "hedef" to Icons.Filled.TrackChanges,
    "ay" to Icons.Filled.NightsStay,
    "kitap" to Icons.Filled.MenuBook,
    "kalp" to Icons.Filled.Favorite,
    "yildiz" to Icons.Filled.Star,
    "gunes" to Icons.Filled.WbSunny
)

private fun simgeCoz(anahtar: String): ImageVector =
    simgeSecenekleri.firstOrNull { it.first == anahtar }?.second ?: Icons.Filled.TrackChanges

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HedeflerGorunum(depo: ZikirDepo, nav: NavHostController) {
    val palet = LocalPalet.current
    var ekleMenusu by remember { mutableStateOf(false) }
    var klasorEkleAcik by remember { mutableStateOf(false) }
    var yeniZikirAcik by remember { mutableStateOf(false) }
    var hedefEkleKlasoru by remember { mutableStateOf<HedefKlasoru?>(null) }
    var silinecekKlasor by remember { mutableStateOf<HedefKlasoru?>(null) }

    Scaffold(
        containerColor = palet.listeZemini,
        topBar = {
            TopAppBar(
                title = { Text("Hedeflerim", color = palet.metin) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = palet.listeZemini),
                actions = {
                    Box {
                        IconButton(onClick = { ekleMenusu = true }) {
                            Icon(Icons.Filled.Add, "Ekle", tint = palet.vurgu)
                        }
                        DropdownMenu(ekleMenusu, { ekleMenusu = false }) {
                            DropdownMenuItem(
                                text = { Text("Yeni klasör") },
                                leadingIcon = { Icon(Icons.Filled.CreateNewFolder, null) },
                                onClick = { ekleMenusu = false; klasorEkleAcik = true }
                            )
                            DropdownMenuItem(
                                text = { Text("Yeni zikir") },
                                leadingIcon = { Icon(Icons.Filled.Edit, null) },
                                onClick = { ekleMenusu = false; yeniZikirAcik = true }
                            )
                        }
                    }
                }
            )
        }
    ) { icBosluk ->
        if (depo.hedefKlasorleri.isEmpty()) {
            Box(Modifier.padding(icBosluk).fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Filled.TrackChanges, null, tint = palet.ucuncuMetin, modifier = Modifier.size(40.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("Henüz hedef klasörün yok.", color = palet.ikincilMetin, fontSize = 14.sp)
                    Spacer(Modifier.height(4.dp))
                    TextButton(onClick = { klasorEkleAcik = true }) { Text("Klasör oluştur") }
                }
            }
        } else {
            LazyColumn(
                Modifier.padding(icBosluk).fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                items(depo.hedefKlasorleri, key = { it.id }) { klasor ->
                    HedefKlasoruKarti(
                        depo = depo, klasor = klasor,
                        onHedefTikla = { hedef ->
                            depo.seciliyiDegistir(hedef.zikirID)
                            depo.haptik.secim()
                            nav.navigate("sayac") { popUpTo("sayac") { inclusive = true } }
                        },
                        onHedefSil = { hedef -> depo.hedefSil(klasor.id, hedef.id) },
                        onHedefEkle = { hedefEkleKlasoru = klasor },
                        onKlasorSil = { silinecekKlasor = klasor }
                    )
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }

    if (klasorEkleAcik) {
        KlasorEkleSayfasi(onKapat = { klasorEkleAcik = false }) { ad, simge ->
            depo.klasorEkle(ad, simge); klasorEkleAcik = false
        }
    }

    if (yeniZikirAcik) {
        YeniZikirSayfasi(depo, onKapat = { yeniZikirAcik = false })
    }

    hedefEkleKlasoru?.let { klasor ->
        HedefEkleSayfasi(depo, onKapat = { hedefEkleKlasoru = null }) { zikirID, adet, duzen ->
            depo.hedefEkle(klasor.id, zikirID, adet, duzen)
            hedefEkleKlasoru = null
        }
    }

    silinecekKlasor?.let { klasor ->
        AlertDialog(
            onDismissRequest = { silinecekKlasor = null },
            title = { Text("\"${klasor.ad}\" klasörünü sil") },
            text = { Text("İçindeki bütün hedefler silinir. Zikirlerin ve sayaçların kendisi etkilenmez.") },
            confirmButton = {
                TextButton(onClick = { depo.klasorSil(klasor.id); silinecekKlasor = null }) { Text("Sil") }
            },
            dismissButton = { TextButton(onClick = { silinecekKlasor = null }) { Text("Vazgeç") } }
        )
    }
}

@Composable
private fun HedefKlasoruKarti(
    depo: ZikirDepo,
    klasor: HedefKlasoru,
    onHedefTikla: (Hedef) -> Unit,
    onHedefSil: (Hedef) -> Unit,
    onHedefEkle: () -> Unit,
    onKlasorSil: () -> Unit
) {
    val palet = LocalPalet.current
    Column(
        Modifier.fillMaxWidth().background(palet.satirZemini, RoundedCornerShape(16.dp)).padding(vertical = 6.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(simgeCoz(klasor.simge), null, tint = palet.vurgu, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                klasor.ad, color = palet.metin, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onHedefEkle) { Icon(Icons.Filled.Add, "Hedef ekle", tint = palet.ikincilMetin) }
            IconButton(onClick = onKlasorSil) { Icon(Icons.Filled.DeleteOutline, "Klasörü sil", tint = palet.ucuncuMetin) }
        }

        if (klasor.hedefler.isEmpty()) {
            Text(
                "Bu klasörde henüz hedef yok.", fontSize = 13.sp, color = palet.ikincilMetin,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
            )
        } else {
            klasor.hedefler.forEach { hedef ->
                val zikir = depo.zikir(hedef.zikirID)
                val toplam = depo.donemToplami(hedef.zikirID, hedef.duzen)
                val oran = if (hedef.adet > 0) (toplam.toFloat() / hedef.adet).coerceIn(0f, 1f) else 0f
                Row(
                    Modifier.fillMaxWidth().clickable { onHedefTikla(hedef) }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(zikir?.okunus ?: "Silinmiş zikir", color = palet.metin, fontSize = 14.sp)
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { oran },
                            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                            color = if (oran >= 1f) Color(0xFF4CAF50) else palet.vurgu,
                            trackColor = palet.dolgu
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "$toplam / ${hedef.adet} · ${hedef.duzen.baslik.lowercase()}",
                            fontSize = 11.sp, color = palet.ikincilMetin
                        )
                    }
                    IconButton(onClick = { onHedefSil(hedef) }) {
                        Icon(Icons.Filled.Close, "Hedefi sil", tint = palet.ucuncuMetin, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun KlasorEkleSayfasi(onKapat: () -> Unit, onKaydet: (String, String) -> Unit) {
    val palet = LocalPalet.current
    var ad by remember { mutableStateOf("") }
    var simge by remember { mutableStateOf("hedef") }

    AlertDialog(
        onDismissRequest = onKapat,
        title = { Text("Yeni klasör") },
        text = {
            Column {
                OutlinedTextField(
                    value = ad, onValueChange = { ad = it },
                    placeholder = { Text("Örn. Sabah virdim") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    simgeSecenekleri.forEach { (anahtar, ikon) ->
                        val secili = simge == anahtar
                        Box(
                            Modifier.size(40.dp).clip(CircleShape)
                                .background(if (secili) palet.vurgu else palet.dolgu)
                                .clickable { simge = anahtar },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(ikon, null, tint = if (secili) Color.White else palet.ikincilMetin,
                                modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (ad.isNotBlank()) onKaydet(ad.trim(), simge) },
                enabled = ad.isNotBlank()
            ) { Text("Oluştur") }
        },
        dismissButton = { TextButton(onClick = onKapat) { Text("Vazgeç") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HedefEkleSayfasi(
    depo: ZikirDepo,
    onKapat: () -> Unit,
    onEkle: (String, Int, HedefDuzeni) -> Unit
) {
    val palet = LocalPalet.current
    var seciliZikir by remember { mutableStateOf<Zikir?>(null) }
    var zikirSeciciAcik by remember { mutableStateOf(false) }
    var duzen by remember { mutableStateOf(HedefDuzeni.GUN) }
    var adet by remember { mutableIntStateOf(33) }

    ModalBottomSheet(onDismissRequest = onKapat, containerColor = palet.zemin) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            Text(
                "Yeni hedef", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = palet.metin,
                modifier = Modifier.padding(bottom = 14.dp)
            )

            Row(
                Modifier.fillMaxWidth().clickable { zikirSeciciAcik = true }
                    .background(palet.satirZemini, RoundedCornerShape(12.dp)).padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    seciliZikir?.okunus ?: "Zikir seç",
                    color = if (seciliZikir == null) palet.ikincilMetin else palet.metin
                )
                Icon(Icons.Filled.ChevronRight, null, tint = palet.ucuncuMetin)
            }

            Spacer(Modifier.height(18.dp))
            Text("Dönem", fontSize = 13.sp, color = palet.ikincilMetin)
            Spacer(Modifier.height(6.dp))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                HedefDuzeni.entries.forEachIndexed { indeks, d ->
                    SegmentedButton(
                        selected = duzen == d,
                        onClick = { duzen = d },
                        shape = SegmentedButtonDefaults.itemShape(indeks, HedefDuzeni.entries.size)
                    ) { Text(d.baslik, fontSize = 12.sp) }
                }
            }

            Spacer(Modifier.height(18.dp))
            Text("Adet", fontSize = 13.sp, color = palet.ikincilMetin)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                IconButton(onClick = { adet = (adet - 1).coerceAtLeast(1) }) { Icon(Icons.Filled.Remove, null) }
                Text(
                    "$adet", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = palet.metin,
                    textAlign = TextAlign.Center, modifier = Modifier.widthIn(min = 48.dp)
                )
                IconButton(onClick = { adet += 1 }) { Icon(Icons.Filled.Add, null) }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(33, 99, 100, 300, 1000).forEach { on ->
                    FilterChip(selected = adet == on, onClick = { adet = on }, label = { Text("$on") })
                }
            }

            Spacer(Modifier.height(22.dp))
            Button(
                onClick = { seciliZikir?.let { onEkle(it.id, adet, duzen) } },
                enabled = seciliZikir != null && adet > 0,
                modifier = Modifier.fillMaxWidth()
            ) { Text("Ekle") }
        }
    }

    if (zikirSeciciAcik) {
        ZikirSecici(depo, onKapat = { zikirSeciciAcik = false }) { z ->
            seciliZikir = z; zikirSeciciAcik = false
        }
    }
}
