"""Script JSON -> finished reel.

Usage:
  python -m factory.render reels/day001-am.json --out out
  python -m factory.render reels/day001-am.json --check-only   # validate, no render
"""
import argparse
import glob
import hashlib
import json
import os
import sys
import time

from . import edit
from .schema import validate, word_count
from .style import SIGNATURE

PAD_AFTER = 0.25  # breathing room after each scene's narration


def pick_music(script_id, music_dir="assets/music"):
    tracks = sorted(glob.glob(os.path.join(music_dir, "*.mp3")) + glob.glob(os.path.join(music_dir, "*.m4a")))
    if not tracks:
        return None
    return tracks[int(hashlib.md5(script_id.encode()).hexdigest(), 16) % len(tracks)]


def render_scene(cls, params, seconds, day, workdir, name):
    from manim import tempconfig
    from .style import FRAME
    conf = {**FRAME, "media_dir": os.path.join(workdir, "media"), "output_file": name,
            "disable_caching": True, "progress_bar": "none", "verbosity": "WARNING"}
    with tempconfig(conf):
        scene = cls(params=params, duration=seconds, day=day)
        scene.render()
        return str(scene.renderer.file_writer.movie_file_path)


def build(script, out_dir):
    from .templates import TEMPLATES
    from .tts import synthesize

    sid = script["id"]
    work = os.path.join(out_dir, sid, "work")
    os.makedirs(work, exist_ok=True)
    scenes = list(script["scenes"]) + [{"template": "sss_end", "voice": SIGNATURE, "params": {}}]
    highlights = list(script.get("highlights", []))

    videos, wavs, words = [], [], []
    t = 0.0
    t0 = time.time()
    for i, sc in enumerate(scenes, 1):
        mp3 = os.path.join(work, f"s{i:02d}.mp3")
        w = synthesize(sc["voice"], mp3)
        speech = edit.duration(mp3)
        seconds = edit.LEAD_IN + speech + float(sc.get("pause_after", PAD_AFTER))
        print(f"[{sid}] scene {i}/{len(scenes)} {sc['template']}: {seconds:.1f}s", flush=True)
        mp4 = render_scene(TEMPLATES[sc["template"]], sc.get("params", {}), seconds,
                           script["day"], work, f"s{i:02d}")
        actual = edit.duration(mp4)
        wav = os.path.join(work, f"s{i:02d}.wav")
        edit.fit_audio(mp3, actual, wav)
        videos.append(mp4)
        wavs.append(wav)
        highlights += sc.get("highlight", [])
        for x in w:
            words.append({"text": x["text"], "start": t + edit.LEAD_IN + x["start"],
                          "end": t + edit.LEAD_IN + x["end"]})
        t += actual

    video = os.path.join(work, "video.mp4")
    narration = os.path.join(work, "narration.wav")
    edit.concat(videos, video, work)
    edit.concat(wavs, narration, work, reencode_audio=True)
    ass = os.path.join(work, "captions.ass")
    edit.write_ass(words, highlights, ass)

    final_dir = os.path.join(out_dir, sid)
    reel = os.path.join(final_dir, "reel.mp4")
    music = pick_music(sid)
    edit.finish(video, narration, ass, reel, music=music)
    edit.thumbnail(reel, os.path.join(final_dir, "thumb.jpg"))

    problems, info = edit.check(reel)
    report = {
        "id": sid, "day": script["day"], "slot": script.get("slot"), "title": script["title"],
        "status": "ready" if not problems else "needs_review", "problems": problems,
        "words": word_count(script), "scenes": len(scenes), "music": os.path.basename(music) if music else None,
        "render_seconds": round(time.time() - t0), **info,
        "caption": script.get("caption", ""), "hashtags": script.get("hashtags", []),
    }
    with open(os.path.join(final_dir, "report.json"), "w") as f:
        json.dump(report, f, indent=2)
    return report


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("script")
    ap.add_argument("--out", default="out")
    ap.add_argument("--check-only", action="store_true")
    a = ap.parse_args()
    with open(a.script, encoding="utf-8") as f:
        script = json.load(f)
    errs = validate(script)
    if errs:
        print("Script rejected:\n- " + "\n- ".join(errs))
        os.makedirs(os.path.join(a.out, str(script.get("id", "unknown"))), exist_ok=True)
        with open(os.path.join(a.out, str(script.get("id", "unknown")), "report.json"), "w") as f:
            json.dump({"id": script.get("id"), "status": "rejected", "problems": errs}, f, indent=2)
        sys.exit(2)
    if a.check_only:
        print(f"OK: {script['id']} ({word_count(script)} words, {len(script['scenes'])} scenes)")
        return
    report = build(script, a.out)
    print(json.dumps(report, indent=2))


if __name__ == "__main__":
    main()
