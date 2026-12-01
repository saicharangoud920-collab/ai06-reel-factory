"""Synthesize ai06's own sound effects and ambient music (no licences, unique to the channel).

Run once:  python tools/make_audio.py   -> remotion/public/sfx/*.wav, remotion/public/music/*.mp3
"""
import os
import subprocess
import wave

import numpy as np

SR = 48000
OUT_SFX = "remotion/public/sfx"
OUT_MUSIC = "remotion/public/music"
rng = np.random.default_rng(6)


def t(sec):
    return np.arange(int(SR * sec)) / SR


def lowpass(x, cutoff):
    """One-pole low-pass; cutoff may be an array (Hz per sample)."""
    cutoff = np.broadcast_to(np.asarray(cutoff, dtype=float), x.shape)
    a = np.exp(-2 * np.pi * cutoff / SR)
    y = np.empty_like(x)
    acc = 0.0
    for i in range(len(x)):
        acc = (1 - a[i]) * x[i] + a[i] * acc
        y[i] = acc
    return y


def save(name, left, right=None, peak=0.9):
    right = left if right is None else right
    st = np.stack([left, right], axis=1)
    st = st / (np.max(np.abs(st)) + 1e-9) * peak
    os.makedirs(OUT_SFX, exist_ok=True)
    with wave.open(os.path.join(OUT_SFX, name), "wb") as w:
        w.setnchannels(2)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes((st * 32767).astype(np.int16).tobytes())


def whoosh():
    d = 0.55
    tt = t(d)
    env = np.sin(np.pi * np.clip(tt / d, 0, 1)) ** 2
    cut = 300 + 5000 * np.sin(np.pi * tt / d) ** 3
    n = lowpass(rng.standard_normal(len(tt)), cut) * env
    pan = np.clip(tt / d, 0, 1)
    save("whoosh.wav", n * (1 - 0.6 * pan), n * (0.4 + 0.6 * pan))


def impact():
    d = 1.6
    tt = t(d)
    f = 70 * np.exp(-tt * 2.2) + 32
    sub = np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-tt * 2.6)
    click = rng.standard_normal(len(tt)) * np.exp(-tt * 90) * 0.6
    body = lowpass(rng.standard_normal(len(tt)), 900) * np.exp(-tt * 7) * 0.8
    x = np.tanh(2.2 * (sub + click + body))
    save("impact.wav", x)


def pop():
    d = 0.18
    tt = t(d)
    f = 1100 * np.exp(-tt * 28) + 380
    x = np.sin(2 * np.pi * np.cumsum(f) / SR) * np.exp(-tt * 30)
    save("pop.wav", x, peak=0.7)


def tick():
    d = 0.08
    tt = t(d)
    x = (np.sin(2 * np.pi * 2400 * tt) + 0.5 * np.sin(2 * np.pi * 3600 * tt)) * np.exp(-tt * 80)
    save("tick.wav", x, peak=0.6)


def riser():
    d = 1.8
    tt = t(d)
    p = tt / d
    noise = lowpass(rng.standard_normal(len(tt)), 400 + 7000 * p ** 2) * p ** 2
    f = 180 + 900 * p ** 2
    tone = np.sin(2 * np.pi * np.cumsum(f) / SR) * p ** 3 * 0.5
    x = (noise + tone) * np.clip((d - tt) / 0.03, 0, 1)
    save("riser.wav", x, peak=0.75)


def chime():
    d = 3.0
    tt = t(d)
    x = np.zeros_like(tt)
    for ratio, amp, dec in [(1, 1, 1.6), (2.76, 0.5, 2.6), (5.4, 0.25, 4), (8.93, 0.12, 6)]:
        x += amp * np.sin(2 * np.pi * 880 * ratio * tt) * np.exp(-tt * dec)
    x2 = np.roll(x, int(0.012 * SR)) * 0.8
    save("chime.wav", x * np.minimum(1, tt / 0.004), x2 * np.minimum(1, tt / 0.004), peak=0.7)


