package com.ozden.zikir.veri

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ozden.zikir.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.ozden.zikir.haptik.Haptik
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Bir artırmanın ardından ne olduğunu bildirir; titreşimi ekran buna göre seçer. */
sealed interface VurusSonucu {
    data object Normal : VurusSonucu
    data class Doruk(val kacinci: Int) : VurusSonucu
    data object Hedef : VurusSonucu
}

/**
 * Kullanıcının yerleşik (kendi eklemediği) bir zikirde değiştirdiği metin
 * alanları. Hedef ayrı tutulur ([DiskVerisi.ozelHedefler]) — bu yalnızca
 * metinler içindir.
 */
@Serializable
data class ZikirDuzenlemesi(
    val arapca: String = "",
    val okunus: String = "",
    val anlam: String = "",
    val kaynak: String = "",
    val etiket: String = "",
    val icsellestirme: String = "",
    /** Ekranlarda [okunus] yerine tercih edilen tam okunuş. */
    val okunusTam: String = "",
    /** Ekranlarda [anlam] yerine tercih edilen tam meal. */
    val meal: String = ""
)

/** Diskteki biçim. */
@Serializable
private data class DiskVerisi(
    val surum: Int = 1,
    val ayarlar: Ayarlar = Ayarlar(),
    val kullaniciZikirleri: List<Zikir> = emptyList(),
    val sayaclar: Map<String, Int> = emptyMap(),
    /** "yyyy-MM-dd" → (zikirID → adet) */
    val gunlukler: Map<String, Map<String, Int>> = emptyMap(),
    val oturumlar: List<Oturum> = emptyList(),
    val gunVirdleri: List<GunVirdi> = emptyList(),
    val favoriler: List<String> = emptyList(),
    val seciliZikirID: String = "temel-subhanallah",
    val ozelHedefler: Map<String, Int> = emptyMap(),
    val ozelDuzenlemeler: Map<String, ZikirDuzenlemesi> = emptyMap(),
    /** Düz hedef listesi. */
    val hedefler: List<Hedef> = emptyList(),
    /** Eski biçim; yalnızca okunup düz listeye taşınır. */
    val hedefKlasorleri: List<HedefKlasoru> = emptyList(),
    val hatirlaticilar: List<Hatirlatici> = emptyList(),
    val virdDurumu: VirdDurumu = VirdDurumu(),
    /** "virdID|yyyy-MM-dd" biçiminde, tamamlanan (vird, gün) anahtarları. */
    val virdTamamlananGunler: List<String> = emptyList(),
    /** Yalnızca dışa aktarılan yedeklerde dolu: "bu yedek ne zaman alınmış". */
    val yedekTarihi: String? = null
)

/** Ayarlar ekranında geri yükleme öncesi kullanıcıya gösterilen özet. */
data class YedekOzeti(
    val alinmaTarihi: String?,
    val genelToplam: Int,
    val gunSayisi: Int,
    val favoriSayisi: Int,
    val kendiZikirSayisi: Int,
    val hedefSayisi: Int,
    val hatirlaticiSayisi: Int,
    val virdGunSayisi: Int
)

class ZikirDepo(uygulama: Application) : AndroidViewModel(uygulama) {

    /** Titreşim motoru. Cihaz yeteneğini çalışma anında yoklar. */
    val haptik = Haptik(uygulama)


    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    private val dosya = File(uygulama.filesDir, "zikir_verisi.json")

    /** assets/zikirler.json — iOS kaynaklarından üretilen ortak içerik. */
    val icerik: Icerik = runCatching {
        uygulama.assets.open("zikirler.json").bufferedReader().use { it.readText() }
            .let { json.decodeFromString<Icerik>(it) }
    }.getOrElse { Icerik() }


    // ---------------------------------------------------------------- durum

    var ayarlar by mutableStateOf(Ayarlar()); private set
    var kullaniciZikirleri by mutableStateOf(emptyList<Zikir>()); private set
    var sayaclar by mutableStateOf(emptyMap<String, Int>()); private set
    var gunlukler by mutableStateOf(emptyMap<String, Map<String, Int>>()); private set
    var oturumlar by mutableStateOf(emptyList<Oturum>()); private set
    var gunVirdleri by mutableStateOf(icerik.gunler); private set
    var favoriler by mutableStateOf(emptySet<String>()); private set
    var seciliZikirID by mutableStateOf("temel-subhanallah"); private set
    var ozelHedefler by mutableStateOf(emptyMap<String, Int>()); private set
    var ozelDuzenlemeler by mutableStateOf(emptyMap<String, ZikirDuzenlemesi>()); private set
    var hedefler by mutableStateOf(emptyList<Hedef>()); private set
    var hatirlaticilar by mutableStateOf(emptyList<Hatirlatici>()); private set
    var virdDurumu by mutableStateOf(VirdDurumu()); private set
    var virdTamamlananGunler by mutableStateOf(emptySet<String>()); private set

