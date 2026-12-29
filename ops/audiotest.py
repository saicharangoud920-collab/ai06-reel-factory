"""Read-only: can our token list Instagram's trending audio? Posts nothing."""
import json, os, sys
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from ops.common import http
import urllib.parse
tok, uid = os.environ["IG_TOKEN"].strip(), os.environ["IG_USER_ID"].strip()
def g(path, **p):
    p["access_token"] = tok
    return http("GET", f"https://graph.facebook.com/{path}?{urllib.parse.urlencode(p)}")
out = {}
for name, path, p in [("permissions", "v25.0/me/permissions", {}),
                      ("music trending", "v25.0/ig_audio", {"audio_type": "music", "user_id": uid}),
                      ("music trending latest", "ig_audio", {"audio_type": "music", "user_id": uid}),
                      ("original trending", "v25.0/ig_audio", {"audio_type": "original_sound", "user_id": uid}),
                      ("search tense", "v25.0/ig_audio", {"audio_type": "music", "user_id": uid, "search_query": "suspense"}),
                      ("search news", "v25.0/ig_audio", {"audio_type": "music", "user_id": uid, "search_query": "breaking news"})]:
    try:
        r = g(path, **p); out[name] = r
        d = r.get("data", r)
        if name == "permissions": print("RESULT", name, [x["permission"] for x in d if x.get("status") == "granted"])
        else:
            print("RESULT", name, len(d))
            for x in d[:12]: print("RESULT   ", json.dumps({k: (v if len(str(v)) < 90 else "<url>") for k, v in x.items()}, ensure_ascii=False))
    except Exception as e:
        print("RESULT", name, "FAILED", str(e).replace(tok, "***")[:400])
