"""Validate a reel script before spending render minutes on it."""
import re

REQUIRED = {
    "hook": ["headline"],
    "statement": ["headline"],
    "flow": ["inputs", "box", "output"],
    "steps": ["steps"],
    "grid": [],
    "network": [],
    "dial": ["value"],
    "compare": ["left", "right"],
    "recap": ["text"],
    "sss_end": [],
    "timeline": ["events"],
    "photo": ["query"],
    "footage": ["query"],
    "damplan": ["stage"],
    "damrise": [],
    "counter": ["value", "label"],
    "chat": ["messages"],
    "mythfact": ["myth", "fact"],
}

WORDS_MIN, WORDS_MAX = 150, 220


def word_count(script):
    return sum(len(re.findall(r"[A-Za-z0-9'\u0900-\u097F]+", s.get("voice", ""))) for s in script["scenes"])


def validate(script):
    """Returns a list of problems; empty list means the script is good to render."""
    errs = []
    for key in ("id", "day", "title", "scenes"):
        if key not in script:
            errs.append(f"missing '{key}'")
    if errs:
        return errs
    if not re.fullmatch(r"[a-z0-9-]+", str(script["id"])):
        errs.append("id must be lowercase letters, digits and dashes, e.g. day001-am")
    scenes = script["scenes"]
    if not 3 <= len(scenes) <= 12:
        errs.append(f"need 3-12 scenes, got {len(scenes)}")
    for i, s in enumerate(scenes, 1):
        t = s.get("template")
        if t not in REQUIRED:
            errs.append(f"scene {i}: unknown template '{t}'")
            continue
        if t == "sss_end":
            errs.append(f"scene {i}: don't add sss_end, it is appended automatically")
        if not s.get("voice", "").strip():
            errs.append(f"scene {i}: empty voice")
        for k in REQUIRED[t]:
            if k not in s.get("params", {}):
                errs.append(f"scene {i} ({t}): missing param '{k}'")
        prm = s.get("params", {})
        # value types the animation code relies on (a wrong type crashes the whole render)
        for k in ("accent", "accentWords", "lines", "steps", "events", "points"):
            v = prm.get(k)
            if v is None or (k == "accent" and t == "statement"):
                continue
            if not isinstance(v, list):
                errs.append(f"scene {i} ({t}): '{k}' must be a list, got {type(v).__name__} {v!r}")
        for side in ("left", "right"):
            if side in prm and not isinstance(prm[side], dict):
                errs.append(f"scene {i} ({t}): '{side}' must be an object with title and points")
        for k in ("value",):
            if k in prm and not isinstance(prm[k], (int, float)):
                errs.append(f"scene {i} ({t}): '{k}' must be a number, got {prm[k]!r}")
    tags = script.get("hashtags", [])
    if len(tags) > 5:
        errs.append(f"{len(tags)} hashtags; Instagram counts at most 5 (use 3-5 specific topic tags)")
    if any(t.lower() in ("#viral", "#fyp", "#foryou", "#explorepage") for t in tags):
        errs.append("drop empty hashtags like #viral/#fyp; use topic labels")
    n = word_count(script)
    if not WORDS_MIN <= n <= WORDS_MAX:
        errs.append(f"voiceover is {n} words; must be {WORDS_MIN}-{WORDS_MAX} for a 60-90 s reel")
    return errs


def warnings(script):
    """Style advice that doesn't block a render."""
    out = []
    sc = script.get("scenes", [])
    for i in range(1, len(sc)):
        if sc[i].get("template") == sc[i - 1].get("template"):
            out.append(f"scenes {i} and {i + 1} both use '{sc[i]['template']}'; vary the visuals (new scripts must)")
    return out
