"""Prepare a cinematic-film project for the vendored engine (tools/cinematic):
1. photos.json entries with a "query" but no "commons" get the best free Commons match.
2. Every script line is voiced with a free Edge voice into audio/lines/segNN.wav + audio/segments.json.

  python ops/film_prep.py films/three-gorges-hi
"""
import asyncio
import json
import pathlib
import re
import subprocess
import sys

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1] / "tools" / "cinematic"))
import fetch_commons as fc  # noqa: E402

VOICES = {"hi": ("hi-IN-MadhurNeural", "+4%", "+0Hz"), "en": ("en-GB-RyanNeural", "+0%", "+0Hz")}


def pick_photos(proj):
    spec = json.loads((proj / "photos.json").read_text())
    used = {p.get("commons") for p in spec["photos"] if p.get("commons")}
    for p in spec["photos"]:
        if p.get("commons") or p.get("url") or not p.get("query"):
            continue
        r = fc.api(action="query", generator="search", gsrsearch=p["query"] + " filetype:bitmap", gsrnamespace=6, gsrlimit=30, **fc.IIPROP)
        pages = sorted((r.get("query") or {}).get("pages", []), key=lambda x: x.get("index", 0))
        need = [w.lower() for w in p.get("must", [])]
        best = None
        for pg in pages:
            d = fc.info(pg)
            t = (d["title"] or "").lower()
            if d["title"] in used or not fc.FREE.search(d["license"] or "") or (d["w"] or 0) < 1400:
                continue
            if re.search(r"map|logo|diagram|\.svg|\.gif|\.tif", t) or any(w not in t + " " + (d["desc"] or "").lower() for w in need):
                continue
            best = d
            break
        if not best:
            sys.exit(f"{p['id']}: no free photo for query {p['query']!r}")
        p["commons"] = best["title"]
        used.add(best["title"])
        print(f"{p['id']}: {best['title']}  [{best['license']}]")
    (proj / "photos.json").write_text(json.dumps(spec, indent=1, ensure_ascii=False) + "\n")


async def say(text, out, lang):
    import edge_tts
    v, r, pch = VOICES[lang]
    await edge_tts.Communicate(text, v, rate=r, pitch=pch).save(out)


def voice(proj):
    script = json.loads((proj / "script.json").read_text())
    lang = script.get("lang", "en")
    ldir = proj / "audio" / "lines"
    ldir.mkdir(parents=True, exist_ok=True)
    segs = []
    for take in script["takes"]:
        lines = take["lines"]
        for j, ln in enumerate(lines):
            mp3 = ldir / f"seg{ln['id']:02d}.mp3"
            for attempt in range(3):
                try:
                    asyncio.run(say(ln["spoken"], str(mp3), lang))
                    break
                except Exception:
                    if attempt == 2:
                        raise
            subprocess.run(["ffmpeg", "-y", "-v", "error", "-i", str(mp3), "-ar", "48000", "-ac", "1",
                            str(ldir / f"seg{ln['id']:02d}.wav")], check=True)
            gap = ln.get("gap_after", 0.7 if j == len(lines) - 1 else 0.3)
            segs.append({"id": ln["id"], "scene": take["take"], "caption": ln["text"], "vo": ln["spoken"], "gap_after": gap})
    (proj / "audio" / "segments.json").write_text(json.dumps({"segments": segs}, indent=1, ensure_ascii=False))
    print(f"voiced {len(segs)} lines")


if __name__ == "__main__":
    proj = pathlib.Path(sys.argv[1])
    pick_photos(proj)
    voice(proj)
