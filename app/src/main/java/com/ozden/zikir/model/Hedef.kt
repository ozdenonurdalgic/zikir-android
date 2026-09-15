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

/**
 * Tek bir zaman hedefi: bir zikir + adet + dönem.
 *
 * **Zikrin kendi `hedef` alanından farklıdır.** Oradaki hedef bir *oturumun*
 * hedefidir (33 çek, sonra sayaç başa döner). Buradaki ise *dönem* hedefidir:
 * "günde 100", "haftada 500". İlerleme ayrı bir sayaçla değil, zaten tutulan
 * günlük toplamlardan hesaplanır (bkz. `ZikirDepo.donemToplami`) — böylece
 * zikri nereden çekersen çek (sayaç, vird, zen) hedefe işler.
 */
@Serializable
data class Hedef(
    val id: String = UUID.randomUUID().toString(),
    val zikirID: String,
    val adet: Int,
    val duzen: HedefDuzeni = HedefDuzeni.GUN
)

/**
 * **Eski biçim.** Hedefler bir zamanlar klasörlere bölünüyordu; klasör katmanı
 * kaldırıldı. Bu sınıf yalnızca eski kayıtları okuyup düz listeye taşımak için
 * duruyor — yeni kayıtlarda kullanılmaz (bkz. `ZikirDepo.uygula`).
 */
@Serializable
data class HedefKlasoru(
    val id: String = UUID.randomUUID().toString(),
    val ad: String,
    val simge: String = "hedef",
    val hedefler: List<Hedef> = emptyList()
)
