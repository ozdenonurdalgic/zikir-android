package com.ozden.zikir.gorunum

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.text.KeyboardOptions
import com.ozden.zikir.model.Ebced
import com.ozden.zikir.model.LocalPalet
import com.ozden.zikir.model.Zikir
import com.ozden.zikir.veri.ZikirDepo

/**
 * Zikir ekleme / düzenleme formu. Tam ekran bir iletişim kutusu olarak açılır.
 *
 * [hazirArapca] ve [hazirHedef], ebced ekranındaki "bu sayıyı hedef alan zikir oluştur"
 * düğmesinden gelen ön dolgudur.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YeniZikirSayfasi(
    depo: ZikirDepo,
    duzenlenen: Zikir? = null,
    hazirArapca: String = "",
    hazirHedef: Int = 0,
    onKapat: () -> Unit
) {
    val palet = LocalPalet.current

    var arapca by remember { mutableStateOf(duzenlenen?.arapca ?: hazirArapca) }
    var okunus by remember { mutableStateOf(duzenlenen?.okunus ?: "") }
    var anlam by remember { mutableStateOf(duzenlenen?.anlam ?: "") }
    var kaynak by remember { mutableStateOf(duzenlenen?.kaynak ?: "") }
    var etiket by remember { mutableStateOf(duzenlenen?.etiket ?: "") }
    var icsellestirme by remember { mutableStateOf(duzenlenen?.icsellestirme ?: "") }
    var okunusTam by remember { mutableStateOf(duzenlenen?.okunusTam ?: "") }
    var meal by remember { mutableStateOf(duzenlenen?.meal ?: "") }
    var hedefMetni by remember {
        mutableStateOf(
            when {
                duzenlenen != null -> duzenlenen.hedef.toString()
                hazirHedef > 0 -> hazirHedef.toString()
                else -> "33"
            }
        )
    }
    var ebcedeBagla by remember { mutableStateOf(false) }

    val ebcedDegeri = Ebced.kokKebir(arapca)
    val hedef = if (ebcedeBagla) ebcedDegeri else (hedefMetni.toIntOrNull() ?: 0)
    val kaydedilebilir = okunus.isNotBlank()

    Dialog(
        onDismissRequest = onKapat,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Scaffold(
            containerColor = palet.listeZemini,
            topBar = {
                TopAppBar(
                    title = {
                        Text(if (duzenlenen == null) "Yeni Zikir" else "Zikri Düzenle", color = palet.metin)
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = palet.listeZemini),
                    navigationIcon = { TextButton(onClick = onKapat) { Text("Vazgeç") } },
                    actions = {
                        TextButton(
                            enabled = kaydedilebilir,
                            onClick = {
                                if (duzenlenen != null) {
                                    depo.guncelle(
                                        duzenlenen.copy(
                                            arapca = arapca.trim(), okunus = okunus.trim(),
                                            anlam = anlam.trim(), kaynak = kaynak.trim(), hedef = hedef,
                                            etiket = etiket.trim(), icsellestirme = icsellestirme.trim(),
                                            okunusTam = okunusTam.trim(), meal = meal.trim()
                                        )
                                    )
                                } else {
                                    val yeni = Zikir.yeni(
                                        arapca = arapca.trim(), okunus = okunus.trim(),
                                        anlam = anlam.trim(), hedef = hedef, kaynak = kaynak.trim()
                                    )
                                    depo.ekle(yeni)
                                    depo.seciliyiDegistir(yeni.id); depo.haptik.secim()
                                }
                                onKapat()
                            }
                        ) { Text("Kaydet") }
                    }
                )
            }
        ) { icBosluk ->
            Column(
                Modifier.padding(icBosluk).fillMaxSize().verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (duzenlenen != null && !duzenlenen.kullaniciZikri) {
                    Text(
                        "Bu yerleşik bir zikir. Değişikliklerin yalnızca bu cihazda geçerli olur; " +
                            "istersen sonradan aslına döndürebilirsin.",
                        fontSize = 12.sp, color = palet.ikincilMetin
                    )
                }

                OutlinedTextField(
                    value = okunus, onValueChange = { okunus = it },
                    label = { Text("Okunuş (ör. Yâ Latîf)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = arapca, onValueChange = { arapca = it },
                    label = { Text("Arapça yazım") },
                    textStyle = androidx.compose.ui.text.TextStyle(
                        fontFamily = ArapcaFont, fontSize = 22.sp
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = anlam, onValueChange = { anlam = it },
                    label = { Text("Anlamı") },
                    minLines = 1, maxLines = 3, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = kaynak, onValueChange = { kaynak = it },
                    label = { Text("Kaynak (isteğe bağlı)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = etiket, onValueChange = { etiket = it },
                    label = { Text("Etiket (isteğe bağlı)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = icsellestirme, onValueChange = { icsellestirme = it },
                    label = { Text("İçselleştirme önerisi (isteğe bağlı)") },
                    minLines = 1, maxLines = 4, modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "Zen ekranında ampul düğmesiyle açılan öneri. Boşsa düğme çıkmaz.",
                    fontSize = 12.sp, color = palet.ikincilMetin
                )
                OutlinedTextField(
                    value = okunusTam, onValueChange = { okunusTam = it },
                    label = { Text("Tam okunuş (isteğe bağlı)") },
                    minLines = 1, maxLines = 4, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = meal, onValueChange = { meal = it },
                    label = { Text("Tam meal (isteğe bağlı)") },
                    minLines = 1, maxLines = 4, modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "Doluysa ekranlarda kısa okunuş/anlam yerine bu gösterilir (uzun âyet/sûre metinleri gibi).",
                    fontSize = 12.sp, color = palet.ikincilMetin
                )

                HorizontalDivider()

                Row(
                    Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Devir = ebced değeri", color = palet.metin)
                        Text(
                            if (Ebced.gecerliMi(arapca)) "Ebced-i kebîr: $ebcedDegeri"
                            else "Arapça yazımı gir ki ebced hesaplanabilsin.",
                            fontSize = 12.sp, color = palet.ikincilMetin
                        )
                    }
                    Switch(
                        checked = ebcedeBagla,
                        onCheckedChange = { ebcedeBagla = it },
                        enabled = Ebced.gecerliMi(arapca)
                    )
                }

                if (!ebcedeBagla) {
                    OutlinedTextField(
                        value = hedefMetni,
                        onValueChange = { yeni -> hedefMetni = yeni.filter { it.isDigit() }.take(6) },
                        label = { Text("Devir") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(33, 99, 100, 313, 500, 1000).forEach { sayi ->
                            OutlinedButton(
                                onClick = { hedefMetni = "$sayi" },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) { Text("$sayi", fontSize = 12.sp) }
                        }
                    }
                }

                Text(
                    if (hedef > 0) "Bir devir $hedef zikir; her devir sonunda halka baştan dolar. 0 girersen devirsiz (serbest) sayar."
                    else "Devirsiz — sayaç sınırsız artar.",
                    fontSize = 12.sp, color = palet.ikincilMetin
                )
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
