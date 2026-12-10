"""3D film prep: voice each step (free Edge voice), time the steps, build the soundtrack.

  python ops/b3d_prep.py films3d/three-gorges
writes  <film>/build/timing.json  (step start/end seconds, fps, frames)  and  <film>/build/audio.m4a
"""
import asyncio
import json
import pathlib
import subprocess
import sys

import edge_tts

FPS = 24
LEAD = 0.5
VOICES = {"hi": ("hi-IN-MadhurNeural", "+2%", "+0Hz"), "en": ("en-GB-RyanNeural", "+0%", "+0Hz")}


def dur(p):
    return float(subprocess.run(["ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0", str(p)],
                                capture_output=True, text=True, check=True).stdout)


async def say(text, out, lang):
    v, r, p = VOICES[lang]
    await edge_tts.Communicate(text, v, rate=r, pitch=p).save(str(out))


def main():
    film = pathlib.Path(sys.argv[1])
    spec = json.loads((film / "steps.json").read_text())
    b = film / "build"
    b.mkdir(exist_ok=True)
    t = 0.0
    steps, parts = [], []
    for i, st in enumerate(spec["steps"]):
        mp3 = b / f"{st['id']}.mp3"
        for attempt in range(3):
            try:
                asyncio.run(say(st["voice"], mp3, spec.get("lang", "en")))
                break
            except Exception:
                if attempt == 2:
                    raise
        d = dur(mp3)
        length = LEAD + d + st.get("pad", 1.5)
        steps.append({"id": st["id"], "start": round(t, 3), "end": round(t + length, 3), "voice_start": round(t + LEAD, 3),
                      "voice_end": round(t + LEAD + d, 3), "label": st.get("label", "")})
        parts.append((mp3, t + LEAD))
        t += length
    total = t
    timing = {"fps": FPS, "duration": round(total, 3), "frames": int(round(total * FPS)), "steps": steps}
    (b / "timing.json").write_text(json.dumps(timing, indent=1, ensure_ascii=False))
    # soundtrack: voice lines at their times + soft music + a boom at the blast
    inputs, filt = [], []
    for k, (mp3, at) in enumerate(parts):
        inputs += ["-i", str(mp3)]
        filt.append(f"[{k}:a]aresample=48000,adelay={int(at * 1000)}|{int(at * 1000)}[v{k}]")
    n = len(parts)
    music = pathlib.Path("remotion/public/music/ai06-ambient-1.mp3")
    boom = pathlib.Path("remotion/public/sfx/impact.wav")
    s5 = next(s for s in steps if s["id"] == "S5")
    blast = s5["voice_start"] + 0.9
    inputs += ["-stream_loop", "-1", "-i", str(music), "-i", str(boom)]
    filt.append(f"[{n}:a]aresample=48000,volume=0.16,afade=t=in:d=2,afade=t=out:st={total - 3:.2f}:d=3,atrim=0:{total:.2f}[m]")
    filt.append(f"[{n + 1}:a]aresample=48000,volume=1.2,adelay={int(blast * 1000)}|{int(blast * 1000)}[x]")
    filt.append("".join(f"[v{k}]" for k in range(n)) + f"[m][x]amix=inputs={n + 2}:normalize=0,loudnorm=I=-14:TP=-1.5,atrim=0:{total:.2f}[out]")
    subprocess.run(["ffmpeg", "-y", "-v", "error", *inputs, "-filter_complex", ";".join(filt), "-map", "[out]",
                    "-c:a", "aac", "-b:a", "192k", str(b / "audio.m4a")], check=True)
    print(json.dumps(timing, ensure_ascii=False))


if __name__ == "__main__":
    main()
