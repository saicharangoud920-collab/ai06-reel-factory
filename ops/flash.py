"""Video-first reel (sample): full-screen real footage, a new shot every 2-3 s, captions + one big number.
Usage: python ops/flash.py samples/x.json out.mp4   (FAKE=1 tests the edit without internet)"""
import json, os, re, subprocess, sys, urllib.parse, urllib.request
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
FAKE = os.environ.get("FAKE")
UA = {"User-Agent": "ai06-reel-factory/1.0 (github.com/saicharangoud920-collab)"}
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SFX = os.path.join(ROOT, "remotion/public/sfx")
W, H, FPS = 1080, 1920, 30
work = "out/flash"; os.makedirs(work, exist_ok=True)
run = lambda *a: subprocess.run(["ffmpeg", "-v", "error", "-y", *a], check=True)
norm = lambda s: re.sub(r"[^a-z0-9]", "", s.lower())


def clip(cid):
    p = f"{work}/{cid}.mp4"
    if os.path.exists(p): return p, "x"
    if FAKE:
        run("-f", "lavfi", "-i", f"testsrc2=s=1920x1080:d=12:r=30,hue=h={cid % 360}", p); return p, "x"
    q = urllib.parse.urlencode({"key": os.environ["PIXABAY_API_KEY"].strip(), "id": cid})
    h = json.load(urllib.request.urlopen(urllib.request.Request("https://pixabay.com/api/videos/?" + q, headers=UA), timeout=30))["hits"][0]
    fs = [f for f in h["videos"].values() if f.get("url") and 0 < f["size"] < 200_000_000]
    full = [f for f in fs if f["height"] >= 1920]
    f = min(full, key=lambda f: f["height"]) if full else max(fs, key=lambda f: f["height"])
    open(p, "wb").write(urllib.request.urlopen(urllib.request.Request(f["url"], headers=UA), timeout=180).read())
    return p, h["user"]


def speak(text, path):
    if FAKE:
        words, t = [], 0.1
        for w in text.split():
            d = 0.12 + 0.05 * len(w); words.append({"text": w.strip(".,?"), "start": t, "end": t + d}); t += d + (0.25 if w[-1] in ".?" else 0.03)
        run("-f", "lavfi", "-i", f"sine=220:d={t+.8}", path); return words
    from factory.tts import synthesize
    return synthesize(text, path)


def dur(p):
    return float(subprocess.check_output(["ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0", p]))


def merge(words, subs):
    """'ninety two crore rupees' -> one caption token '₹92 crore'."""
    out, i = [], 0
    while i < len(words):
        for k, v in subs.items():
            tgt, acc, j = norm(k), "", i
            while j < len(words) and len(acc) < len(tgt): acc += norm(words[j]["text"]); j += 1
            if acc == tgt:
                out.append({"text": v, "start": words[i]["start"], "end": words[j - 1]["end"]}); i = j; break
        else: out.append(words[i]); i += 1
    return out


def ts(t):
    t = max(t, 0); return f"{int(t//3600)}:{int(t%3600//60):02d}:{t%60:05.2f}"


