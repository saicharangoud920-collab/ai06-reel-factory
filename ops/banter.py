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
import numpy as np
import wave

FPS = 30
VOICES = [  # (voice, rate, pitch) for friend 0 and friend 1
    ("te-IN-MohanNeural", "+22%", "+18Hz"),
    ("te-IN-MohanNeural", "+14%", "-14Hz"),
]


def envelope(mp3, frames):
    """Loudness per video frame (0-1), for lip-sync."""
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", mp3, "-ac", "1", "-ar", "16000", "-f", "s16le", "-"],
                         capture_output=True, check=True).stdout
    a = np.frombuffer(raw, dtype=np.int16).astype(np.float32) / 32768
    hop = 16000 // FPS
    rms = np.array([np.sqrt(np.mean(a[i * hop:(i + 1) * hop] ** 2)) if i * hop < len(a) else 0.0 for i in range(frames)])
    ref = np.percentile(rms[rms > 0], 95) if np.any(rms > 0) else 1
    e = np.clip(rms / max(ref, 1e-4), 0, 1)
    e = np.convolve(e, [0.25, 0.5, 0.25], mode="same")
    e[e < 0.12] = 0
    return [round(float(x), 3) for x in e]


def ambience(path, seconds):
    """Night on the canal: crickets + soft water, synthesized."""
    sr = 22050
    n = int(seconds * sr)
    rng = np.random.default_rng(7)
    out = np.zeros(n, dtype=np.float32)
    t = np.arange(int(0.018 * sr)) / sr
    for freq, pan in ((4700, 1.0), (5300, 0.7), (4300, 0.5)):
        pos = int(rng.uniform(0, 0.6) * sr)
        while pos < n - sr:
            for k in range(3):
                st = pos + int(k * 0.045 * sr)
                seg = np.sin(2 * np.pi * freq * t) * np.hanning(len(t)) * 0.06 * pan
                out[st:st + len(t)] += seg[: max(0, min(len(t), n - st))]
            pos += int(rng.uniform(0.7, 1.4) * sr)
    brown = np.cumsum(rng.normal(0, 1, n)).astype(np.float32)
    brown -= np.convolve(brown, np.ones(2000) / 2000, mode="same")
    brown /= np.max(np.abs(brown)) + 1e-6
    out += brown * 0.05
    out = np.clip(out, -1, 1)
    with wave.open(path, "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(sr)
        w.writeframes((out * 32767).astype(np.int16).tobytes())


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
        # cut the silence the voice adds at the start and end, so lines land back to back
        tight = mp3.replace(".mp3", "t.mp3")
        subprocess.run(["ffmpeg", "-y", "-v", "error", "-i", mp3, "-af",
                        "silenceremove=start_periods=1:start_threshold=-45dB:start_silence=0.02,"
                        "areverse,silenceremove=start_periods=1:start_threshold=-45dB:start_silence=0.05,areverse",
                        tight], check=True)
        os.replace(tight, mp3)
        d = round(dur(mp3) * FPS) + 2
        lines.append({"who": ln["who"], "text": ln["text"], "audio": f"banter/l{i:02d}.mp3", "from": t, "dur": d,
                      "punch": bool(ln.get("punch")), "env": envelope(mp3, d)})
        t += d + (16 if ln.get("punch") else 1)
    total = t + 45
    ambience("remotion/public/banter/amb.wav", total / FPS + 1)
    props = {"total": total, "title": s.get("title", ""), "names": s.get("names", ["", ""]), "lines": lines,
             "music": "music/ai06-ambient-1.mp3", "outro": s.get("outro", ""), "ambience": "banter/amb.wav"}
    json.dump(props, open("out/banter-props.json", "w"), ensure_ascii=False)
    comp = s.get("style", "Banter")
    subprocess.run(["npx", "remotion", "render", "src/index.ts", comp, "../out/raw.mp4",
                    "--props=../out/banter-props.json", "--codec=h264", "--crf=18", "--concurrency=4"],
                   cwd="remotion", check=True)
    subprocess.run(["ffmpeg", "-y", "-v", "error", "-i", "out/raw.mp4", "-c:v", "copy", "-af", "loudnorm=I=-14:TP=-1.5:LRA=11",
                    "-c:a", "aac", "-b:a", "192k", "out/banter.mp4"], check=True)
    print(f"done: {total / FPS:.1f}s")


if __name__ == "__main__":
    main()
