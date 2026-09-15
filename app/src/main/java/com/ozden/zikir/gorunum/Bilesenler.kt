package com.ozden.zikir.gorunum

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ozden.zikir.R
import com.ozden.zikir.model.Ebced
import com.ozden.zikir.model.LocalPalet
import com.ozden.zikir.model.Zikir

/**
 * Amiri Quran — Uthmânî mushaf imlâsı için tasarlanmış OFL lisanslı font.
 * Gömülü olması, durak ve tecvid işaretlerinin her Android cihazda aynı çıkmasını sağlar;
 * sistem fontları bu işaretlerde cihazdan cihaza değişiyor.
 */
val ArapcaFont = FontFamily(Font(R.font.amiri_quran))

@Composable
fun ArapcaMetin(
    metin: String,
    modifier: Modifier = Modifier,
    boyut: Int = 30,
    hizala: TextAlign = TextAlign.Center,
    satirSiniri: Int = Int.MAX_VALUE
) {
    val palet = LocalPalet.current
    Text(
        text = metin,
        modifier = modifier,
        fontFamily = ArapcaFont,
        fontSize = boyut.sp,
        lineHeight = (boyut * 1.85).sp,
        color = palet.metin,
        textAlign = hizala,
        maxLines = satirSiniri,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
fun EbcedRozeti(deger: Int, baslik: String = "ebced") {
    val palet = LocalPalet.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .background(palet.dolgu, CircleShape)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(baslik, fontSize = 10.sp, color = palet.ikincilMetin)
        Text("$deger", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = palet.metin)
    }
}

@Composable
fun KaynakEtiketi(kaynak: String) {
    if (kaynak.isBlank()) return
    val palet = LocalPalet.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(Icons.Filled.MenuBook, null, tint = palet.ikincilMetin, modifier = Modifier.size(12.dp))
        Text(kaynak, fontSize = 11.sp, color = palet.ikincilMetin)
    }
}

@Composable
fun ZikirSatiri(
    zikir: Zikir,
    sayac: Int? = null,
    ebcedGoster: Boolean = true,
    favoriMi: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palet = LocalPalet.current
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    zikir.baslik,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = palet.metin,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (favoriMi) {
                    Icon(Icons.Filled.Star, null, tint = palet.vurgu, modifier = Modifier.size(13.dp))
                }
            }
            if (zikir.arapca.isNotBlank()) {
                ArapcaMetin(zikir.arapca, boyut = 16, hizala = TextAlign.Start, satirSiniri = 1)
            }
            if (zikir.anlam.isNotBlank()) {
                Text(
                    zikir.anlam,
                    fontSize = 12.sp,
                    color = palet.ikincilMetin,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(5.dp)) {
            when {
                sayac != null && sayac > 0 ->
                    Text("$sayac", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = palet.vurgu)
                zikir.hedef > 0 ->
                    Text("${zikir.hedef}", fontSize = 15.sp, color = palet.ikincilMetin)
            }
            if (ebcedGoster && zikir.ebced > 0) EbcedRozeti(zikir.ebced)
        }
    }
}

@Composable
fun BilgiKarti(metin: String, modifier: Modifier = Modifier) {
    val palet = LocalPalet.current
    Text(
        metin,
        modifier = modifier
            .fillMaxWidth()
            .background(palet.kart, RoundedCornerShape(12.dp))
            .padding(12.dp),
        fontSize = 13.sp,
        color = palet.ikincilMetin
    )
}

@Composable
fun IstatistikKutusu(
    baslik: String,
    deger: String,
    altBaslik: String? = null,
    modifier: Modifier = Modifier
) {
    val palet = LocalPalet.current
    Column(
        modifier = modifier
            .background(palet.kart, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(baslik, fontSize = 12.sp, color = palet.ikincilMetin)
        Text(deger, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = palet.metin, maxLines = 1)
        if (altBaslik != null) Text(altBaslik, fontSize = 11.sp, color = palet.ucuncuMetin)
    }
}

/** 1.234 gibi binlik ayraçlı gösterim. */
fun bicimle(sayi: Int): String = "%,d".format(java.util.Locale("tr", "TR"), sayi)

/** Ebced dökümündeki tek harf kutusu. */
@Composable
fun HarfKutusu(harf: Ebced.HarfDegeri, modifier: Modifier = Modifier) {
    val palet = LocalPalet.current
    Column(
        modifier = modifier
            .background(palet.dolgu, RoundedCornerShape(9.dp))
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(harf.harf.toString(), fontFamily = ArapcaFont, fontSize = 22.sp, color = palet.metin)
        Text("${harf.deger}", fontSize = 11.sp, color = palet.ikincilMetin)
    }
}


// ------------------------------------------------------- zikir metni (üç satır)

/**
 * Bir zikrin üç metnini **tek blok** hâlinde gösterir: Arapça, Türkçe okunuş ve
 * meal birlikte kayar, ayrı ayrı değil.
 *
 * ## Neden tek kaydırma alanı
 *
 * Üçü ayrı kaydırılsaydı okunan âyetin Arapçası ile meâli birbirinden koparadı.
 * Burada hepsi aynı `verticalScroll` içinde durur; parmak nereye değerse değsin
 * üçü birden hareket eder.
 *
 * ## Sığmayınca ne olur
 *
 * Önce **yazı küçülür**: punto, üç metnin toplam uzunluğuna göre kademeli olarak
 * düşer (kısa bir esmâ iri, uzun bir sûre küçük görünür). Bu da yetmezse blok
 * kendi içinde kaydırılır — dışarıdaki sayaç halkası ve düğmeler yerinde kalır.
 */
@Composable
fun ZikirMetni(
    arapca: String,
    okunus: String,
    meal: String,
    modifier: Modifier = Modifier,
    arapcaGoster: Boolean = true,
    mealGoster: Boolean = true,
    enFazlaYukseklik: Dp = 190.dp,
    iriOkunus: Boolean = false
) {
    val palet = LocalPalet.current

    val uzunluk = (if (arapcaGoster) arapca.length else 0) + okunus.length +
        (if (mealGoster) meal.length else 0)

    val arapcaBoyut = when (arapca.length) {
        in 0..18    -> if (iriOkunus) 36 else 30
        in 19..45   -> if (iriOkunus) 28 else 25
        in 46..110  -> 21
        in 111..260 -> 18
        else        -> 16
    }
    val okunusBoyut = when (uzunluk) {
        in 0..120   -> if (iriOkunus) 19 else 16
        in 121..400 -> if (iriOkunus) 17 else 15
        in 401..900 -> 13
        else        -> 12
    }
    val mealBoyut = when (uzunluk) {
        in 0..400   -> 13
        in 401..900 -> 12
        else        -> 11
    }

    Column(
        modifier = modifier
            .heightIn(max = enFazlaYukseklik)
            .verticalScroll(rememberScrollState())
            .fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (iriOkunus) 12.dp else 6.dp)
    ) {
        if (arapcaGoster && arapca.isNotBlank()) {
            ArapcaMetin(arapca, boyut = arapcaBoyut,
                        modifier = Modifier.padding(horizontal = 20.dp))
        }
        if (okunus.isNotBlank()) {
            Text(
                okunus,
                fontSize = okunusBoyut.sp,
                fontWeight = FontWeight.Medium,
                color = palet.metin,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
        }
        if (mealGoster && meal.isNotBlank()) {
            Text(
                meal,
                fontSize = mealBoyut.sp,
                color = palet.ikincilMetin,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 28.dp)
            )
        }
    }
}
