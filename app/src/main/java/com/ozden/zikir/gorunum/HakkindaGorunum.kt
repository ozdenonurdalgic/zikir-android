package com.ozden.zikir.gorunum

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Email
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.ozden.zikir.model.LocalPalet
import com.ozden.zikir.model.Palet

private const val HAKKINDA_EPOSTA = "ucbesyedi@icloud.com"

/**
 * Kaynak kodun adresi. Depo yayına alınınca burası doldurulacak; boş kaldığı
 * sürece sayfada "yakında" yazar.
 */
private const val HAKKINDA_KAYNAK_KODU_ADRESI = ""

/**
 * Uygulamanın niyetini, sınırlarını ve iletişim yolunu anlatan sayfa —
 * `Gorunum/HakkindaGorunum.swift`'in Android karşılığı.
 *
 * Geliştiricinin adı bilerek yazılmaz.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HakkindaGorunum(nav: NavHostController) {
    val palet = LocalPalet.current
    val baglam = LocalContext.current

    Scaffold(
        containerColor = palet.zemin,
        topBar = {
            TopAppBar(
                title = { Text("Hakkında", color = palet.metin) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = palet.zemin),
                navigationIcon = {
                    IconButton(onClick = { nav.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri", tint = palet.metin)
                    }
                }
            )
        }
    ) { icBosluk ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(icBosluk)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .padding(top = 8.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                Text("Selâmün aleyküm", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = palet.metin)
                Text("Tesbih · Sayısal Maneviyat", fontSize = 14.sp, color = palet.vurgu)
            }

            HakkindaBolumu(
                "Ücretsiz",
                "Bu uygulama tamamen ücretsizdir ve Allah nasip ettiği sürece bakımı yapılacaktır.",
                palet
            )

            HakkindaBolumu(
                "Bağış yok",
                "Hiçbir şekilde bağış kabul edilmiyor. Bağış yapmak isteyen, çevresinde ihtiyaç sahibi " +
                    "birine infak etsin. Tek istediğimiz hayır duasıdır.",
                palet
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Açık kaynak", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = palet.metin)
                Text(
                    "Uygulamanın tamamı açık kaynak olacaktır. Gelir elde etmek amacıyla kullanılmadığı " +
                        "sürece kodun tamamı serbestçe kullanılabilir.",
                    fontSize = 13.sp, color = palet.ikincilMetin
                )
                if (HAKKINDA_KAYNAK_KODU_ADRESI.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.clickable {
                            runCatching {
                                baglam.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(HAKKINDA_KAYNAK_KODU_ADRESI)))
                            }
                        }
                    ) {
                        Icon(Icons.Filled.Code, null, tint = palet.vurgu, modifier = Modifier.size(16.dp))
                        Text("Kaynak kodu", fontSize = 13.sp, color = palet.vurgu)
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Code, null, tint = palet.ucuncuMetin, modifier = Modifier.size(16.dp))
                        Text("Kaynak kodu yakında yayımlanacak", fontSize = 13.sp, color = palet.ucuncuMetin)
                    }
                }
            }

            HakkindaBolumu(
                "Teşekkür",
                "Claude'a ve ekibine teşekkür ederim; bu uygulama onların yardımı olmadan ortaya çıkmazdı.",
                palet
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("İletişim", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = palet.metin)
                Text(
                    "Görüş, hata bildirimi ve dil önerileri için yazabilirsiniz. Kazanç amacı gütmeyen her " +
                        "yaratıcı, eğitici ve öğretici uygulama ya da web uygulaması fikrine açığım; elimden " +
                        "geldiğince zaman ayırmaktan çekinmem.",
                    fontSize = 13.sp, color = palet.ikincilMetin
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.clickable {
                        runCatching {
                            baglam.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$HAKKINDA_EPOSTA")))
                        }
                    }
                ) {
                    Icon(Icons.Filled.Email, null, tint = palet.vurgu, modifier = Modifier.size(16.dp))
                    Text(HAKKINDA_EPOSTA, fontSize = 13.sp, color = palet.vurgu)
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            ) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = palet.dolgu)
                ArapcaMetin("أَلَا بِذِكْرِ ٱللَّهِ تَطْمَئِنُّ ٱلْقُلُوبُ", boyut = 26)
                Text(
                    "Bilesiniz ki kalpler ancak Allah'ı anmakla huzur bulur.",
                    fontSize = 13.sp, color = palet.ikincilMetin, textAlign = TextAlign.Center
                )
                Text("Ra'd 13/28", fontSize = 11.sp, color = palet.ucuncuMetin)
            }
        }
    }
}

@Composable
private fun HakkindaBolumu(baslik: String, metin: String, palet: Palet) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(baslik, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = palet.metin)
        Text(metin, fontSize = 13.sp, color = palet.ikincilMetin)
    }
}