sc = json.load(open(sys.argv[1])); out = sys.argv[2]
T, segs, voices, fx, ass, users = 0.0, [], [], [], [], set()
for bi, b in enumerate(sc["beats"]):
    vp = f"{work}/v{bi}.mp3"; raw = speak(b["voice"], vp)
    end = raw[-1]["end"] + (1.1 if b.get("end") else 0.22)
    # word timings, captions
    words = merge(raw, sc["subs"]); groups, g = [], []
    src = b["voice"]
    pos = 0
    for w in raw:  # does punctuation follow this word? then break the caption there
        k = src.lower().find(w["text"].lower(), pos); w["stop"] = False
        if k >= 0: pos = k + len(w["text"]); w["stop"] = src[pos:pos + 1] in ".?,"
    ends = {round(w["end"], 3) for w in raw if w["stop"]}
    for w in words:
        if g and (len(g) == 3 or sum(len(x["text"]) for x in g) + len(w["text"]) > 14): groups.append(g); g = []
        g.append(w)
        if round(w["end"], 3) in ends: groups.append(g); g = []
    if g: groups.append(g)
    bigs = []
    for text, key, d in b.get("big", []):
        w0 = next((w for w in raw if norm(w["text"]).startswith(key)), raw[0]); s = T + w0["start"]; e = min(s + d, T + end)
        bigs.append((s, e)); size = 430 if len(text) <= 8 else 335; y = b.get('big_y', 760)
        ass.append(f"Dialogue: 2,{ts(s)},{ts(e)},Big,,0,0,0,,{{\\an5\\pos(540,{y})\\fs{size}\\fscx160\\fscy160\\alpha&HFF&\\t(0,90,\\fscx96\\fscy96\\alpha&H00&)\\t(90,170,\\fscx100\\fscy100)\\t(170,{int((e-s)*1000)},\\fscx106\\fscy106)}}{text}")
        fx.append(("hit", s, 1.0))
    if not b.get("end"):
        for gi, g in enumerate(groups):
            ge = groups[gi + 1][0]["start"] if gi + 1 < len(groups) else end
            for wi, w in enumerate(g):
                s, e = T + w["start"], T + (g[wi + 1]["start"] if wi + 1 < len(g) else min(ge, w["end"] + .5))
                line = " ".join(("{\\c&H0B9EF5&}" + x["text"].upper() + "{\\c&HFFFFFF&}") if x is w else x["text"].upper() for x in g)
                pop = "\\fscx88\\fscy88\\t(0,70,\\fscx100\\fscy100)" if wi == 0 else ""
                ass.append(f"Dialogue: 1,{ts(s)},{ts(e)},Cap,,0,0,0,,{{\\an5\\pos(540,1310){pop}}}{line}")
    else:
        for (txt, y, sty), w in zip((("SEE IT.", 520, "Big"), ("SIMPLIFY IT.", 760, "Big"), ("SOLVE IT.", 1000, "Big"), ("SSS", 1310, "Sss")), [groups[0][0], groups[1][0], groups[2][0], groups[-1][-1]]):
            ass.append(f"Dialogue: 2,{ts(T+w['start'])},{ts(T+end)},{sty},,0,0,0,,{{\\an5\\pos(540,{y})\\fs{260 if sty=='Big' else 430}\\fscx130\\fscy130\\t(0,100,\\fscx100\\fscy100)}}{txt}")
        ass.append(f"Dialogue: 2,{ts(T+groups[-1][-1]['start'])},{ts(T+end)},Tag,,0,0,0,,{{\\an5\\pos(540,1560)\\fs84}}@ai_engineer06")
    # shots
    n = len(b["shots"]); frames = round((T + end) * FPS) - round(T * FPS)
    cuts = [round(frames * k / n) for k in range(n + 1)]
    # cut on a word start nearest to the even split, so the picture changes with the voice
    for k in range(1, n):
        cuts[k] = min((round(w["start"] * FPS) for w in raw if 20 < w["start"] * FPS < frames - 20), key=lambda f: abs(f - cuts[k]), default=cuts[k])
    cuts = sorted(set(cuts))
    for k, s in enumerate(b["shots"][:len(cuts) - 1]):
        src_p, who = clip(s["id"]); users.add(who); nf = cuts[k + 1] - cuts[k]; d = nf / FPS
        ss = s.get("ss", min(1.0, max(0, dur(src_p) - d - .3)))
        seg = f"{work}/s{len(segs):02d}.mp4"
        z = f"(1.02+0.07*t/{d:.3f}+0.10*exp(-t*12))"
        dark = 0.45 if b.get("end") else 0.0; lift = s.get("lift", 0.05)
        run("-stream_loop", "-1", "-ss", f"{ss:.2f}", "-i", src_p, "-an", "-vf",
            f"fps={FPS},scale={W}:{H}:force_original_aspect_ratio=increase:flags=lanczos,crop={W}:{H}:(iw-{W})*{s.get('fx', .5)}:(ih-{H})/2,setsar=1,"
            f"scale=w='2*trunc({W}*{z}/2)':h='2*trunc({H}*{z}/2)':eval=frame:flags=bicubic,crop={W}:{H},"
            f"eq=contrast=1.06:brightness={lift}:saturation=1.3:gamma={s.get('gamma', 1.25)},drawbox=c=black@{dark}:t=fill,vignette=PI/9,format=yuv420p",
            "-frames:v", str(nf), "-c:v", "libx264", "-preset", "fast", "-crf", "17", "-r", str(FPS), seg)
        segs.append(seg)
    for name in b.get("sfx", []): fx.append((name, T + .02, .5))
    voices.append((vp, T, end)); T += end
total = T
# soft sounds made here: a deep hit for big numbers, a real Indian phone ring, a slow low heartbeat under the music
SND = {"hit": "aevalsrc='0.55*(sin(2*PI*55*t)+0.6*sin(2*PI*110*t)+0.25*sin(2*PI*165*t))*exp(-3.5*t)*min(1,t*120)':d=1.4:s=48000",
       "ring": "aevalsrc='0.5*sin(2*PI*400*t)*(0.5+0.5*sin(2*PI*25*t))*between(mod(t,0.6),0,0.4)*min(1,min(mod(t,0.6)*60,max(0,0.4-mod(t,0.6))*60))':d=1.0:s=48000,lowpass=f=1800",
       "pulse": f"aevalsrc='0.5*(sin(2*PI*60*mod(t,1.2))+0.5*sin(2*PI*120*mod(t,1.2)))*exp(-8*mod(t,1.2))*min(1,mod(t,1.2)*150)':d={total:.2f}:s=48000"}
for name, src in SND.items():
    run("-f", "lavfi", "-i", src, "-ac", "2", f"{work}/{name}.wav")
