"""Shared helpers for the ai06 bots: schedule, state, Telegram, Instagram."""
import datetime as dt
import json
import mimetypes
import os
import re
import time
import urllib.error
import urllib.parse
import urllib.request
import uuid

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
IST = dt.timezone(dt.timedelta(hours=5, minutes=30))
GRAPH_VERSION = "v25.0"


# ---------- files ----------

def path(*p):
    return os.path.join(ROOT, *p)


def load(rel, default=None):
    try:
        with open(path(rel), encoding="utf-8") as f:
            return json.load(f)
    except FileNotFoundError:
        return default


def save(rel, obj):
    os.makedirs(os.path.dirname(path(rel)), exist_ok=True)
    with open(path(rel), "w", encoding="utf-8") as f:
        json.dump(obj, f, indent=2, ensure_ascii=False)


# ---------- schedule ----------

def now_ist():
    return dt.datetime.now(IST)


def day_number(cfg, date=None):
    date = date or now_ist().date()
    return (date - dt.date.fromisoformat(cfg["start_date"])).days + 1


def reel_id(day, slot):
    return f"day{day:03d}-{slot}"


def settings():
    """Config file values, overridden by Telegram commands saved in state."""
    cfg = load("config/schedule.json")
    st = load("state/state.json", {}) or {}
    for k in ("approval_mode", "paused"):
        if st.get(k) is not None:
            cfg[k] = st[k]
    return cfg, st


# ---------- http ----------

def http(method, url, data=None, headers=None, timeout=90):
    if isinstance(data, dict):
        data = urllib.parse.urlencode(data).encode()
    req = urllib.request.Request(url, data=data, method=method, headers=headers or {})
    try:
        with urllib.request.urlopen(req, timeout=timeout) as r:
            body = r.read()
            return json.loads(body) if body else {}
    except urllib.error.HTTPError as e:
        raise RuntimeError(f"HTTP {e.code} from {url.split('?')[0]}: {e.read().decode(errors='replace')[:600]}")


def multipart(fields, files):
    boundary = uuid.uuid4().hex
    out = bytearray()
    for k, v in fields.items():
        out += f"--{boundary}\r\nContent-Disposition: form-data; name=\"{k}\"\r\n\r\n{v}\r\n".encode()
    for k, p in files.items():
        ctype = mimetypes.guess_type(p)[0] or "application/octet-stream"
        out += (f"--{boundary}\r\nContent-Disposition: form-data; name=\"{k}\"; filename=\"{os.path.basename(p)}\"\r\n"
                f"Content-Type: {ctype}\r\n\r\n").encode()
        with open(p, "rb") as f:
            out += f.read()
        out += b"\r\n"
    out += f"--{boundary}--\r\n".encode()
    return bytes(out), f"multipart/form-data; boundary={boundary}"


# ---------- Telegram ----------

class Telegram:
    def __init__(self):
        raw = os.environ.get("TELEGRAM_BOT_TOKEN", "")
        m = re.search(r"\d{6,}:[A-Za-z0-9_-]{30,}", raw)  # tolerate extra text copied from BotFather
        self.token = m.group(0) if m else raw.strip()
        cm = re.search(r"-?\d{5,}", os.environ.get("TELEGRAM_CHAT_ID", ""))
        self.chat = cm.group(0) if cm else ""
        if raw.strip() and not m:
            print("TELEGRAM_BOT_TOKEN does not look like a bot token (expected digits:letters).")
        self.ok = bool(self.token and self.chat)

    def _url(self, method):
        return f"https://api.telegram.org/bot{self.token}/{method}"

    def send(self, text):
        if not self.ok:
            print("[telegram not configured]", text)
            return
        for chunk in [text[i:i + 3900] for i in range(0, len(text), 3900)] or [""]:
            http("POST", self._url("sendMessage"), {"chat_id": self.chat, "text": chunk, "parse_mode": "HTML",
                                                     "disable_web_page_preview": "true"})

    def send_video(self, video, caption, thumb=None):
        if not self.ok:
            print("[telegram not configured] video", video, caption)
            return
        # Telegram bots can upload at most 50 MB: send a lighter 720p copy when the reel is bigger
        if os.path.exists(video) and os.path.getsize(video) > 45_000_000:
            import subprocess
            small = video.rsplit(".", 1)[0] + "-tg.mp4"
            subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", video, "-vf", "scale=720:-2", "-c:v", "libx264",
                            "-preset", "veryfast", "-crf", "28", "-c:a", "aac", "-b:a", "96k", small], check=True)
            video = small
        files = {"video": video}
        if thumb and os.path.exists(thumb):
            files["thumbnail"] = thumb
        body, ctype = multipart({"chat_id": self.chat, "caption": caption[:1000], "parse_mode": "HTML",
                                 "supports_streaming": "true"}, files)
        http("POST", self._url("sendVideo"), body, {"Content-Type": ctype}, timeout=300)

    def updates(self, offset):
        if not self.token:
            return []
        r = http("GET", self._url("getUpdates") + f"?offset={offset}&timeout=0&allowed_updates=%5B%22message%22%5D")
        return r.get("result", [])


