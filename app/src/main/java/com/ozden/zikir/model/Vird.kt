package com.ozden.zikir.model

import kotlinx.serialization.Serializable

/**
 * Virdin tek bir adımı.
 *
 * Adım kendi metnini taşır — çünkü vird içinde isim "Yâ Bâis" diye çağrılır,
 * esmâ listesindeki "El-Bâis" yazımıyla değil. `zikirID` yalnızca **istatistik
 * bağıdır**: çekilen adet o zikirin günlük toplamına işlenir, böylece vird
 * dışında tutulan sayılarla aynı yerde birikir.
 */
@Serializable
data class VirdAdimi(
    val id: String,
    val arapca: String = "",
    val okunus: String = "",
    val anlam: String = "",
    val adet: Int = 0,
    val kaynak: String = "",
    /** Adımın altında görünen kısa açıklama (neden bu isim, ne için). */
    val not: String = "",
    /** İstatistiklerin işleneceği zikir kimliği. */
    val zikirID: String? = null
)

/** Bir vird içindeki bölüm (kapı). */
@Serializable
data class VirdBolumu(
    val id: String,
    val baslik: String = "",
    val altBaslik: String = "",
    val aciklama: String = "",
    val simge: String = "",
    val adimlar: List<VirdAdimi> = emptyList()
) {
    val toplamAdet: Int get() = adimlar.sumOf { it.adet }
}

@Serializable
data class Vird(
    val id: String,
    val baslik: String = "",
    val ozet: String = "",
    val bolumler: List<VirdBolumu> = emptyList(),
    /** Neden cemâlî ağırlıklı — celâlî isimlerin yüksek adetle çekilmesi uyarısı. */
    val olcuNotu: String = "",
    /** Hangi vakitte. */
    val vakitNotu: String = "",
    /** Adet değil devam. */
    val devamNotu: String = ""
) {
    /** Bütün adımlar, bölüm sırasıyla düz liste hâlinde. */
    val adimlar: List<VirdAdimi> get() = bolumler.flatMap { it.adimlar }

    val adimSayisi: Int get() = adimlar.size
    val toplamAdet: Int get() = bolumler.sumOf { it.toplamAdet }

    /** Verilen düz adım indeksinin hangi bölüme düştüğü. */
    fun bolum(adimIndeksi: Int): VirdBolumu? {
        var kalan = adimIndeksi
        for (b in bolumler) {
            if (kalan < b.adimlar.size) return b
            kalan -= b.adimlar.size
        }
        return null
    }

    /** Adımın kendi bölümü içindeki sırası (1'den başlar). */
    fun bolumIciSira(adimIndeksi: Int): Int {
        var kalan = adimIndeksi
        for (b in bolumler) {
            if (kalan < b.adimlar.size) return kalan + 1
            kalan -= b.adimlar.size
        }
        return 1
    }

    fun adim(indeks: Int): VirdAdimi? = adimlar.getOrNull(indeks)

    /** Bu adıma gelene kadar okunması gereken toplam adet — ilerleme çubuğu için. */
    fun adimOncesiToplam(indeks: Int): Int =
        adimlar.take(indeks.coerceAtLeast(0)).sumOf { it.adet }
}

/** Kullanıcının virddeki yeri. Gün değişince sıfırlanır. */
@Serializable
data class VirdDurumu(
    val virdID: String = "vird-uc-kapi",
    /** "yyyy-MM-dd" — hangi güne ait ilerleme. */
    val gun: String = "",
    val adimIndeksi: Int = 0,
    val adimSayaci: Int = 0,
    val tamamlandi: Boolean = false
)
