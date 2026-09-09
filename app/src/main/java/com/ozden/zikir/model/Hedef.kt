package com.ozden.zikir.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.UUID

/**
 * Bir hedefin dönemi. `takvimBirimi` yok — Android'de dönem sınırları
 * `ZikirDepo.donemToplami`'de doğrudan `java.time` ile hesaplanıyor
 * (hafta ISO-8601'e göre, Pazartesi başlangıçlı).
 */
@Serializable
enum class HedefDuzeni {
    @SerialName("gun")   GUN,
    @SerialName("hafta") HAFTA,
    @SerialName("ay")    AY,
    @SerialName("yil")   YIL;

    val baslik: String
        get() = when (this) {
            GUN -> "Günlük"; HAFTA -> "Haftalık"; AY -> "Aylık"; YIL -> "Yıllık"
        }

    val kisaBaslik: String
        get() = when (this) {
            GUN -> "gün"; HAFTA -> "hafta"; AY -> "ay"; YIL -> "yıl"
        }
}

/** Bir klasördeki tek bir hedef: bir zikir + adet + dönem. */
@Serializable
data class Hedef(
    val id: String = UUID.randomUUID().toString(),
    val zikirID: String,
    val adet: Int,
    val duzen: HedefDuzeni = HedefDuzeni.GUN
)

/**
 * Düzenli çekilmek istenen zikirlerin tutulduğu klasör. `simge` sabit bir
 * küçük anahtar kümesinden biri — `HedeflerGorunum`'daki `simgeEslesmesi`
 * bunu bir `ImageVector`'e çeviriyor.
 */
@Serializable
data class HedefKlasoru(
    val id: String = UUID.randomUUID().toString(),
    val ad: String,
    val simge: String = "hedef",
    val hedefler: List<Hedef> = emptyList()
)
