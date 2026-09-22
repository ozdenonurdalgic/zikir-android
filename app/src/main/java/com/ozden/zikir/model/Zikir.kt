package com.ozden.zikir.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
enum class ZikirKategori {
    @SerialName("temel") TEMEL,
    @SerialName("esma")  ESMA,
    @SerialName("vakit") VAKIT,
    @SerialName("sure")  SURE,
    @SerialName("kendi") KENDI;

    val baslik: String
        get() = when (this) {
            TEMEL -> "Temel Zikirler"
            ESMA  -> "Esmâü'l-Hüsnâ"
            VAKIT -> "Sabah – Akşam"
            SURE  -> "Kısa Sureler"
            KENDI -> "Kendi Zikirlerim"
        }

    val kisaBaslik: String
        get() = when (this) {
            TEMEL -> "Temel"; ESMA -> "Esmâ"; VAKIT -> "Vakit"
            SURE -> "Sure"; KENDI -> "Kendim"
        }
}

@Serializable
data class Zikir(
    /**
     * Yerleşik zikirlerde sabit anahtar ("esma-01", "temel-subhanallah"),
     * kullanıcının eklediklerinde UUID metni. Sabit olması gün atamalarının ve
     * istatistiklerin güncellemelerde bozulmamasını sağlar.
     */
    val id: String,
    val arapca: String = "",
    val okunus: String,
    val anlam: String = "",
    /** Hedef sayı. 0 ise serbest (hedefsiz) zikir. */
    val hedef: Int = 0,
    val kategori: ZikirKategori = ZikirKategori.TEMEL,
    /** Âyet / hadis referansı. Boşsa gösterilmez. */
    val kaynak: String = "",
    /** Kısa serbest etiket: "Sabah & Akşam", "Namaz tesbihatı" gibi. */
    val etiket: String = "",
    /** Esmâü'l-Hüsnâ sırası (1..99); diğerlerinde null. */
    val esmaSirasi: Int? = null,
    /** Kullanıcı ekledi mi — silinebilir/düzenlenebilir olduğunu belirtir. */
    val kullaniciZikri: Boolean = false,
    /**
     * Metnin tamamının Türkçe okunuşu. [okunus] listelerde görünen kısa addır
     * ("Âyetü'l-Kürsî", "Fatiha sûresi"); bu ise baştan sona okunuştur.
     */
    val okunusTam: String = "",
    /** Metnin tam meali. [anlam] kısa açıklamadır; bu meâlin kendisidir. */
    val meal: String = "",
    /**
     * Zen ekranında isteğe bağlı gösterilen kısa öneri: bu zikri çekerken
     * zihinde neye odaklanılabileceğine dair, klasik bir usul iddiası değil.
     */
    val icsellestirme: String = ""
) {
    /** Ekranda gösterilecek okunuş: tam okunuş varsa o, yoksa kısa ad. */
    val gosterilecekOkunus: String get() = okunusTam.ifEmpty { okunus }

    /** Ekranda gösterilecek anlam: meal varsa o, yoksa kısa anlam. */
    val gosterilecekAnlam: String get() = meal.ifEmpty { anlam }

    /** Harf-i tarifsiz kök üzerinden ebced-i kebîr değeri. */
    val ebced: Int get() = Ebced.kokKebir(arapca)

    /** Ebced-i sagîr. */
    val ebcedSagir: Int get() = (ebced % 12).let { if (it == 0) 12 else it }

    /** Listelerde ve sayaç başlığında kullanılan ad. */
    val baslik: String get() = esmaSirasi?.let { "$it. $okunus" } ?: okunus

    companion object {
        fun yeni(arapca: String, okunus: String, anlam: String, hedef: Int, kaynak: String = "") =
            Zikir(
                id = UUID.randomUUID().toString(),
                arapca = arapca,
                okunus = okunus,
                anlam = anlam,
                hedef = hedef,
                kategori = ZikirKategori.KENDI,
                kaynak = kaynak,
                kullaniciZikri = true
            )
    }
}

/** Bir zikir oturumunda çekilen adet. İstatistikler bunlardan beslenir. */
@Serializable
data class Oturum(
    val id: String = UUID.randomUUID().toString(),
    val zikirID: String,
    val zikirAdi: String,
    val adet: Int,
    val hedef: Int,
    /** epoch milisaniye */
    val baslangic: Long,
    val bitis: Long
) {
    val hedefeUlasti: Boolean get() = hedef > 0 && adet >= hedef
}

/**
 * Haftanın bir gününe atanmış zikirler.
 * `gun` değerleri `java.util.Calendar.DAY_OF_WEEK` ile aynıdır: 1 = Pazar … 7 = Cumartesi.
 */
@Serializable
data class GunVirdi(
    val gun: Int,
    val zikirIDleri: List<String> = emptyList(),
    val not: String = ""
) {
    val gunAdi: String get() = gunAdlari[gun] ?: ""

    companion object {
        val gunAdlari = mapOf(
            1 to "Pazar", 2 to "Pazartesi", 3 to "Salı", 4 to "Çarşamba",
            5 to "Perşembe", 6 to "Cuma", 7 to "Cumartesi"
        )
    }
}

/**
 * `assets/zikirler.json` içeriği. Bu dosya iOS'taki Swift kaynaklarından
 * `arac/icerik_uret.py` ile üretilir — elle düzenlenmez.
 */
@Serializable
data class Icerik(
    val surum: Int = 1,
    val esma: List<Zikir> = emptyList(),
    val temel: List<Zikir> = emptyList(),
    val vakit: List<Zikir> = emptyList(),
    val sure: List<Zikir> = emptyList(),
    val gunler: List<GunVirdi> = emptyList(),
    val gunGenelNot: String = "",
    /** Esmâ sırasına göre Kur'ân'daki geçiş bilgisi — bkz. model/EsmaBilgi.kt. */
    val esmaBilgi: List<EsmaBilgisi> = emptyList(),
    /** Virdlerde geçen, zikir listesinde başka karşılığı olmayan isimler — bkz. model/Vird.kt. */
    val virdZikirleri: List<Zikir> = emptyList(),
    /** Yerleşik vird programları (tesbihat, sabah/akşam ezkârı, vb.). */
    val virdler: List<Vird> = emptyList()
) {
    val hepsi: List<Zikir> get() = temel + esma + vakit + sure + virdZikirleri

    fun esmaBilgisi(sira: Int): EsmaBilgisi? = esmaBilgi.firstOrNull { it.sira == sira }
}
