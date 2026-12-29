"""Script JSON -> finished reel (Remotion motion graphics + Ryan voice + SFX + music).

Python does the timing (voice, word cues, sound-effect beats); Remotion draws every frame.

Usage:
  python -m factory.render reels/day001-am.json --out out
  python -m factory.render reels/day001-am.json --check-only
"""
import argparse
import json
import math
import os
import re
import shutil
import subprocess
import sys
import time

from . import edit
from .schema import validate, warnings, word_count
from .style import SIGNATURE

FPS = 30
LEAD = 6      # frames of silence before each scene's narration
PAD = 10      # frames after the narration ends
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
REMOTION = os.path.join(ROOT, "remotion")
PUBLIC = os.path.join(REMOTION, "public")
NUM_WORDS = {"one", "two", "three", "four", "first", "second", "third", "fourth"}
NUMBER_WORDS = {"ten", "twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety", "hundred"}


def clean(w):
    return re.sub(r"[^\w%'\u0900-\u097F]", "", w.lower())


def find_word(words, test, after=0):
    for w in words:
        if w["s"] >= after and test(clean(w["t"])):
            return w["s"]
    return None


def sentence_marks(voice, words):
    """Re-attach the script's punctuation to TTS words (edge-tts drops it) so captions end at sentences."""
    tokens = re.findall(r"\S+", voice)
    marks = [""] * len(words)
    ti = 0
    for j, w in enumerate(words):
        cw = clean(w["text"])
        for k in range(ti, min(ti + 4, len(tokens))):
            ct = clean(tokens[k])
            if ct and (ct == cw or ct.endswith(cw)):
                m = re.search(r"[.,!?;:]+$", tokens[k].rstrip("\"'"))
                marks[j] = m.group(0)[-1] if m else ""
                ti = k + 1
                break
    return marks


def cues_for(tpl, words, dur, params):
    """Moments inside a scene (local frames) where visuals and sound should hit."""
    if tpl == "hook":
        reveal = find_word(words, lambda w: w in {"before", "predicts"}) or round(dur * 0.45)
        sub = find_word(words, lambda w: w in {"not", "that's", "magic"}, after=reveal) or round(dur * 0.62)
        return {"reveal": reveal, "sub": sub}
    if tpl == "flow":
        return {"absorb": round(dur * 0.22), "out": round(dur * 0.62)}
    if tpl == "steps":
        n = len(params.get("steps", []))
        hits = [w["s"] for w in words if clean(w["t"]) in NUM_WORDS][:n]
        if len(hits) < n:
            hits = [round(6 + i * (dur - 20) / max(1, n)) for i in range(n)]
        return {"steps": hits}
    if tpl == "grid":
        nums = find_word(words, lambda w: w.startswith("number")) or round(dur * 0.5)
        return {"scan": round(dur * 0.12), "numbers": max(round(dur * 0.3), nums - 4)}
    if tpl == "network":
        return {"start": 14}
    if tpl == "dial":
        r = find_word(words, lambda w: w in NUMBER_WORDS or w.rstrip("%").isdigit())
        reveal = (r - 3) if r else round(dur * 0.55)
        return {"reveal": reveal, "hit": reveal + 22}
    if tpl == "recap":
        nxt = find_word(words, lambda w: w in {"tomorrow", "next"}) or round(dur * 0.55)
        return {"next": nxt}
    if tpl == "damplan":
        return {"in": 0, "blast": 16 if int(params.get("stage", 1)) == 5 else None}
    if tpl in ("photo", "damrise"):
        return {"in": 0}
    if tpl == "timeline":
        n = len(params.get("events", []))
        return {"events": [round(10 + i * (dur - 30) / max(1, n)) for i in range(n)]}
    if tpl == "counter":
        r = find_word(words, lambda w: w in NUMBER_WORDS or w.replace(",", "").rstrip("%").isdigit()
                      or w in {"lakh", "crore", "million", "billion", "thousand"})
        hit = r if r else round(dur * 0.5)
        return {"start": max(4, hit - 30), "hit": hit}
    if tpl == "chat":
        n = len(params.get("messages", []))
        return {"msgs": [round(8 + i * (dur - 30) / max(1, n)) for i in range(n)]}
    if tpl == "mythfact":
        b = find_word(words, lambda w: w in {"actually", "truth", "fact", "reality", "but", "wrong"}, after=round(dur * 0.2))
        return {"bust": b or round(dur * 0.45)}
    if tpl == "sss_end":
        idx = [0, 2, 4, 6]
        w = [words[i]["s"] for i in idx if i < len(words)]
        while len(w) < 4:
            w.append((w[-1] + 12) if w else 4)
        return {"words": w}
    return {}