def glitch():
    d = 0.35
    n = int(SR * d)
    x = np.zeros(n)
    pos = 0
    while pos < n:
        seg = int(rng.integers(300, 2400))
        f = rng.choice([220, 440, 880, 1760, 3520])
        tt = np.arange(min(seg, n - pos)) / SR
        sq = np.sign(np.sin(2 * np.pi * f * tt)) * rng.uniform(0.2, 0.8)
        x[pos:pos + len(tt)] = np.round(sq * 4) / 4
        pos += seg + int(rng.integers(0, 900))
    save("glitch.wav", x * np.linspace(1, 0.3, n), peak=0.35)


def music():
    """Calm ambient pad: Am - F - C - G, soft sub pulse, sparse bell notes. 150 s."""
    d = 150
    tt = t(d)
    n = len(tt)
    chords = [[57, 60, 64, 69], [53, 57, 60, 65], [48, 55, 60, 64], [55, 59, 62, 67]]
    bar = 8.0
    L = np.zeros(n)
    R = np.zeros(n)

    def hz(m):
        return 440 * 2 ** ((m - 69) / 12)

    for k in range(int(d / bar) + 1):
        start = k * bar
        notes = chords[k % 4]
        s0, s1 = int(max(0, (start - 1.5) * SR)), int(min(n, (start + bar + 1.5) * SR))
        if s0 >= n:
            break
        seg = tt[s0:s1] - (start - 1.5)
        env = np.clip(seg / 2.5, 0, 1) * np.clip((bar + 3 - seg) / 2.5, 0, 1)
        for i, m in enumerate(notes):
            for det, side in [(-0.003, 0), (0.003, 1)]:
                w = np.sin(2 * np.pi * hz(m) * (1 + det) * seg + i) * 0.18
                w += np.sin(2 * np.pi * hz(m - 12) * (1 + det) * seg) * 0.08
                (L if side == 0 else R)[s0:s1] += w * env
        root = hz(notes[0] - 24)
        sub_env = np.exp(-((seg - 1.5) % 2.0) * 1.8) * env
        sub = np.sin(2 * np.pi * root * seg) * 0.22 * sub_env
        L[s0:s1] += sub
        R[s0:s1] += sub
    # sparse bell melody
    scale = [69, 72, 76, 74, 71, 67, 64, 72]
    for j in range(int(d / 4)):
        if rng.random() < 0.55:
            st = j * 4 + rng.uniform(0, 2)
            s0 = int(st * SR)
            if s0 >= n:
                break
            seg = np.arange(min(int(3 * SR), n - s0)) / SR
            f = hz(rng.choice(scale) + 12)
            b = (np.sin(2 * np.pi * f * seg) + 0.3 * np.sin(2 * np.pi * f * 2.76 * seg)) * np.exp(-seg * 1.4) * 0.07
            pan = rng.uniform(0.2, 0.8)
            L[s0:s0 + len(seg)] += b * (1 - pan)
            R[s0:s0 + len(seg)] += b * pan
    # gentle filtering, fade in/out
    L = lowpass(L, 2400)
    R = lowpass(R, 2400)
    fade = np.clip(tt / 3, 0, 1) * np.clip((d - tt) / 4, 0, 1)
    st = np.stack([L * fade, R * fade], axis=1)
    st = st / np.max(np.abs(st)) * 0.5
    os.makedirs(OUT_MUSIC, exist_ok=True)
    tmp = "/tmp/ai06_ambient.wav"
    with wave.open(tmp, "wb") as w:
        w.setnchannels(2)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes((st * 32767).astype(np.int16).tobytes())
    subprocess.run(["ffmpeg", "-y", "-v", "error", "-i", tmp, "-c:a", "libmp3lame", "-b:a", "160k",
                    os.path.join(OUT_MUSIC, "ai06-ambient-1.mp3")], check=True)


if __name__ == "__main__":
    for fn in (whoosh, impact, pop, tick, riser, chime, glitch, music):
        fn()
        print("made", fn.__name__)
