package com.ozden.zikir.gorunum

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ozden.zikir.model.LocalPalet
import com.ozden.zikir.veri.ZikirDepo
import java.time.format.DateTimeFormatter

private enum class Aralik(val etiket: String, val gun: Int) {
    YEDI("7 gün", 7), OTUZ("30 gün", 30), DOKSAN("90 gün", 90)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IstatistikGorunum(depo: ZikirDepo) {
    val palet = LocalPalet.current
    var aralik by remember { mutableStateOf(Aralik.OTUZ) }
    var ekleAcik by remember { mutableStateOf(false) }

    val gunler = depo.sonGunler(aralik.gun)
    val dagilim = depo.dagilim(aralik.gun).take(8)
    val enYuksekDagilim = (dagilim.firstOrNull()?.second ?: 1).coerceAtLeast(1)
    val toplam = gunler.sumOf { it.second }
    val ortalama = if (gunler.isEmpty()) 0 else toplam / gunler.size

    Scaffold(
        containerColor = palet.listeZemini,
        topBar = {
            TopAppBar(
                title = { Text("İstatistik", color = palet.metin) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = palet.listeZemini),
                actions = {
                    IconButton(onClick = { ekleAcik = true }) {
                        Icon(Icons.Filled.Add, "Kayıt ekle", tint = palet.vurgu)
                    }
                }
            )
        }
    ) { icBosluk ->
        LazyColumn(
            Modifier.padding(icBosluk).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    IstatistikKutusu("Bugün", bicimle(depo.bugunToplami), modifier = Modifier.weight(1f))
                    IstatistikKutusu("Son 7 gün", bicimle(depo.araToplam(7)), modifier = Modifier.weight(1f))
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    IstatistikKutusu("Son 30 gün", bicimle(depo.araToplam(30)), modifier = Modifier.weight(1f))
                    IstatistikKutusu("Toplam", bicimle(depo.genelToplam), modifier = Modifier.weight(1f))
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    IstatistikKutusu("Güncel seri", "${depo.seri}", "gün üst üste", Modifier.weight(1f))
                    IstatistikKutusu("En uzun seri", "${depo.enUzunSeri}", "gün", Modifier.weight(1f))
                }
            }

            item {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Aralik.entries.forEachIndexed { i, a ->
                        SegmentedButton(
                            selected = aralik == a,
                            onClick = { aralik = a },
                            shape = SegmentedButtonDefaults.itemShape(i, Aralik.entries.size)
                        ) { Text(a.etiket) }
                    }
                }
            }

            item {
                if (toplam == 0) {
                    Text(
                        "Bu aralıkta henüz kayıt yok.",
                        fontSize = 14.sp, color = palet.ikincilMetin,
                        modifier = Modifier.fillMaxWidth().padding(32.dp)
                    )
                } else {
                    Column(
                        Modifier.fillMaxWidth().background(palet.satirZemini, RoundedCornerShape(14.dp))
                            .padding(14.dp)
                    ) {
                        val enYuksek = gunler.maxOf { it.second }.coerceAtLeast(1)
                        Canvas(Modifier.fillMaxWidth().height(180.dp)) {
                            val bosluk = 2.dp.toPx()
                            val genislik = (size.width - bosluk * (gunler.size - 1)) / gunler.size
                            // ortalama çizgisi
                            if (ortalama > 0) {
                                val y = size.height - (ortalama.toFloat() / enYuksek) * size.height
                                drawLine(
                                    color = palet.ucuncuMetin,
                                    start = Offset(0f, y), end = Offset(size.width, y),
                                    strokeWidth = 1.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
                                )
                            }
                            gunler.forEachIndexed { i, (_, adet) ->
                                if (adet > 0) {
                                    val yukseklik = (adet.toFloat() / enYuksek) * size.height
                                    drawRoundRect(
                                        color = palet.vurgu,
                                        topLeft = Offset(i * (genislik + bosluk), size.height - yukseklik),
                                        size = Size(genislik, yukseklik),
                                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx())
                                    )
                                }
                            }
                        }
                        val bicim = remember { DateTimeFormatter.ofPattern("d MMM") }
                        Row(Modifier.fillMaxWidth().padding(top = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(gunler.first().first.format(bicim), fontSize = 11.sp, color = palet.ucuncuMetin)
                            Text("ort. $ortalama", fontSize = 11.sp, color = palet.ikincilMetin)
                            Text(gunler.last().first.format(bicim), fontSize = 11.sp, color = palet.ucuncuMetin)
                        }
                        Text(
                            "Aralık toplamı: ${bicimle(toplam)} zikir",
                            fontSize = 12.sp, color = palet.ikincilMetin,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }

            if (dagilim.isNotEmpty()) {
                item {
                    Text("EN ÇOK ÇEKİLENLER · SON ${aralik.etiket.uppercase()}",
                        fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                        color = palet.ikincilMetin, modifier = Modifier.padding(top = 8.dp))
                }
                items(dagilim, key = { "d-${it.first.id}" }) { (zikir, adet) ->
                    Column(
                        Modifier.fillMaxWidth().background(palet.satirZemini, RoundedCornerShape(10.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(zikir.baslik, fontSize = 14.sp, color = palet.metin, maxLines = 1)
                            Text(bicimle(adet), fontSize = 14.sp, fontWeight = FontWeight.Medium, color = palet.vurgu)
                        }
                        Box(Modifier.fillMaxWidth().height(6.dp).background(palet.dolgu, CircleShape)) {
                            Box(
                                Modifier.fillMaxWidth(adet.toFloat() / enYuksekDagilim).height(6.dp)
                                    .background(palet.vurgu, CircleShape)
                            )
                        }
                    }
                }
            }

            if (depo.oturumlar.isNotEmpty()) {
                item {
                    Text("SON OTURUMLAR", fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                        color = palet.ikincilMetin, modifier = Modifier.padding(top = 8.dp))
                }
                items(depo.oturumlar.take(15), key = { it.id }) { oturum ->
                    Row(
                        Modifier.fillMaxWidth().background(palet.satirZemini, RoundedCornerShape(10.dp))
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(oturum.zikirAdi, fontSize = 14.sp, color = palet.metin, maxLines = 1)
                            Text(
                                java.text.SimpleDateFormat("d MMM HH:mm", java.util.Locale("tr"))
                                    .format(java.util.Date(oturum.bitis)),
                                fontSize = 11.sp, color = palet.ucuncuMetin
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("${oturum.adet}", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = palet.metin)
                            if (oturum.elle) {
                                Text("✎ elle", fontSize = 11.sp, color = palet.ikincilMetin)
                            } else if (oturum.hedefeUlasti) {
                                Text("hedef", fontSize = 11.sp, color = palet.vurgu)
                            } else if (oturum.hedef > 0) {
                                Text("/ ${oturum.hedef}", fontSize = 11.sp, color = palet.ucuncuMetin)
                            }
                        }
                        // Sonradan eklenen kayıt geri alınabilir: o günün
                        // toplamından (ve eklenirken işlendiyse sayaçtan) düşer.
                        if (oturum.elle) {
                            IconButton(onClick = { depo.elleKaydiSil(oturum) }) {
                                Icon(Icons.Filled.DeleteOutline, "Sil", tint = palet.ucuncuMetin)
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (ekleAcik) {
        SonradanEkleSayfasi(depo, depo.seciliZikirID, onKapat = { ekleAcik = false })
    }
}
