#!/usr/bin/env python3
"""يجهّز نص المصحف (رواية حفص بالرسم العثماني) والتفسير والخطوط داخل التطبيق وقت البناء."""
import html
import json
import os
import re
import shutil
import sys
import time
import urllib.request

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "app", "src", "main", "assets")
FONTS = os.path.join(ROOT, "app", "src", "main", "res", "font")
UA = {"User-Agent": "hifzi-build/2.0", "Accept": "application/json"}


def fetch(url, tries=4):
    last = None
    for i in range(tries):
        try:
            req = urllib.request.Request(url, headers=UA)
            with urllib.request.urlopen(req, timeout=180) as r:
                return r.read()
        except Exception as e:  # noqa
            last = e
            print(f"  retry {i + 1}: {url} -> {e}")
            time.sleep(3 * (i + 1))
    raise RuntimeError(f"failed: {url} ({last})")


def clean(t):
    return (t or "").replace("\ufeff", "").replace("\t", " ").replace("\r", "").replace("\n", "\\n").strip()


SKEL = re.compile("[^\u0621-\u063A\u0641-\u064A\u0671]")


def skel(w):
    return SKEL.sub("", w)


def write(path, lines):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(lines) + "\n")


def quran():
    out = os.path.join(ASSETS, "quran", "quran.tsv")
    print("• المصحف")
    surahs = json.loads(fetch("https://api.alquran.cloud/v1/quran/quran-uthmani"))["data"]["surahs"]
    basmala = [skel(w) for w in clean(surahs[0]["ayahs"][0]["text"]).split()]
    lines, meta = [], []
    for s in surahs:
        n = int(s["number"])
        for a in s["ayahs"]:
            t = clean(a["text"])
            if a["numberInSurah"] == 1 and n not in (1, 9):
                ws = t.split()
                if [skel(w) for w in ws[:4]] == basmala:
                    t = " ".join(ws[4:])
            lines.append(f"{n}\t{a['numberInSurah']}\t{a['page']}\t{a['juz']}\t{t}")
        name = re.sub(r"^سُورَةُ\s+", "", s["name"].replace("\ufeff", "").strip())
        meta.append(f"{n}\t{name}\t{len(s['ayahs'])}\t{s.get('revelationType', '')}")
    if len(lines) != 6236 or len(meta) != 114:
        raise SystemExit(f"بيانات المصحف ناقصة: {len(lines)} آية / {len(meta)} سورة")
    write(out, lines)
    write(os.path.join(ASSETS, "quran", "surahs.tsv"), meta)
    print("  ✓ 6236 آية / 114 سورة")


def muyassar():
    print("• التفسير الميسر")
    surahs = json.loads(fetch("https://api.alquran.cloud/v1/quran/ar.muyassar"))["data"]["surahs"]
    lines = [f"{s['number']}\t{a['numberInSurah']}\t{clean(a['text'])}" for s in surahs for a in s["ayahs"]]
    if len(lines) != 6236:
        raise SystemExit(f"التفسير الميسر ناقص: {len(lines)}")
    write(os.path.join(ASSETS, "tafsir", "muyassar.tsv"), lines)
    print("  ✓")


def strip_html(t):
    t = re.sub(r"(?i)</p>|<br\s*/?>|</h\d>", "\n", t or "")
    t = re.sub(r"<[^>]+>", "", t)
    t = html.unescape(t)
    t = re.sub(r"[ \t]+", " ", t)
    t = re.sub(r"\n\s*\n+", "\n", t).strip()
    return t


def ibn_kathir():
    """اختياري: لو المصدر مش متاح البناء يكمّل والتطبيق يعرض الميسر بس."""
    print("• تفسير ابن كثير (اختياري)")
    out = os.path.join(ASSETS, "tafsir_ik")
    tmp = out + "_tmp"
    shutil.rmtree(tmp, ignore_errors=True)
    os.makedirs(tmp)
    try:
        for ch in range(1, 115):
            rows, page = {}, 1
            while True:
                j = json.loads(fetch(f"https://api.quran.com/api/v4/tafsirs/14/by_chapter/{ch}?per_page=50&page={page}", tries=3))
                for t in j.get("tafsirs", []):
                    vk = t.get("verse_key", "")
                    if ":" in vk:
                        rows[int(vk.split(":")[1])] = strip_html(t.get("text", ""))
                nxt = (j.get("pagination") or {}).get("next_page")
                if not nxt:
                    break
                page = nxt
            if not rows:
                raise RuntimeError(f"empty chapter {ch}")
            last, lines = "", []
            for a in sorted(rows):
                txt = rows[a] or last
                last = txt
                lines.append(f"{a}\t{clean(txt)}")
            write(os.path.join(tmp, f"{ch:03d}.tsv"), lines)
        shutil.rmtree(out, ignore_errors=True)
        os.rename(tmp, out)
        print("  ✓")
    except Exception as e:  # noqa
        shutil.rmtree(tmp, ignore_errors=True)
        print(f"  ⚠ تخطي ابن كثير: {e}")


def font(name, urls):
    dst = os.path.join(FONTS, name)
    if os.path.exists(dst) and os.path.getsize(dst) > 30000:
        return
    for u in urls:
        try:
            data = fetch(u, tries=3)
            if len(data) > 30000:
                os.makedirs(FONTS, exist_ok=True)
                with open(dst, "wb") as f:
                    f.write(data)
                print(f"  ✓ {name}")
                return
        except Exception as e:  # noqa
            print(f"  {e}")
    raise SystemExit(f"تعذّر تنزيل الخط {name}")


def fonts():
    print("• الخطوط")
    g = "https://raw.githubusercontent.com/google/fonts/main/ofl"
    font("amiri_quran.ttf", [f"{g}/amiriquran/AmiriQuran-Regular.ttf", f"{g}/amiri/Amiri-Regular.ttf"])
    font("amiri_bold.ttf", [f"{g}/amiri/Amiri-Bold.ttf"])
    font("tajawal_regular.ttf", [f"{g}/tajawal/Tajawal-Regular.ttf"])
    font("tajawal_medium.ttf", [f"{g}/tajawal/Tajawal-Medium.ttf"])
    font("tajawal_bold.ttf", [f"{g}/tajawal/Tajawal-Bold.ttf"])
    font("tajawal_extrabold.ttf", [f"{g}/tajawal/Tajawal-ExtraBold.ttf"])


if __name__ == "__main__":
    fonts()
    quran()
    muyassar()
    if "--skip-ibn-kathir" not in sys.argv:
        ibn_kathir()
