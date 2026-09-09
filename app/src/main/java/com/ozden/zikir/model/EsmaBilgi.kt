package com.ozden.zikir.model

import kotlinx.serialization.Serializable

/**
 * Bir esmânın Kur'ân'daki bir geçiş yeri. `arac/icerik_uret.py`
 * `zikir-uygulamasi/Zikir/Veri/EsmaBilgi.swift`'i ayrıştırıp üretiyor —
 * arama yöntemi ve doğrulama orada belgeli, burada tekrar edilmiyor.
 */
@Serializable
data class EsmaAyetiVeri(
    val sure: Int,
    val ayet: Int,
    val sureAdi: String,
    val meal: String
) {
    val numara: String get() = "$sureAdi $sure/$ayet"
}

/**
 * Bir esmânın (sıra numarasıyla) Kur'ân'daki geçiş bilgisi. `gecisSayisi`
 * **kelimenin** kaç âyette geçtiğidir — hepsi ilâhî isim olarak kullanılmış
 * demek değildir; 0 ise bu isim Kur'ân'da bu kalıpla hiç geçmiyor demektir
 * (Tirmizî'nin doksan dokuzluk listesinden gelir).
 */
@Serializable
data class EsmaBilgisi(
    val sira: Int,
    val gecisSayisi: Int,
    val ayetler: List<EsmaAyetiVeri> = emptyList()
)
