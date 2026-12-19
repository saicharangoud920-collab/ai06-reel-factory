import React, { useMemo } from "react";
import { AbsoluteFill, Sequence, interpolate, random, spring, staticFile, useCurrentFrame, useVideoConfig } from "remotion";
import { Audio } from "@remotion/media";
import { Background, CricketBall, Grain, Hud, IplBackground, IplHud, LightLeak, Sheen, Sparks, TeamWipe, Ticker } from "./fx";
import { inkOn, team } from "./teams";
import { ReelCtx, TEMPLATES } from "./scenes";
import { C, CAPTION, HEAVY, clamp } from "./theme";
import { ReelProps, SceneData, Word } from "./types";

/* Every cut is a camera move, and the moves vary so no two reels feel the same. */
const MOVES = ["push", "whip", "rise", "zoomThrough", "tilt"] as const;
type Move = (typeof MOVES)[number];

const SceneShell: React.FC<{ dur: number; first: boolean; move: Move; children: React.ReactNode }> = ({ dur, first, move, children }) => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  const inP = first ? 1 : spring({ frame: f, fps, config: { damping: 19, stiffness: 170, mass: 0.9 } });
  const out = interpolate(f, [dur - 6, dur], [0, 1], clamp);
  const drift = interpolate(f, [0, dur], [1, 1.04]); // slow dolly-in while the scene holds
  const e = 1 - inP;
  let tr = "0px 0px";
  let sc = 1;
  let rot = 0;
  let blur = 0;
  let skew = 0;
  if (move === "push") { sc = interpolate(inP, [0, 1], [1.3, 1]); blur = e * 14; }
  if (move === "whip") { tr = `${e * 900}px 0px`; skew = -e * 12; blur = e * 22; }
  if (move === "rise") { tr = `0px ${e * 700}px`; blur = e * 10; }
  if (move === "zoomThrough") { sc = interpolate(inP, [0, 1], [0.55, 1]); blur = e * 8; }
  if (move === "tilt") { rot = e * -9; sc = interpolate(inP, [0, 1], [1.15, 1]); tr = `${e * -260}px ${e * 120}px`; blur = e * 12; }
  // exits: a quick zoom-and-blur away
  sc *= drift * interpolate(out, [0, 1], [1, move === "zoomThrough" ? 1.6 : 0.86]);
  blur += out * 14;
  return (
    <AbsoluteFill
      style={{
        opacity: Math.min(1, inP * 1.5) * (1 - out),
        translate: tr, scale: String(sc), rotate: `${rot}deg`,
        transform: skew ? `skewX(${skew}deg)` : undefined,
        filter: blur > 0.3 ? `blur(${blur.toFixed(1)}px)` : undefined,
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

/* Captions: bold, in the safe band, the spoken word lights up on an amber pill. */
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

const Captions: React.FC<{ words: Word[]; hideFrom: number; look: string }> = ({ words, hideFrom, look }) => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  const chunks = useMemo(() => chunkWords(words), [words]);
  if (f >= hideFrom) return null;
  const c = chunks.find((ch) => f >= ch.s && f < ch.end);
  if (!c) return null;
  const pop = spring({ frame: f - c.s, fps, config: { damping: 14, stiffness: 240 } });
  const pill = look === "news" ? C.news : C.amber;
  return (
    <div
      style={{
        position: "absolute", left: CAPTION.left, width: CAPTION.right - CAPTION.left, top: CAPTION.top, height: CAPTION.bottom - CAPTION.top,
        display: "flex", alignItems: "center", justifyContent: "center",
      }}
    >
      <div
        style={{
          display: "flex", flexWrap: "wrap", justifyContent: "center", alignItems: "center", gap: "4px 18px",
          scale: String(interpolate(pop, [0, 1], [0.82, 1])), opacity: interpolate(pop, [0, 0.35], [0, 1], clamp),
          translate: `0px ${interpolate(pop, [0, 1], [24, 0])}px`,
        }}
      >
        {c.words.map((w, i) => {
          const nextS = i + 1 < c.words.length ? c.words[i + 1].s : c.end;
          const active = f >= w.s && f < nextS;
          const color = active ? (look === "news" ? inkOn(pill) : "#140F02") : w.hl ? (look === "news" ? C.amber : C.blue) : C.text;
          return (
            <span
              key={i}
              style={{
                display: "inline-block", fontFamily: HEAVY, fontWeight: 900, fontSize: 70, textTransform: "uppercase", color,
                padding: "2px 16px", borderRadius: 16, background: active ? pill : "transparent",
                boxShadow: active ? `0 8px 0 #000, 0 0 30px ${pill}88` : "none",
                WebkitTextStroke: active ? "0px" : "3px #000", paintOrder: "stroke fill", letterSpacing: -0.5,
                textShadow: active ? "none" : "0 7px 0 #000",
                rotate: active ? `${(random(`c${w.s}`) - 0.5) * 4}deg` : "0deg",
                scale: active ? "1.06" : "1",
              }}
            >
              {w.t.replace(/[.,!?;:]$/, "")}
            </span>
          );
        })}
      </div>
    </div>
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

const BASE = { news: C.news, amber: C.amber, blue: C.blue, purple: C.purple };

export const Reel: React.FC<ReelProps> = (p) => {
  const frame = useCurrentFrame();
  const ipl = p.look === "ipl";
  // the ipl look is the news look wearing the colours of the team on screen
  const look = ipl ? "news" : p.look || "class";
  const sceneNow = [...p.scenes].reverse().find((s) => frame >= s.from) || p.scenes[0];
  const tm = team(sceneNow?.team || (p as any).team);
  C.news = ipl ? tm.pop || tm.primary : BASE.news;
  C.amber = ipl ? tm.secondary : BASE.amber;
  C.blue = ipl ? tm.primary : BASE.blue;
  C.purple = ipl ? tm.secondary : BASE.purple;
  const wipes = ipl ? p.scenes.map((s, i) => ({ s, prev: i > 0 ? p.scenes[i - 1].team || "IPL" : null })).filter((x) => x.prev !== null && (x.s.team || "IPL") !== x.prev && x.s.template !== "sss_end") : [];
  // pick a varied sequence of camera moves, never the same twice in a row
  const moves = useMemo(() => {
    const out: Move[] = [];
    p.scenes.forEach((_, i) => {
      let m = MOVES[Math.floor(random(`${p.id}-m${i}`) * MOVES.length)];
      if (i > 0 && m === out[i - 1]) m = MOVES[(MOVES.indexOf(m) + 1) % MOVES.length];
      out.push(m);
    });
    return out;
  }, [p.id, p.scenes]);
  const cuts = p.scenes.slice(1).map((s) => s.from);
  const end = p.scenes.find((s) => s.template === "sss_end");
  return (
    <ReelCtx.Provider value={{ look, source: p.source, strap: p.strap, ipl, auction: ipl && String(p.badge || "IPL").includes("IPL") }}>
      <AbsoluteFill style={{ backgroundColor: C.bg, fontFamily: HEAVY }}>
        {ipl ? <IplBackground tm={tm} /> : <Background look={look} />}
        {ipl ? <Sparks colors={[tm.primary, tm.secondary, "#FDE68A"]} /> : null}
        {p.scenes.map((s, i) => (
          <Sequence key={`s${i}`} from={s.from} durationInFrames={s.dur} name={`${i + 1}. ${s.template}`}>
            <SceneShell dur={s.dur} first={i === 0} move={moves[i]}>
              <Scene s={s} />
            </SceneShell>
          </Sequence>
        ))}
        <LightLeak at={cuts.filter((_, i) => i % 2 === 0)} color={look === "news" ? C.news : C.amber} />
        <Captions words={p.words} hideFrom={end ? end.from : p.total} look={look} />
        {ipl ? <IplHud total={p.total} tm={tm} badge={p.badge} badgeSub={p.badgeSub} /> : <Hud day={p.day} total={p.total} look={look} badge={p.badge} badgeSub={p.badgeSub} />}
        {wipes.map((x, i) => <TeamWipe key={`w${i}`} at={x.s.from} tm={team(x.s.team)} />)}
        {wipes.map((x, i) => <CricketBall key={`b${i}`} at={x.s.from - 2} />)}
        {ipl ? <Sheen at={p.scenes.map((s) => s.from)} /> : null}
        {ipl && (p as any).ticker && (!end || frame < end.from) ? <Ticker text={(p as any).ticker} tm={tm} /> : null}
        <Grain />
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
    </ReelCtx.Provider>
  );
};
