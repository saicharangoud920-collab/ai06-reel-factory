"""Free, open-source Hindi narration with AI4Bharat Indic Parler-TTS (Apache 2.0), on CPU.

  python ops/parler_voice.py out_dir sample   -> a few narrator styles reading the same lines
"""
import pathlib
import sys
import time

import soundfile as sf
import torch
from parler_tts import ParlerTTSForConditionalGeneration
from transformers import AutoTokenizer

torch.set_num_threads(4)
NAME = "ai4bharat/indic-parler-tts"
import os
TOKEN = os.environ.get("HF_TOKEN") or None
model = ParlerTTSForConditionalGeneration.from_pretrained(NAME, token=TOKEN).eval()
tok = AutoTokenizer.from_pretrained(NAME, token=TOKEN)
dtok = AutoTokenizer.from_pretrained(model.config.text_encoder._name_or_path)
SR = model.config.sampling_rate


def speak(text, desc, out, seed=7):
    torch.manual_seed(seed)
    d = dtok(desc, return_tensors="pt")
    p = tok(text, return_tensors="pt")
    with torch.inference_mode():
        g = model.generate(input_ids=d.input_ids, attention_mask=d.attention_mask,
                           prompt_input_ids=p.input_ids, prompt_attention_mask=p.attention_mask)
    sf.write(out, g.cpu().numpy().squeeze(), SR)


LINES = [
    "सोचो... दुनिया की तीसरी सबसे लंबी नदी। जो हर सेकंड हज़ारों टन पानी बहाती है।",
    "और इंजीनियरों को, इसी नदी के बीचों बीच, एक सौ पचासी मीटर ऊँची दीवार खड़ी करनी थी।",
    "लेकिन यहीं छुपा था सबसे बड़ा खतरा।",
]
STYLES = {
    "rohit_story": "Rohit speaks in an expressive, animated storytelling tone at a slightly slow pace, with a deep voice, in a very clear, close-sounding studio recording with no background noise.",
    "rohit_calm": "Rohit speaks in a calm, confident documentary narration style at a moderate pace, in a very clear, close-sounding recording with no background noise.",
    "aman_story": "Aman speaks in an expressive, dramatic storytelling tone with a deep, low-pitched voice at a slightly slow pace, in a very clear, close-sounding recording with no background noise.",
}

if __name__ == "__main__":
    out = pathlib.Path(sys.argv[1])
    out.mkdir(parents=True, exist_ok=True)
    for name, desc in STYLES.items():
        parts = []
        for i, line in enumerate(LINES):
            t = time.time()
            f = out / f"{name}_{i}.wav"
            speak(line, desc, str(f))
            parts.append(f)
            print(f"{name} line {i}: {time.time() - t:.0f}s", flush=True)
        (out / f"{name}.txt").write_text("\n".join(f"file '{p.resolve()}'" for p in parts))
