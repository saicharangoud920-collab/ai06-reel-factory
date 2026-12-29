"""ai06 Music agent: gets the FINISHED edit (no music), studies it, picks a track, lines it up with the edit and adds it.
It also watches Instagram's trending audio and learns from views.

python ops/music_agent.py add edit.mp4 script.json out.mp4 [timeline.json]   the main job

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
    """Any death makes the reel sad, whatever else is said. Then the writer's own "mood" wins. Otherwise count mood words."""
    parts = script.get("beats") or script.get("scenes") or []
    text = " ".join([str(script.get("title", ""))] * 3 + [p.get("voice", "") for p in parts]).lower()
    # not a death in the story: cricket's "death overs", or a court's death sentence
    text = re.sub(r"death (?:overs?|bowl\w*)|death (?:sentence|penalty)|sentenced (?:\w+ ){0,3}to death", lambda m: "sentenced" if "sentence" in m[0] or "penalty" in m[0] else "overs", text)
    hits = {m: re.findall(rf"\b(?:{w})\b", text) for m, w in WORDS.items()}
    sports = len(hits["sport"])
    if hits["sad"] and sports < 4: return "sad", "words: " + ", ".join(sorted(set(hits["sad"]))[:3])
    if script.get("mood") in WORDS: return script["mood"], "the writer set it"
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
        if not re.fullmatch(r"\d{4}-\d\d-\d\d\.json", f): continue  # other agents keep their own files here
        try: day = json.load(open(os.path.join(d, f)))
        except (OSError, ValueError): continue
        for r in day.get("reels", []):
            if isinstance(r.get("views"), (int, float)): seen[r["id"]] = r["views"]
    out = {}
    for e in log:
        if e["reel"] in seen: out.setdefault(e["track"], []).append(seen[e["reel"]])
    return out


def score(t, mood, log, views, edit=None):
    m, why, s = t["measured"], [], 0.0
    lo, hi = TEMPO[mood]; bpm = m["bpm"]
    ok = any(lo <= b <= hi for b in (bpm, bpm * 2, bpm / 2)); s += 20 if ok else 6; why.append(f"{bpm} BPM " + ("fits" if ok else "is off") + f" for {mood}")
    s += 30 * max(0, min(1, (0.75 - m["clash"]) / 0.45)); why.append(f"{'low' if m['clash'] < .4 else 'medium' if m['clash'] < .55 else 'high'} clash with the voice")
    s += 15 * min(1, m["beat"] / 1.5) if mood != "sad" else 15
    if edit:
        gap = abs(track_energy(m) - edit["energy"]); s += 20 * (1 - gap); why.append("energy " + ("matches" if gap < .2 else "is close to" if gap < .4 else "differs from") + " the edit")
    if t.get("favourite"): s += 25; why.append("you picked it")
    used = [e["track"] for e in log]
    if t["id"] in used[-3:]: s -= 30; why.append("used in the last 3 reels")
    elif t["id"] in used[-8:]: s -= 10; why.append("used recently")
    v, allv = views.get(t["id"], []), [x for l in views.values() for x in l]
    if len(v) >= 3 and len(allv) >= 6:  # fewer reels than this is luck, not a pattern
        r = (sum(v) / len(v)) / max(1, sum(allv) / len(allv)); s += 20 * (max(.5, min(2, r)) - 1); why.append(f"its reels get {r:.1f}x average views")
    return round(s, 1), why


def usable(t, preview=False):
    """Guardrails for a single track: the owner's yes, a licence with its credit, the file itself, little clash with the voice."""
    return ((t.get("status") == "approved" or (preview and t.get("status") == "candidate")) and bool(t.get("licence")) and bool(t.get("credit"))
            and os.path.exists(path(t.get("file", "?"))) and t.get("measured", {}).get("clash", 1) <= 0.70)


def choose(script, log=None, edit=None, preview=False):
    """Never raises: any problem means the calm house music, so music can never stop a reel."""
    house = {"mood": "none", "mood_reason": "-", "track": None}
    try:
        if not load("config/music.json", {"enabled": True}).get("enabled", True): return house | {"note": "music agent is switched off"}
        return _choose(script, log, edit, preview)
    except Exception as e:
        return house | {"note": f"music agent failed ({type(e).__name__}): using the calm house music"}


