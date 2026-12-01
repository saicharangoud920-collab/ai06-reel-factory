"""The Video editor: joins scenes, syncs voice, burns captions, mixes music, finishes for Instagram."""
import json
import os
import re
import subprocess

from .style import FONT

LEAD_IN = 0.15  # seconds of silence before each scene's narration


def run(cmd, cwd=None):
    r = subprocess.run(cmd, cwd=cwd, capture_output=True, text=True)
    if r.returncode != 0:
        raise RuntimeError(f"command failed: {' '.join(cmd)}\n{r.stderr[-2000:]}")
    return r.stdout


def duration(path):
    out = run(["ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "json", path])
    return float(json.loads(out)["format"]["duration"])


def fit_audio(mp3, seconds, out_wav):
    """Narration for one scene, delayed by LEAD_IN and padded/trimmed to the scene length."""
    ms = int(LEAD_IN * 1000)
    run(["ffmpeg", "-y", "-v", "error", "-i", mp3, "-af",
         f"adelay={ms}|{ms},apad,atrim=0:{seconds:.3f}", "-ar", "48000", "-ac", "2", out_wav])


def silence(seconds, out_wav):
    run(["ffmpeg", "-y", "-v", "error", "-f", "lavfi", "-i", "anullsrc=r=48000:cl=stereo",
         "-t", f"{seconds:.3f}", out_wav])


def concat(files, out, workdir, reencode_audio=False):
    lst = os.path.join(workdir, os.path.basename(out) + ".txt")
    with open(lst, "w") as f:
        for p in files:
            f.write(f"file '{os.path.abspath(p)}'\n")
    cmd = ["ffmpeg", "-y", "-v", "error", "-f", "concat", "-safe", "0", "-i", lst]
    cmd += ["-c:a", "pcm_s16le"] if reencode_audio else ["-c", "copy"]
    run(cmd + [out])


# ---------- captions ----------

def _ass_time(t):
    t = max(0.0, t)
    h, rem = divmod(t, 3600)
    m, s = divmod(rem, 60)
    return f"{int(h)}:{int(m):02d}:{s:05.2f}"


def _chunks(words, max_words=3):
    chunk = []
    for w in words:
        chunk.append(w)
        if len(chunk) >= max_words or re.search(r"[.,!?;:]$", w["text"]):
            yield chunk
            chunk = []
    if chunk:
        yield chunk


def write_ass(words, highlights, out_path):
    """words: [{text,start,end}] on the final timeline. highlights: words shown in amber."""
    hl = {h.lower().strip(".,!?'\"") for h in highlights}
    header = f"""[Script Info]
ScriptType: v4.00+
PlayResX: 1080
PlayResY: 1920
WrapStyle: 0

[V4+ Styles]
Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, BackColour, Bold, Italic, Underline, StrikeOut, ScaleX, ScaleY, Spacing, Angle, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding
Style: Cap,{FONT},80,&H00FFFFFF,&H00FFFFFF,&H00000000,&H64000000,-1,0,0,0,100,100,0,0,1,7,2,2,80,80,400,1

[Events]
Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text
"""
    chunks = list(_chunks(words))
    lines = []
    for i, c in enumerate(chunks):
        start = c[0]["start"]
        end = chunks[i + 1][0]["start"] if i + 1 < len(chunks) else c[-1]["end"] + 0.4
        end = max(end, start + 0.3)
        parts = []
        for w in c:
            t = w["text"].upper().replace("{", "(").replace("}", ")")
            if w["text"].lower().strip(".,!?'\"") in hl:
                t = r"{\c&H000B9EF5&}" + t + r"{\c&H00FFFFFF&}"  # amber (ASS colours are BGR)
            parts.append(t)
        pop = r"{\fscx112\fscy112\t(0,110,\fscx100\fscy100)}"
        lines.append(f"Dialogue: 0,{_ass_time(start)},{_ass_time(end)},Cap,,0,0,0,,{pop}{' '.join(parts)}")
    with open(out_path, "w", encoding="utf-8") as f:
        f.write(header + "\n".join(lines) + "\n")


# ---------- final mix ----------

def finish(video, narration, ass_path, out_path, music=None, music_volume=0.12):
    total = duration(video)
    workdir = os.path.dirname(os.path.abspath(ass_path))
    ass_name = os.path.basename(ass_path)
    cmd = ["ffmpeg", "-y", "-v", "error", "-i", os.path.abspath(video), "-i", os.path.abspath(narration)]
    if music:
        cmd += ["-stream_loop", "-1", "-i", os.path.abspath(music)]
        fade_out = max(0.0, total - 2.0)
        audio = (f"[2:a]volume={music_volume},afade=t=in:d=1.5,afade=t=out:st={fade_out:.2f}:d=2,"
                 f"atrim=0:{total:.3f}[m];[1:a][m]amix=inputs=2:duration=first:normalize=0,"
                 f"loudnorm=I=-14:TP=-1.5:LRA=11[a]")
    else:
        audio = "[1:a]loudnorm=I=-14:TP=-1.5:LRA=11[a]"
    filt = f"[0:v]subtitles={ass_name}[v];{audio}"
    cmd += ["-filter_complex", filt, "-map", "[v]", "-map", "[a]",
            "-c:v", "libx264", "-preset", "veryfast", "-crf", "20", "-pix_fmt", "yuv420p", "-r", "30",
            "-c:a", "aac", "-b:a", "192k", "-ar", "48000", "-t", f"{total:.3f}",
            "-movflags", "+faststart", os.path.abspath(out_path)]
    run(cmd, cwd=workdir)


def thumbnail(video, out_jpg, at=1.2):
    run(["ffmpeg", "-y", "-v", "error", "-ss", str(at), "-i", video, "-frames:v", "1", "-q:v", "2", out_jpg])


def check(video):
    """Instagram + ai06 quality gate. Returns (problems, info)."""
    out = run(["ffprobe", "-v", "error", "-show_entries",
               "stream=codec_type,codec_name,width,height:format=duration,size", "-of", "json", video])
    info = json.loads(out)
    v = next((s for s in info["streams"] if s["codec_type"] == "video"), {})
    a = next((s for s in info["streams"] if s["codec_type"] == "audio"), None)
    dur = float(info["format"]["duration"])
    size_mb = int(info["format"]["size"]) / 1e6
    problems = []
    if (v.get("width"), v.get("height")) != (1080, 1920):
        problems.append(f"resolution {v.get('width')}x{v.get('height')}, expected 1080x1920")
    if v.get("codec_name") != "h264":
        problems.append("video codec is not H.264")
    if a is None:
        problems.append("no audio track")
    if not 60 <= dur <= 90:
        problems.append(f"length {dur:.1f}s, must be 60-90s")
    if size_mb > 100:
        problems.append(f"file {size_mb:.0f} MB, Instagram limit is 100 MB here")
    return problems, {"duration": round(dur, 2), "size_mb": round(size_mb, 1)}
