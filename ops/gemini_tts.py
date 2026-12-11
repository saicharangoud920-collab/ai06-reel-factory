"""Google Gemini TTS (free tier, needs $GEMINI_API_KEY): a directed, expressive narrator.

  python ops/gemini_tts.py out.wav "<direction>" "<text>" [--voice Charon]
One request reads the whole text (the free tier allows only a few requests a day).
"""
import argparse
import base64
import json
import os
import urllib.request
import wave

MODELS = ["gemini-3.1-flash-tts-preview", "gemini-2.5-flash-preview-tts"]


def speak(direction, text, out, voice="Charon"):
    key = os.environ["GEMINI_API_KEY"].strip()
    body = {"contents": [{"parts": [{"text": f"{direction}\n\n{text}"}]}],
            "generationConfig": {"responseModalities": ["AUDIO"],
                                 "speechConfig": {"voiceConfig": {"prebuiltVoiceConfig": {"voiceName": voice}}}}}
    errs = []
    for m in MODELS:
        url = f"https://generativelanguage.googleapis.com/v1beta/models/{m}:generateContent"
        req = urllib.request.Request(url, data=json.dumps(body).encode(), method="POST",
                                     headers={"x-goog-api-key": key, "Content-Type": "application/json"})
        try:
            data = json.load(urllib.request.urlopen(req, timeout=300))
        except urllib.error.HTTPError as e:
            errs.append(f"{m}: HTTP {e.code} {e.read()[:200]!r}")
            continue
        part = data["candidates"][0]["content"]["parts"][0]["inlineData"]
        pcm = base64.b64decode(part["data"])
        rate = 24000
        for bit in part.get("mimeType", "").split(";"):
            if bit.strip().startswith("rate="):
                rate = int(bit.split("=")[1])
        with wave.open(out, "wb") as w:
            w.setnchannels(1)
            w.setsampwidth(2)
            w.setframerate(rate)
            w.writeframes(pcm)
        print(f"{m} -> {out}")
        return out
    raise RuntimeError("Gemini TTS failed: " + " | ".join(errs))


if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("out")
    ap.add_argument("direction")
    ap.add_argument("text")
    ap.add_argument("--voice", default="Charon")
    a = ap.parse_args()
    speak(a.direction, a.text, a.out, a.voice)
