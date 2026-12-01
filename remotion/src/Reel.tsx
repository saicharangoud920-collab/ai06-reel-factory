import React, { useMemo } from "react";
import { AbsoluteFill, Sequence, interpolate, spring, staticFile, useCurrentFrame, useVideoConfig } from "remotion";
import { Audio } from "@remotion/media";
import { Background, Hud } from "./fx";
import { TEMPLATES } from "./scenes";
import { C, HEAVY, clamp, glow } from "./theme";
import { ReelProps, SceneData, Word } from "./types";

/* Each scene zooms/blurs in and out, so cuts feel like camera moves. */
const SceneShell: React.FC<{ dur: number; first: boolean; children: React.ReactNode }> = ({ dur, first, children }) => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  const inP = first ? 1 : spring({ frame: f, fps, config: { damping: 18, stiffness: 150 } });
  const out = interpolate(f, [dur - 7, dur], [0, 1], clamp);
  const push = interpolate(f, [0, dur], [1, 1.045]);
  return (
    <AbsoluteFill
      style={{
        opacity: Math.min(1, inP * 1.4) * (1 - out),
        scale: String(interpolate(inP, [0, 1], [1.35, 1]) * push * interpolate(out, [0, 1], [1, 0.82])),
        filter: `blur(${(1 - inP) * 16 + out * 12}px)`,
      }}
    >
      {children}
    </AbsoluteFill>
  );
};

const Scene: React.FC<{ s: SceneData }> = ({ s }) => {
  const T = TEMPLATES[s.template];
  return T ? <T s={s} /> : null;
};

/* Word-by-word captions: active word pops in amber, keywords glow. */
type Chunk = { words: Word[]; s: number; end: number };

const chunkWords = (words: Word[]): Chunk[] => {
  const out: Chunk[] = [];
  let cur: Word[] = [];
  words.forEach((w, i) => {
    cur.push(w);
    const brk = cur.length >= 3 || /[.,!?;:]$/.test(w.t) || i === words.length - 1;
    if (brk) {
      out.push({ words: cur, s: cur[0].s, end: 0 });
      cur = [];
    }
  });
  out.forEach((c, i) => {
    const nextS = i + 1 < out.length ? out[i + 1].s : c.words[c.words.length - 1].e + 12;
    c.end = Math.min(nextS, c.words[c.words.length - 1].e + 18);
  });
  return out;
};

const Captions: React.FC<{ words: Word[] }> = ({ words }) => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  const chunks = useMemo(() => chunkWords(words), [words]);
  const c = chunks.find((ch) => f >= ch.s && f < ch.end);
  if (!c) return null;
  const pop = spring({ frame: f - c.s, fps, config: { damping: 13, stiffness: 220 } });
  return (
    <AbsoluteFill style={{ justifyContent: "flex-end", alignItems: "center", paddingBottom: 300 }}>
      <div
        style={{
          display: "flex", flexWrap: "wrap", justifyContent: "center", gap: "6px 36px", maxWidth: 880,
          scale: String(interpolate(pop, [0, 1], [0.7, 1])), opacity: interpolate(pop, [0, 0.4], [0, 1], clamp),
        }}
      >
        {c.words.map((w, i) => {
          const nextS = i + 1 < c.words.length ? c.words[i + 1].s : c.end;
          const active = f >= w.s && f < nextS;
          const color = active ? C.amber : w.hl ? C.blue : C.text;
          return (
            <span
              key={i}
              style={{
                display: "inline-block", fontFamily: HEAVY, fontWeight: 900, fontSize: 80, textTransform: "uppercase", color,
                WebkitTextStroke: "3px #000", paintOrder: "stroke fill", letterSpacing: -0.5,
                textShadow: active ? `${glow(C.amber, 0.5)}, 0 8px 0 #000` : "0 8px 0 #000",
                scale: active ? "1.07" : "1", translate: active ? "0px -6px" : "0px 0px",
              }}
            >
              {w.t.replace(/[.,!?;:]$/, "")}
            </span>
          );
        })}
      </div>
    </AbsoluteFill>
  );
};

/* Music ducks under the voice so Ryan is always clear. */
const Music: React.FC<{ src: string; words: Word[]; total: number }> = ({ src, words, total }) => {
  const f = useCurrentFrame();
  const speaking = words.some((w) => f >= w.s - 6 && f <= w.e + 6);
  const fadeIn = interpolate(f, [0, 30], [0, 1], clamp);
  const fadeOut = interpolate(f, [total - 45, total], [1, 0], clamp);
  return <Audio src={staticFile(src)} volume={(speaking ? 0.09 : 0.2) * fadeIn * fadeOut} />;
};

export const Reel: React.FC<ReelProps> = (p) => {
  return (
    <AbsoluteFill style={{ backgroundColor: C.bg, fontFamily: HEAVY }}>
      <Background />
      {p.scenes.map((s, i) => (
        <Sequence key={`s${i}`} from={s.from} durationInFrames={s.dur} name={`${i + 1}. ${s.template}`}>
          <SceneShell dur={s.dur} first={i === 0}>
            <Scene s={s} />
          </SceneShell>
        </Sequence>
      ))}
      <Captions words={p.words} />
      <Hud day={p.day} total={p.total} />
      {p.scenes.map((s, i) => (
        <Sequence key={`v${i}`} from={s.from + s.audioFrom} name={`voice ${i + 1}`}>
          <Audio src={staticFile(s.audio)} volume={1} />
        </Sequence>
      ))}
      {p.sfx.map((x, i) => (
        <Sequence key={`x${i}`} from={Math.max(0, x.at)} name={`sfx ${x.src}`}>
          <Audio src={staticFile(x.src)} volume={x.vol} />
        </Sequence>
      ))}
      {p.music ? (
        <Sequence from={0} durationInFrames={p.total} name="music">
          <Music src={p.music} words={p.words} total={p.total} />
        </Sequence>
      ) : null}
    </AbsoluteFill>
  );
};