def esc(s):
    return str(s).replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")


# ---------- Instagram ----------

class Instagram:
    """Instagram Graph API. Works with Facebook-style (system-user) tokens on graph.facebook.com
    and Instagram-login tokens on graph.instagram.com; picks whichever accepts the token."""

    def __init__(self):
        self.token = os.environ.get("IG_TOKEN", "").strip()
        self.uid = os.environ.get("IG_USER_ID", "").strip()
        self.ok = bool(self.token and self.uid)
        self.base = None

    def _detect(self):
        if self.base:
            return
        errors = []
        for host in ("https://graph.facebook.com", "https://graph.instagram.com"):
            base = f"{host}/{GRAPH_VERSION}"
            try:
                http("GET", f"{base}/{self.uid}?fields=username&access_token={urllib.parse.quote(self.token)}")
                self.base = base
                return
            except RuntimeError as e:
                errors.append(str(e))
        raise RuntimeError("Instagram token or user id not accepted:\n" + "\n".join(errors))

    def get(self, p, **params):
        self._detect()
        params["access_token"] = self.token
        return http("GET", f"{self.base}/{p}?{urllib.parse.urlencode(params)}")

    def post(self, p, **params):
        self._detect()
        params["access_token"] = self.token
        return http("POST", f"{self.base}/{p}", params)

    def _wait(self, cid, log):
        for _ in range(90):  # up to ~15 minutes of processing
            s = self.get(cid, fields="status_code,status")
            code = s.get("status_code")
            if code == "FINISHED":
                return
            if code in ("ERROR", "EXPIRED"):
                raise RuntimeError(f"Instagram could not process the video: {s}")
            time.sleep(10)
        raise RuntimeError("Instagram processing timed out")

    def _resumable(self, video, caption, log):
        size = os.path.getsize(video)
        c = self.post(f"{self.uid}/media", media_type="REELS", upload_type="resumable",
                      caption=caption[:2200], share_to_feed="true", thumb_offset="1500")
        cid = c["id"]
        uri = c.get("uri") or f"https://rupload.facebook.com/ig-api-upload/{GRAPH_VERSION}/{cid}"
        log(f"container {cid}, uploading {size / 1e6:.1f} MB")
        with open(video, "rb") as f:
            http("POST", uri, f.read(), {"Authorization": f"OAuth {self.token}", "offset": "0",
                                          "file_size": str(size), "Content-Type": "application/octet-stream"},
                 timeout=900)
        return cid

    def _from_url(self, url, caption, log):
        log(f"asking Instagram to fetch {url}")
        c = self.post(f"{self.uid}/media", media_type="REELS", video_url=url,
                      caption=caption[:2200], share_to_feed="true", thumb_offset="1500")
        return c["id"]

    def publish_reel(self, video, caption, public_url=None, log=print):
        """Direct upload first; if Meta's upload service refuses, let Instagram fetch the public URL."""
        try:
            cid = self._resumable(video, caption, log)
            self._wait(cid, log)
        except Exception as e:
            if not public_url:
                raise
            log(f"direct upload failed ({str(e)[:200]}); trying the public URL")
            cid = self._from_url(public_url, caption, log)
            self._wait(cid, log)
        mid = self.post(f"{self.uid}/media_publish", creation_id=cid)["id"]
        self.last_id = mid
        link = self.get(mid, fields="permalink").get("permalink", "")
        return mid, link

    def comment(self, media_id, text):
        """Post a comment from the channel itself (a conversation starter under the reel)."""
        return self.post(f"{media_id}/comments", message=text[:300])
