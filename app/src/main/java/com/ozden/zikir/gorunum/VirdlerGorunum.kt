package com.ozden.zikir.gorunum

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.ozden.zikir.model.LocalPalet
import com.ozden.zikir.model.Vird
import com.ozden.zikir.veri.ZikirDepo

/**
 * Vird sekmesinin kökü: bütün vird programları burada listelenir, günün virdi
 * de altında bir bölüm olarak durur.
 *
 * Eskiden virde ulaşmanın tek yolu, sayaç ekranındaki menüden aktif virdi
 * değiştirmekti; hangi virdlerin bulunduğu görünmüyordu. Artık liste açık:
 * bir virde dokunmak onu aktif yapar ve kaldığı yerden açar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VirdlerGorunum(depo: ZikirDepo, nav: NavHostController) {
    val palet = LocalPalet.current

    Scaffold(
        containerColor = palet.listeZemini,
        topBar = {
            TopAppBar(
                title = { Text("Vird", color = palet.metin) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = palet.listeZemini)
            )
        }
    ) { icBosluk ->
        Column(
            Modifier.padding(icBosluk).fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "VİRDLER", fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                    color = palet.ikincilMetin, modifier = Modifier.padding(start = 4.dp)
                )
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(palet.satirZemini)
                        .padding(vertical = 4.dp)
                ) {
                    depo.virdListesi.forEachIndexed { i, vird ->
                        VirdSatiri(depo, vird) {
                            depo.virdSec(vird.id)
                            depo.haptik.secim()
                            nav.navigate("vird")
                        }
                        if (i != depo.virdListesi.lastIndex) HorizontalDivider(color = palet.dolgu)
                    }
                }
                Text(
                    "Vird, tek tek çekilen zikirlerden farklı olarak sıralı bir programdır: adımlar " +
                        "belirli adetlerle art arda okunur, kaldığın yer ertesi güne kadar saklanır.",
                    fontSize = 11.sp, color = palet.ucuncuMetin, modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(palet.satirZemini)
                    .clickable { nav.navigate("gunun-virdi") }.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Filled.CalendarMonth, null, tint = palet.vurgu)
                Column(Modifier.weight(1f)) {
                    Text("Günün Virdi", color = palet.metin, fontSize = 15.sp)
                    Text(
                        "Haftanın gününe göre esmâ tertibi", fontSize = 12.sp, color = palet.ikincilMetin
                    )
                }
                Icon(Icons.Filled.ChevronRight, null, tint = palet.ucuncuMetin, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun VirdSatiri(depo: ZikirDepo, vird: Vird, onTikla: () -> Unit) {
    val palet = LocalPalet.current
    val aktif = vird.id == depo.virdDurumu.virdID
    val tamam = depo.virdTamamMi(vird.id)

    Row(
        Modifier.fillMaxWidth().clickable(onClick = onTikla).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(vird.baslik, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = palet.metin, maxLines = 1)
                if (aktif) {
                    Text(
                        "açık", fontSize = 10.sp, fontWeight = FontWeight.Medium, color = palet.vurgu,
                        modifier = Modifier.background(palet.dolgu, RoundedCornerShape(50)).padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Text(vird.ozet, fontSize = 12.sp, color = palet.ikincilMetin, maxLines = 1)
            Text(
                "${vird.adimSayisi} adım · ${vird.toplamAdet} zikir",
                fontSize = 11.sp, color = palet.ucuncuMetin
            )
        }
        if (tamam) {
            Icon(Icons.Filled.TaskAlt, null, tint = Color(0xFF4CAF50), modifier = Modifier.size(20.dp))
        }
        Icon(Icons.Filled.ChevronRight, null, tint = palet.ucuncuMetin, modifier = Modifier.size(18.dp))
    }
}
