"""Poster bot + Telegram command handling. Runs at 9:00 AM and 7:00 PM IST.

Telegram commands (from the owner chat only):
  /approve [id]  approve a reel (no id = all of today's)   /status   show today's plan
  /pause /resume stop or restart posting                    /auto /manual  approval mode off/on
Usage: python ops/post.py [am|pm|commands]
"""
import json
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
from ops.common import Instagram, Telegram, day_number, esc, load, now_ist, reel_id, save, settings  # noqa: E402

PREVIEWS = os.environ.get("PREVIEWS_DIR", "previews")


def read_json(p):
    try:
        with open(p, encoding="utf-8") as f:
            return json.load(f)
    except (FileNotFoundError, ValueError):
        return {}


def missed_post_alarm(tg, day, slot):
    """From the second try on (10 AM / 8 PM), an approved reel that is still not live raises an alarm."""
    cfg, st = settings()
    late = now_ist().hour >= (10 if slot == "am" else 20)
    rid = reel_id(day, slot)
    approved = (not cfg["approval_mode"]) or rid in st.get("approved", [])
    if late and approved and rid not in st.get("posted", {}):
        tg.send(f"🚨 <b>Missed post</b>: {rid} should be live but is not. Claude is checking; you can also ask in the ai06 project.")


def question_from(caption):
    for line in caption.splitlines():
        line = line.strip().rstrip("👇").strip()
        if line.endswith("?"):
            return f"Quick question for you: {line} Answer below 👇 I read every comment. - SSS"
    return ""


def handle_commands(tg, st, cfg):
    today = [reel_id(day_number(cfg), s) for s in ("am", "pm")]
    for u in tg.updates(st.get("tg_offset", 0)):
        st["tg_offset"] = u["update_id"] + 1
        m = u.get("message") or {}
        if str((m.get("chat") or {}).get("id")) != tg.chat:
            continue  # only the owner can command the bot
        text = (m.get("text") or "").strip()
        parts = text.split()
        cmd = parts[0].lower().split("@")[0] if parts else ""
        if cmd == "/approve":
            ids = parts[1:] or today
            for i in ids:
                if i not in st["approved"]:
                    st["approved"].append(i)
            tg.send("✅ Approved: " + ", ".join(ids))
        elif cmd == "/pause":
            st["paused"] = True
            tg.send("⏸ Posting paused. Send /resume to restart.")
        elif cmd == "/resume":
            st["paused"] = False
            tg.send("▶️ Posting resumed.")
        elif cmd == "/auto":
            st["approval_mode"] = False
            tg.send("🤖 Fully automatic: reels will post without asking.")
        elif cmd == "/manual":
            st["approval_mode"] = True
            tg.send("🙋 Approval mode: every reel waits for /approve.")
        elif cmd in ("/status", "/today", "/start"):
            lines = [f"<b>ai06 status</b> · Day {day_number(cfg)}"]
            for i in today:
                rendered = os.path.exists(os.path.join(PREVIEWS, f"{i}.mp4"))
                posted = i in st["posted"]
                lines.append(f"• {i}: {'posted ✅' if posted else ('ready 🎬' if rendered else 'not rendered yet')}"
                             f"{' · approved' if i in st['approved'] else ''}")
            mode = "approval" if (st.get("approval_mode") if st.get("approval_mode") is not None else cfg["approval_mode"]) else "automatic"
            paused = st.get("paused") if st.get("paused") is not None else cfg["paused"]
            lines.append(f"Mode: {mode}{' · PAUSED' if paused else ''}")
            lines.append(f"Total posted: {len(st['posted'])}")
            tg.send("\n".join(lines))


def post_one(tg, ig, st, rid):
    """Publish one rendered reel from the previews folder. Returns True when it went live."""
    video = os.path.join(PREVIEWS, f"{rid}.mp4")
    report = read_json(os.path.join(PREVIEWS, f"{rid}.json"))
    if not os.path.exists(video):
        tg.send(f"⚠️ {rid} was not rendered, so nothing posted. Check the render in GitHub Actions.")
        return False
    caption = report.get("caption", "")
    tags = " ".join(report.get("hashtags", [])[:5])  # Instagram counts at most 5 hashtags
    # never post twice: if a recent post already starts with this caption's first line, record it and stop
    first = (caption.strip().splitlines() or [""])[0].strip()[:60]
    try:
        recent = ig.get(f"{ig.uid}/media", fields="id,caption,permalink,timestamp", limit=30).get("data", [])
    except Exception as e:
        print("recent media check failed:", e)
        recent = []
    for m in recent:
        if first and (m.get("caption") or "").strip().startswith(first):
            st["posted"][rid] = {"media_id": m["id"], "permalink": m.get("permalink"), "at": m.get("timestamp"), "dedup": True}
            save("state/state.json", st)
            print(f"{rid} is already on Instagram ({m.get('permalink')}); not posting again")
            return False
    try:
        repo = os.environ.get("GITHUB_REPOSITORY", "saicharangoud920-collab/ai06-reel-factory")
        url = f"https://raw.githubusercontent.com/{repo}/previews/{rid}.mp4"
        mid, link = ig.publish_reel(video, (caption + "\n\n" + tags).strip(), public_url=url)
    except Exception as e:  # report and keep going
        tg.send(f"❌ Posting {rid} failed:\n<code>{esc(str(e)[:800])}</code>")
        raise
    st["posted"][rid] = {"media_id": mid, "permalink": link, "at": now_ist().isoformat(timespec="minutes")}
    starter = report.get("first_comment") or question_from(caption)
    if starter:
        try:
            ig.comment(mid, starter)
        except Exception as e:
            print("first comment failed:", e)
    save("state/state.json", st)
    tg.send(f"📤 <b>Posted</b> ✅ {esc(report.get('title', rid))}\n{link}")
    return True


