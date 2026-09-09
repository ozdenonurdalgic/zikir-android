package com.ozden.zikir.bildirim

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.ozden.zikir.R
import com.ozden.zikir.model.Hatirlatici
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.util.Calendar

/**
 * Hatırlatıcıları [AlarmManager] ile kurup söken, çaldıklarında bildirimi
 * gösteren servis. `ZikirDepo`'ya bağlı değil: [BroadcastReceiver]'ın
 * `ViewModel`'e erişimi olmadığından disk okumaları burada bağımsız yapılır.
 *
 * ## Neden "tetiklendiğinde kendini yeniden kurar" modeli
 *
 * Android'de iOS'un `UNCalendarNotificationTrigger`'ı gibi gerçek bir
 * "her hafta bu gün bu saat" tekrarlayıcısı yok: `AlarmManager.setRepeating`
 * belgelerinde artık kesin olmadığı yazıyor, üstelik tek bir alarm kimliğiyle
 * "silinen/değiştirilen bir hatırlatıcının bu tetiğini iptal et" mantığı da
 * kurulamıyor (Android'in "bekleyen alarmların hepsini iptal et" gibi bir
 * API'si yok). Bunun yerine her (hatırlatıcı, gün) çifti kendi başına bir
 * alarm kurar; alarm çaldığında [HatirlaticiAlici] diskten güncel durumu
 * okur, hatırlatıcı hâlâ açıksa ve bu alarmın günü hâlâ geçerliyse bildirimi
 * gösterir, sonra **kendini bir sonraki tetiğe yeniden kurar**
 * ([sonrakiTetik] "şimdi"den hesapladığı için bu otomatik olarak +1 gün ya da
 * +7 gün olur). Böylece silinen/kapatılan/günü değiştirilen bir hatırlatıcının
 * eski alarmı kendiliğinden söner: bir kez zararsızca çalar (koşul artık
 * sağlanmıyorsa hiçbir şey göstermeden çıkar) ve bir daha kurulmaz.
 *
 * Normal akışta zaten her değişiklikte [tumunuKur] çağrılıp bütün alarmlar
 * baştan kurulur (bkz. `ZikirDepo` CRUD işlevlerinin çağrıldığı ekran); bu
 * kendini-yeniden-kurma yalnızca uygulama hiç açılmadan alarmların çalmaya
 * devam etmesi gereken durum için — asıl ihtiyaç budur.
 *
 * ## Neden inexact alarm
 *
 * `setExactAndAllowWhileIdle` API 31+'te `SCHEDULE_EXACT_ALARM` özel iznini
 * ister (kullanıcıyı Ayarlar'a yönlendiren ayrı bir akış gerekir). Bu,
 * uygulamanın "neredeyse hiç izin istemez" felsefesine uymuyor; hatırlatmalar
 * birkaç dakika gecikse de sorun değil, bu yüzden bilerek
 * `setAndAllowWhileIdle` kullanılıyor — yalnızca `POST_NOTIFICATIONS` ve
 * (yeniden kurabilmek için) `RECEIVE_BOOT_COMPLETED` isteniyor.
 */
object Hatirlatmalar {

    private const val KANAL_ID = "hatirlaticilar"
    private const val EYLEM = "com.ozden.zikir.HATIRLATICI_ATES"

    private val json = Json { ignoreUnknownKeys = true }

    // ---------------------------------------------------------------- kanal / izin

    fun kanalOlustur(baglam: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val yonetici = baglam.getSystemService(NotificationManager::class.java) ?: return
        val kanal = NotificationChannel(KANAL_ID, "Hatırlatmalar", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Vird, hedef ve zikir hatırlatmaları."
        }
        yonetici.createNotificationChannel(kanal)
    }

    /** Bildirimlerin gösterilebilir olup olmadığı — sistem anahtarı + (API 33+) çalışma zamanı izni. */
    fun bildirimIzniVarMi(baglam: Context): Boolean =
        NotificationManagerCompat.from(baglam).areNotificationsEnabled()