def sfx_for(tpl, start, dur, cues, first):
    """Sound design: every visual hit gets a sound."""
    S = []
    add = lambda name, at, vol: S.append({"src": f"sfx/{name}.wav", "at": int(start + at), "vol": vol})
    if not first:
        add("whoosh", -5, 0.55)
    if tpl == "hook":
        add("impact", 0, 0.8)
        add("pop", cues["reveal"], 0.6)
        add("chime", cues["reveal"] + 2, 0.25)
    elif tpl == "flow":
        add("whoosh", cues["absorb"], 0.35)
        add("impact", cues["out"], 0.6)
        add("pop", cues["out"], 0.5)
    elif tpl == "steps":
        for t in cues["steps"]:
            add("tick", t, 0.7)
            add("pop", t, 0.35)
    elif tpl == "grid":
        add("whoosh", cues["scan"], 0.3)
        add("glitch", cues["numbers"], 0.5)
    elif tpl == "network":
        add("riser", max(0, dur - 60), 0.25)
    elif tpl == "dial":
        add("riser", max(0, cues["reveal"] - 50), 0.55)
        add("impact", cues["hit"], 0.95)
        add("chime", cues["hit"] + 2, 0.35)
    elif tpl == "recap":
        add("pop", 8, 0.5)
        add("whoosh", cues["next"], 0.4)
    elif tpl == "photo":
        add("whoosh", 2, 0.5)
    elif tpl == "damplan":
        add("riser", max(0, dur - 70), 0.35)
        if cues.get("blast"):
            add("impact", cues["blast"], 0.9)
    elif tpl == "damrise":
        add("riser", 10, 0.4)
        add("impact", dur - 18, 0.7)
    elif tpl == "timeline":
        for t in cues["events"]:
            add("tick", t, 0.7)
    elif tpl == "counter":
        add("riser", max(0, cues["hit"] - 45), 0.5)
        add("impact", cues["hit"], 0.9)
        add("chime", cues["hit"] + 2, 0.3)
    elif tpl == "chat":
        for t in cues["msgs"]:
            add("pop", t, 0.55)
    elif tpl == "mythfact":
        add("glitch", cues["bust"] - 2, 0.5)
        add("impact", cues["bust"], 0.85)
        add("whoosh", cues["bust"] + 10, 0.4)
    elif tpl == "sss_end":
        for t in cues["words"][:3]:
            add("pop", t, 0.6)
        add("impact", cues["words"][3] + 6, 0.7)
        add("chime", cues["words"][3] + 6, 0.5)
    return S


PHOTO_LICENSES = ("cc0", "public domain", "pd", "cc by", "cc-by", "cc by-sa", "cc-by-sa")


def _variants(query):
    """Wikimedia search ANDs every word, so long queries often find nothing: try shorter forms too."""
    w = query.split()
    out = [query, " ".join(w[:2]), " ".join(w[-2:]), w[0]]
    return [q for i, q in enumerate(out) if q and q not in out[:i]]


def fetch_photo(query, dest, used):
    last = None
    for q in _variants(query):
        try:
            return _fetch_photo(q, dest, used)
        except Exception as e:
            last = e
    raise last


