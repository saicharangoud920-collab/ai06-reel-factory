"""Nightly planner: which scripts should be rendered tonight (today's 2 reels, IST)."""
import json
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from ops.common import Telegram, day_number, path, reel_id, settings  # noqa: E402


def main():
    cfg, _ = settings()
    day = day_number(cfg)
    if len(sys.argv) > 1 and sys.argv[1].isdigit():
        day = int(sys.argv[1])
    scripts, missing = [], []
    if day >= 1:
        for s in ("am", "pm"):
            rid = reel_id(day, s)
            f = f"reels/{rid}.json"
            (scripts if os.path.exists(path(f)) else missing).append(f if os.path.exists(path(f)) else rid)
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
