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


from PIL import Image, ImageDraw, ImageFont  # noqa: E402

W, H = 1080, 1920


def label_png(text, path, size, fg, bg, pad=26):
    """A label card as a transparent full-frame PNG (no drawtext needed)."""
    f = ImageFont.truetype(font, size)
    im = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    x0, y0, x1, y1 = d.textbbox((0, 0), text, font=f)
    tw, th = x1 - x0, y1 - y0
    bx, by = (W - tw) // 2 - pad, 330 - pad
    if bg:
        d.rounded_rectangle((bx, by, bx + tw + 2 * pad, by + th + 2 * pad), radius=14, fill=bg)
    d.text((bx + pad - x0, by + pad - y0), text, font=f, fill=fg)
    im.save(path)


overlays = []
tmp = chunks / "labels"
tmp.mkdir(exist_ok=True)
for i, s in enumerate(T["steps"]):
    if s["label"]:
        pth = tmp / f"l{i}.png"
        label_png(s["label"], pth, 58, (17, 17, 17, 255), (245, 184, 65, 242))
        overlays.append((pth, s["start"] + 0.3, s["end"] - 0.2))
pth = tmp / "title.png"
label_png("THREE GORGES DAM · CHINA", pth, 48, (255, 255, 255, 255), (0, 0, 0, 115))
overlays.append((pth, 0.4, T["steps"][0]["end"] - 0.2))
note = Image.new("RGBA", (W, H), (0, 0, 0, 0))
ImageDraw.Draw(note).text((60, H - 560), "ILLUSTRATION (SIMPLIFIED)", font=ImageFont.truetype(font, 26), fill=(255, 255, 255, 140))
note.save(tmp / "note.png")
overlays.append((tmp / "note.png", 0, T["duration"]))

ins, chain, last = [], [], "0:v"
for k, (pth, a, b) in enumerate(overlays):
    ins += ["-loop", "1", "-i", str(pth)]
    out_lbl = f"o{k}"
    chain.append(f"[{last}][{k + 2}:v]overlay=0:0:shortest=1:enable='between(t,{a:.2f},{b:.2f})'[{out_lbl}]")
    last = out_lbl
subprocess.run(["ffmpeg", "-y", "-v", "error", "-f", "concat", "-safe", "0", "-i", str(lst), "-i", str(film / "build" / "audio.m4a"),
                *ins, "-filter_complex", ";".join(chain), "-map", f"[{last}]", "-map", "1:a", "-c:v", "libx264", "-preset", "medium", "-crf", "21",
                "-maxrate", "10M", "-bufsize", "20M", "-pix_fmt", "yuv420p", "-c:a", "aac", "-b:a", "192k", "-shortest",
                "-movflags", "+faststart", out], check=True)
print("wrote", out)