def _fetch_photo(query, dest, used):
    """Find a freely licensed photo on Wikimedia Commons, save a 1600px copy, return its credit line."""
    import html
    import urllib.parse
    import urllib.request
    q = urllib.parse.urlencode({
        "action": "query", "generator": "search", "gsrsearch": f"{query} filetype:bitmap", "gsrnamespace": 6,
        "gsrlimit": 20, "prop": "imageinfo", "iiprop": "url|size|extmetadata", "iiurlwidth": 1600,
        "iiextmetadatafilter": "LicenseShortName|Artist", "format": "json"})
    req = urllib.request.Request(f"https://commons.wikimedia.org/w/api.php?{q}",
                                 headers={"User-Agent": "ai06-reel-factory/1.0 (github.com/saicharangoud920-collab)"})
    data = json.load(urllib.request.urlopen(req, timeout=30))
    good = re.compile(r"(?i)view|night|panorama|interior|match|ground|aerial|inside|floodlight|crowd|pitch")
    pages = sorted((data.get("query") or {}).get("pages", {}).values(),
                   key=lambda p: (0 if good.search(p.get("title", "")) else 1, p.get("index", 99)))
    for pg in pages:
        ii = (pg.get("imageinfo") or [{}])[0]
        meta = ii.get("extmetadata") or {}
        lic = (meta.get("LicenseShortName") or {}).get("value", "")
        title = pg.get("title", "")
        if title in used or ii.get("width", 0) < 1200 or not lic.lower().startswith(PHOTO_LICENSES):
            continue
        if re.search(r"(?i)map|logo|diagram|\.svg|\.gif", title):
            continue
        # venues and objects only: skip pictures that are about a person
        if PERSON_WORDS.search(title):
            continue
        img = urllib.request.Request(ii["thumburl"], headers={"User-Agent": "ai06-reel-factory/1.0"})
        with open(dest, "wb") as f:
            f.write(urllib.request.urlopen(img, timeout=60).read())
        artist = re.sub(r"<[^>]+>", "", html.unescape((meta.get("Artist") or {}).get("value", "unknown"))).strip()
        used.add(title)
        return f"Photo: {artist[:40]} / {lic} / Wikimedia Commons"
    raise RuntimeError(f"no free photo found for '{query}'")


PERSON_WORDS = re.compile(r"(?i)portrait|player|batting|batsman|bowling|bowler|captain|celebrat|selfie|meets|with fans|interview|award|press conference|minister|president|actor|actress|speech|rally|campaign|election|party|protest|procession|chief|government|inaugurat|visit|road ?show|yatra")


def _clip(src, dest, seconds=20):
    """Any video -> 1080x1920 H.264, no audio, at least `seconds` long (loops short clips)."""
    import subprocess
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-stream_loop", "-1", "-i", src, "-t", str(seconds), "-an",
                    "-vf", "scale=1080:1920:force_original_aspect_ratio=increase,crop=1080:1920,fps=30,format=yuv420p",
                    "-c:v", "libx264", "-preset", "veryfast", "-crf", "22", dest], check=True)


