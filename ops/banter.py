"""Render a two-friend comedy chat (Telugu) with the Banter composition.

Script comes base64-encoded in $BANTER_B64 (JSON: title, names, outro, lines[{who, text, punch?}]).
Output: out/banter.mp4. Not part of the ai06 posting pipeline.
"""
import asyncio
import base64
import json
import os
import subprocess

import edge_tts

FPS = 30
VOICES = [  # (voice, rate, pitch) for friend 0 and friend 1
    ("te-IN-MohanNeural", "+0%", "+14Hz"),
    ("te-IN-MohanNeural", "+8%", "-10Hz"),
]


async def synth(text, path, who):
    v, r, p = VOICES[who]
    await edge_tts.Communicate(text, v, rate=r, pitch=p).save(path)


def dur(path):
    out = subprocess.run(["ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0", path],
                         capture_output=True, text=True).stdout
    return float(out.strip())


def main():
    s = json.loads(base64.b64decode(os.environ["BANTER_B64"]).decode("utf-8"))
    pub = "remotion/public/banter"
    os.makedirs(pub, exist_ok=True)
    os.makedirs("out", exist_ok=True)
    t = 20
    lines = []
    for i, ln in enumerate(s["lines"]):
        mp3 = f"{pub}/l{i:02d}.mp3"
        for attempt in range(3):
            try:
                asyncio.run(synth(ln["text"], mp3, ln["who"]))
                break
            except Exception:
                if attempt == 2:
                    raise
        d = round(dur(mp3) * FPS) + 8
        lines.append({"who": ln["who"], "text": ln["text"], "audio": f"banter/l{i:02d}.mp3", "from": t, "dur": d,
                      "punch": bool(ln.get("punch"))})
        t += d + (30 if ln.get("punch") else 6)
    total = t + 75
    props = {"total": total, "title": s.get("title", ""), "names": s["names"], "lines": lines,
             "music": "music/ai06-ambient-1.mp3", "outro": s.get("outro", "")}
    json.dump(props, open("out/banter-props.json", "w"), ensure_ascii=False)
    subprocess.run(["npx", "remotion", "render", "src/index.ts", "Banter", "../out/raw.mp4",
                    "--props=../out/banter-props.json", "--codec=h264", "--crf=18", "--concurrency=4"],
                   cwd="remotion", check=True)
    subprocess.run(["ffmpeg", "-y", "-v", "error", "-i", "out/raw.mp4", "-c:v", "copy", "-af", "loudnorm=I=-14:TP=-1.5:LRA=11",
                    "-c:a", "aac", "-b:a", "192k", "out/banter.mp4"], check=True)
    print(f"done: {total / FPS:.1f}s")


if __name__ == "__main__":
    main()
