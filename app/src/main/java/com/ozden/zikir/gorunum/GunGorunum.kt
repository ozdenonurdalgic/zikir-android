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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.ozden.zikir.model.GunVirdi
import com.ozden.zikir.model.LocalPalet
import com.ozden.zikir.veri.ZikirDepo

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GunGorunum(depo: ZikirDepo, nav: NavHostController) {
    val palet = LocalPalet.current
    val bugun = remember { depo.bugunkuGun() }
    var secilenGun by remember { mutableIntStateOf(bugun) }
    var ekleAcik by remember { mutableStateOf(false) }

    val virt = depo.virt(secilenGun)
    val zikirler = virt.zikirIDleri.mapNotNull { depo.zikir(it) }

    /** Kaynağı âyet/hadise dayanan günler ayrı simgeyle işaretlenir. */
    val kaynakli = listOf("Müslim", "Ebû Dâvûd", "Buhârî").any { virt.not.contains(it) }

    Scaffold(
        containerColor = palet.listeZemini,
        topBar = {
            TopAppBar(
                title = { Text("Günün Virdi", color = palet.metin) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = palet.listeZemini),
                navigationIcon = {
                    IconButton(onClick = { nav.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri", tint = palet.metin)
                    }
                }
            )
        }
    ) { icBosluk ->
        Column(Modifier.padding(icBosluk)) {
            // gün seçici
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                (1..7).forEach { gun ->
                    val secili = gun == secilenGun
                    Column(
                        Modifier
                            .background(if (secili) palet.vurgu else palet.kart, CircleShape)
                            .clickable { secilenGun = gun; depo.haptik.secim() }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            GunVirdi.gunAdlari[gun] ?: "",
                            fontSize = 14.sp,
                            fontWeight = if (secili) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (secili) Color.White else palet.metin
                        )
                        if (gun == bugun) {
                            Box(
                                Modifier.padding(top = 3.dp).size(4.dp)
                                    .background(if (secili) Color.White else palet.vurgu, CircleShape)
                            )
                        }
                    }
                }
            }

            LazyColumn(Modifier.fillMaxSize()) {
                item {
                    if (virt.not.isNotBlank()) {
                        Row(
                            Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                .background(palet.kart, RoundedCornerShape(12.dp)).padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Filled.MenuBook, null,
                                tint = if (kaynakli) palet.vurgu else palet.ikincilMetin,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(virt.not, fontSize = 13.sp, color = palet.ikincilMetin)
                        }
                    }
                }

                item {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "${virt.gunAdi} virdi".uppercase(),
                            fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palet.ikincilMetin
                        )
                        if (secilenGun == bugun) {
                            Text("bugün", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = palet.vurgu)
                        }
                    }
                }

                if (zikirler.isEmpty()) {
                    item {
                        Text(
                            "Bu güne henüz zikir eklenmemiş.",
                            fontSize = 14.sp, color = palet.ikincilMetin,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                } else {
                    items(zikirler, key = { it.id }) { z ->
                        Row(
                            Modifier.padding(horizontal = 12.dp, vertical = 3.dp)
                                .background(palet.satirZemini, RoundedCornerShape(12.dp))
                                .clickable { nav.navigate("detay/${z.id}") },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ZikirSatiri(
                                zikir = z,
                                sayac = depo.bugunToplami(z.id),
                                ebcedGoster = depo.ayarlar.ebcedGoster,
                                favoriMi = z.id in depo.favoriler,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = {
                                depo.seciliyiDegistir(z.id); depo.haptik.secim()
                                nav.navigate("sayac") { popUpTo("sayac") { inclusive = true } }
                            }) { Icon(Icons.Filled.PlayArrow, "Çek", tint = palet.vurgu) }
                            IconButton(onClick = { depo.virttenCikar(secilenGun, z.id) }) {
                                Icon(Icons.Filled.Close, "Çıkar", tint = palet.ucuncuMetin)
                            }
                        }
                    }
                }

                item {
                    TextButton(
                        onClick = { ekleAcik = true },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    ) {
                        Icon(Icons.Filled.Add, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Bu güne zikir ekle")
                    }
                }

                item {
                    BilgiKarti(
                        depo.icerik.gunGenelNot,
                        Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    )
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }

    if (ekleAcik) {
        ZikirSecici(depo, onKapat = { ekleAcik = false }) { secilen ->
            depo.virdeEkle(secilenGun, secilen.id); ekleAcik = false
        }
    }
}
