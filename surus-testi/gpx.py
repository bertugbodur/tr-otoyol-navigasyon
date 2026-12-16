"""Faz 4 simüle sürüş: GPX üretimi ve emülatörde oynatma (devir §8 "Simüle sürüş").

İki iş yapar:

  uret   Valhalla (pyvalhalla 3.9.1, Faz 1'in rota karoları) ile test rotalarını hesaplar ve GPX izine çevirir.
         İz, rotanın kendi hızlarıyla (Valhalla manevra süreleri) ve HIZLANDIRMA katı hızlandırılmış zamanla yazılır.
         Sapma izi: araç rotadan bilerek ayrılır (ara noktadan geçen ikinci bir rota) ve sonra hedefe gider.
  betik  Bir GPX'i emülatörde saniyede bir konum veren bir kabuk betiğine çevirir
         (Android'in kendi test sağlayıcısı: `cmd location providers set-test-provider-location`).

Uçlar şehir merkezleri ve kamuya açık yerler (devir §0.8). İzler OSM verisinden türetilir: © OpenStreetMap katkıcıları, ODbL.

Kullanım (Git Bash, $V pyvalhalla kurulu venv):
  $V/Scripts/python surus-testi/gpx.py uret pipeline/work/valhalla/valhalla_tiles.tar surus-testi
  python surus-testi/gpx.py betik surus-testi/1-sehir-ici.gpx > oynat.sh
"""
import json
import math
import sys
from datetime import datetime, timedelta, timezone
from pathlib import Path
from xml.sax.saxutils import escape

# (dosya, ad, [(lon, lat) ...], hızlandırma). Hedef, uygulamada aranınca çıkan ilk sonucun konumu
# (arama-2026-12-14.sqlite): sürüşte hedef uygulamadan seçilir, iz de tam oraya varır.
ROTALAR = [
    ("1-sehir-ici", "İstanbul Taksim → Kadıköy", [(28.9857, 41.0370), (29.024563, 40.991296)], 3),
    ("2-otoyol", "Adana merkez → Mersin merkez (O-51)", [(35.3308, 36.9914), (34.629839, 36.797838)], 6),
    ("3-sehirlerarasi", "İzmir Konak → Manisa merkez", [(27.1287, 38.4189), (27.433397, 38.612579)], 5),
]
# Rotadan sapma: Kızılay → Esenboğa rotası; araç yol boyunca bir noktada rotadan 1 km kadar yana sapar.
SAPMA = ("4-sapma", "Ankara Kızılay → Esenboğa Uluslararası Havalimanı (rotadan sapma)", (32.8541, 39.9208), (32.994806, 40.101082), 3)

BASLANGIC = datetime(2026, 12, 16, 9, 0, 0, tzinfo=timezone.utc)


def polyline6(s):
    """Valhalla polyline (6 ondalık) → [(lat, lon)]."""
    sonuc, i, lat, lon = [], 0, 0, 0
    while i < len(s):
        for eksen in range(2):
            kayma, deger = 0, 0
            while True:
                b = ord(s[i]) - 63
                i += 1
                deger |= (b & 0x1F) << kayma
                kayma += 5
                if b < 0x20:
                    break
            d = ~(deger >> 1) if deger & 1 else deger >> 1
            if eksen == 0:
                lat += d
            else:
                lon += d
        sonuc.append((lat / 1e6, lon / 1e6))
    return sonuc


def metre(a, b):
    r = 6371008.8
    p1, p2 = math.radians(a[0]), math.radians(b[0])
    dp, dl = p2 - p1, math.radians(b[1] - a[1])
    h = math.sin(dp / 2) ** 2 + math.cos(p1) * math.cos(p2) * math.sin(dl / 2) ** 2
    return 2 * r * math.asin(math.sqrt(h))


def rota(actor, noktalar):
    istek = {
        "locations": [{"lon": x, "lat": y, "type": "break" if i in (0, len(noktalar) - 1) else "through"} for i, (x, y) in enumerate(noktalar)],
        "costing": "auto",
        "units": "kilometers",
        "language": "tr-TR",
    }
    return json.loads(actor.route(json.dumps(istek)))["trip"]


def iz(trip):
    """Rota → [(lat, lon, gercek_saniye)]: her köşenin rotanın kendi hızına göre varış zamanı."""
    noktalar, zaman = [], 0.0
    for bacak in trip["legs"]:
        sekil = polyline6(bacak["shape"])
        for m in bacak["maneuvers"]:
            a, b = m["begin_shape_index"], m["end_shape_index"]
            parca = sekil[a:b + 1]
            uzun = sum(metre(parca[k], parca[k + 1]) for k in range(len(parca) - 1))
            hiz = uzun / m["time"] if m["time"] > 0 and uzun > 0 else 10.0
            if not noktalar:
                noktalar.append((*parca[0], zaman))
            for k in range(len(parca) - 1):
                zaman += metre(parca[k], parca[k + 1]) / hiz
                noktalar.append((*parca[k + 1], zaman))
    return noktalar


def ornekle(noktalar, hizlandirma):
    """Saniyede bir örnek (duvar saati); her örnek hizlandirma kadar gerçek saniye ilerler."""
    sonuc, j, t = [], 0, 0.0
    son = noktalar[-1][2]
    while t <= son:
        while j < len(noktalar) - 2 and noktalar[j + 1][2] < t:
            j += 1
        (la1, lo1, t1), (la2, lo2, t2) = noktalar[j], noktalar[j + 1]
        f = 0.0 if t2 == t1 else min(1.0, max(0.0, (t - t1) / (t2 - t1)))
        sonuc.append((la1 + (la2 - la1) * f, lo1 + (lo2 - lo1) * f))
        t += hizlandirma
    sonuc.append(noktalar[-1][:2])
    return sonuc


