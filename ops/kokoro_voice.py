"""Free, open-source narration with Kokoro-82M (Apache 2.0, no account needed), on CPU.

  python ops/kokoro_voice.py out_dir
"""
import pathlib
import sys

import numpy as np
import soundfile as sf
from kokoro import KPipeline

TEXT = ("सोचो... दुनिया की तीसरी सबसे लंबी नदी। जो हर सेकंड हज़ारों टन पानी बहाती है। "
        "और इंजीनियरों को, इसी नदी के बीचों बीच, एक सौ पचासी मीटर ऊँची दीवार खड़ी करनी थी। "
        "लेकिन यहीं छुपा था सबसे बड़ा खतरा।")
out = pathlib.Path(sys.argv[1])
out.mkdir(parents=True, exist_ok=True)
pipe = KPipeline(lang_code="h")
for voice in ("hm_omega", "hm_psi"):
    for speed in (0.95,):
        chunks = [a for _, _, a in pipe(TEXT, voice=voice, speed=speed)]
        sf.write(out / f"kokoro_{voice}.wav", np.concatenate(chunks), 24000)
        print("ok", voice)
