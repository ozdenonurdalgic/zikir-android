# kotlinx.serialization: @Serializable sınıflarının üreteçleri korunmalı
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class com.ozden.zikir.** {
    *** Companion;
}
-keepclasseswithmembers class com.ozden.zikir.** {
    kotlinx.serialization.KSerializer serializer(...);
}
