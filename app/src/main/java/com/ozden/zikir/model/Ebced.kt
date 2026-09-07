package com.ozden.zikir.model

/**
 * Ebced (hesâb-ı cümel) hesaplama motoru — iOS sürümündeki `Ebced.swift`'in birebir karşılığı.
 *
 * Diziliş **Meşrikî (doğu) tertibi**dir: أبجد هوز حطي كلمن سعفص قرشت ثخذ ضظغ
 *
 * Doğruluğu klasik kaynaklarda nakledilen esmâ değerleriyle karşılaştırılarak ayarlanmıştır:
 * Rahmân 298, Rahîm 258, Fettâh 489, Rezzâk 308, Latîf 129, Vedûd 20, Kayyûm 156,
 * Allah 66, Zü'l-Celâli ve'l-İkrâm 1100.
 */
object Ebced {

    /** Ebced-i kebîr harf değerleri. */
    val kebirTablosu: Map<Char, Int> = mapOf(
        'ا' to 1,    'ب' to 2,    'ج' to 3,    'د' to 4,
        'ه' to 5,    'و' to 6,    'ز' to 7,    'ح' to 8,
        'ط' to 9,    'ي' to 10,   'ك' to 20,   'ل' to 30,
        'م' to 40,   'ن' to 50,   'س' to 60,   'ع' to 70,
        'ف' to 80,   'ص' to 90,   'ق' to 100,  'ر' to 200,
        'ش' to 300,  'ت' to 400,  'ث' to 500,  'خ' to 600,
        'ذ' to 700,  'ض' to 800,  'ظ' to 900,  'غ' to 1000
    )

    /**
     * Yazımda farklı görünen ama ebcedde taşıyıcı harfi üzerinden sayılan biçimler.
     *
     * - Hemzeli biçimler taşıyıcısına iner: أ إ آ ٱ → ا, ؤ → و, ئ → ي  (مؤمن = 136)
     * - Müstakil hemze ء elif sayılır (1)  → رءوف = 287
     * - Tâ-i merbûta ة, hâ gibi 5
     * - Elif-i maksûre ى elif gibi 1       → مصطفى = 220
     */
    private val normalizasyon: Map<Char, Char> = mapOf(
        'أ' to 'ا', 'إ' to 'ا', 'آ' to 'ا', 'ٱ' to 'ا', 'ء' to 'ا',
        'ؤ' to 'و', 'ئ' to 'ي', 'ى' to 'ا', 'ة' to 'ه',
        'ک' to 'ك', 'ی' to 'ي', 'ۀ' to 'ه', 'ە' to 'ه'
    )

    /** Harekeler, şedde, sükûn, tenvin ve tecvid işaretleri — hepsi atılır. */
    private val atilacakKodlar: Set<Int> = buildSet {
        addAll(0x064B..0x065F)   // harekeler, tenvin, şedde
        add(0x0670)              // hançer elif
        addAll(0x06D6..0x06ED)   // durak / tecvid işaretleri
        add(0x0640)              // tatvil (ـ)
        addAll(listOf(0x200C, 0x200D, 0x200E, 0x200F, 0xFEFF))
    }

    /**
     * Başındaki "ال" harf-i tarif sayılmayan kelimeler.
     * Lafza-i celâlde lâmlar ismin kendisindendir: الله = 1+30+30+5 = 66.
     */
    private val tarifIstisnalari = setOf("الله", "اللهم", "اللهي")

    /** Arapça metni ebced hesabına uygun hâle getirir. */
    fun normalize(metin: String): String = buildString {
        for (karakter in metin) {
            if (karakter.code in atilacakKodlar) continue
            val hedef = normalizasyon[karakter] ?: karakter
            if (kebirTablosu.containsKey(hedef)) append(hedef)
        }
    }

    /**
     * Harf-i tarifi (ال) baştan atar: "الرحمن" → "رحمن".
     * Esmânın gelenekte nakledilen değerleri tarifsiz köke göre verilir.
     */
    fun harfiTarifiAt(metin: String): String {
        val temiz = normalize(metin)
        if (temiz in tarifIstisnalari) return temiz
        return if (temiz.startsWith("ال") && temiz.length > 3) temiz.substring(2) else temiz
    }

    /** Büyük ebced (kebîr) — metnin tamamı üzerinden. */
    fun kebir(metin: String): Int = normalize(metin).sumOf { kebirTablosu[it] ?: 0 }

    /** Küçük ebced (sagîr): kebîr'in 12'ye bölümünden kalan, 0 çıkarsa 12. */
    fun sagir(metin: String): Int {
        val kalan = kebir(metin) % 12
        return if (kalan == 0) 12 else kalan
    }

    /** Harf-i tarifsiz kök üzerinden büyük ebced — esmâ için kullanılan değer. */
    fun kokKebir(metin: String): Int = harfiTarifiAt(metin).sumOf { kebirTablosu[it] ?: 0 }

    /** Kelimedeki sırasıyla birlikte tek harf. */
    data class HarfDegeri(val id: Int, val harf: Char, val deger: Int)

    /** Harf harf döküm — hesaplayıcı ekranında gösterilir. */
    fun dokum(metin: String, harfiTarifsiz: Boolean = false): List<HarfDegeri> {
        val kaynak = if (harfiTarifsiz) harfiTarifiAt(metin) else normalize(metin)
        return kaynak.mapIndexed { sira, harf -> HarfDegeri(sira, harf, kebirTablosu[harf] ?: 0) }
    }

    /** Metin, hesaba girebilecek en az bir Arapça harf içeriyor mu? */
    fun gecerliMi(metin: String): Boolean = normalize(metin).isNotEmpty()

    /** Metinde harf-i tarif var mı — hesaplayıcıda iki değeri de göstermek için. */
    fun harfiTarifVar(metin: String): Boolean = harfiTarifiAt(metin) != normalize(metin)

    /** Klavye ve tablo ekranlarında kullanılan ebced sırası. */
    val tabloSirasi: List<Char> = listOf(
        'ا','ب','ج','د','ه','و','ز','ح','ط','ي','ك','ل','م','ن',
        'س','ع','ف','ص','ق','ر','ش','ت','ث','خ','ذ','ض','ظ','غ'
    )

    /** Gömülü Arapça klavyenin dizilişi (sistem klavyesinde Arapça olmasa da yazılabilsin). */
    val klavyeSirasi: List<List<Char>> = listOf(
        listOf('ض','ص','ث','ق','ف','غ','ع','ه','خ','ح'),
        listOf('ش','س','ي','ب','ل','ا','ت','ن','م','ك'),
        listOf('ظ','ط','ذ','د','ز','ر','و','ة','ى','ء')
    )
}
