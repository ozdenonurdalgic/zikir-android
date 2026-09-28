package com.ozden.zikir.gorunum

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ozden.zikir.model.LocalPalet
import com.ozden.zikir.veri.ZikirDepo
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Uygulama dışında çekilenleri (tespihle, uygulamayı açmayı unutarak)
 * sonradan ekleme sayfası — iOS'taki `SonradanEkleGorunum`un karşılığı.
 * Sayaç ekranının üst çubuğundaki "+" ve istatistik ekranındaki "+" açar;
 * alt sayfa olduğu için kapanınca açıldığı ekrana dönülür.
 *
 * "Sayaca da ekle" bugün için açık başlar (sayaç kaldığı yerden devam
 * etsin), geçmiş bir gün seçilince kapanır (dünkü 500 bugünkü sayacı ve
 * devri karıştırmasın). Bkz. [ZikirDepo.sonradanEkle].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SonradanEkleSayfasi(depo: ZikirDepo, baslangicZikirID: String, onKapat: () -> Unit) {
    val palet = LocalPalet.current
    var zikirID by remember { mutableStateOf(baslangicZikirID) }
    var adetMetni by remember { mutableStateOf("") }
    var tarih by remember { mutableStateOf(LocalDate.now()) }
    var sayacaEkle by remember { mutableStateOf(true) }
    var seciciAcik by remember { mutableStateOf(false) }
    var takvimAcik by remember { mutableStateOf(false) }

    val zikir = depo.zikir(zikirID)
    val adet = adetMetni.toIntOrNull() ?: 0
    val bugun = LocalDate.now()

    fun tarihSec(yeni: LocalDate) {
        tarih = yeni
        sayacaEkle = yeni == LocalDate.now()
    }

    val hazirAdetler = buildList {
        val h = zikir?.hedef ?: 0
        if (h > 0) {
            add("1 devir · $h" to h)
            add("3 devir · ${h * 3}" to h * 3)
        }
        addAll(listOf("33" to 33, "99" to 99, "100" to 100, "1000" to 1000))
    }

    ModalBottomSheet(onDismissRequest = onKapat, containerColor = palet.zemin) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onKapat) { Text("Vazgeç", color = palet.ikincilMetin) }
                Spacer(Modifier.weight(1f))
                Text("Sonradan ekle", fontSize = 17.sp, color = palet.metin)
                Spacer(Modifier.weight(1f))
                TextButton(
                    enabled = adet > 0 && zikir != null,
                    onClick = {
                        zikir?.let { depo.sonradanEkle(it, adet, tarih, sayacaEkle) }
                        depo.haptik.hedefTamamlandi()
                        onKapat()
                    }
                ) { Text("Ekle", color = if (adet > 0) palet.vurgu else palet.ucuncuMetin) }
            }

            // Zikir
            Text("ZİKİR", fontSize = 12.sp, color = palet.ikincilMetin)
            Surface(
                onClick = { seciciAcik = true },
                color = palet.satirZemini,
                shape = MaterialTheme.shapes.medium
            ) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(zikir?.baslik ?: "Seç", color = palet.metin, maxLines = 1, modifier = Modifier.weight(1f))
                    Icon(Icons.Filled.ChevronRight, null, tint = palet.ucuncuMetin)
                }
            }

            // Adet
            Text("ADET", fontSize = 12.sp, color = palet.ikincilMetin)
            OutlinedTextField(
                value = adetMetni,
                onValueChange = { adetMetni = it.filter(Char::isDigit).take(7) },
                placeholder = { Text("Kaç tane çektin?") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                hazirAdetler.forEach { (etiket, deger) ->
                    AssistChip(
                        onClick = { adetMetni = "$deger"; depo.haptik.secim() },
                        label = { Text(etiket, fontSize = 13.sp) }
                    )
                }
            }

            // Gün
            Text("GÜN", fontSize = 12.sp, color = palet.ikincilMetin)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(selected = tarih == bugun, onClick = { tarihSec(bugun) }, label = { Text("Bugün") })
                FilterChip(
                    selected = tarih == bugun.minusDays(1),
                    onClick = { tarihSec(bugun.minusDays(1)) },
                    label = { Text("Dün") }
                )
                AssistChip(
                    onClick = { takvimAcik = true },
                    label = { Text(tarih.format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale("tr")))) },
                    leadingIcon = { Icon(Icons.Filled.DateRange, null, Modifier.size(16.dp)) }
                )
            }

            // Sayaca da ekle
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Sayaca da ekle", color = palet.metin, modifier = Modifier.weight(1f))
                Switch(checked = sayacaEkle, onCheckedChange = { sayacaEkle = it })
            }
            Text(
                if (sayacaEkle) "Sayaç bu kadar ilerler, kaldığın yerden devam edersin; devir de ilerler."
                else "Yalnızca istatistiğe ve hedeflere yazılır; sayaç ve devir olduğu gibi kalır.",
                fontSize = 12.sp, color = palet.ucuncuMetin
            )
        }
    }

    if (seciciAcik) {
        ZikirSecici(depo, onKapat = { seciciAcik = false }) { secilen ->
            zikirID = secilen.id
            seciciAcik = false
        }
    }

    if (takvimAcik) {
        // Material takvimi UTC gece yarısıyla çalışıyor; ileri tarih seçilemez.
        val bugunUtc = bugun.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val durum = rememberDatePickerState(
            initialSelectedDateMillis = tarih.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= bugunUtc
                override fun isSelectableYear(year: Int) = year <= bugun.year
            }
        )
        DatePickerDialog(
            onDismissRequest = { takvimAcik = false },
            confirmButton = {
                TextButton(onClick = {
                    durum.selectedDateMillis?.let {
                        tarihSec(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    takvimAcik = false
                }) { Text("Tamam") }
            },
            dismissButton = { TextButton(onClick = { takvimAcik = false }) { Text("Vazgeç") } }
        ) {
            DatePicker(state = durum)
        }
    }
}