def _choose(script, log=None, edit=None, preview=False):
    lib, log = load(LIB, []), load(LOG, []) if log is None else log
    mood, reason = mood_of(script)
    ok = [t for t in lib if usable(t, preview)]
    pool, note = [t for t in ok if mood in t["moods"]], ""
    if not pool and mood != "sad":
        pool = [t for t in ok if "neutral" in t["moods"]]; note = f"no approved {mood} track yet"
    if not pool: return {"mood": mood, "mood_reason": reason, "track": None, "note": f"no approved {mood} track yet: using the calm house music"}
    views = views_by_track(log); ranked = sorted(((score(t, mood, log, views, edit), t) for t in pool), key=lambda x: -x[0][0])
    (s, why), t = ranked[0]
    return {"mood": mood, "mood_reason": reason, "track": t, "score": s, "why": why, "note": note, "others": [(x[1]["title"], x[0][0]) for x in ranked[1:4]]}


def remember(reel, pick):
    log = [e for e in load(LOG, []) if e["reel"] != reel]
    log.append({"reel": reel, "track": pick["track"]["id"] if pick["track"] else "house", "mood": pick["mood"], "at": dt.date.today().isoformat(), "why": pick.get("why", [])})
    save(LOG, log[-300:])


def onsets(file, secs=None):
    """How strongly the sound hits at each moment (43 values a second)."""
    import numpy as np
    x = np.frombuffer(subprocess.check_output(["ffmpeg", "-v", "error", "-i", file, *(["-t", str(secs)] if secs else []), "-vn", "-ac", "1", "-ar", "22050", "-f", "f32le", "-"]), np.float32)
    n = len(x) // 512; X = x[:n * 512].reshape(n, 512); S = np.log1p(20 * np.abs(np.fft.rfft(X * np.hanning(512), axis=1)))
    return np.r_[0, np.maximum(np.diff(S, axis=0), 0).sum(1)], np.sqrt((X ** 2).mean(1)), 22050 / 512


def study(video, timeline=None):
    """Watch the finished edit: cuts, movement, light, colour, big moments and gaps in the voice."""
    import numpy as np
    w, h, fps = 54, 96, 15
    v = np.frombuffer(subprocess.check_output(["ffmpeg", "-v", "error", "-i", video, "-an", "-vf", f"fps={fps},scale={w}:{h}", "-pix_fmt", "rgb24", "-f", "rawvideo", "-"]), np.uint8).reshape(-1, h, w, 3).astype(np.float32) / 255
    g = v[:, : int(h * .6)].mean(3); d = np.abs(np.diff(g, axis=0)).mean((1, 2))  # upper part: captions would look like movement
    hist = np.stack([np.histogram(f, 24, (0, 1))[0] for f in g]) / g[0].size; hd = np.abs(np.diff(hist, axis=0)).sum(1)
    peak = d / (np.median(d) + .004) ; cuts = []
    for k in np.argsort(-(hd + d * 4)):
        if (hd[k] > .45 or d[k] > .12) and all(abs(k - c) > fps * .5 for c in cuts): cuts.append(int(k))
    cuts = sorted(cuts); still = np.ones(len(d), bool)
    for c in cuts: still[max(0, c - 1):c + 4] = False
    secs = len(v) / fps; move = float(d[still].mean()) if still.any() else 0.0
    sat = float((v.max(3) - v.min(3)).mean()); light = float(g.mean())
    _, r, af = onsets(video); quiet = r < .12 * np.percentile(r, 90); gaps, start = [], None
    for k, q in enumerate(np.r_[quiet, False]):
        if q and start is None: start = k
        elif not q and start is not None:
            if (k - start) / af > .35: gaps.append([round(start / af, 2), round(k / af, 2)])
            start = None
    pace = len(cuts) / secs * 60
    tl = timeline or {}
    return {"seconds": round(secs, 2), "cuts": tl.get("cuts") or [round((c + 1) / fps, 2) for c in cuts], "cuts_seen": len(cuts), "cuts_per_minute": round(pace, 1), "movement": round(move, 4),
            "light": round(light, 2), "colour": round(sat, 2), "moments": tl.get("moments", []), "voice_gaps": gaps,
            "energy": round(max(0, min(1, .55 * min(1, pace / 30) + .45 * min(1, move / .02))), 2)}


def track_energy(m):
    b = m["bpm"] * 2 if m["bpm"] < 85 else m["bpm"]
    return max(0, min(1, .6 * (b - 75) / 95 + .4 * m["beat"] / 1.8))


