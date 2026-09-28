package com.ozden.zikir.gorunum

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.ozden.zikir.bildirim.MetronomHizmeti
import com.ozden.zikir.model.ArkaSes
import com.ozden.zikir.model.LocalPalet
import com.ozden.zikir.ses.FonSesi
import com.ozden.zikir.veri.ZikirDepo

// Bütün modların ortak fon sesi (iOS: Gorunum/FonSesi.swift).

/**
 * Bu ekran görünürken fon sesi çalsın. Ekran kaybolunca istek bırakılır, ses
 * son istek kalkınca susar (bkz. [FonSesi]). Uygulama arka plana geçince ses
 * duraklar — metronom arka planda sürüyorsa hariç.
 */
@Composable
fun FonSesiIstegi(depo: ZikirDepo) {
    val baglam = LocalContext.current
    DisposableEffect(Unit) {
        FonSesi.iste(baglam, depo.ayarlar.fonSesi, depo.ayarlar.fonSeviyesi)
        onDispose { FonSesi.birak() }
    }
    val yasamDongusu = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(yasamDongusu) {
        val gozlemci = LifecycleEventObserver { _, olay ->
            when (olay) {
                Lifecycle.Event.ON_STOP -> if (!MetronomHizmeti.calisiyor) FonSesi.duraklat()
                Lifecycle.Event.ON_START -> FonSesi.surdur()
                else -> {}
            }
        }
        yasamDongusu.addObserver(gozlemci)
        onDispose { yasamDongusu.removeObserver(gozlemci) }
    }
}

/** Fon sesi düğmesi: hoparlör simgesi, dokununca seçim sayfası açılır. */
@Composable
fun FonSesiDugmesi(depo: ZikirDepo, modifier: Modifier = Modifier, soluk: Boolean = false) {
    val palet = LocalPalet.current
    var acik by remember { mutableStateOf(false) }
    val kapali = depo.ayarlar.fonSesi == ArkaSes.KAPALI
    IconButton(onClick = { acik = true; depo.haptik.secim() }, modifier = modifier) {
        Icon(
            if (kapali) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
            "Fon sesi",
            tint = if (soluk) palet.ucuncuMetin else palet.ikincilMetin
        )
    }
    if (acik) FonSesiSayfasi(depo, onKapat = { acik = false })
}

/** Fon sesi seçimi ve seviyesi; her modun köşesinden açılır. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FonSesiSayfasi(depo: ZikirDepo, onKapat: () -> Unit) {
    val palet = LocalPalet.current
    val baglam = LocalContext.current
    val ayarlar = depo.ayarlar
    ModalBottomSheet(onDismissRequest = onKapat, containerColor = palet.zemin, scrimColor = Color.Black.copy(alpha = 0.2f)) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Fon sesi", fontSize = 17.sp, color = palet.metin)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onKapat) { Text("Kapat", color = palet.vurgu) }
            }
            ArkaSes.entries.forEach { ses ->
                Row(
                    Modifier.fillMaxWidth()
                        .clickable {
                            depo.ayarlariGuncelle { it.copy(fonSesi = ses) }
                            FonSesi.degistir(baglam, ses, ayarlar.fonSeviyesi)
                            depo.haptik.secim()
                        }
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(ses.baslik, color = palet.metin, modifier = Modifier.weight(1f))
                    if (ayarlar.fonSesi == ses) Icon(Icons.Filled.Check, null, tint = palet.vurgu)
                }
            }
            if (ayarlar.fonSesi != ArkaSes.KAPALI) {
                Text("Seviye", fontSize = 14.sp, color = palet.ikincilMetin, modifier = Modifier.padding(top = 8.dp))
                Slider(
                    value = ayarlar.fonSeviyesi,
                    onValueChange = { v ->
                        depo.ayarlariGuncelle { it.copy(fonSeviyesi = v) }
                        FonSesi.seviye(v)
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = palet.vurgu, activeTrackColor = palet.vurgu,
                        inactiveTrackColor = palet.dolgu
                    )
                )
            }
            Text(
                "Bütün modlarda fonda çalar. Kayıt dikişsiz döngü olacak şekilde üretildi.",
                fontSize = 12.sp, color = palet.ucuncuMetin
            )
        }
    }
}
