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
 * Uygulama teması — iOS sürümündeki `Tema.swift` ile aynı seçenekler ve aynı palet.
 *
 * `SISTEM`, `ACIK` ve `KOYU` iOS'un uyarlanabilir renklerinin karşılığını kullanır;
 * diğerleri kendi paletini getirir ve en yakın renk şemasını zorlar.
 */
@Serializable
enum class Tema {
    SISTEM, ACIK, KOYU, GECE, KAGIT, ZUMRUT, LACIVERT, KAHVE, MURDUM, ANTRASIT, KUM, NANE, GUL, RAVZA, IZNIK, LALE;

    val baslik: String get() = when (this) {
        SISTEM -> "Sistem"; ACIK -> "Açık"; KOYU -> "Koyu"
        GECE -> "Gece"
        KAGIT -> "Kâğıt"
        ZUMRUT -> "Zümrüt"
        LACIVERT -> "Lacivert"
        KAHVE -> "Kahve"
        MURDUM -> "Mürdüm"
        ANTRASIT -> "Antrasit"
        KUM -> "Kum"
        NANE -> "Nane"
        GUL -> "Gül"
        RAVZA -> "Ravza"
        IZNIK -> "İznik"
        LALE -> "Lale"
    }

    val aciklama: String get() = when (this) {
        SISTEM -> "Cihazın açık/koyu ayarını takip eder."
        ACIK   -> "Her zaman açık."
        KOYU   -> "Her zaman koyu."
        GECE -> "Saf siyah zemin, sıcak altın vurgu. Gece ve OLED ekran için."
        KAGIT -> "Krem zemin, kahve-altın vurgu. Kâğıt hissi."
        ZUMRUT -> "Derin yeşil zemin, zümrüt vurgu."
        LACIVERT -> "Derin lacivert zemin, gök mavisi vurgu."
        KAHVE -> "Koyu kahve zemin, bal rengi vurgu. Sıcak ve yumuşak."
        MURDUM -> "Koyu mor zemin, leylak vurgu."
        ANTRASIT -> "Füme zemin, çelik mavisi vurgu. Sade ve serin."
        KUM -> "Kum rengi zemin, tarçın vurgu."
        NANE -> "Açık nane yeşili zemin, yaprak yeşili vurgu."
        GUL -> "Gül kurusu zemin, koyu gül vurgu."
        RAVZA -> "Yeşil, altın ve krem: Ravza'nın renkleri."
        IZNIK -> "Kobalt, turkuaz ve beyaz: İznik çinisi."
        LALE -> "Beyaz zemin, lale kırmızısı ve yaprak yeşili."
    }

    /** Bu tema koyu mu? `SISTEM` için cihaz ayarına bakılır. */
    fun koyuMu(sistemKoyu: Boolean): Boolean = palet(sistemKoyu).koyu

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
        KAHVE -> Palet(
            koyu = true,
            zemin = Color(0xFF1A1410), listeZemini = Color(0xFF15100C),
            kart = Color(0xFF2A2019), satirZemini = Color(0xFF2A2019),
            dolgu = Color(0xFF3B2E24), vurgu = Color(0xFFD9A066),
            metin = Color(0xFFF3E9DF), ikincilMetin = Color(0xFFB39E8A), ucuncuMetin = Color(0xFF7A6A5B)
        )
        MURDUM -> Palet(
            koyu = true,
            zemin = Color(0xFF1A0F1C), listeZemini = Color(0xFF150B17),
            kart = Color(0xFF2A1A2D), satirZemini = Color(0xFF2A1A2D),
            dolgu = Color(0xFF3D2742), vurgu = Color(0xFFD59BE0),
            metin = Color(0xFFF4ECF5), ikincilMetin = Color(0xFFB39CB8), ucuncuMetin = Color(0xFF7C6881)
        )
        ANTRASIT -> Palet(
            koyu = true,
            zemin = Color(0xFF16181B), listeZemini = Color(0xFF121417),
            kart = Color(0xFF23262B), satirZemini = Color(0xFF23262B),
            dolgu = Color(0xFF33373D), vurgu = Color(0xFF9FB4C8),
            metin = Color(0xFFECEFF2), ikincilMetin = Color(0xFF9AA2AB), ucuncuMetin = Color(0xFF666E77)
        )
        KUM -> Palet(
            koyu = false,
            zemin = Color(0xFFF6EFE3), listeZemini = Color(0xFFF1E8D8),
            kart = Color(0xFFFFFBF4), satirZemini = Color(0xFFFFFBF4),
            dolgu = Color(0xFFE6D9C2), vurgu = Color(0xFFB0703A),
            metin = Color(0xFF2E251B), ikincilMetin = Color(0xFF72624F), ucuncuMetin = Color(0xFFA39480)
        )
        NANE -> Palet(
            koyu = false,
            zemin = Color(0xFFEEF6F1), listeZemini = Color(0xFFE6F0EA),
            kart = Color(0xFFFAFDFB), satirZemini = Color(0xFFFAFDFB),
            dolgu = Color(0xFFD4E6DB), vurgu = Color(0xFF2E8B67),
            metin = Color(0xFF17261F), ikincilMetin = Color(0xFF55695F), ucuncuMetin = Color(0xFF8FA197)
        )
        GUL -> Palet(
            koyu = false,
            zemin = Color(0xFFF8EEEE), listeZemini = Color(0xFFF3E6E6),
            kart = Color(0xFFFFFAFA), satirZemini = Color(0xFFFFFAFA),
            dolgu = Color(0xFFEBD5D5), vurgu = Color(0xFFB2555F),
            metin = Color(0xFF2E1F21), ikincilMetin = Color(0xFF735B5E), ucuncuMetin = Color(0xFFA69092)
        )
        RAVZA -> Palet(
            koyu = true,
            zemin = Color(0xFF0E2A20), listeZemini = Color(0xFF0B2219),
            kart = Color(0xFF17392C), satirZemini = Color(0xFF17392C),
            dolgu = Color(0xFF23493A), vurgu = Color(0xFFE0B654),
            metin = Color(0xFFF6EFD9), ikincilMetin = Color(0xFFC2B791), ucuncuMetin = Color(0xFF7F8C6E)
        )
        IZNIK -> Palet(
            koyu = true,
            zemin = Color(0xFF0D1E4A), listeZemini = Color(0xFF0A1840),
            kart = Color(0xFF16306A), satirZemini = Color(0xFF16306A),
            dolgu = Color(0xFF21407F), vurgu = Color(0xFF3FC1C9),
            metin = Color(0xFFF2F6FF), ikincilMetin = Color(0xFFA9BCE0), ucuncuMetin = Color(0xFF6F84B3)
        )
        LALE -> Palet(
            koyu = false,
            zemin = Color(0xFFFBF7F4), listeZemini = Color(0xFFF5EFEA),
            kart = Color(0xFFEEF6EE), satirZemini = Color(0xFFFFFFFF),
            dolgu = Color(0xFFDCEBDD), vurgu = Color(0xFFC8323C),
            metin = Color(0xFF1F1A1A), ikincilMetin = Color(0xFF5E5656), ucuncuMetin = Color(0xFF9A9090)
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