def _pixabay_video(query, dest, used, tmp, ua):
    """Real (not animated) stock video from Pixabay. Needs PIXABAY_API_KEY."""
    import urllib.parse
    import urllib.request
    q = urllib.parse.urlencode({"key": os.environ["PIXABAY_API_KEY"].strip(), "q": query[:100], "video_type": "film",
                                "safesearch": "true", "per_page": 30})
    hits = json.load(urllib.request.urlopen(urllib.request.Request(f"https://pixabay.com/api/videos/?{q}", headers=ua), timeout=30)).get("hits", [])

    def best_file(h):
        """Smallest version that fills a 1920 px tall reel without upscaling, else the tallest one."""
        fs = [f for f in (h.get("videos") or {}).values() if f.get("url") and 0 < (f.get("size") or 0) <= 150_000_000]
        full = [f for f in fs if f.get("height", 0) >= 1920]
        if full:
            return min(full, key=lambda f: f["height"])
        return max(fs, key=lambda f: f.get("height", 0), default=None)

    picks = [(h, best_file(h)) for h in hits if f"pixabay{h['id']}" not in used and h.get("duration", 0) >= 4]
    picks = [(h, f) for h, f in picks if f and f.get("height", 0) >= 720]
    # sharp enough for a full-screen reel first; otherwise keep Pixabay's own order
    picks.sort(key=lambda hf: hf[1]["height"] < 1080)
    for h, f in picks[:4]:
        try:
            with open(tmp, "wb") as fh:
                fh.write(urllib.request.urlopen(urllib.request.Request(f["url"], headers=ua), timeout=180).read())
            _clip(tmp, dest)
        except Exception as e:
            print("pixabay clip failed:", h["id"], e)
            continue
        used.add(f"pixabay{h['id']}")
        return f"Video: {str(h.get('user') or 'Pixabay')[:40]} / Pixabay"
    raise RuntimeError(f"no Pixabay video for '{query}'")


def fetch_footage(query, dest, used):
    """Free video for a 'footage' scene: Pexels (if PEXELS_API_KEY is set), then Pixabay (if PIXABAY_API_KEY
    is set), else Wikimedia Commons video.
    Saves a 20 s 1080x1920 clip and returns its credit line."""
    import html
    import tempfile
    import urllib.parse
    import urllib.request
    ua = {"User-Agent": "ai06-reel-factory/1.0 (github.com/saicharangoud920-collab)"}
    tmp = tempfile.mktemp(suffix=".src")
    key = os.environ.get("PEXELS_API_KEY")
    if key:
        q = urllib.parse.urlencode({"query": query, "per_page": 15, "orientation": "portrait"})
        req = urllib.request.Request(f"https://api.pexels.com/videos/search?{q}", headers={**ua, "Authorization": key})
        try:
            vids = json.load(urllib.request.urlopen(req, timeout=30)).get("videos", [])
        except Exception as e:
            print("pexels failed:", e)
            vids = []
        for v in vids:
            if f"pexels{v['id']}" in used or v.get("duration", 0) < 4:
                continue
            files = sorted([f for f in v.get("video_files", []) if f.get("file_type") == "video/mp4" and (f.get("height") or 0) >= 1080],
                           key=lambda f: f.get("height") or 9999)
            if not files:
                continue
            with open(tmp, "wb") as fh:
                fh.write(urllib.request.urlopen(urllib.request.Request(files[0]["link"], headers=ua), timeout=120).read())
            _clip(tmp, dest)
            used.add(f"pexels{v['id']}")
            who = (v.get("user") or {}).get("name", "Pexels")
            return f"Video: {who[:40]} / Pexels"
    if os.environ.get("PIXABAY_API_KEY", "").strip():
        for qv in _variants(query):
            if len(query.split()) > 2 and " " not in qv:
                continue  # one word out of a long query is too vague for stock video
            try:
                return _pixabay_video(qv, dest, used, tmp, ua)
            except Exception as e:
                print("pixabay:", qv, e)
    for qv in _variants(query):
        try:
            return _commons_video(qv, dest, used, tmp, ua)
        except Exception as e:
            print("commons video:", qv, e)
    raise RuntimeError(f"no free footage found for '{query}'")