    private val oturumBaslangici = mutableMapOf<String, Long>()
    private var kaydetIsi: Job? = null

    init { yukle() }

    // ---------------------------------------------------------------- liste

    /** Yerleşik + kullanıcı zikirleri, kullanıcının hedef düzenlemeleri uygulanmış hâlde. */
    val tumZikirler: List<Zikir>
        get() = (icerik.hepsi + kullaniciZikirleri).map { z ->
            var kopya = ozelHedefler[z.id]?.let { z.copy(hedef = it) } ?: z
            ozelDuzenlemeler[z.id]?.let { d ->
                kopya = kopya.copy(
                    arapca = d.arapca, okunus = d.okunus, anlam = d.anlam,
                    kaynak = d.kaynak, etiket = d.etiket, icsellestirme = d.icsellestirme,
                    okunusTam = d.okunusTam, meal = d.meal
                )
            }
            kopya
        }

    fun zikir(id: String): Zikir? = tumZikirler.firstOrNull { it.id == id }

    val seciliZikir: Zikir
        get() = zikir(seciliZikirID) ?: tumZikirler.firstOrNull()
            ?: Zikir(id = "bos", okunus = "Zikir yok")

    fun zikirler(kategori: ZikirKategori) = tumZikirler.filter { it.kategori == kategori }

    val favoriZikirler: List<Zikir> get() = tumZikirler.filter { it.id in favoriler }

    fun ara(metin: String): List<Zikir> {
        val sorgu = metin.trim().lowercase()
        if (sorgu.isEmpty()) return tumZikirler
        return tumZikirler.filter {
            it.okunus.lowercase().contains(sorgu) ||
                it.anlam.lowercase().contains(sorgu) ||
                it.arapca.contains(sorgu) ||
                it.ebced.toString().contains(sorgu)
        }
    }

    fun seciliyiDegistir(id: String) {
        acikOturumlariKapat()
        seciliZikirID = id
        kaydetGecikmeli()
    }

    // ---------------------------------------------------------------- sayaç

    fun sayac(id: String): Int = sayaclar[id] ?: 0

    fun artir(z: Zikir): VurusSonucu {
        oturumBaslangici.getOrPut(z.id) { System.currentTimeMillis() }

        val yeni = sayac(z.id) + 1
        sayaclar = sayaclar + (z.id to yeni)
        gunlugeEkle(z.id, 1)
        kaydetGecikmeli()

        // Her devir sonunda (100, 200, 300…) — halka baştan dolar.
        if (z.devirBitti(yeni)) {
            oturumuKapat(z)
            if (ayarlar.hedefteOtomatikSifirla) sayaclar = sayaclar + (z.id to 0)
            return VurusSonucu.Hedef
        }
        val aralik = ayarlar.dorukAraligi
        if (aralik > 0 && yeni % aralik == 0) return VurusSonucu.Doruk(yeni / aralik)
        return VurusSonucu.Normal
    }

    fun azalt(z: Zikir): Boolean {
        val mevcut = sayac(z.id)
        if (mevcut <= 0) return false
        sayaclar = sayaclar + (z.id to mevcut - 1)
        gunlugeEkle(z.id, -1)
        kaydetGecikmeli()
        return true
    }

    fun sifirla(z: Zikir) {
        oturumuKapat(z)
        sayaclar = sayaclar + (z.id to 0)
        kaydetGecikmeli()
    }

    fun tumSayaclariSifirla() {
        tumZikirler.filter { sayac(it.id) > 0 }.forEach { oturumuKapat(it) }
        sayaclar = emptyMap()
        kaydetHemen()
    }

    private fun oturumuKapat(z: Zikir) {
        val adet = sayac(z.id)
        if (adet <= 0) { oturumBaslangici.remove(z.id); return }
        val simdi = System.currentTimeMillis()
        oturumlar = (listOf(
            Oturum(
                zikirID = z.id, zikirAdi = z.okunus, adet = adet, hedef = z.hedef,
                baslangic = oturumBaslangici[z.id] ?: simdi, bitis = simdi
            )
        ) + oturumlar).take(300)
        oturumBaslangici.remove(z.id)
    }

    // ---------------------------------------------------------------- sonradan ekleme

