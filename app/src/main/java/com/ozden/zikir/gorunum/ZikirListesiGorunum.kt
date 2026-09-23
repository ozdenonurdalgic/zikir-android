package com.ozden.zikir.gorunum

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.ozden.zikir.model.*
import com.ozden.zikir.veri.ZikirDepo

// ------------------------------------------------------------------ liste

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZikirListesiGorunum(depo: ZikirDepo, nav: NavHostController) {
    val palet = LocalPalet.current
    var arama by remember { mutableStateOf("") }
    var kategori by remember { mutableStateOf<ZikirKategori?>(null) }
    var yeniAcik by remember { mutableStateOf(false) }
    var kategoriMenusu by remember { mutableStateOf(false) }

    val gosterilecekler = remember(arama, kategori, depo.kullaniciZikirleri, depo.ozelHedefler) {
        val temel = if (arama.isBlank()) depo.tumZikirler else depo.ara(arama)
        kategori?.let { k -> temel.filter { it.kategori == k } } ?: temel
    }
    val favoriler = if (arama.isBlank() && kategori == null) depo.favoriZikirler else emptyList()

    Scaffold(
        containerColor = palet.listeZemini,
        topBar = {
            TopAppBar(
                title = { Text("Zikirler", color = palet.metin) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = palet.listeZemini),
                navigationIcon = {
                    Box {
                        IconButton(onClick = { kategoriMenusu = true }) {
                            Icon(Icons.Filled.FilterList, "Süz",
                                tint = if (kategori == null) palet.ikincilMetin else palet.vurgu)
                        }
                        DropdownMenu(kategoriMenusu, { kategoriMenusu = false }) {
                            DropdownMenuItem(
                                text = { Text("Tümü") },
                                trailingIcon = { if (kategori == null) Icon(Icons.Filled.Check, null, tint = palet.vurgu) },
                                onClick = { kategori = null; kategoriMenusu = false }
                            )
                            ZikirKategori.entries.forEach { k ->
                                DropdownMenuItem(
                                    text = { Text(k.baslik) },
                                    trailingIcon = { if (kategori == k) Icon(Icons.Filled.Check, null, tint = palet.vurgu) },
                                    onClick = { kategori = k; kategoriMenusu = false }
                                )
                            }
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { nav.navigate("ebced") }) {
                        Icon(Icons.Filled.Numbers, "Ebced hesabı", tint = palet.ikincilMetin)
                    }
                    IconButton(onClick = { yeniAcik = true }) {
                        Icon(Icons.Filled.Add, "Yeni zikir", tint = palet.vurgu)
                    }
                }
            )
        }
    ) { icBosluk ->
        Column(Modifier.padding(icBosluk)) {
            OutlinedTextField(
                value = arama,
                onValueChange = { arama = it },
                placeholder = { Text("Zikir, anlam veya ebced ara") },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                trailingIcon = {
                    if (arama.isNotBlank()) {
                        IconButton(onClick = { arama = "" }) { Icon(Icons.Filled.Close, "Temizle") }
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
            )

            LazyColumn(Modifier.fillMaxSize()) {
                if (favoriler.isNotEmpty()) {
                    item { BolumBasligi("Favoriler") }
                    items(favoriler, key = { "fav-${it.id}" }) { z ->
                        ZikirKarti(depo, z) { nav.navigate("detay/${z.id}") }
                    }
                }
                ZikirKategori.entries.forEach { kat ->
                    val alt = gosterilecekler.filter { it.kategori == kat }
                    if (alt.isNotEmpty()) {
                        item { BolumBasligi(kat.baslik) }
                        items(alt, key = { it.id }) { z ->
                            ZikirKarti(depo, z) { nav.navigate("detay/${z.id}") }
                        }
                        if (kat == ZikirKategori.ESMA) {
                            item {
                                Text(
                                    "Hedef sayılar, her ismin harf-i tarifsiz ebced-i kebîr değeridir. " +
                                        "Sayaç ekranından 33 / 100 / serbest hedefe geçebilirsin.",
                                    fontSize = 12.sp, color = palet.ucuncuMetin,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
                if (gosterilecekler.isEmpty()) {
                    item {
                        Text(
                            "Sonuç yok. Okunuş, anlam, Arapça yazım veya ebced değeriyle arayabilirsin.",
                            fontSize = 14.sp, color = palet.ikincilMetin, textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(32.dp)
                        )
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }

    if (yeniAcik) {
        YeniZikirSayfasi(depo, onKapat = { yeniAcik = false })
    }
}

@Composable
private fun BolumBasligi(metin: String) {
    val palet = LocalPalet.current
    Text(
        metin.uppercase(),
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        color = palet.ikincilMetin,
        modifier = Modifier.padding(start = 20.dp, top = 18.dp, bottom = 6.dp)
    )
}

@Composable
private fun ZikirKarti(depo: ZikirDepo, zikir: Zikir, onTikla: () -> Unit) {
    val palet = LocalPalet.current
    Box(
        Modifier
            .padding(horizontal = 12.dp, vertical = 3.dp)
            .background(palet.satirZemini, RoundedCornerShape(12.dp))
            .clickable(onClick = onTikla)
    ) {
        ZikirSatiri(
            zikir = zikir,
            sayac = depo.sayac(zikir.id),
            ebcedGoster = depo.ayarlar.ebcedGoster,
            favoriMi = zikir.id in depo.favoriler
        )
    }
}

// ------------------------------------------------------------------ seçici

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZikirSecici(depo: ZikirDepo, onKapat: () -> Unit, onSecim: (Zikir) -> Unit) {
    val palet = LocalPalet.current
    var arama by remember { mutableStateOf("") }
    val liste = remember(arama, depo.kullaniciZikirleri) {
        if (arama.isBlank()) depo.tumZikirler else depo.ara(arama)
    }

    ModalBottomSheet(onDismissRequest = onKapat, containerColor = palet.zemin) {
        Column(Modifier.fillMaxWidth().heightIn(max = 620.dp)) {
            Text(
                "Zikir seç",
                fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = palet.metin,
                modifier = Modifier.padding(start = 20.dp, bottom = 8.dp)
            )
            OutlinedTextField(
                value = arama, onValueChange = { arama = it },
                placeholder = { Text("Ara") },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            )
            LazyColumn(Modifier.fillMaxWidth()) {
                if (arama.isBlank() && depo.favoriZikirler.isNotEmpty()) {
                    item { BolumBasligi("Favoriler") }
                    items(depo.favoriZikirler, key = { "sf-${it.id}" }) { z ->
                        SeciciSatiri(depo, z, onSecim)
                    }
                }
                ZikirKategori.entries.forEach { kat ->
                    val alt = liste.filter { it.kategori == kat }
                    if (alt.isNotEmpty()) {
                        item { BolumBasligi(kat.baslik) }
                        items(alt, key = { "s-${it.id}" }) { z -> SeciciSatiri(depo, z, onSecim) }
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun SeciciSatiri(depo: ZikirDepo, zikir: Zikir, onSecim: (Zikir) -> Unit) {
    val palet = LocalPalet.current
    Row(
        Modifier.fillMaxWidth().clickable { onSecim(zikir) },
        verticalAlignment = Alignment.CenterVertically
    ) {
        ZikirSatiri(zikir, ebcedGoster = depo.ayarlar.ebcedGoster,
            favoriMi = zikir.id in depo.favoriler, modifier = Modifier.weight(1f))
        if (zikir.id == depo.seciliZikirID) {
            Icon(Icons.Filled.Check, null, tint = palet.vurgu, modifier = Modifier.padding(end = 16.dp))
        }
    }
}

// ------------------------------------------------------------------ detay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZikirDetayGorunum(depo: ZikirDepo, nav: NavHostController, zikirID: String) {
    val palet = LocalPalet.current
    val zikir = depo.zikir(zikirID)
    var duzenleAcik by remember { mutableStateOf(false) }
    var silSorusu by remember { mutableStateOf(false) }

    if (zikir == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Zikir bulunamadı", color = palet.ikincilMetin)
        }
        return
    }

    Scaffold(
        containerColor = palet.listeZemini,
        topBar = {
            TopAppBar(
                title = { Text(zikir.okunus, color = palet.metin, maxLines = 1) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = palet.listeZemini),
                navigationIcon = {
                    IconButton(onClick = { nav.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri", tint = palet.metin)
                    }
                },
                actions = {
                    IconButton(onClick = { depo.favoriDegistir(zikir); depo.haptik.secim() }) {
                        Icon(
                            if (zikir.id in depo.favoriler) Icons.Filled.Star else Icons.Filled.StarBorder,
                            "Favori",
                            tint = if (zikir.id in depo.favoriler) palet.vurgu else palet.ikincilMetin
                        )
                    }
                }
            )
        }
    ) { icBosluk ->
        Column(
            Modifier.padding(icBosluk).fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                Modifier.fillMaxWidth().background(palet.satirZemini, RoundedCornerShape(14.dp)).padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (zikir.arapca.isNotBlank()) {
                    ArapcaMetin(zikir.arapca, boyut = if (zikir.arapca.length > 60) 21 else 30)
                }
                Text(zikir.okunus, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                    color = palet.metin, textAlign = TextAlign.Center)
                if (zikir.anlam.isNotBlank()) {
                    Text(zikir.anlam, fontSize = 14.sp, color = palet.ikincilMetin, textAlign = TextAlign.Center)
                }
            }

            if (zikir.okunusTam.isNotBlank()) {
                DetayBolumu("Okunuş") {
                    Text(zikir.okunusTam, fontSize = 14.sp, color = palet.metin,
                         modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                }
            }

            if (zikir.meal.isNotBlank()) {
                DetayBolumu("Meal") {
                    Text(zikir.meal, fontSize = 14.sp, color = palet.metin,
                         modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                }
            }

            DetayBolumu("Ebced") {
                DetaySatiri("Ebced-i kebîr", "${zikir.ebced}")
                DetaySatiri("Ebced-i sagîr", "${zikir.ebcedSagir}")
                if (Ebced.harfiTarifVar(zikir.arapca)) {
                    DetaySatiri("Harf-i tarif ile", "${Ebced.kebir(zikir.arapca)}")
                }
            }

            DetayBolumu("Zikir") {
                DetaySatiri("Hedef", if (zikir.hedef > 0) "${zikir.hedef}" else "Serbest")
                DetaySatiri("Sayaç", "${depo.sayac(zikir.id)}")
                DetaySatiri("Bugün", "${depo.bugunToplami(zikir.id)}")
                if (zikir.etiket.isNotBlank()) DetaySatiri("Etiket", zikir.etiket)
                if (zikir.kaynak.isNotBlank()) DetaySatiri("Kaynak", zikir.kaynak)
            }

            zikir.esmaSirasi?.let { sira ->
                KuranBolumu(depo, sira)
                GunBolumu(depo, zikir.id)
            }

            Button(
                onClick = {
                    depo.seciliyiDegistir(zikir.id); depo.haptik.secim()
                    nav.navigate("sayac") { popUpTo("sayac") { inclusive = true } }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.PlayArrow, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Tesbihte aç")
            }

            OutlinedButton(onClick = { duzenleAcik = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Edit, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Düzenle")
            }
            if (!zikir.kullaniciZikri && zikir.id in depo.ozelDuzenlemeler) {
                OutlinedButton(
                    onClick = { depo.zikirDuzenlemesiniSil(zikir) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Undo, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Aslına dön")
                }
            }
            if (zikir.kullaniciZikri) {
                OutlinedButton(
                    onClick = { silSorusu = true },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Icon(Icons.Filled.Delete, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Sil")
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (duzenleAcik) {
        YeniZikirSayfasi(depo, duzenlenen = zikir, onKapat = { duzenleAcik = false })
    }

    if (silSorusu) {
        AlertDialog(
            onDismissRequest = { silSorusu = false },
            title = { Text("Zikri sil") },
            text = { Text("\"${zikir.okunus}\" silinecek. Bu işlem geri alınamaz.") },
            confirmButton = {
                TextButton(onClick = {
                    depo.sil(zikir); silSorusu = false; nav.popBackStack()
                }) { Text("Sil") }
            },
            dismissButton = { TextButton(onClick = { silSorusu = false }) { Text("Vazgeç") } }
        )
    }
}

@Composable
private fun DetayBolumu(baslik: String, icerik: @Composable ColumnScope.() -> Unit) {
    val palet = LocalPalet.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(baslik.uppercase(), fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            color = palet.ikincilMetin, modifier = Modifier.padding(start = 4.dp, bottom = 4.dp))
        Column(
            Modifier.fillMaxWidth().background(palet.satirZemini, RoundedCornerShape(12.dp)).padding(4.dp),
            content = icerik
        )
    }
}

@Composable
private fun DetaySatiri(baslik: String, deger: String) {
    val palet = LocalPalet.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(baslik, fontSize = 14.sp, color = palet.metin)
        Text(deger, fontSize = 14.sp, color = palet.ikincilMetin, textAlign = TextAlign.End,
            modifier = Modifier.padding(start = 16.dp))
    }
}

/**
 * İsmin Kur'ân'daki geçişi. Sayı da âyetler de elle yazılmadı —
 * `arac/icerik_uret.py`, iOS'taki `Veri/EsmaBilgi.swift`'i ayrıştırıp üretti;
 * arama yöntemi orada belgeli.
 */
@Composable
private fun KuranBolumu(depo: ZikirDepo, sira: Int) {
    val palet = LocalPalet.current
    val bilgi = depo.icerik.esmaBilgisi(sira)

    DetayBolumu("Kur'ân'da") {
        if (bilgi == null || bilgi.gecisSayisi == 0) {
            Text(
                "Bu isim Kur'ân'da bu kalıpla geçmez. Tirmizî'nin naklettiği doksan dokuzluk " +
                    "listeden gelir; mânası Kur'ân'da çoğu zaman fiil olarak bulunur.",
                fontSize = 13.sp, color = palet.ikincilMetin,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
            )
        } else {
            DetaySatiri("Geçtiği âyet", "${bilgi.gecisSayisi}")
            bilgi.ayetler.forEach { ayet ->
                Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
                    Text(ayet.numara, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palet.vurgu)
                    Spacer(Modifier.height(2.dp))
                    Text(ayet.meal, fontSize = 13.sp, color = palet.metin)
                }
            }
            Text(
                "Sayı, kelimenin geçtiği âyet sayısıdır; hepsi ilâhî isim olarak kullanılmış demek " +
                    "değildir. Meal: Diyanet.",
                fontSize = 11.sp, color = palet.ucuncuMetin,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }
    }
}

/** Bu isim haftanın hangi gününün virdinde? Sabit değil, güncel listeden okunur. */
@Composable
private fun GunBolumu(depo: ZikirDepo, zikirID: String) {
    val gunler = depo.gunVirdleri.filter { zikirID in it.zikirIDleri }
    if (gunler.isEmpty()) return

    DetayBolumu("Gün") {
        gunler.forEach { gun -> DetaySatiri("Vird", gun.gunAdi) }
    }
}
