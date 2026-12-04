"""CEO bot: nightly report on Telegram (9:30 PM IST) + stats saved for Claude's weekly review."""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from ops.common import Instagram, Telegram, day_number, esc, load, now_ist, path, reel_id, save, settings  # noqa: E402

PREVIEWS = os.environ.get("PREVIEWS_DIR", "previews")
METRICS = ["views", "reach", "likes", "comments", "saved", "shares"]
TARGET = 500_000  # views per reel the channel is aiming for


def media_insights(ig, mid):
    out = {}
    try:
        r = ig.get(f"{mid}/insights", metric=",".join(METRICS))
        for m in r.get("data", []):
            vals = m.get("values") or [{}]
            out[m["name"]] = m.get("total_value", {}).get("value", vals[0].get("value"))
    except Exception as e:  # some metrics are not available for every account type yet
        out["error"] = str(e)[:200]
    return out


def main():
    tg = Telegram()
    cfg, st = settings()
    today = now_ist().date()
    day = day_number(cfg, today)
    lines = [f"<b>📊 ai06 daily report</b> · {today:%d %b} · Day {day}"]
    stats = {"date": today.isoformat(), "day": day, "reels": []}

    ig = Instagram()
    if ig.ok:
        try:
            prof = ig.get(ig.uid, fields="username,followers_count,media_count")
            stats["followers"] = prof.get("followers_count")
            stats["media_count"] = prof.get("media_count")
            lines.append(f"👥 Followers: <b>{prof.get('followers_count', '?')}</b> · Posts: {prof.get('media_count', '?')}")
            posted = st.get("posted", {})
            recent = sorted(posted.items(), key=lambda kv: kv[1].get("at", ""), reverse=True)[:6]
            best = None
            for rid, info in recent:
                ins = media_insights(ig, info["media_id"])
                title = load_title(rid)
                stats["reels"].append({"id": rid, "title": title, **ins})
                views = ins.get("views") or ins.get("reach") or 0
                if best is None or (views or 0) > best[1]:
                    best = (title, views or 0)
                v = ins.get("views") or 0
                pct = f"{100 * v / TARGET:.1f}%" if isinstance(v, (int, float)) else "-"
                lines.append(f"• {esc(title)}: 👁 {ins.get('views', '-')} ({pct} of 500K) · ❤️ {ins.get('likes', '-')} · 💬 {ins.get('comments', '-')} · 🔖 {ins.get('saved', '-')} · ↗️ {ins.get('shares', '-')}")
            if best:
                lines.append(f"🏆 Best recent reel: <b>{esc(best[0])}</b> · {best[1]:,} views")
                views = [r.get("views") or 0 for r in stats["reels"] if isinstance(r.get("views"), (int, float))]
                avg = sum(views) / len(views) if views else 0
                if avg and best[1] >= 2 * avg:
                    lines.append("🔥 It's beating your average by 2x or more. Share it again today: WhatsApp, LinkedIn, college groups.")
                lines.append(f"🎯 Viral goal: 500K views per reel. Best so far: {100 * best[1] / TARGET:.2f}% of it.")
            total_comments = sum((r.get("comments") or 0) for r in stats["reels"] if isinstance(r.get("comments"), (int, float)))
            if total_comments:
                lines.append(f"💬 {total_comments} comments on recent reels. Reply to each one yourself today; replies boost reach.")
        except Exception as e:
            lines.append(f"⚠️ Could not read Instagram stats: <code>{esc(str(e)[:300])}</code>")
    else:
        lines.append("⚠️ Instagram not connected yet, so no stats.")

    # tomorrow's pipeline
    tmr = day + 1
    if tmr < 1:
        lines.append(f"🚀 Season 1 starts on {cfg['start_date']}.")
        tmr = 1
    ready = []
    for s in ("am", "pm"):
        rid = reel_id(tmr, s)
        has_script = os.path.exists(path("reels", f"{rid}.json"))
        ready.append(f"{rid}: {'script ✅' if has_script else 'script missing ❌'}")
    lines.append("🗓 Tomorrow: " + " · ".join(ready))
    lines.append(f"Mode: {'approval' if cfg['approval_mode'] else 'automatic'}{' · PAUSED' if cfg['paused'] else ''}")

    note = path("notes", "strategy.md")
    if os.path.exists(note):
        with open(note, encoding="utf-8") as f:
            tips = [l.strip("-• ").strip() for l in f if l.strip().startswith(("-", "•"))][:2]
        if tips:
            lines.append("💡 This week's focus: " + esc(" | ".join(tips)))

    save(f"stats/{today.isoformat()}.json", stats)
    tg.send("\n".join(lines))


def load_title(rid):
    cur = load("reels/curriculum.json", {"reels": []})
    for r in cur["reels"]:
        if r["id"] == rid:
            return r["title"]
    return rid


if __name__ == "__main__":
    main()