def post_extras(tg, cfg, st):
    """Extra series (e.g. IPL auction) from config/extras.json: [{"id": ..., "at": "2026-12-17T11:00"}].
    Every run posts the extras whose time has come (within the last 6 hours) and that are not live yet."""
    import datetime as dt
    extras = read_json("config/extras.json") or []
    now = now_ist().replace(tzinfo=None)
    due = [e for e in extras if e["id"] not in st["posted"]
           and dt.timedelta(0) <= now - dt.datetime.fromisoformat(e["at"]) <= dt.timedelta(hours=6)]
    if not due:
        return
    if cfg["paused"]:
        print("paused: extras skipped")
        return
    ig = Instagram()
    if not ig.ok:
        return
    # One bad reel must never block the ones behind it: skip reels with no video, and carry on after a failed post.
    alerted = st.setdefault("no_video_alerted", [])
    live = 0
    for e in sorted(due, key=lambda e: e["at"]):
        rid = e["id"]
        if not os.path.exists(os.path.join(PREVIEWS, f"{rid}.mp4")):
            print(f"{rid} has no video; skipped")
            if rid not in alerted:  # one alert per reel, not one per run
                alerted.append(rid)
                del alerted[:-50]
                save("state/state.json", st)
                try:
                    tg.send(f"⚠️ {rid} has no video, so I skipped it and moved on to the next reel. "
                            "It will still post if the video is ready within 6 hours of its time.")
                except Exception as err:
                    print("alert failed:", err)
            continue
        try:
            live += bool(post_one(tg, ig, st, rid))
        except Exception as err:  # post_one already told Telegram
            print(f"posting {rid} failed:", err)
        if live == 2:  # at most two extras per run
            break


def main():
    slot = sys.argv[1] if len(sys.argv) > 1 else "auto"
    if slot == "auto":
        # Never post before a reel's time; any run after its time posts it if it is still waiting.
        h = now_ist().hour
        slot = "pm" if h >= 19 else ("am" if h >= 9 else "commands")
        print(f"auto slot by IST clock ({now_ist():%H:%M}): {slot}")
    tg = Telegram()
    cfg, _ = settings()
    st = load("state/state.json", {}) or {}
    st.setdefault("approved", [])
    st.setdefault("posted", {})
    handle_commands(tg, st, cfg)
    save("state/state.json", st)
    cfg, st = settings()
    try:
        post_extras(tg, cfg, st)
    except Exception as e:
        print("extras failed:", e)
    if slot == "commands":
        return
    if slot in (read_json("config/schedule.json") or {}).get("skip_slots", []):
        print(f"slot {slot} is switched off in config/schedule.json; nothing to post")
        return
    cfg, st = settings()
    day = day_number(cfg)
    if day < 1:
        print(f"Before start date ({cfg['start_date']}); nothing to post.")
        return
    if cfg["paused"]:
        tg.send(f"⏸ Paused, skipped {reel_id(day, slot)}.")
        return
    ig = Instagram()
    if not ig.ok:
        tg.send("⚠️ Instagram is not connected yet (IG_TOKEN / IG_USER_ID secrets missing). Nothing posted.")
        return
    # current slot, plus this morning's reel if it was approved late
    candidates = [reel_id(day, "am")] if slot == "pm" else []
    candidates.append(reel_id(day, slot))
    for rid in candidates:
        if rid in st["posted"]:
            continue
        video = os.path.join(PREVIEWS, f"{rid}.mp4")
        report = read_json(os.path.join(PREVIEWS, f"{rid}.json"))
        if not os.path.exists(video):
            if rid == candidates[-1]:
                tg.send(f"⚠️ {rid} was not rendered, so nothing posted. Check the nightly render in GitHub Actions.")
            continue
        if cfg["approval_mode"] and rid not in st["approved"]:
            if rid == candidates[-1]:
                tg.send(f"⏳ <b>{esc(report.get('title', rid))}</b> is waiting for you.\nReply <code>/approve {rid}</code> to post it.")
            continue
        caption = report.get("caption", "")
        tags = " ".join(report.get("hashtags", [])[:5])  # Instagram counts at most 5 hashtags
        try:
            repo = os.environ.get("GITHUB_REPOSITORY", "saicharangoud920-collab/ai06-reel-factory")
            url = f"https://raw.githubusercontent.com/{repo}/previews/{rid}.mp4"
            mid, link = ig.publish_reel(video, (caption + "\n\n" + tags).strip(), public_url=url)
        except Exception as e:  # report and keep going
            tg.send(f"❌ Posting {rid} failed:\n<code>{esc(str(e)[:800])}</code>")
            raise
        st["posted"][rid] = {"media_id": mid, "permalink": link, "at": now_ist().isoformat(timespec="minutes")}
        starter = report.get("first_comment") or question_from(caption)
        if starter:
            try:  # a first comment that invites answers: comments are a strong reach signal
                ig.comment(mid, starter)
            except Exception as e:
                print("first comment failed:", e)
        save("state/state.json", st)
        tg.send(f"📤 <b>Posted</b> ✅ {esc(report.get('title', rid))}\n{link}\n🚀 Growth tip: share it to your WhatsApp status and 2-3 groups in the first hour. Early views tell Instagram to push it further.")
    missed_post_alarm(tg, day, slot)


if __name__ == "__main__":
    main()
