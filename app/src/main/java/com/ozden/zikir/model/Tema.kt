package com.ozden.zikir.model

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import kotlinx.serialization.Serializable

/** Bir temanın çözülmüş renk seti. */
data class Palet(
    val koyu: Boolean,
    val zemin: Color,
    val listeZemini: Color,
    val kart: Color,
    val satirZemini: Color,
    val dolgu: Color,
    val vurgu: Color,
    val metin: Color,
    val ikincilMetin: Color,
    val ucuncuMetin: Color
)

/**
 * Uygulama teması — iOS sürümündeki `Tema.swift` ile aynı yedi seçenek ve aynı palet.
 *
 * `SISTEM`, `ACIK` ve `KOYU` iOS'un uyarlanabilir renklerinin karşılığını kullanır;
 * diğerleri kendi paletini getirir ve en yakın renk şemasını zorlar.
 */
@Serializable
enum class Tema {
    SISTEM, ACIK, KOYU, GECE, KAGIT, ZUMRUT, LACIVERT;

    val baslik: String get() = when (this) {
        SISTEM -> "Sistem"; ACIK -> "Açık"; KOYU -> "Koyu"; GECE -> "Gece"
        KAGIT -> "Kâğıt"; ZUMRUT -> "Zümrüt"; LACIVERT -> "Lacivert"
    }

    val aciklama: String get() = when (this) {
        SISTEM   -> "Cihazın açık/koyu ayarını takip eder."
        ACIK     -> "Her zaman açık."
        KOYU     -> "Her zaman koyu."
        GECE     -> "Saf siyah zemin, sıcak altın vurgu. Gece ve OLED ekran için."
        KAGIT    -> "Krem zemin, kahve-altın vurgu. Kâğıt hissi."
        ZUMRUT   -> "Derin yeşil zemin, zümrüt vurgu."
        LACIVERT -> "Derin lacivert zemin, gök mavisi vurgu."
    }

    /** Bu tema koyu mu? `SISTEM` için cihaz ayarına bakılır. */
    fun koyuMu(sistemKoyu: Boolean): Boolean = when (this) {
        SISTEM -> sistemKoyu
        ACIK, KAGIT -> false
        KOYU, GECE, ZUMRUT, LACIVERT -> true
    }

    fun palet(sistemKoyu: Boolean): Palet = when (this) {
        SISTEM -> if (sistemKoyu) koyuPalet else acikPalet
        ACIK   -> acikPalet
        KOYU   -> koyuPalet
        GECE -> Palet(
            koyu = true,
            zemin = Color(0xFF000000), listeZemini = Color(0xFF000000),
            kart = Color(0xFF131315), satirZemini = Color(0xFF131315),
            dolgu = Color(0xFF24242A), vurgu = Color(0xFFD8B26A),
            metin = Color(0xFFF0EFEC), ikincilMetin = Color(0xFF9A968E), ucuncuMetin = Color(0xFF66635D)
        )
        KAGIT -> Palet(
            koyu = false,
            zemin = Color(0xFFF3EDE1), listeZemini = Color(0xFFEFE8D9),
            kart = Color(0xFFFCF9F2), satirZemini = Color(0xFFFCF9F2),
            dolgu = Color(0xFFE2D8C4), vurgu = Color(0xFF8A6634),
            metin = Color(0xFF2B2620), ikincilMetin = Color(0xFF6B5F4E), ucuncuMetin = Color(0xFF9C9080)
        )
        ZUMRUT -> Palet(
            koyu = true,
            zemin = Color(0xFF061A13), listeZemini = Color(0xFF04140F),
            kart = Color(0xFF0F2C22), satirZemini = Color(0xFF0F2C22),
            dolgu = Color(0xFF1B4436), vurgu = Color(0xFF4FC79A),
            metin = Color(0xFFE8F4EE), ikincilMetin = Color(0xFF94B5A8), ucuncuMetin = Color(0xFF5F8375)
        )
        LACIVERT -> Palet(
            koyu = true,
            zemin = Color(0xFF080E1C), listeZemini = Color(0xFF060B16),
            kart = Color(0xFF141D33), satirZemini = Color(0xFF141D33),
            dolgu = Color(0xFF22304F), vurgu = Color(0xFF74A4F5),
            metin = Color(0xFFE6ECF8), ikincilMetin = Color(0xFF93A2C0), ucuncuMetin = Color(0xFF63718C)
        )
    }

    /** Tema seçicideki yuvarlak örneğin renkleri (zeminden vurguya). */
    fun onizleme(sistemKoyu: Boolean): List<Color> =
        palet(sistemKoyu).let { listOf(it.zemin, it.kart, it.vurgu) }

    companion object {
        /** iOS'un açık sistem renklerinin karşılığı. */
        private val acikPalet = Palet(
            koyu = false,
            zemin = Color(0xFFFFFFFF), listeZemini = Color(0xFFF2F2F7),
            kart = Color(0xFFF2F2F7), satirZemini = Color(0xFFFFFFFF),
            dolgu = Color(0xFFE3E3E8), vurgu = Color(0xFF216A5D),
            metin = Color(0xFF000000), ikincilMetin = Color(0xFF6C6C70), ucuncuMetin = Color(0xFFA0A0A6)
        )

        /** iOS'un koyu sistem renklerinin karşılığı. */
        private val koyuPalet = Palet(
            koyu = true,
            zemin = Color(0xFF000000), listeZemini = Color(0xFF000000),
            kart = Color(0xFF1C1C1E), satirZemini = Color(0xFF1C1C1E),
            dolgu = Color(0xFF2C2C2E), vurgu = Color(0xFF69C8AE),
            metin = Color(0xFFFFFFFF), ikincilMetin = Color(0xFF98989F), ucuncuMetin = Color(0xFF636367)
        )
    }
}

/** Alt bileşenlerin temaya ulaşması için. */
val LocalPalet = compositionLocalOf { Tema.SISTEM.palet(false) }

/**
 * Kök tema sarmalayıcısı. Hem [LocalPalet]'i sağlar hem de Material3 bileşenlerinin
 * (anahtar, kaydırıcı, uyarı kutusu) temayla uyumlu çıkması için renk şemasını kurar.
 */
@Composable
fun ZikirTemasi(tema: Tema, icerik: @Composable () -> Unit) {
    val sistemKoyu = isSystemInDarkTheme()
    val palet = tema.palet(sistemKoyu)

    val temel = if (palet.koyu) darkColorScheme() else lightColorScheme()
    val sema = temel.copy(
        primary = palet.vurgu,
        onPrimary = if (palet.koyu) Color.Black else Color.White,
        secondary = palet.vurgu,
        background = palet.zemin,
        onBackground = palet.metin,
        surface = palet.zemin,
        onSurface = palet.metin,
        surfaceVariant = palet.kart,
        onSurfaceVariant = palet.ikincilMetin,
        surfaceContainer = palet.kart,
        surfaceContainerHigh = palet.kart,
        surfaceContainerHighest = palet.dolgu,
        outline = palet.ucuncuMetin,
        outlineVariant = palet.dolgu
    )

    CompositionLocalProvider(LocalPalet provides palet) {
        MaterialTheme(colorScheme = sema, content = icerik)
    }
}