def _commons_video(query, dest, used, tmp, ua):
    import html
    import urllib.parse
    import urllib.request
    q = urllib.parse.urlencode({
        "action": "query", "generator": "search", "gsrsearch": f"{query} filetype:video", "gsrnamespace": 6,
        "gsrlimit": 20, "prop": "imageinfo", "iiprop": "url|size|extmetadata|mediatype",
        "iiextmetadatafilter": "LicenseShortName|Artist", "format": "json"})
    data = json.load(urllib.request.urlopen(urllib.request.Request(f"https://commons.wikimedia.org/w/api.php?{q}", headers=ua), timeout=30))
    pages = sorted((data.get("query") or {}).get("pages", {}).values(), key=lambda p: p.get("index", 99))
    for pg in pages:
        ii = (pg.get("imageinfo") or [{}])[0]
        meta = ii.get("extmetadata") or {}
        lic = (meta.get("LicenseShortName") or {}).get("value", "")
        title = pg.get("title", "")
        if title in used or not lic.lower().startswith(PHOTO_LICENSES) or PERSON_WORDS.search(title):
            continue
        if ii.get("size", 0) > 150_000_000 or ii.get("width", 0) < 640:
            continue
        who = re.sub(r"<[^>]+>", "", (meta.get("Artist") or {}).get("value", ""))
        if re.search(r"(?i)government|ministry|\bPIB\b|party|office of|secretariat|raj bhavan|press information", who):
            continue  # official channels mostly film politicians and events
        with open(tmp, "wb") as fh:
            fh.write(urllib.request.urlopen(urllib.request.Request(ii["url"], headers=ua), timeout=180).read())
        try:
            _clip(tmp, dest)
        except Exception as e:
            print("clip failed:", title, e)
            continue
        artist = re.sub(r"<[^>]+>", "", html.unescape((meta.get("Artist") or {}).get("value", "unknown"))).strip()
        used.add(title)
        return f"Video: {artist[:40]} / {lic} / Wikimedia Commons"
    raise RuntimeError(f"no free footage found for '{query}'")


def normalize(script):
    """Writers sometimes give `accent` as a colour name. Only `statement` takes a colour there;
    every other template wants a list of words, so a string would crash the render."""
    for sc in script.get("scenes", []):
        p = sc.get("params", {})
        for k in ("accent", "accentWords"):
            v = p.get(k)
            if v is None or isinstance(v, list):
                continue
            if sc.get("template") == "statement" and k == "accent":
                continue
            p[k] = [] if k == "accent" and v.lower() in ("red", "amber", "green", "blue", "purple", "gold") else [str(v)]
    return script


