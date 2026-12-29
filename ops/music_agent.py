"""ai06 Music agent: watches Instagram's trending audio, matches a mood, scores tracks, mixes the winner, learns from views.

python ops/music_agent.py monitor              save today's trending + mood ideas from Instagram, tell Telegram
python ops/music_agent.py choose script.json   show the pick and the reasons
python ops/music_agent.py approve|reject ID    the owner's taste: only approved tracks are ever used
Code measures tempo, beat and clash with the voice. It cannot judge beauty, so a person approves every track."""
import datetime as dt, json, os, re, subprocess, sys, tempfile, urllib.parse, urllib.request
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
sys.path.insert(0, ROOT)
LIB, LOG = "assets/music/library.json", "state/music_log.json"
# words that decide the mood when the script has no "mood" field; the first mood with a match wins ties
WORDS = {
    "sad": r"dead|deaths?|dies|died|killed|kills|toll|funeral|mourn\w*|victims?|passes away|stampede|bodies|survivors?",
    "tense": r"cyber|hack\w*|attack\w*|fraud\w*|scam\w*|bomb\w*|strikes?|war|missiles?|crisis|arrest\w*|court|tribunal|sentenced|border|ban|banned|storm|warning|alert|delayed|cancelled|stranded|leak\w*",
    "sport": r"cricket|ipl|runs|wickets?|sixes|innings|chase[ds]?|t20i?|odi|captain|batters?|bowlers?|medal|goals?|championship|trophy|world cup",
    "happy": r"wins?|won|celebrat\w*|festival|launch\w*|record|box office|movie|film|scholarship|topper|percentile|rescued|lifts?|historic|proud",
    "curious": r"why|how|what if|secret|ai|chips?|quantum|science|scientists|space|robot\w*|inside|discover\w*"}
TEMPO = {"sad": (60, 130), "tense": (110, 165), "sport": (100, 180), "happy": (90, 190), "curious": (90, 135)}
SEARCH = {"tense": "suspense", "sad": "emotional piano", "sport": "epic sport", "happy": "happy upbeat", "curious": "technology"}


def path(p): return os.path.join(ROOT, p)
def load(p, d):
    try: return json.load(open(path(p), encoding="utf-8"))
    except FileNotFoundError: return d
def save(p, o):
    os.makedirs(os.path.dirname(path(p)), exist_ok=True)
    json.dump(o, open(path(p), "w", encoding="utf-8"), indent=1, ensure_ascii=False)


def mood_of(script):
    """The writer's own "mood" wins. Otherwise count mood words; any death makes the reel sad, never upbeat or action."""
    if script.get("mood") in WORDS: return script["mood"], "the writer set it"
    parts = script.get("beats") or script.get("scenes") or []
    text = " ".join([str(script.get("title", ""))] * 3 + [p.get("voice", "") for p in parts]).lower()
    # not a death in the story: cricket's "death overs", or a court's death sentence
    text = re.sub(r"death (?:overs?|bowl\w*)|death (?:sentence|penalty)|sentenced (?:\w+ ){0,3}to death", lambda m: "sentenced" if "sentence" in m[0] or "penalty" in m[0] else "overs", text)
    hits = {m: re.findall(rf"\b(?:{w})\b", text) for m, w in WORDS.items()}
    sports = len(hits["sport"])
    if hits["sad"] and sports < 4: return "sad", "words: " + ", ".join(sorted(set(hits["sad"]))[:3])
    if str(script.get("id", "")).startswith("ipl-"): return "sport", "IPL series"  # by id: news reels share the "ipl" look
    if sports >= 3: return "sport", "words: " + ", ".join(sorted(set(hits["sport"]))[:3])
    m = max((k for k in WORDS if k != "sad"), key=lambda k: len(hits[k]))
    return (m, "words: " + ", ".join(sorted(set(hits[m]))[:3])) if hits[m] else ("curious", "no strong words")


def measure(file):
    import numpy as np
    sr, hop = 22050, 512
    x = np.frombuffer(subprocess.check_output(["ffmpeg", "-v", "error", "-i", file, "-ac", "1", "-ar", str(sr), "-t", "180", "-f", "f32le", "-"]), np.float32)
    n = len(x) // hop; X = x[:n * hop].reshape(n, hop); S = np.abs(np.fft.rfft(X * np.hanning(hop), axis=1)); fps = sr / hop
    on = np.maximum(np.diff(np.log1p(20 * S), axis=0), 0).sum(1); z = on - on.mean()
    ac = np.correlate(z, z, "full")[len(z) - 1:]; lag = np.arange(int(fps * 60 / 180), int(fps * 60 / 70))
    f = np.fft.rfftfreq(hop, 1 / sr); r = np.sqrt((X ** 2).mean(1)); w = min(int(46 * fps), n - 1)
    c = np.cumsum(np.r_[0, r]); best = max(range(0, max(1, n - w), int(fps)), key=lambda i: c[i + w] - c[i])
    return {"bpm": int(60 * fps / lag[np.argmax(ac[lag])]), "beat": round(float(on.std() / on.mean()), 2),
            "clash": round(float(S[:, (f > 300) & (f < 3500)].sum() / S.sum()), 2), "best_start": round(best / fps, 1), "seconds": round(len(x) / sr)}


