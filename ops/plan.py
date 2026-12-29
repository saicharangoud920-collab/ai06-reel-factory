"""Nightly planner: which scripts should be rendered tonight (today's 2 reels, IST)."""
import glob
import json
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from ops.common import Telegram, day_number, path, reel_id, settings  # noqa: E402


def use_spare(day):
    """If tonight's trending (am) script is missing, promote the oldest spare from reels/spare/."""
    rid = reel_id(day, "am")
    target = path(f"reels/{rid}.json")
    spares = sorted(glob.glob(path("reels/spare/*.json")))
    if os.path.exists(target) or not spares:
        return None
    src = spares[0]
    s = json.load(open(src))
    s.update(id=rid, day=day, slot="am")
    s["caption"] = re.sub(r"^Day \d+:", f"Day {day}:", s.get("caption", ""))
    json.dump(s, open(target, "w"), indent=2, ensure_ascii=False)
    os.remove(src)
    return s.get("title", rid)


def main():
    cfg, _ = settings()
    day = day_number(cfg)
    if len(sys.argv) > 1 and sys.argv[1].isdigit():
        day = int(sys.argv[1])
    scripts, missing = [], []
    used_spare = use_spare(day) if day >= 1 else None
    if used_spare:
        Telegram().send(f"🔁 The Researcher didn't deliver a trending script for {reel_id(day, 'am')}, so I used a spare evergreen script: <b>{used_spare}</b>.")
    if day >= 1:
        skip = set(json.load(open(path("config/schedule.json"))).get("skip_slots", []))
        for s in ("am", "pm"):
            if s in skip:
                continue
            rid = reel_id(day, s)
            f = f"reels/{rid}.json"
            (scripts if os.path.exists(path(f)) else missing).append(f if os.path.exists(path(f)) else rid)
    # extra series (IPL): render every extra scheduled for today (IST) from config/extras.json
    from ops.common import now_ist
    today = now_ist().date().isoformat()
    try:
        extras = json.load(open(path("config/extras.json")))
    except (FileNotFoundError, ValueError):
        extras = []
    for e in extras:
        if e["at"][:10] == today and not e["id"].startswith("news-"):  # news reels are rendered by their own writer
            f = f"reels/extra/{e['id']}.json"
            (scripts if os.path.exists(path(f)) else missing).append(f if os.path.exists(path(f)) else e["id"])
    # finished by hand and approved by the owner: never render over them
    try:
        keep = set(json.load(open(path("config/keep.json"))).get("ids", []))
    except (FileNotFoundError, ValueError):
        keep = set()
    scripts = [f for f in scripts if os.path.basename(f)[:-5] not in keep]
    if missing:
        Telegram().send("⚠️ No script yet for: " + ", ".join(missing) + ". The weekly Claude task writes them; you can also ask Claude in the ai06 project.")
    out = os.environ.get("GITHUB_OUTPUT")
    line = f"scripts={json.dumps(scripts)}"
    print(line)
    if out:
        with open(out, "a") as f:
            f.write(line + "\n")


if __name__ == "__main__":
    main()
