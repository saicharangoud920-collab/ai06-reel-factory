"""Sarvam AI 'Bulbul' text-to-speech (natural Hindi/Hinglish voices). Needs $SARVAM_API_KEY.

  python ops/sarvam_tts.py out.wav "टेक्स्ट" --speaker shubh [--pace 1.0] [--temperature 0.6]
"""
import argparse
import base64
import json
import os
import time
import urllib.request

URL = "https://api.sarvam.ai/text-to-speech"


def speak(text, out, speaker="shubh", lang="hi-IN", pace=1.0, temperature=0.6, model="bulbul:v3", rate=44100):
    key = os.environ["SARVAM_API_KEY"].strip()
    body = {"text": text, "language_code": lang, "model": model, "speaker": speaker, "pace": pace,
            "temperature": temperature, "speech_sample_rate": rate, "enable_preprocessing": True}
    last = None
    for attempt in range(4):
        try:
            req = urllib.request.Request(URL, data=json.dumps(body).encode(), method="POST",
                                         headers={"api-subscription-key": key, "Content-Type": "application/json"})
            data = json.load(urllib.request.urlopen(req, timeout=120))
            with open(out, "wb") as f:
                f.write(b"".join(base64.b64decode(a) for a in data["audios"]))
            return out
        except urllib.error.HTTPError as e:
            last = f"HTTP {e.code}: {e.read()[:300]!r}"
            if e.code in (400, 401, 403):
                break
        except Exception as e:  # network hiccup
            last = repr(e)
        time.sleep(3 * (attempt + 1))
    raise RuntimeError(f"Sarvam TTS failed: {last}")


if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("out")
    ap.add_argument("text")
    ap.add_argument("--speaker", default="shubh")
    ap.add_argument("--pace", type=float, default=1.0)
    ap.add_argument("--temperature", type=float, default=0.6)
    a = ap.parse_args()
    print(speak(a.text, a.out, a.speaker, pace=a.pace, temperature=a.temperature))
