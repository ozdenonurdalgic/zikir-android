package com.ozden.zikir.bildirim

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.ozden.zikir.AnaEtkinlik
import com.ozden.zikir.R

/**
 * Metronomun arka planda (telefon kilitliyken, başka uygulamadayken) sürmesi.
 *
 * Ritmin kendisi hâlâ metronom ekranındaki [com.ozden.zikir.gorunum.Ritim]'de
 * çalışıyor; bu hizmet onun **ölmemesini** sağlıyor:
 *
 * - **Ön plan hizmeti** olarak süreç "görünür iş yapıyor" sayılır; sistem
 *   onu öldürmez, arka plandaki uygulamalara getirilen titreşim kısıtı da
 *   ona uygulanmaz — ses de titreşim de sürer.
 * - **Kısmi uyanıklık kilidi** (`PARTIAL_WAKE_LOCK`): ekran kapanınca işlemci
 *   uykuya dalıp vuruşları geciktirmesin. Ritmin 45 dakikalık güvenlik
 *   sınırına bir pay eklenmiş süreyle alınır; unutulsa bile kendiliğinden
 *   bırakılır.
 * - Bildirim çubuğunda zikrin adı, sayı ve **Durdur** düğmesi durur.
 *
 * Xiaomi/Redmi gibi pil yönetimi agresif telefonlarda uygulamanın pil ayarı
 * "Kısıtlama yok" değilse sistem hizmeti yine de kapatabilir.
 */
class MetronomHizmeti : Service() {

    companion object {
        private const val KANAL_ID = "metronom"
        private const val BILDIRIM_ID = 7331
        private const val EYLEM_DURDUR = "com.ozden.zikir.METRONOM_DURDUR"
        private const val KILIT_SURESI_MS = 50L * 60 * 1000

        /** Bildirimdeki Durdur düğmesine basılınca çağrılır; metronom ekranı bağlar. */
        var durdurIstegi: (() -> Unit)? = null

        private var ornek: MetronomHizmeti? = null

        /** Metronom şu an arka planda sürüyor mu — fon sesi o zaman susmasın. */
        val calisiyor: Boolean get() = ornek != null
        private var baslik = "Tesbih"
        private var altSatir = ""
        private var sonGuncellemeMs = 0L

        fun baslat(baglam: Context, baslik: String, altSatir: String) {
            this.baslik = baslik
            this.altSatir = altSatir
            ContextCompat.startForegroundService(baglam, Intent(baglam, MetronomHizmeti::class.java))
        }

        fun durdur(baglam: Context) {
            baglam.stopService(Intent(baglam, MetronomHizmeti::class.java))
        }

        /**
         * Her vuruşta çağrılır. Sistem sık bildirim güncellemesini kısıyor
         * (saniyede birkaç), bu yüzden en fazla saniyede bir yenilenir.
         */
        fun guncelle(baslik: String, altSatir: String) {
            this.baslik = baslik
            this.altSatir = altSatir
            val simdi = SystemClock.elapsedRealtime()
            if (simdi - sonGuncellemeMs < 1000) return
            sonGuncellemeMs = simdi
            ornek?.bildirimiYenile()
        }
    }

    private var kilit: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ornek = this
        kanalOlustur()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == EYLEM_DURDUR) {
            durdurIstegi?.invoke()
            stopSelf()
            return START_NOT_STICKY
        }

        val tur = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
        ServiceCompat.startForeground(this, BILDIRIM_ID, bildirim(), tur)

        if (kilit == null) {
            kilit = getSystemService(PowerManager::class.java)
                ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Tesbih:Metronom")
                ?.apply {
                    setReferenceCounted(false)
                    acquire(KILIT_SURESI_MS)
                }
        }
        // Süreç ölürse kendiliğinden yeniden başlamasın: ritim zaten gitmiş olur.
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        kilit?.let { if (it.isHeld) it.release() }
        kilit = null
        if (ornek === this) ornek = null
        super.onDestroy()
    }

    private fun bildirimiYenile() {
        getSystemService(NotificationManager::class.java)?.notify(BILDIRIM_ID, bildirim())
    }

    private fun bildirim(): Notification {
        val ac = PendingIntent.getActivity(
            this, 0,
            Intent(this, AnaEtkinlik::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val durdur = PendingIntent.getService(
            this, 1,
            Intent(this, MetronomHizmeti::class.java).setAction(EYLEM_DURDUR),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, KANAL_ID)
            .setSmallIcon(R.drawable.ic_bildirim)
            .setContentTitle(baslik)
            .setContentText(altSatir)
            .setContentIntent(ac)
            .addAction(0, "Durdur", durdur)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    private fun kanalOlustur() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val kanal = NotificationChannel(KANAL_ID, "Metronom", NotificationManager.IMPORTANCE_LOW).apply {
            description = "Metronom arka planda çalışırken sayıyı ve durdur düğmesini gösterir."
            setShowBadge(false)
        }
        getSystemService(NotificationManager::class.java)?.createNotificationChannel(kanal)
    }
}
