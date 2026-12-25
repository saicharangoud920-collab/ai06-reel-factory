"""Ryan's voice via the free Microsoft Edge TTS service, with word timings for captions."""
import asyncio

import edge_tts

from .style import VOICE, VOICE_PITCH, VOICE_RATE


# per-language narrators (free Edge voices)
VOICES = {
    "en": (VOICE, VOICE_RATE, VOICE_PITCH),
    "hi": ("en-US-BrianMultilingualNeural", "+10%", "+0Hz"),  # chosen by the user on 25 Dec 2026
}


async def _synth(text, mp3_path, lang="en"):
    voice, rate, pitch = VOICES.get(lang, VOICES["en"])
    try:
        comm = edge_tts.Communicate(text, voice, rate=rate, pitch=pitch, boundary="WordBoundary")
    except TypeError:  # older edge-tts versions emit word boundaries by default
        comm = edge_tts.Communicate(text, voice, rate=rate, pitch=pitch)
    words = []
    with open(mp3_path, "wb") as f:
        async for chunk in comm.stream():
            if chunk["type"] == "audio":
                f.write(chunk["data"])
            elif chunk["type"] == "WordBoundary":
                start = chunk["offset"] / 1e7  # 100-ns ticks -> seconds
                words.append({"text": chunk["text"], "start": start,
                              "end": start + chunk["duration"] / 1e7})
    return words


def synthesize(text, mp3_path, retries=3, lang="en"):
    last = None
    for attempt in range(retries):
        try:
            return asyncio.run(_synth(text, mp3_path, lang))
        except Exception as e:  # network hiccups happen; retry
            last = e
    raise RuntimeError(f"TTS failed after {retries} tries: {last}")
