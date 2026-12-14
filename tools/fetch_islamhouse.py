#!/usr/bin/env python3
"""Rebuilds the IslamHouse content bundled in the app. Run it again before every release (IslamHouse asks for the latest copy).

  HadeethEnc.com  -> app/src/main/assets/hadith.json        (hadith + full explanation + lessons, text untouched)
  QuranEnc.com    -> app/src/main/assets/tafsir_muyassar.json (Tafsir al-Muyassar for the ayat shown on the ayah card)
                  -> app/src/main/assets/kahf.json           (Surat al-Kahf, Hafs text, for the Friday reader)
  everyayah.com   -> app/src/main/assets/kahf_audio/*.mp3    (Surat al-Kahf recitation, Sheikh Ali al-Hudhaify, 32 kbps, 110 files, about 7 MB; bundled so it works offline)
  Also adds "s" (sura), "a"/"b" (first/last ayah) to assets/ayat.json; the "t" text is never changed.

Usage: python3 -I tools/fetch_islamhouse.py   (about 3 requests to HadeethEnc and 1 per sura to QuranEnc, with pauses)
"""
import csv, io, json, re, sys, time, urllib.request
from pathlib import Path

ASSETS = Path(__file__).resolve().parent.parent / "app/src/main/assets"
UA = {"User-Agent": "islamic-tv-launcher-build-script"}
MAX_HADITH_CHARS = 190   # the home card shows the whole hadith in a small box; longer ones are left out (the reader shows the explanation in full)

SURAS = ("الفاتحة البقرة آل_عمران النساء المائدة الأنعام الأعراف الأنفال التوبة يونس هود يوسف الرعد إبراهيم الحجر النحل الإسراء الكهف مريم طه الأنبياء الحج المؤمنون النور الفرقان الشعراء النمل القصص العنكبوت الروم لقمان السجدة الأحزاب سبأ فاطر يس الصافات ص الزمر غافر فصلت الشورى الزخرف الدخان الجاثية الأحقاف محمد الفتح الحجرات ق الذاريات الطور النجم القمر الرحمن الواقعة الحديد المجادلة الحشر الممتحنة الصف الجمعة المنافقون التغابن الطلاق التحريم الملك القلم الحاقة المعارج نوح الجن المزمل المدثر القيامة الإنسان المرسلات النبأ النازعات عبس التكوير الانفطار المطففين الانشقاق البروج الطارق الأعلى الغاشية الفجر البلد الشمس الليل الضحى الشرح التين العلق القدر البينة الزلزلة العاديات القارعة التكاثر العصر الهمزة الفيل قريش الماعون الكوثر الكافرون النصر المسد الإخلاص الفلق الناس").split()
SURAS = [s.replace("_", " ") for s in SURAS]
assert len(SURAS) == 114

def get(url):
    with urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=60) as r:
        return r.read()

def hadith():
    raw = get("https://hadeethenc.com/ar/browse/download/ar/csv").decode("utf-8")
    ver = re.search(r"\(v([\d.]+)\)", raw).group(1)
    lines = raw.split("\n")
    rows = list(csv.DictReader(io.StringIO("\n".join(lines[next(i for i, l in enumerate(lines) if l.startswith("id,title")):]))))
    out = []
    for r in rows:
        if len(r["hadith_text"]) > MAX_HADITH_CHARS or not r["explanation"].strip(): continue
        out.append({"id": int(r["id"]), "t": r["hadith_text"], "e": r["explanation"], "b": r["benefits"], "g": r["grade"], "r": r["takhrij"]})
    (ASSETS / "hadith.json").write_text(json.dumps({"v": ver, "h": out}, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    print(f"hadith.json: {len(out)} of {len(rows)} hadiths, version {ver}")

def digits(s): return s.translate(str.maketrans("٠١٢٣٤٥٦٧٨٩", "0123456789"))

def quran():
    ayat = json.loads((ASSETS / "ayat.json").read_text(encoding="utf-8"))
    need = {}   # sura -> set of ayah numbers
    for x in ayat:
        name, nums = x["r"].rsplit(" ", 1)
        s = SURAS.index(name) + 1
        a, _, b = digits(nums).partition("-")
        x["s"], x["a"], x["b"] = s, int(a), int(b or a)
        need.setdefault(s, set()).update(range(x["a"], x["b"] + 1))
    (ASSETS / "ayat.json").write_text(json.dumps(ayat, ensure_ascii=False, indent=0), encoding="utf-8")
    # arabic_moyassar is not in QuranEnc's list endpoint (so it has no version number there): record the date of this copy instead.
    ver = "نسخة " + time.strftime("%Y-%m-%d")
    taf = {}
    for s in sorted(need | {18: set()}):
        time.sleep(1)
        res = json.loads(get(f"https://quranenc.com/api/v1/translation/sura/arabic_moyassar/{s}"))["result"]
        if s == 18:
            (ASSETS / "kahf.json").write_text(json.dumps({"v": ver, "a": [{"n": int(r["aya"]), "t": r["arabic_text"]} for r in res]}, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
        if s in need:
            taf[str(s)] = {r["aya"]: r["translation"] for r in res if int(r["aya"]) in need[s]}
    (ASSETS / "tafsir_muyassar.json").write_text(json.dumps({"v": ver, "s": taf}, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    print(f"tafsir_muyassar.json: {len(taf)} suras, kahf.json, QuranEnc version {ver}")

def kahf_audio():
    out = ASSETS / "kahf_audio"; out.mkdir(exist_ok=True)
    for n in range(1, 111):
        f = out / f"018{n:03d}.mp3"
        if f.exists() and f.stat().st_size > 0: continue
        time.sleep(0.5)
        f.write_bytes(get(f"https://everyayah.com/data/Hudhaify_32kbps/018{n:03d}.mp3"))
    print(f"kahf_audio: {len(list(out.glob('*.mp3')))} files, {sum(x.stat().st_size for x in out.glob('*.mp3')) / 1048576:.1f} MB")

if __name__ == "__main__":
    hadith(); quran(); kahf_audio()
