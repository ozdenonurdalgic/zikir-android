package com.ozden.zikir.gorunum

import android.content.Context
import android.graphics.RuntimeShader
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Waves
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ozden.zikir.model.LocalPalet
import com.ozden.zikir.veri.ZikirDepo
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.exp

// Zen ve metronom ekranlarının ortak parçaları (iOS: ZenGorunum.swift'teki
// ZenMetni / IcsellestirmeSatiri ve IsikDalgalari.swift).

// ------------------------------------------------------------------ metin

private val OLCEKLER = floatArrayOf(1f, 0.88f, 0.76f, 0.66f, 0.57f, 0.49f, 0.42f, 0.36f)

/** Zen ekranında biraz daha büyük Arapça yazı tipi — sayaç ekranından farklı ölçekte. */
private fun zenArapcaBoyutu(metin: String): Int = when (metin.length) {
    in 0..18 -> 44
    in 19..45 -> 33
    in 46..110 -> 25
    else -> 20
}

/**
 * Zen ve metronomun metni: Arapça ve okunuş, meal yok.
 *
 * Kaydırma yok (bütün ekran sayma alanı), bu yüzden uzun metinler —
 * Âyetü'l-Kürsî gibi — sığana kadar küçültülüyor: blok büyükten küçüğe
 * ölçeklerle ölçülüyor, verilen yüksekliğe sığan ilki yerleştiriliyor.
 */
@Composable
fun ZenMetni(arapca: String, okunus: String, modifier: Modifier = Modifier) {
    SubcomposeLayout(modifier) { k ->
        val serbest = Constraints(maxWidth = k.maxWidth, maxHeight = Constraints.Infinity)
        var secilen = subcompose(0) { ZenMetinBlogu(arapca, okunus, OLCEKLER[0]) }
            .map { it.measure(serbest) }
        for (i in 1 until OLCEKLER.size) {
            if (!k.hasBoundedHeight || secilen.sumOf { it.height } <= k.maxHeight) break
            secilen = subcompose(i) { ZenMetinBlogu(arapca, okunus, OLCEKLER[i]) }
                .map { it.measure(serbest) }
        }
        val icerik = secilen.sumOf { it.height }
        val yukseklik = if (k.hasBoundedHeight) k.maxHeight else icerik
        layout(k.maxWidth, yukseklik) {
            var y = (yukseklik - icerik) / 2
            secilen.forEach { p ->
                p.place((k.maxWidth - p.width) / 2, y)
                y += p.height
            }
        }
    }
}

@Composable
private fun ZenMetinBlogu(arapca: String, okunus: String, olcek: Float) {
    val palet = LocalPalet.current
    val arapcaBoyutu = zenArapcaBoyutu(arapca) * olcek
    val okunusBoyutu = (if (arapca.length + okunus.length <= 160) 20f else 18f) * olcek
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy((18 * olcek).dp)
    ) {
        if (arapca.isNotBlank()) {
            Text(
                arapca,
                fontFamily = ArapcaFont,
                fontSize = arapcaBoyutu.sp,
                lineHeight = (arapcaBoyutu * 1.85f).sp,
                color = palet.metin,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 26.dp)
            )
        }
        if (okunus.isNotBlank()) {
            Text(
                okunus, fontSize = okunusBoyutu.sp, color = palet.metin.copy(alpha = 0.9f),
                textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 30.dp)
            )
        }
    }
}

// ----------------------------------------------------------- içselleştirme

/**
 * İçselleştirme önerisi ekranda sürekli durmaz: 20 sn sonra belirir, 10 sn
 * kalır, söner; sonra 75 sn arayla yine. Yeri baştan ayrılıyor ki cümle
 * belirip kaybolurken sayı kıpırdamasın. Metin değişince (başka zikir,
 * sonraki vird adımı) döngü baştan başlar.
 */
