"""List Pixabay video options per shot and draw contact sheets, so shots can be picked by eye."""
import json, os, subprocess, sys, urllib.parse, urllib.request
UA = {"User-Agent": "ai06-reel-factory/1.0 (github.com/saicharangoud920-collab)"}
key = os.environ.get("PIXABAY_API_KEY", "").strip()
if not key:
    print("RESULT key missing"); sys.exit(1)
os.makedirs("scout/t", exist_ok=True)
out = {}
for shot, qs in json.load(open(sys.argv[1])).items():
    seen = []
    for q in qs:
        u = "https://pixabay.com/api/videos/?" + urllib.parse.urlencode({"key": key, "q": q, "safesearch": "true", "per_page": 12})
        try:
            hits = json.load(urllib.request.urlopen(urllib.request.Request(u, headers=UA), timeout=30))["hits"]
        except Exception as e:
            print("RESULT failed", q, type(e).__name__, getattr(e, "code", "")); continue
        for h in hits[:6]:
            if h["id"] in [s["id"] for s in seen]: continue
            v = h["videos"]
            seen.append({"id": h["id"], "tags": h["tags"], "dur": h["duration"], "user": h["user"], "type": h.get("type"),
                         "files": {k: [f["width"], f["height"], f["size"]] for k, f in v.items()}, "thumb": v["medium"].get("thumbnail") or v["tiny"].get("thumbnail")})
    out[shot] = seen
    n = 0
    for s in seen:
        p = f"scout/t/{n:02d}.jpg"
        try:
            open(p, "wb").write(urllib.request.urlopen(urllib.request.Request(s["thumb"], headers=UA), timeout=30).read())
            subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", p, "-vf", "scale=300:200:force_original_aspect_ratio=decrease,pad=300:200:(ow-iw)/2:(oh-ih)/2", f"scout/t/s{n:02d}.png"], check=True); n += 1
            s["cell"] = n
        except Exception as e:
            print("thumb failed", s["id"], e)
    if n:
        subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", "scout/t/s%02d.png", "-vf", "tile=6x2:padding=4", "-frames:v", "1", f"scout/{shot}.jpg"], check=True)
    for f in os.listdir("scout/t"): os.remove("scout/t/" + f)
    print("RESULT", shot, len(seen))
json.dump(out, open("scout/scout.json", "w"), indent=1)
