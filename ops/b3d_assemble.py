"""Join rendered 3D chunks, add the step labels and the soundtrack.

  python ops/b3d_assemble.py films3d/three-gorges chunks_dir out.mp4 font.ttf
"""
import json
import pathlib
import subprocess
import sys

film, chunks, out, font = pathlib.Path(sys.argv[1]), pathlib.Path(sys.argv[2]), sys.argv[3], sys.argv[4]
T = json.loads((film / "build" / "timing.json").read_text())
parts = sorted(chunks.glob("*.mp4"))
lst = chunks / "list.txt"
lst.write_text("".join(f"file '{p.resolve()}'\n" for p in parts))


def esc(s):
    return s.replace("\\", "\\\\").replace(":", "\\:").replace("'", "’").replace("%", "\\%")


draw = []
for s in T["steps"]:
    if not s["label"]:
        continue
    a, b = s["start"] + 0.3, s["end"] - 0.2
    en = f"between(t,{a:.2f},{b:.2f})"
    draw.append(f"drawtext=fontfile={font}:text='{esc(s['label'])}':fontsize=58:fontcolor=0x111111:x=(w-tw)/2:y=330"
                f":box=1:boxcolor=0xF5B841@0.95:boxborderw=26:enable='{en}'")
draw.append(f"drawtext=fontfile={font}:text='ILLUSTRATION (SIMPLIFIED)':fontsize=26:fontcolor=white@0.55:x=60:y=h-560")
draw.append(f"drawtext=fontfile={font}:text='THREE GORGES DAM · CHINA':fontsize=44:fontcolor=white:x=(w-tw)/2:y=330"
            f":box=1:boxcolor=0x000000@0.45:boxborderw=22:enable='between(t,0.4,{T['steps'][0]['end'] - 0.2:.2f})'")
subprocess.run(["ffmpeg", "-y", "-v", "error", "-f", "concat", "-safe", "0", "-i", str(lst), "-i", str(film / "build" / "audio.m4a"),
                "-vf", ",".join(draw), "-map", "0:v", "-map", "1:a", "-c:v", "libx264", "-preset", "medium", "-crf", "21",
                "-maxrate", "10M", "-bufsize", "20M", "-pix_fmt", "yuv420p", "-c:a", "aac", "-b:a", "192k", "-shortest",
                "-movflags", "+faststart", out], check=True)
print("wrote", out)
