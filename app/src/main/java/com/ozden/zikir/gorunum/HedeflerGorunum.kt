package com.ozden.zikir.gorunum

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.ozden.zikir.model.*
import com.ozden.zikir.veri.ZikirDepo

/**
 * Hedeflerim — **zaman hedefleri**.
 *
 * Buradaki hedef, zikrin kendi `hedef` alanından farklıdır: oradaki bir
 * *oturumun* hedefidir (33 çek, sayaç başa dönsün), buradaki *dönem*
 * hedefidir — "günde 100", "haftada 500".
 *
 * İlerleme için ayrı bir sayaç tutulmaz: zaten kaydedilen günlük toplamlar
 * dönemin takvim sınırları içinde toplanır ([ZikirDepo.donemToplami]).
 * Böylece zikri nereden çekersen çek — sayaç, vird, zen — hedefe işler.
 *
 * Klasör katmanı kaldırıldı; hedefler tek düz liste. Eski klasörlü kayıtlar
 * yüklenirken düzleştiriliyor (bkz. `ZikirDepo.uygula`).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HedeflerGorunum(depo: ZikirDepo, nav: NavHostController) {
    val palet = LocalPalet.current

    var hedefEkleAcik by remember { mutableStateOf(false) }
    var yeniZikirAcik by remember { mutableStateOf(false) }
    var silinecek by remember { mutableStateOf<Hedef?>(null) }
    var duzenlenen by remember { mutableStateOf<Hedef?>(null) }

    Scaffold(
        containerColor = palet.zemin,
        topBar = {
            TopAppBar(
                title = { Text("Hedeflerim", color = palet.metin) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = palet.zemin),
                actions = {
                    IconButton(onClick = { hedefEkleAcik = true }) {
                        Icon(Icons.Filled.Add, "Hedef ekle", tint = palet.metin)
                    }
                }
            )
        }
    ) { icBosluk ->
        if (depo.hedefler.isEmpty()) {
            Column(
                Modifier.fillMaxSize().padding(icBosluk).padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Filled.TrackChanges, null, tint = palet.ucuncuMetin,
                     modifier = Modifier.size(40.dp))
                Spacer(Modifier.height(12.dp))
                Text("Henüz hedef yok.", color = palet.ikincilMetin, fontSize = 15.sp)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Bir zikir için dönem hedefi koy: günde 100, haftada 500 gibi. " +
                    "İlerleme zikri nereden çekersen çek işler.",
                    color = palet.ucuncuMetin, fontSize = 13.sp, textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(16.dp))
                Button(onClick = { hedefEkleAcik = true }) { Text("Hedef ekle") }
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize().padding(icBosluk),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(depo.hedefler, key = { it.id }) { hedef ->
                    HedefSatiri(
                        depo = depo,
                        hedef = hedef,
                        onTikla = {
                            depo.zikir(hedef.zikirID)?.let {
                                depo.seciliyiDegistir(it.id); depo.haptik.secim()
                                nav.navigate("sayac")
                            }
                        },
                        onDuzenle = { duzenlenen = hedef },
                        onSil = { silinecek = hedef }
                    )
                }
            }
        }
    }

    if (hedefEkleAcik) {
        HedefEkleSayfasi(
            depo = depo,
            onKapat = { hedefEkleAcik = false },
            onYeniZikir = { hedefEkleAcik = false; yeniZikirAcik = true }
        ) { zikirID, adet, duzen ->
            depo.hedefEkle(zikirID, adet, duzen)
            hedefEkleAcik = false
        }
    }

    if (yeniZikirAcik) {
        // Yeni zikir eklendikten sonra hedef sayfası yeniden açılıyor ki
        // kullanıcı az önce eklediği zikri hemen seçebilsin.
        YeniZikirSayfasi(depo, onKapat = { yeniZikirAcik = false; hedefEkleAcik = true })
    }

    duzenlenen?.let { hedef ->
        HedefEkleSayfasi(
            depo = depo,
            duzenlenen = hedef,
            onKapat = { duzenlenen = null },
            onYeniZikir = {}
        ) { _, adet, duzen ->
            depo.hedefGuncelle(hedef.id, adet, duzen)
            duzenlenen = null
        }
    }

    silinecek?.let { hedef ->
        val zikir = depo.zikir(hedef.zikirID)
        AlertDialog(
            onDismissRequest = { silinecek = null },
            title = { Text("Hedefi sil") },
            text = {
                Text("\"${zikir?.okunus ?: hedef.zikirID}\" için ${hedef.duzen.kisaBaslik}de " +
                     "${hedef.adet} hedefi silinecek. Zikrin kendisi ve sayaçlar etkilenmez.")
            },
            confirmButton = {
                TextButton(onClick = { depo.hedefSil(hedef.id); silinecek = null }) { Text("Sil") }
            },
            dismissButton = { TextButton(onClick = { silinecek = null }) { Text("Vazgeç") } }
        )
    }
}

@Composable
private fun HedefSatiri(
    depo: ZikirDepo,
    hedef: Hedef,
    onTikla: () -> Unit,
    onDuzenle: () -> Unit,
    onSil: () -> Unit
) {
    val palet = LocalPalet.current
    val zikir = depo.zikir(hedef.zikirID)
    val toplam = depo.donemToplami(hedef.zikirID, hedef.duzen)
    val oran = if (hedef.adet > 0) (toplam.toFloat() / hedef.adet).coerceIn(0f, 1f) else 0f
    val tamam = toplam >= hedef.adet

    Column(
        Modifier.fillMaxWidth()
            .background(palet.satirZemini, RoundedCornerShape(16.dp))
            .clickable { onTikla() }
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    zikir?.okunus ?: hedef.zikirID,
                    color = palet.metin, fontSize = 15.sp, fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
                Text(
                    "${hedef.duzen.baslik} · ${hedef.adet}",
                    color = palet.ikincilMetin, fontSize = 12.sp
                )
            }
            Text(
                "$toplam / ${hedef.adet}",
                color = if (tamam) Color(0xFF4CAF50) else palet.vurgu,
                fontSize = 14.sp, fontWeight = FontWeight.SemiBold
            )
            IconButton(onClick = onDuzenle) {
                Icon(Icons.Filled.Edit, "Düzenle", tint = palet.ucuncuMetin,
                     modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onSil) {
                Icon(Icons.Filled.DeleteOutline, "Sil", tint = palet.ucuncuMetin,
                     modifier = Modifier.size(18.dp))
            }
        }

        Spacer(Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { oran },
            color = if (tamam) Color(0xFF4CAF50) else palet.vurgu,
            trackColor = palet.dolgu,
            modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp))
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HedefEkleSayfasi(
    depo: ZikirDepo,
    duzenlenen: Hedef? = null,
    onKapat: () -> Unit,
    onYeniZikir: () -> Unit,
    onEkle: (String, Int, HedefDuzeni) -> Unit
) {
    val palet = LocalPalet.current
    val duzenleme = duzenlenen != null

    // Düzenlemede zikir değişmez: hedefin kimliği zikre bağlı ve ilerleme o
    // zikrin geçmiş toplamlarından okunuyor. Zikri değiştirmek istiyorsa
    // hedefi silip yenisini kurması daha dürüst bir davranış.
    var seciliZikir by remember { mutableStateOf(duzenlenen?.let { depo.zikir(it.zikirID) }) }
    var zikirSeciciAcik by remember { mutableStateOf(false) }
    var duzen by remember { mutableStateOf(duzenlenen?.duzen ?: HedefDuzeni.GUN) }
    var adetMetni by remember { mutableStateOf("${duzenlenen?.adet ?: 33}") }
    val adet = adetMetni.toIntOrNull() ?: 0

    ModalBottomSheet(onDismissRequest = onKapat, containerColor = palet.zemin) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            Text(
                if (duzenleme) "Hedefi düzenle" else "Yeni hedef",
                fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = palet.metin,
                modifier = Modifier.padding(bottom = 4.dp)
            )
            Text(
                "Dönem hedefi — zikrin kendi hedefinden ayrıdır.",
                fontSize = 12.sp, color = palet.ucuncuMetin,
                modifier = Modifier.padding(bottom = 14.dp)
            )

            Row(
                Modifier.fillMaxWidth()
                    .then(if (duzenleme) Modifier else Modifier.clickable { zikirSeciciAcik = true })
                    .background(palet.satirZemini, RoundedCornerShape(12.dp)).padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    seciliZikir?.okunus ?: duzenlenen?.zikirID ?: "Zikir seç",
                    color = when {
                        duzenleme -> palet.ikincilMetin
                        seciliZikir == null -> palet.ikincilMetin
                        else -> palet.metin
                    }
                )
                if (!duzenleme) Icon(Icons.Filled.ChevronRight, null, tint = palet.ucuncuMetin)
            }

            if (!duzenleme) {
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.fillMaxWidth().clickable { onYeniZikir() }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Filled.Add, null, tint = palet.vurgu, modifier = Modifier.size(16.dp))
                    Text("Listede yoksa yeni zikir ekle", color = palet.vurgu, fontSize = 13.sp)
                }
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                IconButton(onClick = { adetMetni = "${(adet - 1).coerceAtLeast(1)}" }) {
                    Icon(Icons.Filled.Remove, "Azalt", tint = palet.metin)
                }
                TextField(
                    value = adetMetni,
                    // En fazla bir milyar.
                    onValueChange = { yeni ->
                        val rakamlar = yeni.filter(Char::isDigit).take(10)
                        adetMetni = if ((rakamlar.toLongOrNull() ?: 0L) > 1_000_000_000L) "1000000000" else rakamlar
                    },
                    textStyle = androidx.compose.ui.text.TextStyle(
                        fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = palet.metin,
                        textAlign = TextAlign.Center
                    ),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    colors = TextFieldDefaults.colors(
                        unfocusedContainerColor = Color.Transparent,
                        focusedContainerColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        focusedIndicatorColor = palet.vurgu
                    ),
                    modifier = Modifier.widthIn(min = 72.dp)
                )
                IconButton(onClick = { adetMetni = "${(adet + 1).coerceAtMost(1_000_000_000)}" }) {
                    Icon(Icons.Filled.Add, "Artır", tint = palet.metin)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(33, 99, 100, 300, 500, 1000).forEach { on ->
                    FilterChip(selected = adet == on, onClick = { adetMetni = "$on" }, label = { Text("$on") })
                }
            }

            Spacer(Modifier.height(22.dp))
            Button(
                onClick = {
                    val id = seciliZikir?.id ?: duzenlenen?.zikirID
                    if (id != null) onEkle(id, adet, duzen)
                },
                enabled = (seciliZikir != null || duzenleme) && adet > 0,
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (duzenleme) "Kaydet" else "Ekle") }
        }
    }

    if (zikirSeciciAcik) {
        ZikirSecici(depo, onKapat = { zikirSeciciAcik = false }) { z ->
            seciliZikir = z; zikirSeciciAcik = false
        }
    }
}