def gpx_yaz(yol, ad, ornekler, aciklama):
    satirlar = [
        '<?xml version="1.0" encoding="UTF-8"?>',
        '<gpx version="1.1" creator="otoyol surus-testi/gpx.py" xmlns="http://www.topografix.com/GPX/1/1">',
        f"  <metadata><name>{escape(ad)}</name><desc>{escape(aciklama)}</desc>"
        "<copyright author=\"OpenStreetMap katkıcıları\"><license>https://opendatacommons.org/licenses/odbl/</license></copyright></metadata>",
        f"  <trk><name>{escape(ad)}</name><trkseg>",
    ]
    for i, (la, lo) in enumerate(ornekler):
        an = (BASLANGIC + timedelta(seconds=i)).strftime("%Y-%m-%dT%H:%M:%SZ")
        satirlar.append(f'    <trkpt lat="{la:.6f}" lon="{lo:.6f}"><time>{an}</time></trkpt>')
    satirlar += ["  </trkseg></trk>", "</gpx>", ""]
    Path(yol).write_text("\n".join(satirlar), encoding="utf-8")


def sapma_noktasi(trip, oran=0.35, yana=1000.0):
    """Rotanın oran kadarındaki noktadan rotaya dik yana kaydırılmış nokta (lon, lat)."""
    sekil = [p for b in trip["legs"] for p in polyline6(b["shape"])]
    toplam = sum(metre(sekil[k], sekil[k + 1]) for k in range(len(sekil) - 1))
    gidilen, k = 0.0, 0
    while k < len(sekil) - 2 and gidilen + metre(sekil[k], sekil[k + 1]) < toplam * oran:
        gidilen += metre(sekil[k], sekil[k + 1])
        k += 1
    (la1, lo1), (la2, lo2) = sekil[k], sekil[k + 1]
    dy, dx = la2 - la1, (lo2 - lo1) * math.cos(math.radians(la1))
    n = math.hypot(dx, dy) or 1.0
    sx, sy = -dy / n, dx / n  # sola dik birim vektör
    return (lo1 + sx * yana / (111320 * math.cos(math.radians(la1))), la1 + sy * yana / 110540)


def uret(tar, klasor):
    from valhalla import Actor, get_config

    # get_config var olan bir karo klasörü de istiyor; karolar yine de tar'dan okunur.
    actor = Actor(get_config(tile_extract=tar, tile_dir=str(Path(tar).parent / "tiles"), verbose=False))
    Path(klasor).mkdir(parents=True, exist_ok=True)
    ozet = []
    for dosya, ad, noktalar, hiz in ROTALAR:
        trip = rota(actor, noktalar)
        o = ornekle(iz(trip), hiz)
        s = trip["summary"]
        gpx_yaz(Path(klasor) / f"{dosya}.gpx", ad, o, f"{s['length']:.1f} km, {s['time'] / 60:.0f} dk; {hiz}x hızlandırılmış, {len(o)} nokta")
        ozet.append((dosya, s["length"], s["time"] / 60, hiz, len(o)))
    dosya, ad, a, b, hiz = SAPMA
    duz = rota(actor, [a, b])
    d = sapma_noktasi(duz)
    trip = rota(actor, [a, d, b])
    o = ornekle(iz(trip), hiz)
    duz_sekil = [p for bb in duz["legs"] for p in polyline6(bb["shape"])]
    en_uzak = max(min(metre(p, q) for q in duz_sekil) for p in o[::5])
    s = trip["summary"]
    gpx_yaz(Path(klasor) / f"{dosya}.gpx", ad, o,
            f"{s['length']:.1f} km; rotadan en çok {en_uzak:.0f} m uzaklaşır; {hiz}x hızlandırılmış, {len(o)} nokta")
    ozet.append((dosya, s["length"], s["time"] / 60, hiz, len(o)))
    print(f"iz rotadan en çok {en_uzak:.0f} m uzaklaşıyor")
    for x in ozet:
        print("%-16s %6.1f km %5.0f dk  %dx  %4d nokta (%.1f dk oynatma)" % (*x, x[4] / 60))


def betik(gpx):
    import re

    metin = Path(gpx).read_text(encoding="utf-8")
    sys.stdout.reconfigure(newline="\n", encoding="utf-8")  # cihazdaki sh CRLF kabul etmez
    noktalar = re.findall(r'<trkpt lat="([^"]+)" lon="([^"]+)"', metin)
    print("#!/system/bin/sh")
    print("# " + Path(gpx).name + ": saniyede bir konum (Android test sağlayıcısı).")
    for p in ("gps", "fused"):
        print(f"cmd location providers add-test-provider {p} 2>/dev/null; cmd location providers set-test-provider-enabled {p} true")
    for la, lo in noktalar:
        print(f"for p in gps fused; do cmd location providers set-test-provider-location $p --location {la},{lo} --accuracy 5; done; sleep 1")
    # Hedefte duran araç: GPS konum vermeye devam eder (varış için Ferrostar'ın bir konum daha görmesi gerekir).
    la, lo = noktalar[-1]
    print(f"for i in $(seq 1 20); do for p in gps fused; do cmd location providers set-test-provider-location $p --location {la},{lo} --accuracy 5; done; sleep 1; done")
    print('echo "iz bitti"')


if __name__ == "__main__":
    if sys.argv[1] == "uret":
        uret(sys.argv[2], sys.argv[3])
    elif sys.argv[1] == "betik":
        betik(sys.argv[2])