def build(script, out_dir):
    from .tts import synthesize
    normalize(script)
    lang = script.get("lang", "en")

    sid = script["id"]
    work = os.path.abspath(os.path.join(out_dir, sid, "work"))
    os.makedirs(work, exist_ok=True)
    voice_dir = os.path.join(PUBLIC, "voice", sid)
    os.makedirs(voice_dir, exist_ok=True)
    scenes_in = list(script["scenes"]) + [{"template": "sss_end", "voice": SIGNATURE, "params": {}}]
    highlights = {clean(h) for h in script.get("highlights", [])}
    for sc in scenes_in:
        highlights |= {clean(h) for h in sc.get("highlight", [])}

    # real free footage for "footage" scenes; falls back to a photo, then to a text card
    used_clips = set()  # the same clip never appears twice in one reel
    for i, sc in enumerate(scenes_in, 1):
        if sc["template"] == "footage":
            vdir = os.path.join(PUBLIC, "footage", sid)
            os.makedirs(vdir, exist_ok=True)
            try:
                credit = fetch_footage(sc["params"]["query"], os.path.join(vdir, f"v{i:02d}.mp4"), used_clips)
                scenes_in[i - 1] = {**sc, "params": {**sc["params"], "src": f"footage/{sid}/v{i:02d}.mp4", "credit": credit}}
                print(f"[{sid}] footage {i}: {credit}", flush=True)
            except Exception as e:
                print(f"[{sid}] footage {i} skipped ({e}); trying a photo", flush=True)
                scenes_in[i - 1] = {**sc, "template": "photo"}

    # real photos for "photo" scenes (free licences only; credit shown on screen)
    photo_dir = os.path.join(PUBLIC, "photos", sid)
    used = set()
    for i, sc in enumerate(scenes_in, 1):
        if sc["template"] == "photo":
            os.makedirs(photo_dir, exist_ok=True)
            dest = os.path.join(photo_dir, f"p{i:02d}.jpg")
            try:
                credit = fetch_photo(sc["params"]["query"], dest, used)
            except Exception as e:  # no free photo: keep the reel, show the words as a statement card
                print(f"[{sid}] photo {i} skipped ({e}); using a statement card", flush=True)
                p = sc["params"]
                scenes_in[i - 1] = {**sc, "template": "statement",
                                    "params": {"headline": p.get("label", ""), "accentWords": p.get("accent", []),
                                               "lines": [p["stat"]] if p.get("stat") else []}}
                continue
            sc = scenes_in[i - 1] = {**sc, "params": {**sc["params"], "src": f"photos/{sid}/p{i:02d}.jpg", "credit": credit}}
            print(f"[{sid}] photo {i}: {credit}", flush=True)

    scenes, words_global, sfx = [], [], []
    t = 0
    t0 = time.time()
    for i, sc in enumerate(scenes_in, 1):
        mp3 = os.path.join(voice_dir, f"s{i:02d}.mp3")
        w = synthesize(sc["voice"], mp3, lang=lang)
        speech = edit.duration(mp3)
        extra = int(float(sc.get("pause_after", 0)) * FPS)
        dur = LEAD + math.ceil(speech * FPS) + PAD + extra
        punct = sentence_marks(sc["voice"], w)
        local = [{"t": x["text"] + punct[j], "s": LEAD + round(x["start"] * FPS), "e": LEAD + round(x["end"] * FPS),
                  "hl": clean(x["text"]) in highlights} for j, x in enumerate(w)]
        cues = cues_for(sc["template"], local, dur, sc.get("params", {}))
        scenes.append({"template": sc["template"], "params": sc.get("params", {}), "from": t, "dur": dur,
                       "audio": f"voice/{sid}/s{i:02d}.mp3", "audioFrom": LEAD, "words": local, "cues": cues,
                       "team": sc.get("team")})
        words_global += [{**x, "s": x["s"] + t, "e": x["e"] + t} for x in local]
        sfx += sfx_for(sc["template"], t, dur, cues, i == 1)
        print(f"[{sid}] scene {i}/{len(scenes_in)} {sc['template']}: {dur / FPS:.1f}s", flush=True)
        t += dur

    agent_on = os.environ.get("MUSIC_AGENT") == "1"  # the editor hands over an edit without music; the Music agent adds it last
    if agent_on:
        sfx = [x for x in sfx if not any(n in json.dumps(x) for n in ("whoosh", "riser"))]

    look = script.get("look") or ("news" if str(script.get("level", "")).lower() == "trending" else "class")
    src = ((script.get("research") or {}).get("sources") or [None])[0]
    source = re.sub(r"^https?://(www\.)?", "", src).split("/")[0] if src else None
    props = {"id": sid, "day": script["day"], "total": t, "scenes": scenes, "words": words_global,
             "sfx": sfx, "music": None if agent_on else pick_music(sid), "look": look, "source": source,
             "badge": script.get("badge"), "badgeSub": script.get("badge_sub"), "strap": script.get("strap"), "team": script.get("team"), "ticker": script.get("ticker")}
    props_path = os.path.join(work, "props.json")
    with open(props_path, "w") as f:
        json.dump(props, f)

    raw = os.path.join(work, "raw.mp4")
    cmd = ["npx", "remotion", "render", "src/index.ts", "Reel", raw, f"--props={props_path}",
           "--codec=h264", "--crf=18", "--concurrency=4", "--log=warn"]
    r = subprocess.run(cmd, cwd=REMOTION)
    if r.returncode != 0:
        raise RuntimeError("Remotion render failed")

    final_dir = os.path.join(out_dir, sid)
    reel = os.path.join(final_dir, "reel.mp4")
    pick = None
    if agent_on:
        from ops import music_agent
        hits = []
        for sc in scenes:
            c = sc["cues"]
            k = c.get("hit") or c.get("reveal") or c.get("bust") or (c.get("steps") or c.get("events") or c.get("words") or [0])[0]
            if k and int(k) < sc["dur"]:
                hits.append(round((sc["from"] + int(k)) / FPS, 2))
        timeline = {"cuts": [round(sc["from"] / FPS, 2) for sc in scenes[1:]], "moments": hits}
        pick = music_agent.add(raw, script, reel, timeline, preview=os.environ.get("MUSIC_PREVIEW") == "1")
        print("RESULT " + music_agent.explain(pick).replace("\n", "\nRESULT "), flush=True)
    else:
        edit.run(["ffmpeg", "-y", "-v", "error", "-i", raw, "-c:v", "copy", "-af", "loudnorm=I=-14:TP=-1.5:LRA=11",
                  "-c:a", "aac", "-b:a", "192k", "-ar", "48000", "-movflags", "+faststart", reel])
    edit.thumbnail(reel, os.path.join(final_dir, "thumb.jpg"), at=1.6)

    # review frames at the moments that matter (for checking the look without watching)
    frames_dir = os.path.join(final_dir, "frames")
    os.makedirs(frames_dir, exist_ok=True)
    moments = []
    for k, sc in enumerate(scenes, 1):
        c = sc["cues"]
        key = c.get("hit") or c.get("out") or c.get("reveal") or c.get("numbers") or c.get("bust") \
            or (c.get("steps") or c.get("events") or c.get("msgs") or [0])[-1] \
            or (c.get("words") or [0])[-1] or sc["dur"] // 2
        moments.append((k, sc["template"], sc["from"] + min(sc["dur"] - 8, int(key) + 14)))
    for k, tpl, fr in moments:
        edit.run(["ffmpeg", "-y", "-v", "error", "-ss", f"{fr / FPS:.2f}", "-i", reel, "-frames:v", "1",
                  "-vf", "scale=540:-1", "-q:v", "3", os.path.join(frames_dir, f"{k:02d}-{tpl}.jpg")])

    problems, info = edit.check(reel)
    report = {
        "id": sid, "day": script["day"], "slot": script.get("slot"), "title": script["title"],
        "status": "ready" if not problems else "needs_review", "problems": problems,
        "words": word_count(script), "scenes": len(scenes), "music": props["music"],
        "render_seconds": round(time.time() - t0), **info,
        "caption": script.get("caption", ""), "hashtags": script.get("hashtags", []),
    }
    if pick:
        report["music"] = pick["track"]["title"] if pick["track"] else "house music"
        if pick.get("caption_credit"):  # the licence asks for this line
            report["caption"] = report["caption"].rstrip() + "\n\n🎵 " + pick["caption_credit"]
    with open(os.path.join(final_dir, "report.json"), "w") as f:
        json.dump(report, f, indent=2)
    shutil.rmtree(voice_dir, ignore_errors=True)
    return report


def pick_music(script_id):
    d = os.path.join(PUBLIC, "music")
    tracks = sorted(x for x in os.listdir(d) if x.endswith((".mp3", ".m4a"))) if os.path.isdir(d) else []
    if not tracks:
        return None
    return "music/" + tracks[sum(map(ord, script_id)) % len(tracks)]


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("script")
    ap.add_argument("--out", default="out")
    ap.add_argument("--check-only", action="store_true")
    a = ap.parse_args()
    with open(a.script, encoding="utf-8") as f:
        script = json.load(f)
    errs = validate(script)
    if errs:
        print("Script rejected:\n- " + "\n- ".join(errs))
        d = os.path.join(a.out, str(script.get("id", "unknown")))
        os.makedirs(d, exist_ok=True)
        with open(os.path.join(d, "report.json"), "w") as f:
            json.dump({"id": script.get("id"), "status": "rejected", "problems": errs}, f, indent=2)
        sys.exit(2)
    for w in warnings(script):
        print("WARN: " + w)
    if a.check_only:
        print(f"OK: {script['id']} ({word_count(script)} words, {len(script['scenes'])} scenes)")
        return
    print(json.dumps(build(script, a.out), indent=2))


if __name__ == "__main__":
    main()