    // ---------------------------------------------------------------- kurma / sökme

    /** Bütün hatırlatıcıların alarmlarını söker, açık olanları baştan kurar. */
    fun tumunuKur(baglam: Context, hatirlaticilar: List<Hatirlatici>) {
        hatirlaticilar.forEach { h -> (0..7).forEach { gun -> iptalEt(baglam, h.id, gun) } }
        if (!bildirimIzniVarMi(baglam)) return
        hatirlaticilar.filter { it.acik }.forEach { h ->
            val gunler = if (h.herGun) listOf(0) else h.gunler.sorted()
            gunler.forEach { gun -> alarmKur(baglam, h, gun) }
        }
    }

    /** `gun`: 0 = her gün, 1–7 = `Calendar.DAY_OF_WEEK` (Pazar…Cumartesi). */
    private fun alarmKur(baglam: Context, hatirlatici: Hatirlatici, gun: Int) {
        val yonetici = baglam.getSystemService(AlarmManager::class.java) ?: return
        val tetikZamani = sonrakiTetik(hatirlatici.saat, hatirlatici.dakika, gun)
        val niyet = alarmNiyeti(baglam, hatirlatici.id, gun)
        runCatching { yonetici.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, tetikZamani, niyet) }
    }

    private fun iptalEt(baglam: Context, hatirlaticiID: String, gun: Int) {
        val yonetici = baglam.getSystemService(AlarmManager::class.java) ?: return
        yonetici.cancel(alarmNiyeti(baglam, hatirlaticiID, gun))
    }

    /**
     * Verilen saat/dakika için bugünden itibaren bir sonraki tetik zamanı.
     * `gun == 0` ise en yakın "şimdiden sonraki" an (bugün geçtiyse yarın);
     * `gun` belirliyse o haftanın günü (bugün geçtiyse bir sonraki hafta).
     */
    fun sonrakiTetik(saat: Int, dakika: Int, gun: Int): Long {
        val simdi = Calendar.getInstance()
        val aday = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, saat)
            set(Calendar.MINUTE, dakika)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (gun == 0) {
            if (!aday.after(simdi)) aday.add(Calendar.DAY_OF_MONTH, 1)
            return aday.timeInMillis
        }
        while (aday.get(Calendar.DAY_OF_WEEK) != gun) aday.add(Calendar.DAY_OF_MONTH, 1)
        if (!aday.after(simdi)) aday.add(Calendar.DAY_OF_MONTH, 7)
        return aday.timeInMillis
    }

    private fun alarmNiyeti(baglam: Context, hatirlaticiID: String, gun: Int): PendingIntent {
        val niyet = Intent(baglam, HatirlaticiAlici::class.java).apply {
            action = EYLEM
            putExtra("hatirlaticiID", hatirlaticiID)
            putExtra("gun", gun)
        }
        val istekKodu = "$hatirlaticiID-$gun".hashCode()
        val bayrak = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(baglam, istekKodu, niyet, bayrak)
    }

    // ---------------------------------------------------------------- ateşleme

    /** [HatirlaticiAlici] tarafından, alarm çaldığında çağrılır. */
    fun atesle(baglam: Context, hatirlaticiID: String, gun: Int) {
        val hatirlatici = hatirlaticilariOku(baglam).firstOrNull { it.id == hatirlaticiID } ?: return
        if (!hatirlatici.acik) return
        // Bu alarmın günü hâlâ hatırlatıcının güncel takvimiyle eşleşiyor mu?
        // Eşleşmiyorsa (düzenlenmiş/silinmiş) kendini yeniden kurmadan çıkar —
        // bu, iptal API'si olmadan "eski alarm sönsün" davranışını sağlıyor.
        val gecerli = if (gun == 0) hatirlatici.herGun else !hatirlatici.herGun && gun in hatirlatici.gunler
        if (!gecerli) return

        if (bildirimIzniVarMi(baglam)) bildirimGoster(baglam, hatirlatici)
        alarmKur(baglam, hatirlatici, gun)
    }

    private fun bildirimGoster(baglam: Context, hatirlatici: Hatirlatici) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ActivityCompat.checkSelfPermission(baglam, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) return

        val zikirAdi = hatirlatici.zikirID?.let { zikirAdiBul(baglam, it) }
        val govde = hatirlatici.govde(zikirAdi)

        val acmaNiyeti = baglam.packageManager.getLaunchIntentForPackage(baglam.packageName)
        val icerikNiyeti = acmaNiyeti?.let {
            PendingIntent.getActivity(
                baglam, hatirlatici.id.hashCode(), it,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val bildirim = NotificationCompat.Builder(baglam, KANAL_ID)
            .setSmallIcon(R.drawable.ic_bildirim)
            .setContentTitle(hatirlatici.tur.varsayilanBaslik)
            .setContentText(govde)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .apply { if (icerikNiyeti != null) setContentIntent(icerikNiyeti) }
            .build()

        runCatching { NotificationManagerCompat.from(baglam).notify(hatirlatici.id.hashCode(), bildirim) }
    }

    // ---------------------------------------------------------------- disk okuma

    /**
     * `zikir_verisi.json`'dan yalnızca `"hatirlaticilar"` anahtarını okur.
     * `ZikirDepo`'nun `DiskVerisi`'si `private` olduğundan ve bir
     * `BroadcastReceiver`'ın `AndroidViewModel`'e erişimi olmadığından burada
     * bağımsız, küçük bir okuma yapılıyor.
     */
    fun hatirlaticilariOku(baglam: Context): List<Hatirlatici> {
        val dosya = File(baglam.filesDir, "zikir_verisi.json")
        if (!dosya.exists()) return emptyList()
        val metin = runCatching { dosya.readText() }.getOrNull() ?: return emptyList()
        val kok = runCatching { json.parseToJsonElement(metin).jsonObject }.getOrNull() ?: return emptyList()
        val dizi = kok["hatirlaticilar"]?.jsonArray ?: return emptyList()
        return dizi.mapNotNull { runCatching { json.decodeFromJsonElement<Hatirlatici>(it) }.getOrNull() }
    }

    /** Bir zikrin okunuşunu kimliğinden bulur — önce kullanıcı zikirleri, sonra yerleşikler. */
    fun zikirAdiBul(baglam: Context, zikirID: String): String? {
        val dosya = File(baglam.filesDir, "zikir_verisi.json")
        if (dosya.exists()) {
            val metin = runCatching { dosya.readText() }.getOrNull()
            val kok = metin?.let { runCatching { json.parseToJsonElement(it).jsonObject }.getOrNull() }
            val kullaniciAdi = kok?.get("kullaniciZikirleri")?.jsonArray?.firstNotNullOfOrNull { el ->
                val obj = el.jsonObject
                if (obj["id"]?.jsonPrimitive?.contentOrNull == zikirID) {
                    obj["okunus"]?.jsonPrimitive?.contentOrNull
                } else null
            }
            if (kullaniciAdi != null) return kullaniciAdi
        }

        val icerikMetni = runCatching {
            baglam.assets.open("zikirler.json").bufferedReader().use { it.readText() }
        }.getOrNull() ?: return null
        val icerikKok = runCatching { json.parseToJsonElement(icerikMetni).jsonObject }.getOrNull() ?: return null
        listOf("temel", "esma", "vakit").forEach { anahtar ->
            val bulunan = icerikKok[anahtar]?.jsonArray?.firstNotNullOfOrNull { el ->
                val obj = el.jsonObject
                if (obj["id"]?.jsonPrimitive?.contentOrNull == zikirID) {
                    obj["okunus"]?.jsonPrimitive?.contentOrNull
                } else null
            }
            if (bulunan != null) return bulunan
        }
        return null
    }
}