open(f"{work}/list.txt", "w").write("".join(f"file '{os.path.abspath(s)}'\n" for s in segs))
run("-f", "concat", "-safe", "0", "-i", f"{work}/list.txt", "-c", "copy", f"{work}/silent.mp4")
ass.append(f"Dialogue: 0,{ts(0)},{ts(total)},Tag,,0,0,0,,{{\\an5\\pos(540,1700)\\fs40\\alpha&H50&}}Illustrative footage: Pixabay")
open(f"{work}/s.ass", "w").write(f"""[Script Info]
ScriptType: v4.00+
PlayResX: {W}
PlayResY: {H}
WrapStyle: 2
[V4+ Styles]
Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, BackColour, Bold, Italic, Underline, StrikeOut, ScaleX, ScaleY, Spacing, Angle, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding
Style: Cap,Poppins,150,&H00FFFFFF,&H00FFFFFF,&H00000000,&H90000000,1,0,0,0,100,100,0,0,1,10,5,5,40,40,0,1
Style: Big,Anton,220,&H00FFFFFF,&H00FFFFFF,&H00000000,&H90000000,0,0,0,0,100,100,2,0,1,8,8,5,20,20,0,1
Style: Sss,Anton,300,&H000B9EF5,&H00FFFFFF,&H00000000,&H90000000,0,0,0,0,100,100,6,0,1,8,8,5,20,20,0,1
Style: Tag,Poppins,58,&H00FFFFFF,&H00FFFFFF,&H00000000,&H90000000,1,0,0,0,100,100,0,0,1,3,1,5,20,20,0,1
[Events]
Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
""" + "\n".join(ass) + "\n")
ins, f, vl, xl = [], [], [], []
for i, (p, t, e) in enumerate(voices):
    ins += ["-i", p]; f.append(f"[{i}:a]atrim=0:{e:.3f},afade=t=out:st={e-.06:.3f}:d=0.06,aresample=48000,aformat=channel_layouts=stereo,adelay={int(t*1000)}:all=1[v{i}]"); vl.append(f"[v{i}]")
k = len(voices)
for j, (name, t, vol) in enumerate(fx):
    ins += ["-i", f"{work}/{name}.wav"]; f.append(f"[{k+j}:a]aresample=48000,aformat=channel_layouts=stereo,volume={vol*.45:.2f},adelay={max(0,int(t*1000))}:all=1[x{j}]"); xl.append(f"[x{j}]")
m = k + len(fx); ins += ["-stream_loop", "-1", "-i", os.path.join(ROOT, "remotion/public/music/ai06-ambient-1.mp3"), "-i", f"{work}/silent.mp4", "-i", f"{work}/pulse.wav"]
f += ["".join(vl) + f"amix={len(vl)}:normalize=0,highpass=f=85,equalizer=f=250:t=q:w=1:g=-2,equalizer=f=3200:t=q:w=1:g=2.5,acompressor=threshold=0.1:ratio=3:attack=8:release=120:makeup=1.6,asplit[vo][key]", "".join(xl) + f"amix={len(xl)}:normalize=0[sx]",
      f"[{m}:a]aresample=48000,aformat=channel_layouts=stereo,volume=0.75[m0]", f"[{m+2}:a]volume=0.35[pu]", "[m0][pu]amix=2:normalize=0,afade=t=in:d=0.4[mu]", "[mu][key]sidechaincompress=threshold=0.04:ratio=4:attack=30:release=450[md]",
      f"[vo][sx][md]amix=3:normalize=0:duration=longest,atrim=0:{total:.3f},loudnorm=I=-14:TP=-1.5:LRA=9,aresample=48000[a]", f"[{m+1}:v]ass={work}/s.ass:fontsdir=fonts[v]"]
run(*ins, "-filter_complex", ";".join(f), "-map", "[v]", "-map", "[a]", "-t", f"{total:.3f}", "-c:v", "libx264", "-preset", "medium", "-crf", "21", "-maxrate", "8M", "-bufsize", "16M", "-c:a", "aac", "-b:a", "192k", "-movflags", "+faststart", out)
# separate voice and effects tracks, so music can be tried without a new render
sub = [x for x in f if re.match(r"\[\d+:a\]", x) and re.search(r"\[[vx]\d+\]$", x)]
sub += ["".join(vl) + f"amix={len(vl)}:normalize=0,highpass=f=85,equalizer=f=250:t=q:w=1:g=-2,equalizer=f=3200:t=q:w=1:g=2.5,acompressor=threshold=0.1:ratio=3:attack=8:release=120:makeup=1.6,apad,atrim=0:{total:.3f}[vo]", "".join(xl) + f"amix={len(xl)}:normalize=0,apad,atrim=0:{total:.3f}[sx]"]
run(*ins, "-filter_complex", ";".join(sub), "-map", "[vo]", f"{work}/voice.flac", "-map", "[sx]", f"{work}/sfx.flac")
print(f"RESULT ok {total:.1f}s, {len(segs)} shots, average {total/len(segs):.1f}s; creators: {', '.join(sorted(users))}")
