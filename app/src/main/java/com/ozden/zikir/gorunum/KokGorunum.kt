package com.ozden.zikir.gorunum

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.ozden.zikir.model.LocalPalet
import com.ozden.zikir.veri.ZikirDepo

/** Alt çubuktaki üst düzey sekmeler. */
enum class Sekme(val rota: String, val baslik: String, val simge: ImageVector) {
    SAYAC("sayac", "Tesbih", Icons.Filled.Circle),
    ZIKIRLER("zikirler", "Zikirler", Icons.AutoMirrored.Filled.List),
    GUN("gun", "Vird", Icons.Filled.FormatListNumbered),
    HEDEFLER("hedefler", "Hedeflerim", Icons.Filled.TrackChanges),
    ISTATISTIK("istatistik", "İstatistik", Icons.Filled.BarChart)
}
// Ebced sekmeden çıkarıldı (bkz. ANDROID-YAPILACAKLAR.md madde 3): alt çubuk
// beşi geçmesin diye, iOS'takiyle aynı gerekçeyle. "ebced" rotası NavHost'ta
// hâlâ kayıtlı — Zikirler ekranının araç çubuğundan ulaşılıyor.

@Composable
fun KokGorunum(depo: ZikirDepo) {
    val nav: NavHostController = rememberNavController()
    val palet = LocalPalet.current
    val yigin by nav.currentBackStackEntryAsState()
    val rota = yigin?.destination?.route

    Scaffold(
        containerColor = palet.zemin,
        bottomBar = {
            // Alt çubuk yalnızca üst düzey sekmelerde görünür; detay ve ayarlar
            // ekranlarında yer kaplamasın.
            if (Sekme.entries.any { it.rota == rota }) {
                NavigationBar(containerColor = palet.kart) {
                    Sekme.entries.forEach { sekme ->
                        NavigationBarItem(
                            selected = rota == sekme.rota,
                            onClick = {
                                if (rota != sekme.rota) {
                                    depo.acikOturumlariKapat()
                                    nav.navigate(sekme.rota) {
                                        popUpTo(Sekme.SAYAC.rota) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            icon = { Icon(sekme.simge, contentDescription = sekme.baslik) },
                            label = { Text(sekme.baslik, maxLines = 1) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = palet.vurgu,
                                selectedTextColor = palet.vurgu,
                                unselectedIconColor = palet.ikincilMetin,
                                unselectedTextColor = palet.ikincilMetin,
                                indicatorColor = palet.dolgu
                            )
                        )
                    }
                }
            }
        }
    ) { icBosluk ->
        NavHost(
            navController = nav,
            startDestination = Sekme.SAYAC.rota,
            modifier = Modifier.padding(icBosluk)
        ) {
            composable(Sekme.SAYAC.rota) { SayacGorunum(depo, nav) }
            composable(Sekme.ZIKIRLER.rota) { ZikirListesiGorunum(depo, nav) }
            composable(Sekme.GUN.rota) { VirdlerGorunum(depo, nav) }
            composable("gunun-virdi") { GunGorunum(depo, nav) }
            composable("vird") { VirdGorunum(depo, nav) }
            composable(Sekme.HEDEFLER.rota) { HedeflerGorunum(depo, nav) }
            composable(Sekme.ISTATISTIK.rota) { IstatistikGorunum(depo) }
            composable("ebced") { EbcedGorunum(depo, nav) }
            composable("hatirlaticilar") { HatirlaticilarGorunum(depo, nav) }
            composable("zen-zikir") { ZenGorunum(depo, nav, ZenKaynagi.ZIKIR) }
            composable("zen-vird") { ZenGorunum(depo, nav, ZenKaynagi.VIRD) }
            composable("otomatik-zikir") { OtomatikGorunum(depo, nav, ZenKaynagi.ZIKIR) }
            composable("otomatik-vird") { OtomatikGorunum(depo, nav, ZenKaynagi.VIRD) }
            composable("cark-zikir") { CarkGorunum(depo, nav, ZenKaynagi.ZIKIR) }
            composable("cark-vird") { CarkGorunum(depo, nav, ZenKaynagi.VIRD) }
            composable("ayarlar") { AyarlarGorunum(depo, nav) }
            composable("hakkinda") { HakkindaGorunum(nav) }
            composable("detay/{id}") { girdi ->
                ZikirDetayGorunum(depo, nav, girdi.arguments?.getString("id").orEmpty())
            }
        }
    }
}