@Composable
fun IcsellestirmeSatiri(metin: String) {
    if (metin.isBlank()) return
    val palet = LocalPalet.current
    var goster by remember(metin) { mutableStateOf(false) }
    // Uzun cümle ayrılan yere sığana kadar küçülür, kesilmez.
    var boyut by remember(metin) { mutableFloatStateOf(13f) }
    var hazir by remember(metin) { mutableStateOf(false) }
    val alfa by animateFloatAsState(
        if (goster) 1f else 0f, tween(if (goster) 1200 else 1600), label = "icsellestirme"
    )
    LaunchedEffect(metin) {
        var bekleme = 20_000L
        while (isActive) {
            delay(bekleme)
            goster = true
            delay(10_000)
            goster = false
            bekleme = 75_000L
        }
    }
    Text(
        metin,
        fontSize = boyut.sp,
        lineHeight = (boyut * 1.3f).sp,
        fontStyle = FontStyle.Italic,
        color = palet.ikincilMetin,
        textAlign = TextAlign.Center,
        onTextLayout = { sonuc ->
            if (sonuc.hasVisualOverflow && boyut > 7f) boyut *= 0.92f else hazir = true
        },
        modifier = Modifier
            .padding(top = 14.dp)
            .padding(horizontal = 28.dp)
            .fillMaxWidth()
            .height(72.dp)
            .graphicsLayer { alpha = if (hazir) alfa else 0f }
    )
}

// ----------------------------------------------------------- ışık dalgaları

/**
 * iOS'taki `IsikDalgasi.metal`'in AGSL karşılığı. Farklı yönlerde akan
 * birkaç sinüs dalgası bir yükseklik haritası çıkarıyor, tepeden gelen ışıkla
 * gölgelendiriliyor; göz bunu kıvrılan bir yüzey olarak okuyor.
 */
private const val ISIK_DALGASI = """
uniform float2 boyut;
uniform float zaman;
uniform float nabiz;
uniform float siddet;
layout(color) uniform half4 zemin;
layout(color) uniform half4 isik;

float yukseklik(float2 p, float t) {
    float h = 0.0;
    h += sin(dot(p, float2( 1.0,  0.35)) * 2.6 + t * 0.50) * 0.50;
    h += sin(dot(p, float2(-0.6,  1.0 )) * 3.7 - t * 0.37) * 0.30;
    h += sin(dot(p, float2( 0.8, -0.9 )) * 5.9 + t * 0.66) * 0.14;
    h += sin(length(p - float2(0.3, 1.4)) * 7.0 - t * 0.80) * 0.06;
    return h;
}

half4 main(float2 konum) {
    float2 p = konum / min(boyut.x, boyut.y);
    const float e = 0.003;
    float h  = yukseklik(p, zaman);
    float hx = yukseklik(p + float2(e, 0.0), zaman);
    float hy = yukseklik(p + float2(0.0, e), zaman);
    float3 n = normalize(float3((h - hx) / e * 0.10, (h - hy) / e * 0.10, 1.0));

    float3 l = normalize(float3(-0.35, -0.65, 0.70));
    float dagilma = saturate(dot(n, l));
    float parlama = pow(saturate(dot(reflect(-l, n), float3(0.0, 0.0, 1.0))), 18.0);
    float sirt = smoothstep(0.35, 0.95, h);

    float yogunluk = 0.10 * (dagilma - 0.55) + 0.30 * parlama + 0.14 * sirt;
    float dikey = konum.y / boyut.y;
    yogunluk *= mix(0.40, 1.0, smoothstep(0.10, 0.95, dikey));
    yogunluk *= 1.0 + 1.3 * nabiz;
    yogunluk *= siddet;

    float k = clamp(yogunluk, -0.12, 0.75);
    half4 sonuc = k >= 0.0 ? mix(zemin, isik, half(k)) : zemin * half(1.0 + k);
    return half4(sonuc.rgb, 1.0);
}
"""

/**
 * Zen ve metronom zemininde yavaşça akan, üç boyutlu görünen ışık dalgaları.
 *
 * `tetik` her değiştiğinde (her sayımda) yüzey bir an aydınlanıp söner.
 * AGSL Android 13 (API 33) ile geldi; daha eskisinde, Pil Tasarrufu'nda,
 * animasyonlar kapalıyken ya da şiddet 0 iken düz zemin kalır. Ekran uzun
 * süre açık kalacağı için kare hızı 30'la sınırlı.
 */
