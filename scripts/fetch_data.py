#!/usr/bin/env python3
# يجهّز بيانات التطبيق وقت البناء: المصحف العثماني + الصفحات + التفسير + الخط
import json, os, re, sys, time, urllib.request

A = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "app", "src", "main", "assets")
UA = {"User-Agent": "Mozilla/5.0 HifziBuild", "Accept-Encoding": "identity"}

def get(url, binary=False, tries=5):
    for i in range(tries):
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=180) as r:
                d = r.read(); return d if binary else d.decode("utf-8")
        except Exception as e:
            print("retry", i + 1, url, e); time.sleep(3 + 4 * i)
    return None

def mk(*p):
    d = os.path.join(A, *p); os.makedirs(d, exist_ok=True); return d

HARAKAT = re.compile("[\u0610-\u061A\u064B-\u065F\u0670\u06D6-\u06ED]")
def plain(s):
    s = HARAKAT.sub("", s).replace("ٱ", "ا").strip()
    return re.sub(r"^سورة\s+", "", s)

def quran():
    j = json.loads(get("https://api.alquran.cloud/v1/quran/quran-uthmani"))["data"]["surahs"]
    lines, pages, juz, meta = [], [], [], []
    for s in j:
        for a in s["ayahs"]:
            t = a["text"].replace("\ufeff", "").strip()
            if s["number"] not in (1, 9) and a["numberInSurah"] == 1 and t.startswith("بِسْمِ"):
                w = t.split(" "); t = " ".join(w[4:]).strip()
            lines.append(t); pages.append(a["page"]); juz.append(a["juz"])
        meta.append({"n": s["number"], "name": plain(s["name"]), "ayahs": len(s["ayahs"])})
    assert len(lines) == 6236 and max(pages) == 604, "عدد الآيات أو الصفحات غلط"
    with open(os.path.join(mk("quran"), "quran.txt"), "w", encoding="utf-8") as f: f.write("\n".join(lines))
    start, pj = [], []
    for i, p in enumerate(pages):
        if i == 0 or p != pages[i - 1]: start.append(i); pj.append(juz[i])
    assert len(start) == 604
    json.dump({"start": start, "juz": pj}, open(os.path.join(A, "quran", "pages.json"), "w"))
    # خطة الحفظ: من الأقصر للأطول (بطول النص)
    off = 0; ln = []
    for m in meta:
        ln.append(sum(len(x) for x in lines[off:off + m["ayahs"]])); off += m["ayahs"]
    total = sum(ln)
    for m, l in zip(meta, ln): m["pages"] = round(l / total * 604, 2)
    order = [m["n"] for m in sorted(meta, key=lambda m: (m["pages"], m["n"]))]
    json.dump({"surahs": meta, "order": order}, open(os.path.join(mk("meta"), "surahs.json"), "w", encoding="utf-8"), ensure_ascii=False)
    return [m["ayahs"] for m in meta]

def clean(t):
    t = re.sub(r"<[^>]+>", " ", t or ""); return re.sub(r"[ \t]+", " ", t).strip()

def muyassar(counts):
    d = mk("tafsir", "muyassar"); n = 0
    r = get("https://api.alquran.cloud/v1/quran/ar.muyassar")
    if not r: return 0
    for s in json.loads(r)["data"]["surahs"]:
        arr = [clean(a["text"]) for a in s["ayahs"]]; n += sum(1 for x in arr if x)
        json.dump(arr, open(os.path.join(d, f"{s['number']}.json"), "w", encoding="utf-8"), ensure_ascii=False)
    return n

def ibn_kathir(counts):
    d = mk("tafsir", "ibnkathir"); n = 0
    bases = ["https://cdn.jsdelivr.net/gh/spa5k/tafsir_api@main/tafsir/ar-tafsir-ibn-kathir",
             "https://raw.githubusercontent.com/spa5k/tafsir_api/main/tafsir/ar-tafsir-ibn-kathir"]
    for s, c in enumerate(counts, 1):
        arr = [""] * c; r = None
        for b in bases:
            r = get(f"{b}/{s}.json", tries=3)
            if r: break
        if r:
            j = json.loads(r); items = j.get("ayahs", j) if isinstance(j, dict) else j
            for it in items:
                a = int(it.get("ayah", 0))
                if 1 <= a <= c: arr[a - 1] = clean(it.get("text", ""))
        n += sum(1 for x in arr if x)
        json.dump(arr, open(os.path.join(d, f"{s}.json"), "w", encoding="utf-8"), ensure_ascii=False)
    return n

def font():
    out = os.path.join(mk("fonts"), "quran.ttf")
    for u in ["https://github.com/google/fonts/raw/main/ofl/amiriquran/AmiriQuran-Regular.ttf",
              "https://cdn.jsdelivr.net/gh/google/fonts@main/ofl/amiriquran/AmiriQuran-Regular.ttf"]:
        b = get(u, binary=True)
        if b and len(b) > 50000: open(out, "wb").write(b); return
    sys.exit("فشل تحميل الخط")

if __name__ == "__main__":
    counts = quran(); font()
    m = muyassar(counts); k = ibn_kathir(counts)
    print("muyassar", m, "ibnkathir", k)
    json.dump({"muyassar": m, "ibnkathir": k}, open(os.path.join(A, "meta", "tafsir_coverage.json"), "w"))
    if m < 6000: sys.exit("التفسير الميسر ناقص")
