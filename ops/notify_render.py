"""After a render: send the finished reel to Telegram for review (or report a failure)."""
import json
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from ops.common import Telegram, esc, settings  # noqa: E402


def main():
    rid, status = sys.argv[1], sys.argv[2]
    if rid.startswith("draft-"):
        print("draft render: not sent to Telegram")
        return
    tg = Telegram()
    run = os.environ.get("RUN_URL", "")
    rep_path = f"out/{rid}/report.json"
    rep = json.load(open(rep_path)) if os.path.exists(rep_path) else {}
    if status != "success" or rep.get("status") not in ("ready", "needs_review"):
        tg.send(f"❌ Render failed for <b>{esc(rid)}</b>.\n{esc('; '.join(rep.get('problems', [])) or 'see the GitHub run')}\n{run}")
        return
    cfg, _ = settings()
    cap = [f"🎬 <b>{esc(rep.get('title', rid))}</b>", f"{rid} · {rep.get('duration')} s"]
    try:
        why = json.load(open(f"reels/{rid}.json")).get("research", {}).get("why")
    except Exception:
        why = None
    if why:
        cap.append("🔎 Researcher: " + esc(why))
    if rep.get("problems"):
        cap.append("⚠️ " + esc("; ".join(rep["problems"])))
    if rid.startswith("sample"):
        cap.append("🧪 New-editing sample for your approval. This one will NOT be posted.")
    elif cfg["approval_mode"]:
        cap.append(f"Reply <code>/approve {rid}</code> to post it at its time.")
    else:
        cap.append("It will post automatically at its time.")
    tg.send_video(f"out/{rid}/reel.mp4", "\n".join(cap), thumb=f"out/{rid}/thumb.jpg")


if __name__ == "__main__":
    main()