@Composable
fun IsikDalgalari(tetik: Int, siddet: Float, hiz: Float, modifier: Modifier = Modifier) {
    val palet = LocalPalet.current
    val baglam = LocalContext.current
    val kapali = remember { dusukGucMu(baglam) || animasyonKapaliMi(baglam) }
    // Shader çalışma anında derleniyor; bir sürücü reddederse çökmek yerine düz zemin.
    val golgelendirici = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
            runCatching { RuntimeShader(ISIK_DALGASI) }.getOrNull()
        else null
    }
    if (golgelendirici == null || kapali || siddet <= 0.01f) {
        Box(modifier.background(palet.zemin))
    } else {
        IsikDalgalariAgsl(golgelendirici, tetik, siddet, hiz, palet.zemin, palet.vurgu, modifier)
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun IsikDalgalariAgsl(
    golgelendirici: RuntimeShader,
    tetik: Int, siddet: Float, hiz: Float, zemin: Color, isik: Color, modifier: Modifier
) {
    val firca = remember(golgelendirici) { ShaderBrush(golgelendirici) }
    val guncelHiz by rememberUpdatedState(hiz)

    // Evre her karede hızla çarpılarak biriktiriliyor: hız değişince dalgalar
    // yerinden sıçramıyor, akış yumuşakça hızlanıp yavaşlıyor.
    var evre by remember { mutableFloatStateOf(0f) }
    var nabiz by remember { mutableFloatStateOf(0f) }
    var sonVurus by remember { mutableLongStateOf(Long.MIN_VALUE) }
    var ilk by remember { mutableStateOf(true) }

    LaunchedEffect(tetik) {
        if (ilk) ilk = false else sonVurus = System.nanoTime()
    }
    LaunchedEffect(Unit) {
        var onceki = withFrameNanos { it }
        var sonCizim = onceki
        while (isActive) {
            val simdi = withFrameNanos { it }
            if (simdi - sonCizim < 33_000_000L) continue
            evre += ((simdi - onceki) / 1e9f) * guncelHiz
            onceki = simdi
            sonCizim = simdi
            nabiz = if (sonVurus == Long.MIN_VALUE) 0f
                    else exp(-((System.nanoTime() - sonVurus) / 1e9f) * 2.8f)
        }
    }

    Canvas(modifier) {
        golgelendirici.setFloatUniform("boyut", size.width, size.height)
        golgelendirici.setFloatUniform("zaman", evre)
        golgelendirici.setFloatUniform("nabiz", nabiz)
        golgelendirici.setFloatUniform("siddet", siddet)
        golgelendirici.setColorUniform("zemin", zemin.toArgb())
        golgelendirici.setColorUniform("isik", isik.toArgb())
        drawRect(firca)
    }
}

private fun dusukGucMu(baglam: Context): Boolean =
    baglam.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true

private fun animasyonKapaliMi(baglam: Context): Boolean =
    Settings.Global.getFloat(baglam.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

// ------------------------------------------------------------ dalga ayarı

/** Zen ve metronomun köşesindeki soluk dalga düğmesi. */
@Composable
fun DalgaAyarDugmesi(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val palet = LocalPalet.current
    IconButton(onClick = onClick, modifier = modifier) {
        Icon(Icons.Filled.Waves, "Işık dalgaları", tint = palet.ucuncuMetin)
    }
}

/**
 * Işık dalgalarının şiddet ve hız ayarı. Sayfa alçak ve yarı saydam, arkası
 * karartılmıyor: kaydırıcı oynatılırken dalgalardaki değişiklik canlı görünür.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DalgaAyarSayfasi(depo: ZikirDepo, onKapat: () -> Unit) {
    val palet = LocalPalet.current
    val ayarlar = depo.ayarlar
    ModalBottomSheet(
        onDismissRequest = onKapat,
        containerColor = palet.kart.copy(alpha = 0.82f),
        scrimColor = Color.Transparent
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Işık dalgaları", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = palet.metin)
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onKapat) { Text("Kapat", color = palet.vurgu) }
            }
            AyarKaydirici("Şiddet", ayarlar.zenDalgaSiddeti, 0f..2f) { v ->
                depo.ayarlariGuncelle { it.copy(zenDalgaSiddeti = v) }
            }
            AyarKaydirici("Hız", ayarlar.zenDalgaHizi, 0.25f..2.5f) { v ->
                depo.ayarlariGuncelle { it.copy(zenDalgaHizi = v) }
            }
            Text("Şiddeti en sola çekersen dalgalar kapanır.", fontSize = 12.sp, color = palet.ucuncuMetin)
        }
    }
}

@Composable
private fun AyarKaydirici(
    baslik: String, deger: Float, aralik: ClosedFloatingPointRange<Float>, degisti: (Float) -> Unit
) {
    val palet = LocalPalet.current
    Column {
        Text(baslik, fontSize = 14.sp, color = palet.ikincilMetin)
        Slider(
            value = deger, onValueChange = degisti, valueRange = aralik,
            colors = SliderDefaults.colors(
                thumbColor = palet.vurgu,
                activeTrackColor = palet.vurgu,
                inactiveTrackColor = palet.dolgu
            )
        )
    }
}