def views_by_track(log):
    """Latest known views of every reel, grouped by the track it used."""
    seen, d = {}, path("stats")
    for f in sorted(os.listdir(d)) if os.path.isdir(d) else []:
        for r in json.load(open(os.path.join(d, f))).get("reels", []):
            if isinstance(r.get("views"), (int, float)): seen[r["id"]] = r["views"]
    out = {}
    for e in log:
        if e["reel"] in seen: out.setdefault(e["track"], []).append(seen[e["reel"]])
    return out


def score(t, mood, log, views):
    m, why, s = t["measured"], [], 0.0
    lo, hi = TEMPO[mood]; bpm = m["bpm"]
    ok = any(lo <= b <= hi for b in (bpm, bpm * 2, bpm / 2)); s += 20 if ok else 6; why.append(f"{bpm} BPM " + ("fits" if ok else "is off") + f" for {mood}")
    s += 30 * max(0, min(1, (0.75 - m["clash"]) / 0.45)); why.append(f"{'low' if m['clash'] < .4 else 'medium' if m['clash'] < .55 else 'high'} clash with the voice")
    s += 15 * min(1, m["beat"] / 1.5) if mood != "sad" else 15
    if t.get("favourite"): s += 25; why.append("you picked it")
    used = [e["track"] for e in log]
    if t["id"] in used[-3:]: s -= 30; why.append("used in the last 3 reels")
    elif t["id"] in used[-8:]: s -= 10; why.append("used recently")
    v, allv = views.get(t["id"], []), [x for l in views.values() for x in l]
    if len(v) >= 3 and len(allv) >= 6:  # fewer reels than this is luck, not a pattern
        r = (sum(v) / len(v)) / max(1, sum(allv) / len(allv)); s += 20 * (max(.5, min(2, r)) - 1); why.append(f"its reels get {r:.1f}x average views")
    return round(s, 1), why


def usable(t):
    """Guardrails for a single track: the owner's yes, a licence with its credit, the file itself, little clash with the voice."""
    return (t.get("status") == "approved" and bool(t.get("licence")) and bool(t.get("credit"))
            and os.path.exists(path(t.get("file", "?"))) and t.get("measured", {}).get("clash", 1) <= 0.70)


def choose(script, log=None):
    """Never raises: any problem means the calm house music, so music can never stop a reel."""
    house = {"mood": "none", "mood_reason": "-", "track": None}
    try:
        if not load("config/music.json", {"enabled": True}).get("enabled", True): return house | {"note": "music agent is switched off"}
        return _choose(script, log)
    except Exception as e:
        return house | {"note": f"music agent failed ({type(e).__name__}): using the calm house music"}


def _choose(script, log=None):
    lib, log = load(LIB, []), load(LOG, []) if log is None else log
    mood, reason = mood_of(script)
    ok = [t for t in lib if usable(t)]
    pool, note = [t for t in ok if mood in t["moods"]], ""
    if not pool and mood != "sad":
        pool = [t for t in ok if "neutral" in t["moods"]]; note = f"no approved {mood} track yet"
    if not pool: return {"mood": mood, "mood_reason": reason, "track": None, "note": f"no approved {mood} track yet: using the calm house music"}
    views = views_by_track(log); ranked = sorted(((score(t, mood, log, views), t) for t in pool), key=lambda x: -x[0][0])
    (s, why), t = ranked[0]
    return {"mood": mood, "mood_reason": reason, "track": t, "score": s, "why": why, "note": note, "others": [(x[1]["title"], x[0][0]) for x in ranked[1:4]]}


def remember(reel, pick):
    log = [e for e in load(LOG, []) if e["reel"] != reel]
    log.append({"reel": reel, "track": pick["track"]["id"] if pick["track"] else "house", "mood": pick["mood"], "at": dt.date.today().isoformat(), "why": pick.get("why", [])})
    save(LOG, log[-300:])


