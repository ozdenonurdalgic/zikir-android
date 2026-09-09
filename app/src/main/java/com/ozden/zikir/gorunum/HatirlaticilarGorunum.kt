package com.ozden.zikir.gorunum

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.navigation.NavHostController
import com.ozden.zikir.bildirim.Hatirlatmalar
import com.ozden.zikir.model.Hatirlatici
import com.ozden.zikir.model.HatirlatmaTuru
import com.ozden.zikir.model.LocalPalet
import com.ozden.zikir.veri.ZikirDepo

/** Hatırlatmaların listesi ve düzenlenmesi. Ayarlar → Hatırlatmalar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HatirlaticilarGorunum(depo: ZikirDepo, nav: NavHostController) {
    val palet = LocalPalet.current
    val baglam = LocalContext.current

    var duzenlenen by remember { mutableStateOf<Hatirlatici?>(null) }
    var yeniAcik by remember { mutableStateOf(false) }
    var izinVar by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < 33 ||
                ContextCompat.checkSelfPermission(baglam, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    fun kur() {
        Hatirlatmalar.kanalOlustur(baglam)
        Hatirlatmalar.tumunuKur(baglam, depo.hatirlaticilar)
    }

    val izinIsteyici = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { verildi ->
        izinVar = verildi
        kur()
    }

    LaunchedEffect(Unit) { kur() }

    Scaffold(
        containerColor = palet.listeZemini,
        topBar = {
            TopAppBar(
                title = { Text("Hatırlatmalar", color = palet.metin) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = palet.listeZemini),
                navigationIcon = {
                    IconButton(onClick = { nav.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri", tint = palet.metin)
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { yeniAcik = true }, containerColor = palet.vurgu) {
                Icon(Icons.Filled.Add, "Hatırlatma ekle", tint = Color.White)
            }
        }
    ) { icBosluk ->
        Column(
            Modifier.padding(icBosluk).fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Spacer(Modifier.height(4.dp))

            if (!izinVar) {
                IzinKarti { izinIsteyici.launch(Manifest.permission.POST_NOTIFICATIONS) }
            }

            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(palet.satirZemini)
                    .padding(vertical = 4.dp)
            ) {
                if (depo.hatirlaticilar.isEmpty()) {
                    Text(
                        "Henüz hatırlatma yok.", fontSize = 13.sp, color = palet.ikincilMetin,
                        modifier = Modifier.padding(14.dp)
                    )
                } else {
                    depo.hatirlaticilar.forEachIndexed { i, h ->
                        HatirlaticiSatiri(
                            depo = depo,
                            hatirlatici = h,
                            onDuzenle = { duzenlenen = h },
                            onDegistir = { yeni -> depo.hatirlaticiGuncelle(yeni); kur() },
                            onSil = { depo.hatirlaticiSil(h); kur() }
                        )
                        if (i != depo.hatirlaticilar.lastIndex) HorizontalDivider(color = palet.dolgu)
                    }
                }
            }

            Text(
                "Bildirim metni, hatırlatma kurulurken yazılır; çaldığı anda yeniden hesaplanmaz. " +
                    "Bu yüzden \"hedefine 40 kaldı\" gibi o âna ait bir sayı yazılamıyor — yazılsaydı " +
                    "çaldığında çoktan yanlış olurdu.",
                fontSize = 11.sp, color = palet.ucuncuMetin, modifier = Modifier.padding(horizontal = 4.dp)
            )

            Spacer(Modifier.height(72.dp))
        }
    }

    if (yeniAcik) {
        HatirlaticiDuzenle(depo = depo, mevcut = Hatirlatici(), onKapat = { yeniAcik = false }) { yeni ->
            depo.hatirlaticiEkle(yeni); kur(); yeniAcik = false
        }
    }
    duzenlenen?.let { mevcut ->
        HatirlaticiDuzenle(depo = depo, mevcut = mevcut, onKapat = { duzenlenen = null }) { guncel ->
            depo.hatirlaticiGuncelle(guncel); kur(); duzenlenen = null
        }
    }
}

// ------------------------------------------------------------------ parçalar

@Composable
private fun IzinKarti(onIzinIste: () -> Unit) {
    val palet = LocalPalet.current
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(palet.satirZemini)
            .clickable(onClick = onIzinIste).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Filled.NotificationsActive, null, tint = palet.vurgu)
            Text("Bildirimlere izin ver", color = palet.metin, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        }
        Text(
            "Hatırlatmaların çalması için bildirim izni gerekiyor — uygulamanın istediği tek " +
                "çalışma zamanı izni bu.",
            fontSize = 12.sp, color = palet.ikincilMetin
        )
    }
}

/** Satırın kendisi düzenlemeyi açar; anahtar ve silme dokunuşu ayrı, satırın dışında. */
@Composable
private fun HatirlaticiSatiri(
    depo: ZikirDepo,
    hatirlatici: Hatirlatici,
    onDuzenle: () -> Unit,
    onDegistir: (Hatirlatici) -> Unit,
    onSil: () -> Unit
) {
    val palet = LocalPalet.current
    val baslik = if (hatirlatici.tur == HatirlatmaTuru.ZIKIR) {
        hatirlatici.zikirID?.let { depo.zikir(it)?.okunus } ?: hatirlatici.tur.baslik
    } else {
        hatirlatici.tur.baslik
    }

    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            Modifier.weight(1f).clickable(onClick = onDuzenle),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                turSimgesi(hatirlatici.tur), null,
                tint = if (hatirlatici.acik) palet.vurgu else palet.ucuncuMetin,
                modifier = Modifier.size(22.dp)
            )
            Column {
                Text(
                    hatirlatici.saatMetni, fontSize = 18.sp, fontWeight = FontWeight.Medium,
                    color = if (hatirlatici.acik) palet.metin else palet.ucuncuMetin
                )
                Text(
                    "${hatirlatici.gunMetni} · $baslik", fontSize = 12.sp, color = palet.ikincilMetin, maxLines = 1
                )
            }
        }
        Switch(checked = hatirlatici.acik, onCheckedChange = { onDegistir(hatirlatici.copy(acik = it)) })
        IconButton(onClick = onSil) {
            Icon(Icons.Filled.DeleteOutline, "Sil", tint = palet.ucuncuMetin)
        }
    }
}

