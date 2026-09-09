package com.ozden.zikir.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.UUID

/** Hatırlatmanın neyi hatırlattığı. Metni tür belirler; kullanıcı dilerse kendi metnini yazabilir. */
@Serializable
enum class HatirlatmaTuru {
    @SerialName("vird") VIRD,
    @SerialName("hedef") HEDEF,
    @SerialName("zikir") ZIKIR,
    @SerialName("serbest") SERBEST;

    val baslik: String
        get() = when (this) {
            VIRD -> "Vird"; HEDEF -> "Hedefler"; ZIKIR -> "Zikir"; SERBEST -> "Serbest"
        }

    val varsayilanBaslik: String
        get() = when (this) {
            VIRD -> "Vird"; HEDEF -> "Hedeflerin"; ZIKIR -> "Zikir"; SERBEST -> "Hatırlatma"
        }

    /**
     * Bildirimin gövdesi. Metin **zamanlanırken** yazılır, bildirim çalarken
     * değil: Android da iOS gibi ileri tarihli bir bildirimin metnini çalma
     * ânında yeniden hesaplatmaz. Bu yüzden "hedefine 40 kaldı" gibi o âna
     * ait bir sayı yazılamaz — yazılsaydı çaldığında çoktan yanlış olurdu.
     */
    val varsayilanMetin: String
        get() = when (this) {
            VIRD -> "Virdin seni bekliyor."
            HEDEF -> "Hedeflerine bakmanın vakti."
            ZIKIR -> "Zikir vakti."
            SERBEST -> "Hatırlatma."
        }
}

/** Kullanıcının kendi kurduğu tek bir hatırlatma. */
@Serializable
data class Hatirlatici(
    val id: String = UUID.randomUUID().toString(),
    val acik: Boolean = true,
    /** 0–23. */
    val saat: Int = 6,
    /** 0–59. */
    val dakika: Int = 30,
    /** `Calendar.DAY_OF_WEEK` ile aynı: 1 = Pazar … 7 = Cumartesi. Boş küme "her gün" demektir. */
    val gunler: Set<Int> = emptySet(),
    val tur: HatirlatmaTuru = HatirlatmaTuru.VIRD,
    /** `tur == ZIKIR` ise hangi zikir. */
    val zikirID: String? = null,
    /** Kullanıcının kendi metni; boşsa türün varsayılanı kullanılır. */
    val metin: String = ""
) {
    val herGun: Boolean get() = gunler.isEmpty() || gunler.size == 7

    /** "06:30" */
    val saatMetni: String get() = "%02d:%02d".format(saat, dakika)

    /** "Her gün" · "Pazartesi, Perşembe" */
    val gunMetni: String
        get() = if (herGun) "Her gün"
        else gunler.sorted().mapNotNull { GunVirdi.gunAdlari[it] }.joinToString(", ")

    /** Bildirimde görünecek gövde. */
    fun govde(zikirAdi: String?): String {
        val temiz = metin.trim()
        if (temiz.isNotEmpty()) return temiz
        if (tur == HatirlatmaTuru.ZIKIR && zikirAdi != null) return "$zikirAdi — zikir vakti."
        return tur.varsayilanMetin
    }
}
