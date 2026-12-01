"""Ryan's voice via the free Microsoft Edge TTS service, with word timings for captions."""
import asyncio

import edge_tts

from .style import VOICE, VOICE_PITCH, VOICE_RATE


async def _synth(text, mp3_path):
    try:
        comm = edge_tts.Communicate(text, VOICE, rate=VOICE_RATE, pitch=VOICE_PITCH,
                                    boundary="WordBoundary")
    except TypeError:  # older edge-tts versions emit word boundaries by default
        comm = edge_tts.Communicate(text, VOICE, rate=VOICE_RATE, pitch=VOICE_PITCH)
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


def synthesize(text, mp3_path, retries=3):
    last = None
    for attempt in range(retries):
        try:
            return asyncio.run(_synth(text, mp3_path))
        except Exception as e:  # network hiccups happen; retry
            last = e
    raise RuntimeError(f"TTS failed after {retries} tries: {last}")