def line_up(music, edit):
    """Slide the track along the edit until its strongest beats land on the big moments and cuts. Returns (start, share of moments on a beat)."""
    import numpy as np
    env, loud, fps = onsets(music); env = env / (np.percentile(env, 98) + 1e-6)
    near = np.minimum(1.5, np.maximum.reduce([np.roll(env, k) for k in (-1, 0, 1)]))
    marks = [(0.0, 2.0)] + [(m, 3.0) for m in edit["moments"]] + [(c, 1.0) for c in edit["cuts"]]
    marks = [(int(t * fps), w) for t, w in marks if t < edit["seconds"] - .2]; need = int(edit["seconds"] * fps); last = len(env) - need - 2
    if last <= 0: return 0.0, None
    csum = np.r_[0, np.cumsum(loud)]; avg = (csum[need:need + last] - csum[:last]) / need; floor = .85 * np.median(avg)
    tot = np.zeros(last)
    for t, w in marks: tot += w * near[t:t + last]
    tot[avg < floor] = -1; o = int(np.argmax(tot))
    hit = [near[o + int(m * fps)] > .5 for m in edit["moments"] if m < edit["seconds"] - .2]
    return round(max(0, o / fps - .02), 3), (round(sum(hit) / len(hit), 2) if hit else None)


def mix_filter(edit, music, secs, moments=(), out="a"):
    """Music drops under the voice, lifts for a moment at each big number, and fades out at the end."""
    lift = "+".join(["1"] + [f"0.5*gte(t,{m:.2f})*exp(-3*(t-{m:.2f}))" for m in moments])
    return (f"[{edit}:a]loudnorm=I=-15:TP=-2,aresample=48000,aformat=channel_layouts=stereo,asplit[vo][key];"
            f"[{music}:a]loudnorm=I=-19:TP=-3:LRA=7,aresample=48000,aformat=channel_layouts=stereo,equalizer=f=2200:t=q:w=0.8:g=-4,afade=t=in:d=0.15,afade=t=out:st={secs-1.6:.2f}:d=1.6[mu];"
            f"[mu][key]sidechaincompress=threshold=0.03:ratio=4:attack=15:release=280,volume='{lift}':eval=frame[md];[vo][md]amix=2:normalize=0:duration=first,atrim=0:{secs:.3f},alimiter=limit=0.84:level=0,volume=1dB[{out}]")


def parts_of(script, timeline, secs):
    """The story's parts with their own mood, as the writer marked them: [(start, end, mood)]. Parts under 6 s join the one before."""
    marks = [(float(t), m) for t, m in (timeline or {}).get("parts", []) if m in WORDS]
    if not marks or mood_of(script)[0] == "sad": return []
    out = []
    for t, m in marks:
        if out and (out[-1][1] == m or t - out[-1][0] < 6 or secs - t < 6): continue
        out.append((t if out else 0.0, m))
    return [(t, out[k + 1][0] if k + 1 < len(out) else secs, m) for k, (t, m) in enumerate(out)] if len(out) > 1 else []


def bed(script, edit, parts, file, preview=False):
    """One soundtrack from several tracks: each part gets music for its own mood, changing over exactly on a cut."""
    ins, f, used, info, X = [], [], [], [], .5
    for k, (a, b, mood) in enumerate(parts):
        near = min(edit["cuts"] or [a], key=lambda c: abs(c - a)); a = near if k and abs(near - a) < .6 else a
        parts[k] = (a, b, mood)
        if k: parts[k - 1] = (parts[k - 1][0], a, parts[k - 1][2])
    for k, (a, b, mood) in enumerate(parts):
        p = choose({"id": "part", "mood": mood}, log=used, edit=edit, preview=preview); t = p["track"]
        if not t: return None
        sub = {"seconds": b - a, "moments": [round(m - a, 2) for m in edit["moments"] if a <= m < b], "cuts": [round(c - a, 2) for c in edit["cuts"] if a < c < b]}
        start, hit = line_up(path(t["file"]), sub); n = b - a + (X if k + 1 < len(parts) else 0)
        ins += ["-ss", str(start), "-t", f"{n:.3f}", "-i", path(t["file"])]
        f.append(f"[{k}:a]loudnorm=I=-19:TP=-3:LRA=7,aresample=48000,aformat=channel_layouts=stereo,atrim=0:{n:.3f},apad=whole_dur={n:.3f}" + (f",afade=t=out:st={n-X:.3f}:d={X}" if k + 1 < len(parts) else "") + (",afade=t=in:d=0.06" if k else "") + f",adelay={int(a*1000)}:all=1[p{k}]")
        info.append({"from": round(a, 1), "to": round(b, 1), "mood": mood, "track": t["title"], "why": p["why"], "moments_on_beat": hit, "credit": t["credit"]}); used.append({"reel": "part", "track": t["id"]})
    f.append("".join(f"[p{k}]" for k in range(len(parts))) + f"amix={len(parts)}:normalize=0:duration=longest[o]")
    subprocess.run(["ffmpeg", "-v", "error", "-y", *ins, "-filter_complex", ";".join(f), "-map", "[o]", file], check=True)
    return info


