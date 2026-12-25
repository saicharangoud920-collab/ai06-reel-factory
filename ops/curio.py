"""Render a Hindi "why / what if" reel with the Curio composition.
Usage: python ops/curio.py reels/curio/<topic>.json  ->  out/<id>.mp4 (not posted)."""
import json
import os
import re
import subprocess
import sys

sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from factory.tts import synthesize  # noqa: E402

FPS = 30
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
REM = os.path.join(ROOT, "remotion")


def dur(mp3):
    out = subprocess.run(["ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0", mp3],
                         capture_output=True, text=True, check=True).stdout
    return float(out.strip())


def clean(w):
    return re.sub(r"[^\w\u0900-\u097F]", "", w)


def main(path):
    sc = json.load(open(path))
    sid = sc["id"]
    vdir = os.path.join(REM, "public", "curio", sid)
    os.makedirs(vdir, exist_ok=True)
    scenes, words, sfx = [], [], []
    t = 0
    for i, s in enumerate(sc["scenes"], 1):
        mp3 = os.path.join(vdir, f"s{i:02d}.mp3")
        ws = synthesize(s["voice"], mp3, lang=sc.get("lang", "hi"))
        d = max(int((dur(mp3) + 0.35) * FPS), 2 * FPS)
        hl = {clean(h) for h in s.get("hl", [])}
        for w in ws:
            words.append({"text": w["text"], "from": t + int(w["start"] * FPS), "to": t + int(w["end"] * FPS),
                          "hl": clean(w["text"]) in hl})
        scenes.append({"type": s["type"], "from": t, "dur": d, "audio": f"curio/{sid}/s{i:02d}.mp3", "tag": s.get("tag")})
        if i > 1:
            sfx.append({"src": "sfx/whoosh.wav", "at": t - 2, "vol": 0.55})
        if s["type"] in ("weight_spread", "grip"):
            sfx.append({"src": "sfx/impact.wav", "at": t + 24, "vol": 0.45})
        if i == len(sc["scenes"]):
            sfx.append({"src": "sfx/riser.wav", "at": max(0, t - 40), "vol": 0.35})
        t += d
    props = {"total": t, "scenes": scenes, "words": words, "sfx": sfx, "music": "music/ai06-ambient-1.mp3"}
    os.makedirs(os.path.join(ROOT, "out"), exist_ok=True)
    pp = os.path.join(ROOT, "out", f"{sid}.props.json")
    json.dump(props, open(pp, "w"), ensure_ascii=False)
    raw = os.path.join(ROOT, "out", f"{sid}.raw.mp4")
    subprocess.run(["npx", "remotion", "render", "src/index.ts", "Curio", raw, f"--props={pp}",
                    "--codec=h264", "--crf=18", "--concurrency=4", "--log=warn"], cwd=REM, check=True)
    final = os.path.join(ROOT, "out", f"{sid}.mp4")
    subprocess.run(["ffmpeg", "-y", "-v", "error", "-i", raw, "-c:v", "copy", "-af", "loudnorm=I=-14:TP=-1.5:LRA=11",
                    "-c:a", "aac", "-b:a", "192k", "-movflags", "+faststart", final], check=True)
    print(f"{sid}: {t / FPS:.1f}s, {len(scenes)} scenes, {len(words)} words")


if __name__ == "__main__":
    main(sys.argv[1])
