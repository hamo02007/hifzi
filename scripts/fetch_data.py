#!/usr/bin/env python3
"""يحمّل نص القرآن (الرسم العثماني) + التفسير + الخط العثماني وقت البناء على GitHub Actions،
ويحطهم جوه assets عشان التطبيق يشتغل أوفلاين بالكامل."""
import json, os, re, sys, time, urllib.request, zipfile, io, html

ROOT = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "assets")
UA = {"User-Agent": "Mozilla/5.0 (HifzBuild)"}

def get(url, tries=4, binary=False):
    for i in range(tries):
        try:
            req = urllib.request.Request(url, headers=UA)
            with urllib.request.urlopen(req, timeout=60) as r:
                data = r.read()
                return data if binary else data.decode("utf-8")
        except Exception as e:
            print(f"  retry {i+1} {url}: {e}")
            time.sleep(2 + i * 3)
    return None

BISM = "بِسْمِ ٱللَّهِ ٱلرَّحْمَٰنِ ٱلرَّحِيمِ"

def clean(t):
    t = re.sub(r"<[^>]+>", " ", t or "")
    t = html.unescape(t)
    return re.sub(r"[ \t]+", " ", t).replace("\r", "").strip()

def quran():
    out = os.path.join(ROOT, "quran", "quran.json")
    os.makedirs(os.path.dirname(out), exist_ok=True)
    surahs = None
    raw = get("https://api.alquran.cloud/v1/quran/quran-uthmani")
    if raw:
        js = json.loads(raw)["data"]["surahs"]
        surahs = []
        for s in js:
            ays = []
            for a in s["ayahs"]:
                t = a["text"].replace("\ufeff", "").strip()
                if s["number"] not in (1, 9) and a["numberInSurah"] == 1 and t.startswith(BISM):
                    t = t[len(BISM):].strip()
                ays.append(t)
            surahs.append(ays)
    if not surahs:
        raw = get("https://cdn.jsdelivr.net/npm/quran-json@3.1.2/dist/quran.json")
        if raw:
            js = json.loads(raw)
            surahs = [[v["text"] for v in s["verses"]] for s in js]
    if not surahs or len(surahs) != 114 or sum(map(len, surahs)) != 6236:
        sys.exit("فشل تحميل نص القرآن")
    json.dump(surahs, open(out, "w", encoding="utf-8"), ensure_ascii=False)
    print("quran ok")

def tafsir_muyassar():
    d = os.path.join(ROOT, "tafsir", "muyassar"); os.makedirs(d, exist_ok=True)
    raw = get("https://api.alquran.cloud/v1/quran/ar.muyassar")
    if not raw:
        print("!! الميسر لم يُحمّل"); return
    for s in json.loads(raw)["data"]["surahs"]:
        json.dump([clean(a["text"]) for a in s["ayahs"]],
                  open(os.path.join(d, f"{s['number']}.json"), "w", encoding="utf-8"), ensure_ascii=False)
    print("muyassar ok")

def tafsir_ibn_kathir(counts):
    d = os.path.join(ROOT, "tafsir", "ibnkathir"); os.makedirs(d, exist_ok=True)
    ok = 0
    for n in range(1, 115):
        arr = [""] * counts[n - 1]
        raw = get(f"https://cdn.jsdelivr.net/gh/spa5k/tafsir_api@main/tafsir/ar-tafsir-ibn-kathir/{n}.json", tries=3)
        if raw:
            try:
                for a in json.loads(raw).get("ayahs", []):
                    i = int(a.get("ayah", 0)) - 1
                    if 0 <= i < len(arr): arr[i] = clean(a.get("text", ""))
            except Exception as e:
                print("parse", n, e)
        if not any(arr):
            raw = get(f"https://api.quran.com/api/v4/tafsirs/14/by_chapter/{n}?per_page=300", tries=3)
            if raw:
                try:
                    for a in json.loads(raw).get("tafsirs", []):
                        k = a.get("verse_key", "0:0").split(":")
                        i = int(k[1]) - 1
                        if 0 <= i < len(arr): arr[i] = clean(a.get("text", ""))
                except Exception as e:
                    print("parse2", n, e)
        if any(arr): ok += 1
        json.dump(arr, open(os.path.join(d, f"{n}.json"), "w", encoding="utf-8"), ensure_ascii=False)
    print("ibn kathir surahs:", ok)

def font():
    d = os.path.join(ROOT, "fonts"); os.makedirs(d, exist_ok=True)
    out = os.path.join(d, "quran.ttf")
    for u in ["https://github.com/google/fonts/raw/main/ofl/amiriquran/AmiriQuran-Regular.ttf",
              "https://cdn.jsdelivr.net/gh/google/fonts@main/ofl/amiriquran/AmiriQuran-Regular.ttf"]:
        b = get(u, binary=True)
        if b and len(b) > 50000:
            open(out, "wb").write(b); print("font ok", u); return
    b = get("https://github.com/aliftype/amiri/releases/download/1.000/Amiri-1.000.zip", binary=True)
    if b:
        z = zipfile.ZipFile(io.BytesIO(b))
        for name in z.namelist():
            if name.endswith("AmiriQuran.ttf"):
                open(out, "wb").write(z.read(name)); print("font ok zip"); return
    sys.exit("فشل تحميل الخط العثماني")

if __name__ == "__main__":
    meta = json.load(open(os.path.join(ROOT, "meta", "surahs.json"), encoding="utf-8"))
    counts = [s["ayahs"] for s in meta["surahs"]]
    quran(); font(); tafsir_muyassar(); tafsir_ibn_kathir(counts)