    /**
     * Uygulama dışında çekilenleri (tespihle, uygulamayı açmayı unutarak)
     * sonradan kaydeder — iOS'taki `sonradanEkle` ile aynı. Adet seçilen günün
     * kaydına yazılır; istatistik, seri ve Hedeflerim oradan hesaplandığı için
     * kendiliğinden güncellenir. [sayacaEkle] açıksa sayaç da o kadar ilerler.
     * Kayıt, istatistikte ayrı görünsün ve geri alınabilsin diye `elle`
     * işaretli bir oturum olarak da tutulur.
     */
    fun sonradanEkle(z: Zikir, adet: Int, tarih: LocalDate, sayacaEkle: Boolean) {
        if (adet <= 0) return
        val a = anahtar(tarih)
        val gun = gunlukler[a] ?: emptyMap()
        gunlukler = gunlukler + (a to (gun + (z.id to ((gun[z.id] ?: 0) + adet))))
        if (sayacaEkle) sayaclar = sayaclar + (z.id to (sayac(z.id) + adet))

        val an = if (tarih == LocalDate.now()) System.currentTimeMillis()
            else tarih.atTime(12, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val kayit = Oturum(
            zikirID = z.id, zikirAdi = z.okunus, adet = adet, hedef = z.hedef,
            baslangic = an, bitis = an, elle = true, sayacaEklendi = sayacaEkle
        )
        // Liste yeniden eskiye; geçmiş bir güne eklenen kayıt kendi yerine girer.
        val yer = oturumlar.indexOfFirst { it.bitis < an }.let { if (it < 0) oturumlar.size else it }
        oturumlar = (oturumlar.subList(0, yer) + kayit + oturumlar.subList(yer, oturumlar.size)).take(300)
        kaydetGecikmeli()
    }

    /** Sonradan eklenmiş bir kaydı geri alır: o günün toplamından ve
     *  (eklenirken işlendiyse) sayaçtan düşer. */
    fun elleKaydiSil(kayit: Oturum) {
        if (!kayit.elle || oturumlar.none { it.id == kayit.id }) return
        val tarih = java.time.Instant.ofEpochMilli(kayit.bitis).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
        val a = anahtar(tarih)
        val gun = gunlukler[a] ?: emptyMap()
        gunlukler = gunlukler + (a to (gun + (kayit.zikirID to ((gun[kayit.zikirID] ?: 0) - kayit.adet).coerceAtLeast(0))))
        if (kayit.sayacaEklendi) {
            sayaclar = sayaclar + (kayit.zikirID to (sayac(kayit.zikirID) - kayit.adet).coerceAtLeast(0))
        }
        oturumlar = oturumlar.filterNot { it.id == kayit.id }
        kaydetGecikmeli()
    }

    fun acikOturumlariKapat() {
        oturumBaslangici.keys.toList().forEach { id -> zikir(id)?.let { oturumuKapat(it) } }
        kaydetHemen()
    }

    // ---------------------------------------------------------------- hedef

    fun hedefBelirle(z: Zikir, hedef: Int) {
        val temiz = hedef.coerceAtLeast(0)
        if (z.kullaniciZikri) {
            kullaniciZikirleri = kullaniciZikirleri.map { if (it.id == z.id) it.copy(hedef = temiz) else it }
        } else {
            ozelHedefler = ozelHedefler + (z.id to temiz)
        }
        kaydetGecikmeli()
    }

    fun hedefiVarsayilanaDondur(z: Zikir) {
        ozelHedefler = ozelHedefler - z.id
        kaydetGecikmeli()
    }

    // ---------------------------------------------------------------- hedeflerim

    /**
     * Bir hedefin dönem sınırları içindeki toplamı. Ayrı bir sayaç tutulmuyor —
     * zaten kaydedilen [gunlukler]'den o dönem için toplanıyor. Böylece zikri
     * nereden çekersen çek (sayaç, gün virdi, ileride vird/zen/otomatik),
     * hedefe işliyor. Hafta ISO-8601'e göre (Pazartesi başlangıçlı).
     */
    fun donemToplami(zikirID: String, duzen: HedefDuzeni): Int {
        val bugun = LocalDate.now()
        val alan = java.time.temporal.WeekFields.ISO
        return gunlukler.entries.sumOf { (tarihMetni, gun) ->
            val tarih = runCatching { LocalDate.parse(tarihMetni, gunBicimi) }.getOrNull()
                ?: return@sumOf 0
            val icinde = when (duzen) {
                HedefDuzeni.GUN -> tarih == bugun
                HedefDuzeni.HAFTA ->
                    tarih.get(alan.weekBasedYear()) == bugun.get(alan.weekBasedYear()) &&
                        tarih.get(alan.weekOfWeekBasedYear()) == bugun.get(alan.weekOfWeekBasedYear())
                HedefDuzeni.AY -> tarih.year == bugun.year && tarih.monthValue == bugun.monthValue
                HedefDuzeni.YIL -> tarih.year == bugun.year
            }
            if (icinde) gun[zikirID] ?: 0 else 0
        }
    }

    fun hedefEkle(zikirID: String, adet: Int, duzen: HedefDuzeni) {
        hedefler = hedefler + Hedef(zikirID = zikirID, adet = adet, duzen = duzen)
        kaydetGecikmeli()
    }

    fun hedefSil(hedefID: String) {
        hedefler = hedefler.filterNot { it.id == hedefID }
        kaydetGecikmeli()
    }

    fun hedefGuncelle(hedefID: String, adet: Int, duzen: HedefDuzeni) {
        hedefler = hedefler.map {
            if (it.id == hedefID) it.copy(adet = adet, duzen = duzen) else it
        }
        kaydetGecikmeli()
    }

    // ---------------------------------------------------------------- hatırlatıcılar

    private val hatirlaticiSirasi = compareBy<Hatirlatici>({ it.saat }, { it.dakika })

    fun hatirlaticiEkle(h: Hatirlatici) {
        hatirlaticilar = (hatirlaticilar + h).sortedWith(hatirlaticiSirasi)
        kaydetHemen()
    }

    fun hatirlaticiGuncelle(h: Hatirlatici) {
        hatirlaticilar = hatirlaticilar.map { if (it.id == h.id) h else it }.sortedWith(hatirlaticiSirasi)
        kaydetHemen()
    }

    fun hatirlaticiSil(h: Hatirlatici) {
        hatirlaticilar = hatirlaticilar.filterNot { it.id == h.id }
        kaydetHemen()
    }

    // ---------------------------------------------------------------- kullanıcı zikirleri

    fun ekle(z: Zikir) { kullaniciZikirleri = kullaniciZikirleri + z; kaydetGecikmeli() }

    /**
     * Var olan bir zikri günceller. Kullanıcının kendi zikriyse doğrudan
     * listede değişir; yerleşik bir zikirse [ozelDuzenlemeler]'e bir
     * düzenleme olarak yazılır — kaynak koddaki tanım hiç değişmez.
     */
    fun guncelle(z: Zikir) {
        if (z.kullaniciZikri) {
            kullaniciZikirleri = kullaniciZikirleri.map { if (it.id == z.id) z else it }
        } else {
            ozelHedefler = ozelHedefler + (z.id to z.hedef)
            ozelDuzenlemeler = ozelDuzenlemeler + (z.id to ZikirDuzenlemesi(
                arapca = z.arapca, okunus = z.okunus, anlam = z.anlam,
                kaynak = z.kaynak, etiket = z.etiket, icsellestirme = z.icsellestirme,
                okunusTam = z.okunusTam, meal = z.meal
            ))
        }
        kaydetGecikmeli()
    }

    /** Yerleşik bir zikrin metin ve hedef düzenlemesini siler; orijinal tanımına döner. */
    fun zikirDuzenlemesiniSil(z: Zikir) {
        ozelDuzenlemeler = ozelDuzenlemeler - z.id
        ozelHedefler = ozelHedefler - z.id
        kaydetGecikmeli()
    }

    fun sil(z: Zikir) {
        kullaniciZikirleri = kullaniciZikirleri.filterNot { it.id == z.id }
        sayaclar = sayaclar - z.id
        favoriler = favoriler - z.id
        gunVirdleri = gunVirdleri.map { it.copy(zikirIDleri = it.zikirIDleri.filterNot { x -> x == z.id }) }
        if (seciliZikirID == z.id) seciliZikirID = icerik.temel.firstOrNull()?.id ?: seciliZikirID
        kaydetHemen()
    }

    fun favoriDegistir(z: Zikir) {
        favoriler = if (z.id in favoriler) favoriler - z.id else favoriler + z.id
        kaydetGecikmeli()
    }

    // ---------------------------------------------------------------- gün virdi

    fun virt(gun: Int): GunVirdi = gunVirdleri.firstOrNull { it.gun == gun } ?: GunVirdi(gun)

    fun bugunkuGun(): Int {
        // java.time: Pazartesi=1 … Pazar=7. Uygulama Pazar=1 kullanıyor.
        val gun = LocalDate.now().dayOfWeek.value
        return if (gun == 7) 1 else gun + 1
    }

    fun virdeEkle(gun: Int, zikirID: String) {
        gunVirdleri = gunVirdleri.map {
            if (it.gun == gun && zikirID !in it.zikirIDleri) it.copy(zikirIDleri = it.zikirIDleri + zikirID) else it
        }
        kaydetGecikmeli()
    }

    fun virttenCikar(gun: Int, zikirID: String) {
        gunVirdleri = gunVirdleri.map {
            if (it.gun == gun) it.copy(zikirIDleri = it.zikirIDleri.filterNot { x -> x == zikirID }) else it
        }
        kaydetGecikmeli()
    }

    fun virdiVarsayilanaDondur() { gunVirdleri = icerik.gunler; kaydetHemen() }

    // ---------------------------------------------------------------- vird

    /** Şu an takip edilen vird. */
    val aktifVird: Vird
        get() = icerik.virdler.firstOrNull { it.id == virdDurumu.virdID }
            ?: icerik.virdler.firstOrNull()
            ?: Vird(id = "yok", baslik = "Vird yok")

    /** Seçilebilecek bütün virdler. */
    val virdListesi: List<Vird> get() = icerik.virdler

    private fun virdGunAnahtari(virdID: String, tarih: LocalDate = LocalDate.now()): String =
        "$virdID|${anahtar(tarih)}"

    /**
     * Farklı bir virde geçer; o virdin bugünkü ilerlemesi sıfırdan başlar
     * (daha önce bugün tamamlanmışsa tamamlandı ekranı gösterilir).
     */
    fun virdSec(id: String) {
        if (id == virdDurumu.virdID || icerik.virdler.none { it.id == id }) return
        val bugun = anahtar()
        virdDurumu = VirdDurumu(
            virdID = id, gun = bugun, adimIndeksi = 0, adimSayaci = 0,
            tamamlandi = virdGunAnahtari(id) in virdTamamlananGunler
        )
        kaydetHemen()
    }

    /** Gün değiştiyse ilerlemeyi başa alır. Vird ekranı açılırken çağrılır. */
    fun virdiHazirla() {
        val bugun = anahtar()
        if (virdDurumu.gun == bugun) return
        virdDurumu = VirdDurumu(
            virdID = virdDurumu.virdID, gun = bugun, adimIndeksi = 0, adimSayaci = 0, tamamlandi = false
        )
        kaydetGecikmeli()
    }

    /** Üzerinde bulunulan adım. */
    val virdAdimi: VirdAdimi? get() = aktifVird.adim(virdDurumu.adimIndeksi)

    val virdBugunTamam: Boolean get() = virdGunAnahtari(virdDurumu.virdID) in virdTamamlananGunler

    /** Verilen vird bugün tamamlandı mı — vird listesinde her satır için. */
    fun virdTamamMi(virdID: String): Boolean = virdGunAnahtari(virdID) in virdTamamlananGunler

    /** Bugün virdde okunan toplam adet (tamamlanan adımlar + o anki sayaç). */
    val virdOkunanToplam: Int
        get() = aktifVird.adimOncesiToplam(virdDurumu.adimIndeksi) + virdDurumu.adimSayaci

    val virdIlerlemeOrani: Float
        get() {
            val toplam = aktifVird.toplamAdet
            if (toplam <= 0) return 0f
            return (virdOkunanToplam.toFloat() / toplam).coerceIn(0f, 1f)
        }

    /**
     * Vird adımını bir artırır. Sayım, adımın bağlı olduğu zikirin günlük
     * toplamına da işlenir; böylece vird dışında tutulanlarla aynı yerde birikir.
     */
    fun virdArtir(): VurusSonucu {
        val adim = virdAdimi ?: return VurusSonucu.Normal
        val yeni = virdDurumu.adimSayaci + 1
        virdDurumu = virdDurumu.copy(adimSayaci = yeni)
        adim.zikirID?.let { gunlugeEkle(it, 1) }
        kaydetGecikmeli()

        if (yeni >= adim.adet) return VurusSonucu.Hedef
        val aralik = ayarlar.dorukAraligi
        if (aralik > 0 && yeni % aralik == 0) return VurusSonucu.Doruk(yeni / aralik)
        return VurusSonucu.Normal
    }

    fun virdAzalt(): Boolean {
        val adim = virdAdimi ?: return false
        if (virdDurumu.adimSayaci <= 0) return false
        virdDurumu = virdDurumu.copy(adimSayaci = virdDurumu.adimSayaci - 1)
        adim.zikirID?.let { gunlugeEkle(it, -1) }
        kaydetGecikmeli()
        return true
    }

    /** Sonraki adıma geçer. Son adımdaysa virdi tamamlar. */
    fun virdSonraki() {
        val sonIndeks = aktifVird.adimSayisi - 1
        if (virdDurumu.adimIndeksi >= sonIndeks) {
            virdTamamla()
        } else {
            virdDurumu = virdDurumu.copy(adimIndeksi = virdDurumu.adimIndeksi + 1, adimSayaci = 0)
            kaydetGecikmeli()
        }
    }

    fun virdOnceki() {
        if (virdDurumu.adimIndeksi <= 0) return
        virdDurumu = virdDurumu.copy(
            adimIndeksi = virdDurumu.adimIndeksi - 1, adimSayaci = 0, tamamlandi = false
        )
        kaydetGecikmeli()
    }

    fun virdAdimaGit(indeks: Int) {
        if (indeks < 0 || indeks >= aktifVird.adimSayisi) return
        virdDurumu = virdDurumu.copy(adimIndeksi = indeks, adimSayaci = 0)
        kaydetGecikmeli()
    }

    private fun virdTamamla() {
        virdDurumu = virdDurumu.copy(tamamlandi = true)
        virdTamamlananGunler = virdTamamlananGunler + virdGunAnahtari(virdDurumu.virdID)
        kaydetHemen()
    }

    /** Bugünkü ilerlemeyi başa alır (tamamlanan günler silinmez). */
    fun virdSifirla() {
        virdDurumu = VirdDurumu(
            virdID = virdDurumu.virdID, gun = anahtar(), adimIndeksi = 0, adimSayaci = 0, tamamlandi = false
        )
        kaydetHemen()
    }

    /**
     * Virdin kesintisiz tamamlandığı gün sayısı. Metnin kendi vurgusu: semere
     * adette değil devamdadır.
     */
    val virdSerisi: Int
        get() {
            var gun = LocalDate.now()
            if (virdGunAnahtari(virdDurumu.virdID, gun) !in virdTamamlananGunler) gun = gun.minusDays(1)
            var sayi = 0
            while (virdGunAnahtari(virdDurumu.virdID, gun) in virdTamamlananGunler) {
                sayi++; gun = gun.minusDays(1)
            }
            return sayi
        }

    /** Son `gunSayisi` günün hangilerinde vird tamamlandı — küçük şerit için. */
    fun virdSonGunler(gunSayisi: Int = 30): List<Pair<LocalDate, Boolean>> {
        val bugun = LocalDate.now()
        return (gunSayisi - 1 downTo 0).map { geri ->
            val t = bugun.minusDays(geri.toLong())
            t to (virdGunAnahtari(virdDurumu.virdID, t) in virdTamamlananGunler)
        }
    }

    // ---------------------------------------------------------------- istatistik

    private val gunBicimi: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    private fun anahtar(tarih: LocalDate = LocalDate.now()): String = tarih.format(gunBicimi)

    private fun gunlugeEkle(zikirID: String, adet: Int) {
        val a = anahtar()
        val gun = gunlukler[a] ?: emptyMap()
        val yeni = ((gun[zikirID] ?: 0) + adet).coerceAtLeast(0)
        gunlukler = gunlukler + (a to (gun + (zikirID to yeni)))
    }

    fun gunToplami(tarih: LocalDate): Int = (gunlukler[anahtar(tarih)] ?: emptyMap()).values.sum()

    val bugunToplami: Int get() = gunToplami(LocalDate.now())

    /** Bugün, tek bir zikir için çekilen adet. */
    fun bugunToplami(zikirID: String): Int = (gunlukler[anahtar()] ?: emptyMap())[zikirID] ?: 0

    val genelToplam: Int get() = gunlukler.values.sumOf { it.values.sum() }

    /** Son `gunSayisi` gün için (tarih, adet) — eskiden yeniye. */
    fun sonGunler(gunSayisi: Int): List<Pair<LocalDate, Int>> {
        val bugun = LocalDate.now()
        return (gunSayisi - 1 downTo 0).map { geri ->
            val t = bugun.minusDays(geri.toLong())
            t to gunToplami(t)
        }
    }

    fun araToplam(gunSayisi: Int): Int = sonGunler(gunSayisi).sumOf { it.second }

    /** Kesintisiz zikir çekilen gün sayısı (bugün boşsa dünden geriye bakar). */
    val seri: Int
        get() {
            var gun = LocalDate.now()
            if (gunToplami(gun) == 0) gun = gun.minusDays(1)
            var sayi = 0
            while (gunToplami(gun) > 0) { sayi++; gun = gun.minusDays(1) }
            return sayi
        }

    val enUzunSeri: Int
        get() {
            val gunler = gunlukler.filterValues { it.values.sum() > 0 }.keys
                .mapNotNull { runCatching { LocalDate.parse(it, gunBicimi) }.getOrNull() }
                .sorted()
            if (gunler.isEmpty()) return 0
            var enUzun = 1
            var mevcut = 1
            for (i in 1 until gunler.size) {
                val fark = java.time.temporal.ChronoUnit.DAYS.between(gunler[i - 1], gunler[i])
                if (fark == 1L) {
                    mevcut++
                    enUzun = maxOf(enUzun, mevcut)
                } else if (fark > 1L) {
                    mevcut = 1
                }
            }
            return enUzun
        }

    /** Zikir bazında toplam dağılım — çoktan aza. */
    fun dagilim(sonGunSayisi: Int? = null): List<Pair<Zikir, Int>> {
        val anahtarlar = sonGunSayisi?.let { sonGunler(it).map { p -> anahtar(p.first) } } ?: gunlukler.keys.toList()
        val toplamlar = mutableMapOf<String, Int>()
        anahtarlar.forEach { a ->
            (gunlukler[a] ?: emptyMap()).forEach { (id, adet) -> toplamlar[id] = (toplamlar[id] ?: 0) + adet }
        }
        return toplamlar.mapNotNull { (id, adet) ->
            if (adet <= 0) null else zikir(id)?.let { it to adet }
        }.sortedByDescending { it.second }
    }

    fun istatistikleriSil() {
        gunlukler = emptyMap(); oturumlar = emptyList(); sayaclar = emptyMap()
        kaydetHemen()
    }

    // ---------------------------------------------------------------- ayarlar

    fun ayarlariGuncelle(donustur: (Ayarlar) -> Ayarlar) {
        ayarlar = donustur(ayarlar)
        kaydetGecikmeli()
    }

    // ---------------------------------------------------------------- kalıcılık

    private fun yukle() {
        if (!dosya.exists()) return
        val metin = runCatching { dosya.readText() }.getOrNull() ?: return
        val disk = runCatching { json.decodeFromString<DiskVerisi>(metin) }.getOrElse {
            // Kayıt bozulmuş: üzerine yazılmadan önce bir kenara alınır. Varsayılanlarla
            // devam edilir ama veri sessizce kaybolmaz — bir sonraki "Yedekten geri yükle"
            // ile elle kurtarılabilir.
            runCatching { File(dosya.parentFile, "zikir_verisi-kurtarma.json").writeText(metin) }
            return
        }

        uygula(disk)
    }

    /** `yukle()` ve "üzerine yaz" geri yüklemesi ortak bu işlevi kullanır. */
    private fun uygula(disk: DiskVerisi) {
        ayarlar = disk.ayarlar
        kullaniciZikirleri = disk.kullaniciZikirleri
        sayaclar = disk.sayaclar
        gunlukler = disk.gunlukler
        oturumlar = disk.oturumlar
        gunVirdleri = disk.gunVirdleri.ifEmpty { icerik.gunler }
        favoriler = disk.favoriler.toSet()
        seciliZikirID = disk.seciliZikirID
        ozelHedefler = disk.ozelHedefler
        ozelDuzenlemeler = disk.ozelDuzenlemeler
        // Eski klasörlü kayıtlar düz listeye taşınır; klasör katmanı kaldırıldı.
        hedefler = disk.hedefler + disk.hedefKlasorleri.flatMap { it.hedefler }
        hatirlaticilar = disk.hatirlaticilar
        virdDurumu = disk.virdDurumu
        virdTamamlananGunler = disk.virdTamamlananGunler.toSet()
    }

    private fun anlikGoruntu() = DiskVerisi(
        ayarlar = ayarlar,
        kullaniciZikirleri = kullaniciZikirleri,
        sayaclar = sayaclar,
        gunlukler = gunlukler,
        oturumlar = oturumlar,
        gunVirdleri = gunVirdleri,
        favoriler = favoriler.toList(),
        seciliZikirID = seciliZikirID,
        ozelHedefler = ozelHedefler,
        ozelDuzenlemeler = ozelDuzenlemeler,
        hedefler = hedefler,
        hatirlaticilar = hatirlaticilar,
        virdDurumu = virdDurumu,
        virdTamamlananGunler = virdTamamlananGunler.toList()
    )

    /** Her vuruşta diske yazmamak için ~1,2 saniyelik gecikmeli kayıt. */
    private fun kaydetGecikmeli() {
        kaydetIsi?.cancel()
        val veri = anlikGoruntu()
        kaydetIsi = viewModelScope.launch {
            delay(1200)
            diskeYaz(veri)
        }
    }

    /** Uygulama arka plana geçerken / ekrandan çıkarken. */
    fun kaydetHemen() {
        kaydetIsi?.cancel()
        val veri = anlikGoruntu()
        viewModelScope.launch { diskeYaz(veri) }
    }

    private suspend fun diskeYaz(veri: DiskVerisi) = withContext(Dispatchers.IO) {
        runCatching {
            val gecici = File(dosya.parentFile, "${dosya.name}.tmp")
            gecici.writeText(json.encodeToString(DiskVerisi.serializer(), veri))
            gecici.renameTo(dosya)
        }
    }

    // ---------------------------------------------------------------- yedekleme

    private val yedekTarihiBicimi = DateTimeFormatter.ofPattern("d MMMM yyyy, HH:mm", Locale("tr"))

    /** Dışa aktarma ekranının paylaşacağı JSON metni. */
    fun yedekJsonUret(): String {
        val veri = anlikGoruntu().copy(yedekTarihi = LocalDateTime.now().format(yedekTarihiBicimi))
        return json.encodeToString(DiskVerisi.serializer(), veri)
    }

    /** Geri yükleme onay ekranı için: uygulamadan önce özet çıkarır. Geçersiz JSON'da null döner. */
    fun yedekOzetiCikar(icerikJson: String): YedekOzeti? = runCatching {
        val disk = json.decodeFromString<DiskVerisi>(icerikJson)
        YedekOzeti(
            alinmaTarihi = disk.yedekTarihi,
            genelToplam = disk.gunlukler.values.sumOf { g -> g.values.sum() },
            gunSayisi = disk.gunlukler.size,
            favoriSayisi = disk.favoriler.size,
            kendiZikirSayisi = disk.kullaniciZikirleri.size,
            hedefSayisi = disk.hedefler.size + disk.hedefKlasorleri.sumOf { it.hedefler.size },
            hatirlaticiSayisi = disk.hatirlaticilar.size,
            virdGunSayisi = disk.virdTamamlananGunler.size
        )
    }.getOrNull()

    /**
     * Yedeği uygular. `birlestir = false` ise cihazdaki her şeyin yerini yedekteki
     * alır. `birlestir = true` ise hiçbir şey silinmez — bkz. [birlestirilen].
     * Geçersiz JSON'da `false` döner, hiçbir şey değişmez.
     */
    fun yedegiUygula(icerikJson: String, birlestir: Boolean): Boolean {
        val disk = runCatching { json.decodeFromString<DiskVerisi>(icerikJson) }.getOrNull() ?: return false
        acikOturumlariKapat()
        if (birlestir) birlestirilen(disk) else uygula(disk)
        kaydetHemen()
        return true
    }

    /**
     * Birleştirirken hiçbir şey silinmez: sayaç ve gün kayıtlarında aynı anahtarda
     * *büyük olan* alınır (aynı yedeği iki kez yüklemek sayıyı şişirmesin diye),
     * oturumlar kimliğe göre tekilleştirilir, favoriler ve kendi zikirlerin
     * birleştirilir, gün virdi atamaları toplanır (çıkarılan bir zikir geri
     * gelmez, yalnızca eklenir). Ayarlar, seçili zikir ve özel hedefler bu
     * cihazınki kalır — birleştirme geçmişi kurtarmak içindir, tercihleri
     * devralmak için değil.
     */
    private fun birlestirilen(disk: DiskVerisi) {
        sayaclar = (sayaclar.keys + disk.sayaclar.keys).associateWith { id ->
            maxOf(sayaclar[id] ?: 0, disk.sayaclar[id] ?: 0)
        }

        gunlukler = (gunlukler.keys + disk.gunlukler.keys).associateWith { gun ->
            val yerel = gunlukler[gun] ?: emptyMap()
            val gelen = disk.gunlukler[gun] ?: emptyMap()
            (yerel.keys + gelen.keys).associateWith { id -> maxOf(yerel[id] ?: 0, gelen[id] ?: 0) }
        }

        val mevcutOturumIDleri = oturumlar.map { it.id }.toSet()
        oturumlar = (oturumlar + disk.oturumlar.filter { it.id !in mevcutOturumIDleri })
            .sortedByDescending { it.bitis }.take(300)

        favoriler = favoriler + disk.favoriler

        val mevcutZikirIDleri = kullaniciZikirleri.map { it.id }.toSet()
        kullaniciZikirleri = kullaniciZikirleri + disk.kullaniciZikirleri.filter { it.id !in mevcutZikirIDleri }

        gunVirdleri = gunVirdleri.map { yerel ->
            val gelen = disk.gunVirdleri.firstOrNull { it.gun == yerel.gun } ?: return@map yerel
            yerel.copy(zikirIDleri = (yerel.zikirIDleri + gelen.zikirIDleri).distinct())
        }

        // Hedefler: kimliğe göre eksik olanlar eklenir.
        val mevcutHedefIDleri = hedefler.map { it.id }.toSet()
        val gelenHedefler = disk.hedefler + disk.hedefKlasorleri.flatMap { it.hedefler }
        hedefler = hedefler + gelenHedefler.filter { it.id !in mevcutHedefIDleri }

        // Hatırlatıcılar: kimliği eşleşen bu cihazdaki hâliyle kalır (birleştirme
        // geçmişi kurtarmak içindir, cihazdaki hatırlatma ayarlarının üzerine
        // yazmak için değil) — yalnızca yedekte olup burada olmayanlar eklenir.
        val mevcutHatirlaticiIDleri = hatirlaticilar.map { it.id }.toSet()
        hatirlaticilar = (hatirlaticilar + disk.hatirlaticilar.filter { it.id !in mevcutHatirlaticiIDleri })
            .sortedWith(hatirlaticiSirasi)

        // virdDurumu (bugünkü ilerleme) bilerek dokunulmuyor — cihazdaki kalır, aynı
        // gerekçeyle: birleştirme geçmişi kurtarmak içindir, o anki ilerlemenin üzerine
        // yazmak için değil. Tamamlanan günler ise yalnızca birikir, hiçbiri silinmez.
        virdTamamlananGunler = virdTamamlananGunler + disk.virdTamamlananGunler
    }
}