def mix_filter(voice, sfx, music, secs, out="a"):
    """Music starts on its beat, drops under the voice, fades out at the end."""
    return (f"[{voice}:a]loudnorm=I=-15:TP=-2,aresample=48000,aformat=channel_layouts=stereo,asplit[vo][key];[{sfx}:a]aresample=48000,volume=0.8[sx];"
            f"[{music}:a]loudnorm=I=-19:TP=-3:LRA=7,aresample=48000,aformat=channel_layouts=stereo,equalizer=f=2200:t=q:w=0.8:g=-4,afade=t=in:d=0.15,afade=t=out:st={secs-1.6:.2f}:d=1.6[mu];"
            f"[mu][key]sidechaincompress=threshold=0.03:ratio=4:attack=15:release=280[md];[vo][sx][md]amix=3:normalize=0:duration=first,atrim=0:{secs:.3f},alimiter=limit=0.84:level=0,volume=1dB[{out}]")


def telegram(text):
    try:
        from ops.common import Telegram
        Telegram().send(text)
    except Exception as e: print("telegram failed:", str(e)[:120])


def ig_audio(**p):
    from ops.common import http
    p.update(access_token=os.environ["IG_TOKEN"].strip(), user_id=os.environ["IG_USER_ID"].strip())
    try: return http("GET", "https://graph.facebook.com/v25.0/ig_audio?" + urllib.parse.urlencode(p)).get("audio", [])
    except Exception as e: print("instagram audio failed:", str(e).replace(p["access_token"], "***")[:200]); return []


def monitor():
    from ops.common import esc
    day = dt.datetime.now(dt.timezone(dt.timedelta(hours=5, minutes=30))).date().isoformat()
    slim = lambda a: {k: a.get(k) for k in ("audio_id", "title", "display_artist", "duration_in_ms", "ig_username") if a.get(k)} | {"link": f"https://www.instagram.com/reels/audio/{a['audio_id']}/"}
    out = {"date": day, "trending_music": [slim(a) for a in ig_audio(audio_type="music")], "trending_sounds": [slim(a) for a in ig_audio(audio_type="original_sound")], "ideas": {}}
    if not out["trending_music"] and not out["trending_sounds"]:
        telegram("🎵 Music agent: Instagram gave me no trending list today. Reels still use your approved tracks."); print("RESULT no trending list"); return
    for mood, q in SEARCH.items():
        got = []
        for a in ig_audio(audio_type="music", search_query=q)[:6]:
            if not a.get("download_url"): continue  # full commercial songs: cannot be measured, usually sung
            f = tempfile.mktemp(suffix=".audio")
            try:
                open(f, "wb").write(urllib.request.urlopen(a["download_url"], timeout=60).read()); m = measure(f)
            except Exception as e: print("measure failed", a["title"], type(e).__name__); continue
            finally:
                if os.path.exists(f): os.remove(f)
            t = {"id": a["audio_id"], "measured": m}; got.append(slim(a) | {"measured": m, "score": score(t, mood, [], {})[0]})
        out["ideas"][mood] = sorted(got, key=lambda x: -x["score"])[:3]
    old = sorted(f for f in os.listdir(path("music_watch")) if f < day + ".json") if os.path.isdir(path("music_watch")) else []
    prev = {a["audio_id"] for a in load("music_watch/" + old[-1], {}).get("trending_music", [])} if old else set()
    for a in out["trending_music"]: a["new"] = bool(prev) and a["audio_id"] not in prev
    save(f"music_watch/{day}.json", out)
    L = ["🎵 <b>Music agent</b> · trending on Instagram today"] + [f"{i}. {esc(a['title'])} · {esc(a.get('display_artist', ''))}{' 🆕' if a['new'] else ''}" for i, a in enumerate(out["trending_music"][:5], 1)]
    L += ["", "Best mood ideas (listen, then tell Claude yes or no):"] + [f"• {m}: <a href=\"{v[0]['link']}\">{esc(v[0]['title'])}</a>" for m, v in out["ideas"].items() if v]
    telegram("\n".join(L)); print("RESULT", json.dumps(out, ensure_ascii=False)[:9000])


def main():
    cmd, *a = sys.argv[1:] or ["help"]
    if cmd == "monitor": monitor()
    elif cmd == "choose":
        s = json.load(open(a[0])); p = choose(s); t = p["track"]
        print(f"{s.get('title') or s['id']}\n  mood  {p['mood']} ({p['mood_reason']})\n  track {t['title'] + ' · score ' + str(p['score']) if t else '-'}\n  why   {', '.join(p.get('why', [])) or p['note']}")
    elif cmd in ("approve", "reject"):
        lib = load(LIB, []); hit = [t for t in lib if t["id"] == a[0]]
        if not hit: sys.exit(f"no track {a[0]}")
        hit[0]["status"] = "approved" if cmd == "approve" else "rejected"; save(LIB, lib); print(a[0], hit[0]["status"])
    else: print(__doc__)


if __name__ == "__main__": main()