private fun turSimgesi(tur: HatirlatmaTuru): ImageVector = when (tur) {
    HatirlatmaTuru.VIRD -> Icons.Filled.FormatListNumbered
    HatirlatmaTuru.HEDEF -> Icons.Filled.TrackChanges
    HatirlatmaTuru.ZIKIR -> Icons.Filled.Circle
    HatirlatmaTuru.SERBEST -> Icons.Filled.Notifications
}

private fun gunKisaAdi(gun: Int): String = when (gun) {
    1 -> "Pz"; 2 -> "Pt"; 3 -> "Sa"; 4 -> "Ça"; 5 -> "Pe"; 6 -> "Cu"; 7 -> "Ct"; else -> ""
}

// ------------------------------------------------------------------ düzenleme sayfası

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HatirlaticiDuzenle(
    depo: ZikirDepo,
    mevcut: Hatirlatici,
    onKapat: () -> Unit,
    onKaydet: (Hatirlatici) -> Unit
) {
    val palet = LocalPalet.current
    var taslak by remember { mutableStateOf(mevcut) }
    var saatSeciciAcik by remember { mutableStateOf(false) }
    var zikirSeciciAcik by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onKapat, containerColor = palet.zemin) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Text("Hatırlatma", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = palet.metin)

            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(palet.satirZemini)
                    .clickable { saatSeciciAcik = true }.padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Saat", color = palet.metin, fontSize = 15.sp)
                Text(taslak.saatMetni, color = palet.vurgu, fontSize = 17.sp, fontWeight = FontWeight.Medium)
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Günler", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = palet.ikincilMetin)
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(palet.satirZemini)
                        .clickable {
                            taslak = taslak.copy(gunler = if (taslak.herGun) setOf(2, 3, 4, 5, 6) else emptySet())
                        }.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Her gün", color = palet.metin, fontSize = 15.sp)
                    if (taslak.herGun) Icon(Icons.Filled.Check, null, tint = palet.vurgu)
                }
                if (!taslak.herGun) {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        (1..7).forEach { gun ->
                            val secili = gun in taslak.gunler
                            FilterChip(
                                selected = secili,
                                onClick = {
                                    val yeni = if (secili) taslak.gunler - gun else taslak.gunler + gun
                                    taslak = taslak.copy(gunler = if (yeni.isEmpty()) setOf(gun) else yeni)
                                },
                                label = { Text(gunKisaAdi(gun)) }
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Ne için", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = palet.ikincilMetin)
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HatirlatmaTuru.entries.forEach { tur ->
                        FilterChip(
                            selected = taslak.tur == tur,
                            onClick = { taslak = taslak.copy(tur = tur) },
                            leadingIcon = { Icon(turSimgesi(tur), null, modifier = Modifier.size(18.dp)) },
                            label = { Text(tur.baslik) }
                        )
                    }
                }
                if (taslak.tur == HatirlatmaTuru.ZIKIR) {
                    val secilenZikir = depo.zikir(taslak.zikirID ?: depo.seciliZikirID)
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(palet.satirZemini)
                            .clickable { zikirSeciciAcik = true }.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Zikir", color = palet.metin, fontSize = 15.sp)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(secilenZikir?.okunus ?: "Seç", color = palet.ikincilMetin, fontSize = 14.sp)
                            Icon(Icons.Filled.ChevronRight, null, tint = palet.ucuncuMetin)
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Metin", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = palet.ikincilMetin)
                OutlinedTextField(
                    value = taslak.metin,
                    onValueChange = { taslak = taslak.copy(metin = it) },
                    placeholder = { Text(taslak.tur.varsayilanMetin) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 1, maxLines = 3
                )
                Text(
                    "Boş bırakırsan türün kendi metni kullanılır.", fontSize = 11.sp, color = palet.ucuncuMetin
                )
            }

            Button(
                onClick = {
                    var nihai = taslak
                    if (nihai.tur == HatirlatmaTuru.ZIKIR && nihai.zikirID == null) {
                        nihai = nihai.copy(zikirID = depo.seciliZikirID)
                    }
                    depo.haptik.secim()
                    onKaydet(nihai)
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = palet.vurgu)
            ) { Text("Kaydet") }
        }
    }

    if (saatSeciciAcik) {
        SaatSeciciDialog(
            baslangicSaat = taslak.saat, baslangicDakika = taslak.dakika,
            onKapat = { saatSeciciAcik = false }
        ) { saat, dakika ->
            taslak = taslak.copy(saat = saat, dakika = dakika)
            saatSeciciAcik = false
        }
    }

    if (zikirSeciciAcik) {
        ZikirSecici(depo, onKapat = { zikirSeciciAcik = false }) { z ->
            taslak = taslak.copy(zikirID = z.id)
            zikirSeciciAcik = false
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SaatSeciciDialog(
    baslangicSaat: Int,
    baslangicDakika: Int,
    onKapat: () -> Unit,
    onSec: (Int, Int) -> Unit
) {
    val durum = rememberTimePickerState(initialHour = baslangicSaat, initialMinute = baslangicDakika, is24Hour = true)
    AlertDialog(
        onDismissRequest = onKapat,
        confirmButton = { TextButton(onClick = { onSec(durum.hour, durum.minute) }) { Text("Tamam") } },
        dismissButton = { TextButton(onClick = onKapat) { Text("Vazgeç") } },
        text = { TimePicker(state = durum) }
    )
}
