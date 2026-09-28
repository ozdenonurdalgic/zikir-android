package com.ozden.zikir.model

import kotlinx.serialization.Serializable

/** Bütün modlarda fonda dönen ses — iOS'taki `ArkaSes` ile aynı seçenekler. */
@Serializable
enum class ArkaSes {
    KAPALI, YAGMUR, KUS;

    val baslik: String get() = when (this) {
        KAPALI -> "Kapalı"
        YAGMUR -> "Yağmur"
        KUS    -> "Kuş sesi"
    }
}