def add(video, script, out, timeline=None, preview=False):
    """The whole job. A reel always comes out: chosen track, else house music, else the edit as it is."""
    try: edit = study(video, timeline)
    except Exception as e: print("could not study the edit:", type(e).__name__, str(e)[:120]); edit = None
    secs = edit["seconds"] if edit else float(subprocess.check_output(["ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0", video]))
    pick = choose(script, edit=edit, preview=preview); t = pick["track"]; house = path("remotion/public/music/ai06-ambient-1.mp3")
    parts, story = [], None
    try:
        parts = parts_of(script, timeline, secs) if edit else []
        if parts:
            story = tempfile.mktemp(suffix=".wav"); info = bed(script, edit, parts, story, preview)
            if not info: story = None
    except Exception as e: print("part-by-part music failed, using one track:", type(e).__name__, str(e)[:120]); story = None
    for music in ([story] if story else []) + ([path(t["file"])] if t else []) + [house]:
        try:
            start, on_beat = line_up(music, edit) if edit and music not in (house, story) else (0.0, None)
            subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", video, "-ss", str(start), "-stream_loop", "-1", "-i", music, "-filter_complex", mix_filter(0, 1, secs, edit["moments"] if edit else ()),
                            "-map", "0:v", "-map", "[a]", "-t", f"{secs:.3f}", "-c:v", "copy", "-c:a", "aac", "-b:a", "192k", "-movflags", "+faststart", out], check=True)
            if music == house: pick = pick | {"track": None}
            if music == story:
                pick |= {"edit": edit, "parts": info, "caption_credit": 'Music: ' + ", ".join(dict.fromkeys(f'"{i["track"]}"' for i in info)) + " Kevin MacLeod (incompetech.com), CC BY 4.0, shortened"}; break
            pick |= {"edit": edit, "start": start, "moments_on_beat": on_beat, "caption_credit": pick["track"]["credit"] if pick["track"] else ""}; break
        except Exception as e: print("mix failed:", os.path.basename(music), type(e).__name__)
    else:
        import shutil; shutil.copy(video, out); pick = pick | {"track": None, "note": "no music could be added"}
    json.dump(pick, open(out + ".music.json", "w", encoding="utf-8"), indent=1, ensure_ascii=False)
    return pick


def explain(p):
    t, e = p["track"], p.get("edit") or {}
    if p.get("parts"): return "\n".join(["music follows the story:"] + [f"{i['from']}-{i['to']}s {i['mood']}: {i['track']} ({', '.join(i['why'])}; big moments on a beat: {i['moments_on_beat']})" for i in p["parts"]])
    return "\n".join([f"mood: {p['mood']} ({p['mood_reason']})", f"edit: {len(e.get('cuts', []))} cuts, {e.get('cuts_per_minute')}/min, movement {e.get('movement')}, light {e.get('light')}, energy {e.get('energy')}, {len(e.get('voice_gaps', []))} voice gaps, {len(e.get('moments', []))} big moments",
                      f"track: {t['title'] if t else 'house music'}" + (f", score {p.get('score')}, from {p.get('start')}s, big moments on a beat: {p.get('moments_on_beat')}" if t else ""), "why: " + (", ".join(p.get("why", [])) or p.get("note", "")), f"next best: {p.get('others')}"])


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
    elif cmd == "add": print(explain(add(a[0], json.load(open(a[1])), a[2], json.load(open(a[3])) if len(a) > 3 else None)))
    elif cmd == "choose":
        s = json.load(open(a[0])); p = choose(s); t = p["track"]
        print(f"{s.get('title') or s['id']}\n  mood  {p['mood']} ({p['mood_reason']})\n  track {t['title'] + ' · score ' + str(p['score']) if t else '-'}\n  why   {', '.join(p.get('why', [])) or p['note']}")
    elif cmd in ("approve", "reject"):
        lib = load(LIB, []); hit = [t for t in lib if t["id"] == a[0]]
        if not hit: sys.exit(f"no track {a[0]}")
        hit[0]["status"] = "approved" if cmd == "approve" else "rejected"; save(LIB, lib); print(a[0], hit[0]["status"])
    else: print(__doc__)


if __name__ == "__main__": main()
