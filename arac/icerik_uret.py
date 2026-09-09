#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
iOS Swift kaynaklarından Android'in okuduğu ortak içerik JSON'unu üretir.

    python3 arac/icerik_uret.py

Kaynak:  ../zikir-uygulamasi/Zikir/Veri/*.swift   (tek doğruluk kaynağı)
Hedef :  app/src/main/assets/zikirler.json

İçerik burada elle düzenlenmez. Bir esmânın anlamını düzeltmek ya da yeni zikir
eklemek gerekiyorsa Swift kaynağında yapılır, sonra bu betik yeniden çalıştırılır;
böylece iki uygulama aynı metni gösterir.
"""
import io, json, os, re, sys

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
IOS = os.path.join(os.path.dirname(KOK), "zikir-uygulamasi", "Zikir")
HEDEF = os.path.join(KOK, "app", "src", "main", "assets", "zikirler.json")

# --- Ebced (Swift ve Kotlin motorlarıyla birebir aynı kurallar) ---
TAB = {"ا":1,"ب":2,"ج":3,"د":4,"ه":5,"و":6,"ز":7,"ح":8,"ط":9,"ي":10,"ك":20,"ل":30,
       "م":40,"ن":50,"س":60,"ع":70,"ف":80,"ص":90,"ق":100,"ر":200,"ش":300,"ت":400,
       "ث":500,"خ":600,"ذ":700,"ض":800,"ظ":900,"غ":1000}
NORM = {"أ":"ا","إ":"ا","آ":"ا","ٱ":"ا","ء":"ا","ؤ":"و","ئ":"ي","ى":"ا","ة":"ه",
        "ک":"ك","ی":"ي","ۀ":"ه","ە":"ه"}
DROP = set(range(0x064B, 0x0660)) | {0x0670, 0x0640, 0x200C, 0x200D, 0x200E, 0x200F, 0xFEFF} \
       | set(range(0x06D6, 0x06EE))
ISTISNA = {"الله", "اللهم", "اللهي"}


def kok_kebir(metin):
    t = "".join(NORM.get(c, c) for c in metin if ord(c) not in DROP and NORM.get(c, c) in TAB)
    if t not in ISTISNA and t.startswith("ال") and len(t) > 3:
        t = t[2:]
    return sum(TAB[c] for c in t)


def oku(gorece):
    yol = os.path.join(IOS, gorece)
    if not os.path.exists(yol):
        sys.exit(f"iOS kaynağı bulunamadı: {yol}")
    return io.open(yol, encoding="utf-8").read()


def zikir_alanlari(blok):
    d = {}
    for ad in ("id", "arapca", "okunus", "anlam", "kaynak", "etiket"):
        m = re.search(rf'\b{ad}:\s*"((?:[^"\\]|\\.)*)"', blok)
        if m:
            d[ad] = m.group(1).replace('\\"', '"').replace('\\\\', '\\')
    m = re.search(r'\bhedef:\s*(\d+)', blok)
    d["hedef"] = int(m.group(1)) if m else 0
    m = re.search(r'\bkategori:\s*\.(\w+)', blok)
    d["kategori"] = m.group(1) if m else "temel"
    return d


AYET_DESENI = re.compile(
    r'EsmaAyeti\(sure:\s*(\d+),\s*ayet:\s*(\d+),\s*sureAdi:\s*"((?:[^"\\]|\\.)*)",'
    r'\s*meal:\s*"((?:[^"\\]|\\.)*)"\s*\)'
)


def _swift_cozul(metin):
    return metin.replace('\\"', '"').replace('\\\\', '\\')


def esma_bilgi_uret():
    """`EsmaBilgi.swift`'teki `gecisSayisi` ve `ayetler` sözlüklerini ayrıştırır.

    Regex ile ayrıştırma bilerek tercih edildi (Swift'i çalıştırmadan): metin
    içindeki kaçışlı tırnaklar (`\\"`) ve parantezler (mesela meal metninin
    içinde geçen "(...)") göz önünde bulunduruluyor — sınırlar tırnak
    karakterlerine göre çiziliyor, parantez sayarak değil.
    """
    txt = oku("Veri/EsmaBilgi.swift")

    m = re.search(r'static let gecisSayisi: \[Int: Int\] = \[(.*?)\n    \]', txt, re.S)
    if not m:
        sys.exit("EsmaBilgi.swift: gecisSayisi bulunamadı")
    sayilar = {int(k): int(v) for k, v in re.findall(r'(\d+):\s*(\d+)', m.group(1))}

    m2 = re.search(r'static let ayetler: \[Int: \[EsmaAyeti\]\] = \[(.*?)\n    \]', txt, re.S)
    if not m2:
        sys.exit("EsmaBilgi.swift: ayetler bulunamadı")
    govde = m2.group(1)

    baslangiclar = [(int(mm.group(1)), mm.start(), mm.end())
                    for mm in re.finditer(r'(?<!\d)(\d+):\s*\[', govde)]

    ayetler = {}
    for i, (sira, _bas, basSonu) in enumerate(baslangiclar):
        bitis = baslangiclar[i + 1][1] if i + 1 < len(baslangiclar) else len(govde)
        parca = govde[basSonu:bitis]
        ayetler[sira] = [
            {"sure": int(sure), "ayet": int(ayet), "sureAdi": _swift_cozul(sureAdi),
             "meal": _swift_cozul(meal)}
            for sure, ayet, sureAdi, meal in AYET_DESENI.findall(parca)
        ]

    if len(sayilar) != 99:
        sys.exit(f"gecisSayisi 99 isim içermeli, {len(sayilar)} bulundu")

    esma_bilgi = [
        {"sira": sira, "gecisSayisi": sayilar[sira], "ayetler": ayetler.get(sira, [])}
        for sira in sorted(sayilar)
    ]

    toplam_ayet = sum(len(e["ayetler"]) for e in esma_bilgi)
    if toplam_ayet == 0:
        sys.exit("EsmaBilgi.swift ayrıştırıldı ama hiç âyet bulunamadı — regex bozulmuş olabilir")

    return esma_bilgi


def main():
    esma_ham = re.findall(r'^\s*\("([^"]+)",\s*"([^"]+)",\s*"([^"]*)"\)',
                          oku("Veri/EsmaulHusna.swift"), re.M)
    if len(esma_ham) != 99:
        sys.exit(f"Esmâ sayısı 99 olmalı, {len(esma_ham)} bulundu")

    hazir = oku("Veri/HazirZikirler.swift")
    zikirler = [zikir_alanlari(b) for b in re.findall(r'Zikir\(\s*\n(.*?)\n\s*\)', hazir, re.S)]
    temel = [z for z in zikirler if z["kategori"] == "temel"]
    vakit = [z for z in zikirler if z["kategori"] == "vakit"]

    gun_src = oku("Veri/GunZikirleri.swift")
    gunler = [
        {"gun": int(m.group(1)),
         "zikirIDleri": re.findall(r'"([^"]+)"', m.group(2)),
         "not": m.group(3).replace('\\"', '"')}
        for m in re.finditer(
            r'GunVirdi\(\s*gun:\s*(\d+),\s*zikirIDleri:\s*\[(.*?)\],\s*not:\s*"((?:[^"\\]|\\.)*)"',
            gun_src, re.S)
    ]
    genel = re.search(r'static let genelNot = """\n(.*?)\n\s*"""', gun_src, re.S).group(1)
    genel = re.sub(r'\\\n\s*', ' ', genel).strip()

    esma_bilgi = esma_bilgi_uret()

    cikti = {
        "surum": 1,
        "uretildi": "iOS Swift kaynaklarindan otomatik uretildi — elle duzenleme",
        "esma": [
            {"id": f"esma-{i+1:02d}", "arapca": a, "okunus": o, "anlam": n,
             "hedef": kok_kebir(a), "kategori": "esma", "kaynak": "Tirmizî, Deavât 82",
             "etiket": "", "esmaSirasi": i + 1}
            for i, (a, o, n) in enumerate(esma_ham)
        ],
        "temel": temel,
        "vakit": vakit,
        "gunler": gunler,
        "gunGenelNot": genel,
        "esmaBilgi": esma_bilgi,
    }

    # gün virdlerindeki kimlikler gerçekten var mı?
    kimlikler = {z["id"] for z in cikti["esma"] + temel + vakit}
    for g in gunler:
        for zid in g["zikirIDleri"]:
            if zid not in kimlikler:
                sys.exit(f"Gün {g['gun']}: tanımsız zikir kimliği {zid}")

    os.makedirs(os.path.dirname(HEDEF), exist_ok=True)
    with io.open(HEDEF, "w", encoding="utf-8") as f:
        json.dump(cikti, f, ensure_ascii=False, indent=1)

    toplam_ayet = sum(len(e["ayetler"]) for e in esma_bilgi)
    print(f"{HEDEF}\n  esmâ={len(cikti['esma'])} temel={len(temel)} vakit={len(vakit)} gün={len(gunler)} "
          f"esmâ-âyet={toplam_ayet}")
    for ad, bek in [("Er-Rahmân", 298), ("El-Fettâh", 489), ("Zü'l-Celâli ve'l-İkrâm", 1100)]:
        v = next(e["hedef"] for e in cikti["esma"] if e["okunus"] == ad)
        print(f"  {'OK ' if v == bek else '!! '}{ad}: {v} (beklenen {bek})")

    # EsmaBilgi.swift'teki dokümantasyonda anılan klasik sayılarla çapraz kontrol.
    esma_sayi = {e["sira"]: e["gecisSayisi"] for e in esma_bilgi}
    for sira, isim, bek in [(1, "Er-Rahmân", 57), (63, "El-Kayyûm", 3),
                             (99, "Es-Sabûr", 0)]:
        v = esma_sayi.get(sira)
        print(f"  {'OK ' if v == bek else '!! '}{isim} (#{sira}) geçiş sayısı: {v} (beklenen {bek})")


if __name__ == "__main__":
    main()
