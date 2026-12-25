/* Curio: Hindi "why / what if" reels. Every sentence gets its own animated scene (no text cards),
   one-word captions, a whoosh on every cut and a slow camera push. First topic: railway ballast. */
import React from "react";
import { AbsoluteFill, Easing, Sequence, interpolate, random, spring, staticFile, useCurrentFrame, useVideoConfig } from "remotion";
import { Audio } from "@remotion/media";
import { HEAVY } from "./theme";

export type CurioScene = { type: string; from: number; dur: number; audio: string; tag?: string };
export type CurioWord = { text: string; from: number; to: number; hl?: boolean };
export type CurioProps = {
  total: number;
  scenes: CurioScene[];
  words: CurioWord[];
  sfx: { src: string; at: number; vol?: number }[];
  music: string | null;
};

const clamp = { extrapolateLeft: "clamp", extrapolateRight: "clamp" } as const;
const ease = Easing.inOut(Easing.cubic);
const GOLD = "#FFC94A";
const STEEL = "linear-gradient(180deg,#F1F5F9,#94A3B8 45%,#475569)";

/* ---------- shared drawing ---------- */

// angular ballast stones as SVG polygons
const Stone: React.FC<{ x: number; y: number; r: number; seed: string; shade?: number; rot?: number }> = ({ x, y, r, seed, shade = 0, rot = 0 }) => {
  const n = 6 + Math.floor(random(seed + "n") * 3);
  const pts = new Array(n).fill(0).map((_, i) => {
    const a = (i / n) * Math.PI * 2 + random(seed + i) * 0.5;
    const rr = r * (0.7 + random(seed + "r" + i) * 0.45);
    return `${(Math.cos(a) * rr).toFixed(1)},${(Math.sin(a) * rr).toFixed(1)}`;
  });
  const g = Math.floor(95 + random(seed + "g") * 70 + shade);
  const base = `rgb(${g},${g - 6},${g - 14})`;
  return (
    <g transform={`translate(${x},${y}) rotate(${rot + random(seed + "a") * 360})`}>
      <polygon points={pts.join(" ")} fill={base} stroke="#00000055" strokeWidth={1.5} />
      <polygon points={pts.slice(0, Math.ceil(n / 2)).join(" ") + " 0,0"} fill="#ffffff22" />
    </g>
  );
};

const Rain: React.FC<{ f: number; n?: number; opacity?: number }> = ({ f, n = 90, opacity = 0.55 }) => (
  <svg width={1080} height={1920} style={{ position: "absolute", inset: 0 }}>
    {new Array(n).fill(0).map((_, i) => {
      const x = random(`rx${i}`) * 1180 - 50;
      const sp = 38 + random(`rs${i}`) * 20;
      const y = ((f * sp + random(`ry${i}`) * 2000) % 2100) - 100;
      return <line key={i} x1={x} y1={y} x2={x - 10} y2={y + 46} stroke="#BFD7FF" strokeWidth={3} opacity={opacity} />;
    })}
  </svg>
);

/* ---------- scenes ---------- */

// 1. a train's headlight rushing at you down a perspective track
const TrainHook: React.FC<{ t: number; d: number }> = ({ t, d }) => {
  const k = interpolate(t, [0, d], [0, 1], clamp);
  const vx = 540, vy = 760;
  const sleepers = new Array(26).fill(0).map((_, i) => {
    const z = ((i / 26 + k * 2.2) % 1);
    const p = Math.pow(z, 2.2);
    const y = vy + p * 1250;
    const w = 40 + p * 1500;
    return <rect key={i} x={vx - w / 2} y={y} width={w} height={6 + p * 60} fill="#6B7280" opacity={0.25 + p * 0.75} />;
  });
  const light = interpolate(k, [0, 1], [30, 420], { easing: Easing.in(Easing.quad) });
  return (
    <AbsoluteFill style={{ background: "radial-gradient(ellipse at 50% 38%, #1E293B 0%, #0B1020 60%, #05070D 100%)", translate: `${Math.sin(t * 2.1) * k * 6}px ${Math.cos(t * 1.7) * k * 6}px` }}>
      {/* gravel bed */}
      <svg width={1080} height={1920} style={{ position: "absolute", inset: 0 }}>
        <polygon points={`${vx - 30},${vy} ${vx + 30},${vy} 1500,1920 -420,1920`} fill="#3B3A36" />
        {new Array(260).fill(0).map((_, i) => {
          const yy = vy + Math.pow(random(`gy${i}`), 1.6) * 1180;
          const half = 30 + ((yy - vy) / 1160) * 930;
          const xx = vx + (random(`gx${i}`) * 2 - 1) * half;
          const r = 3 + ((yy - vy) / 1160) * 22;
          return <Stone key={i} x={xx} y={yy} r={r} seed={`g${i}`} shade={-20} />;
        })}
      </svg>
      <svg width={1080} height={1920} style={{ position: "absolute", inset: 0 }}>{sleepers}</svg>
      {/* rails */}
      <svg width={1080} height={1920} style={{ position: "absolute", inset: 0 }}>
        <defs>
          <linearGradient id="rail" x1="0" x2="1"><stop offset="0" stopColor="#64748B" /><stop offset="0.5" stopColor="#F8FAFC" /><stop offset="1" stopColor="#64748B" /></linearGradient>
        </defs>
        <polygon points={`${vx - 14},${vy} ${vx - 8},${vy} 330,1920 200,1920`} fill="url(#rail)" />
        <polygon points={`${vx + 8},${vy} ${vx + 14},${vy} 880,1920 750,1920`} fill="url(#rail)" />
      </svg>
      {/* headlight */}
      <div style={{ position: "absolute", left: vx - light, top: vy - 120 - light * 0.6, width: light * 2, height: light * 2, borderRadius: "50%", background: "radial-gradient(circle, #FFFBEB 0%, #FDE68A88 25%, transparent 70%)", filter: "blur(4px)" }} />
      <div style={{ position: "absolute", inset: 0, background: `radial-gradient(ellipse at 50% 40%, #FDE68A${Math.round(k * 50).toString(16).padStart(2, "0")} 0%, transparent 60%)` }} />
      {/* glints on the stones */}
      {new Array(14).fill(0).map((_, i) => {
        const on = (Math.sin(t * 0.4 + i * 1.7) + 1) / 2;
        return <div key={i} style={{ position: "absolute", left: 120 + random(`sx${i}`) * 840, top: 1150 + random(`sy${i}`) * 650, width: 10, height: 10, borderRadius: "50%", background: "#fff", boxShadow: "0 0 18px 6px #ffffffaa", opacity: on * on }} />;
      })}
    </AbsoluteFill>
  );
};

// 2. macro: angular stones pile in, the name appears
const StonesMacro: React.FC<{ t: number; d: number; tag?: string }> = ({ t, tag }) => {
  const { fps } = useVideoConfig();
  return (
    <AbsoluteFill style={{ background: "radial-gradient(ellipse at 50% 35%, #374151 0%, #111827 70%)" }}>
      <svg width={1080} height={1920} style={{ position: "absolute", inset: 0 }}>
        {new Array(60).fill(0).map((_, i) => {
          const col = i % 8, row = Math.floor(i / 8);
          const tx = 70 + col * 135 + (row % 2) * 60 + (random(`mx${i}`) - 0.5) * 40;
          const ty = 1700 - row * 120 + (random(`my${i}`) - 0.5) * 30;
          const s = spring({ frame: t - row * 4 - col, fps, config: { damping: 11, stiffness: 140 } });
          return <Stone key={i} x={tx} y={interpolate(s, [0, 1], [-200, ty])} r={78} seed={`m${i}`} rot={s * 20} />;
        })}
      </svg>
      <div style={{ position: "absolute", top: 360, left: 0, right: 0, textAlign: "center", opacity: interpolate(t, [18, 30], [0, 1], clamp), translate: `0px ${interpolate(t, [18, 30], [30, 0], clamp)}px` }}>
        <span style={{ display: "inline-block", padding: "18px 40px", borderRadius: 22, background: "#000000aa", border: `4px solid ${GOLD}`, color: GOLD, fontFamily: HEAVY, fontWeight: 900, fontSize: 92 }}>{tag || "बैलास्ट"}</span>
      </div>
    </AbsoluteFill>
  );
};

// 3. cross-section: the wheel's weight spreads out through sleeper -> ballast -> ground
const WeightSpread: React.FC<{ t: number; d: number }> = ({ t }) => {
  const { fps } = useVideoConfig();
  const roll = spring({ frame: t, fps, config: { damping: 20, stiffness: 60 } });
  const wx = interpolate(roll, [0, 1], [-260, 540]);
  const press = spring({ frame: t - 22, fps, config: { damping: 8, stiffness: 180 } });
  const fan = interpolate(t, [30, 70], [0, 1], { ...clamp, easing: ease });
  const arrows = (n: number, y0: number, y1: number, spread: number, col: string, delay: number) =>
    new Array(n).fill(0).map((_, i) => {
      const a = interpolate(t, [30 + delay, 50 + delay], [0, 1], clamp);
      const x0 = 540 + (i - (n - 1) / 2) * 30;
      const x1 = 540 + (i - (n - 1) / 2) * spread;
      return (
        <g key={`${y0}-${i}`} opacity={a}>
          <line x1={x0} y1={y0} x2={x0 + (x1 - x0) * a} y2={y0 + (y1 - y0) * a} stroke={col} strokeWidth={10} strokeLinecap="round" />
          <circle cx={x0 + (x1 - x0) * a} cy={y0 + (y1 - y0) * a} r={12} fill={col} />
        </g>
      );
    });
  return (
    <AbsoluteFill style={{ background: "linear-gradient(180deg,#0B1222 0%,#152036 45%,#2A1E14 70%,#1A120B 100%)" }}>
      <svg width={1080} height={1920} style={{ position: "absolute", inset: 0 }}>
        {/* ground */}
        <rect x={0} y={1230} width={1080} height={700} fill="#5B4331" />
        {new Array(40).fill(0).map((_, i) => <circle key={i} cx={random(`dx${i}`) * 1080} cy={1260 + random(`dy${i}`) * 640} r={4 + random(`dr${i}`) * 8} fill="#7A5B43" />)}
        {/* ballast trapezoid */}
        <polygon points="120,1230 960,1230 820,960 260,960" fill="#4B4A45" />
        {new Array(70).fill(0).map((_, i) => {
          const yy = 975 + random(`by${i}`) * 245;
          const half = 280 + ((yy - 960) / 270) * 140;
          return <Stone key={i} x={540 + (random(`bx${i}`) * 2 - 1) * half} y={yy} r={22} seed={`b${i}`} />;
        })}
        {/* sleeper + rail */}
        <rect x={250} y={915 + press * 6} width={580} height={52} rx={8} fill="#9CA3AF" stroke="#4B5563" strokeWidth={4} />
        <rect x={480} y={870 + press * 6} width={120} height={18} fill="#CBD5E1" />
        <rect x={525} y={820 + press * 6} width={30} height={55} fill="#E2E8F0" />
        <rect x={495} y={800 + press * 6} width={90} height={26} rx={4} fill="#F8FAFC" />
        {/* wheel */}
        <g transform={`translate(${wx},${700 + press * 6}) rotate(${wx * 0.8})`}>
          <circle r={110} fill="#334155" stroke="#94A3B8" strokeWidth={10} />
          <circle r={70} fill="#1E293B" />
          {[0, 60, 120].map((a) => <rect key={a} x={-6} y={-100} width={12} height={200} fill="#64748B" transform={`rotate(${a})`} />)}
          <circle r={16} fill="#CBD5E1" />
        </g>
        {/* load arrows fanning out */}
        {arrows(1, 840, 905, 30, "#F87171", 0)}
        {arrows(3, 975, 1110, 120, "#FB923C", 8)}
        {arrows(7, 1240, 1560, 150, "#FACC15", 16)}
      </svg>
      <div style={{ position: "absolute", top: 380, left: 0, right: 0, textAlign: "center", opacity: fan }}>
        <span style={{ fontFamily: HEAVY, fontWeight: 900, fontSize: 70, color: "#FDE68A", textShadow: "0 6px 24px #000" }}>वज़न ⟶ चारों तरफ़</span>
      </div>
    </AbsoluteFill>
  );
};

// 4. round pebbles roll away, sharp stones lock the sleeper in place
const Grip: React.FC<{ t: number; d: number }> = ({ t }) => {
  const shove = Math.sin(t * 0.25) * 1;
  const slide = interpolate(t, [20, 80], [0, 140], { ...clamp, easing: ease });
  const panel = (top: number, round: boolean) => (
    <div style={{ position: "absolute", left: 50, right: 50, top, height: 620, borderRadius: 34, overflow: "hidden", background: round ? "#2A1215" : "#0F2A1B", border: `5px solid ${round ? "#F87171" : "#4ADE80"}` }}>
      <svg width={980} height={620} style={{ position: "absolute", inset: 0 }}>
        {new Array(36).fill(0).map((_, i) => {
          const col = i % 9, row = Math.floor(i / 9);
          const bx = 60 + col * 108, by = 380 + row * 70;
          if (round) {
            const run = slide * (0.6 + random(`pr${i}`) * 0.8) * (col < 4 ? -1 : 1);
            return <circle key={i} cx={bx + run} cy={by + Math.abs(run) * 0.15} r={32} fill="#A8A29E" stroke="#57534E" strokeWidth={3} />;
          }
          return <Stone key={i} x={bx + shove} y={by} r={40} seed={`q${i}`} />;
        })}
        <rect x={round ? 290 + slide * 1.2 : 290 + shove} y={300} width={400} height={56} rx={8} fill="#9CA3AF" stroke="#4B5563" strokeWidth={4} transform={round ? `rotate(${slide * 0.08} 490 328)` : ""} />
      </svg>
      <div style={{ position: "absolute", top: 28, left: 34, fontFamily: HEAVY, fontWeight: 900, fontSize: 58, color: round ? "#F87171" : "#4ADE80" }}>{round ? "गोल ✗" : "नुकीले ✓"}</div>
    </div>
  );
  return (
    <AbsoluteFill style={{ background: "#0B1020" }}>
      {panel(300, true)}
      {panel(960, false)}
    </AbsoluteFill>
  );
};

// 5. rain drains straight through the gaps; no mud under the track
const Drain: React.FC<{ t: number; d: number }> = ({ t }) => {
  const drops = new Array(22).fill(0).map((_, i) => {
    const start = (i * 9) % 70;
    const p = ((t - start) % 90) / 90;
    if (t < start) return null;
    const x = 200 + random(`wx${i}`) * 680 + Math.sin(p * 18 + i) * 22;
    const y = 900 + p * 760;
    return <ellipse key={i} cx={x} cy={y} rx={13} ry={18} fill="#60A5FA" opacity={p < 0.95 ? 0.9 : 0} />;
  });
  return (
    <AbsoluteFill style={{ background: "linear-gradient(180deg,#0B1222 0%,#1B2A44 45%,#2A1E14 80%)" }}>
      <Rain f={t} />
      <svg width={1080} height={1920} style={{ position: "absolute", inset: 0 }}>
        <rect x={0} y={1560} width={1080} height={360} fill="#5B4331" />
        <rect x={0} y={1600} width={1080} height={60} fill="#1D4ED8" opacity={interpolate(t, [20, 80], [0.15, 0.6], clamp)} />
        <polygon points="80,1560 1000,1560 840,900 240,900" fill="#3F3E3A" />
        {new Array(80).fill(0).map((_, i) => {
          const yy = 915 + random(`cy${i}`) * 630;
          const half = 300 + ((yy - 900) / 660) * 160;
          return <Stone key={i} x={540 + (random(`cx${i}`) * 2 - 1) * half} y={yy} r={30} seed={`c${i}`} />;
        })}
        {drops}
        <rect x={250} y={850} width={580} height={52} rx={8} fill="#9CA3AF" stroke="#4B5563" strokeWidth={4} />
      </svg>
      <div style={{ position: "absolute", top: 1680, left: 0, right: 0, textAlign: "center", fontFamily: HEAVY, fontWeight: 900, fontSize: 56, color: "#93C5FD", opacity: interpolate(t, [30, 45], [0, 1], clamp) }}>पानी नीचे ⟶ बाहर</div>
    </AbsoluteFill>
  );
};

// 6. a sprout tries to grow through the stones and gives up
const NoWeeds: React.FC<{ t: number; d: number }> = ({ t, d }) => {
  const grow = interpolate(t, [0, d * 0.45], [0, 1], { ...clamp, easing: ease });
  const wilt = interpolate(t, [d * 0.5, d * 0.85], [0, 1], { ...clamp, easing: ease });
  return (
    <AbsoluteFill style={{ background: "radial-gradient(ellipse at 50% 60%, #1F2A1E 0%, #0A0F0A 75%)" }}>
      <svg width={1080} height={1920} style={{ position: "absolute", inset: 0 }}>
        {new Array(90).fill(0).map((_, i) => {
          const col = i % 10, row = Math.floor(i / 10);
          return <Stone key={i} x={40 + col * 112 + (row % 2) * 50} y={1080 + row * 95} r={62} seed={`w${i}`} />;
        })}
        <g transform={`translate(540,1100) rotate(${wilt * 70})`}>
          <path d={`M0,0 C -10,${-120 * grow} 10,${-220 * grow} 0,${-300 * grow}`} stroke={wilt > 0.3 ? "#A3A35A" : "#4ADE80"} strokeWidth={14} fill="none" strokeLinecap="round" />
          <ellipse cx={-50 * grow} cy={-240 * grow} rx={60 * grow} ry={24 * grow} fill={wilt > 0.3 ? "#9A8F4A" : "#22C55E"} transform={`rotate(-30 ${-50 * grow} ${-240 * grow})`} />
          <ellipse cx={50 * grow} cy={-290 * grow} rx={60 * grow} ry={24 * grow} fill={wilt > 0.3 ? "#9A8F4A" : "#22C55E"} transform={`rotate(30 ${50 * grow} ${-290 * grow})`} />
        </g>
      </svg>
    </AbsoluteFill>
  );
};

// 7. a lit-up passenger train races across; the stones shiver and soak up the shake
const TrainPass: React.FC<{ t: number; d: number }> = ({ t, d }) => {
  const x = interpolate(t, [0, d], [1100, -6800]);
  const shake = Math.sin(t * 3.1) * 3;
  return (
    <AbsoluteFill style={{ background: "linear-gradient(180deg,#0A1124 0%,#1E2B4A 55%,#0B0F18 100%)" }}>
      {new Array(40).fill(0).map((_, i) => <div key={i} style={{ position: "absolute", left: random(`st${i}`) * 1080, top: random(`su${i}`) * 700, width: 3, height: 3, borderRadius: "50%", background: "#fff", opacity: 0.6 }} />)}
      <svg width={1080} height={1920} style={{ position: "absolute", inset: 0 }}>
        <rect x={0} y={1240} width={1080} height={680} fill="#2D2A26" />
        {new Array(90).fill(0).map((_, i) => <Stone key={i} x={random(`tx${i}`) * 1080} y={1250 + random(`ty${i}`) * 300 + shake * random(`tj${i}`)} r={20} seed={`t${i}`} />)}
        {new Array(14).fill(0).map((_, i) => <rect key={i} x={i * 80 - (t * 0) % 80} y={1215} width={44} height={22} fill="#6B7280" />)}
        <rect x={0} y={1200} width={1080} height={16} fill="#E2E8F0" />
        {/* train */}
        <g transform={`translate(${x},${880 + shake * 0.4})`}>
          {new Array(9).fill(0).map((_, c) => (
            <g key={c} transform={`translate(${c * 820},0)`}>
              <rect x={0} y={0} width={800} height={300} rx={c === 0 ? 90 : 26} fill="#1D4ED8" />
              <rect x={0} y={200} width={800} height={30} fill="#FACC15" />
              {new Array(7).fill(0).map((_, w) => <rect key={w} x={50 + w * 105} y={60} width={78} height={90} rx={12} fill="#FDE68A" opacity={0.92} />)}
              <circle cx={170} cy={310} r={44} fill="#111827" /><circle cx={630} cy={310} r={44} fill="#111827" />
            </g>
          ))}
          <circle cx={30} cy={180} r={26} fill="#FFFBEB" />
        </g>
      </svg>
      <div style={{ position: "absolute", left: 0, right: 0, top: 560, height: 260, background: "linear-gradient(90deg, transparent, #ffffff12, transparent)", translate: `${(t * 40) % 1080 - 540}px 0px` }} />
    </AbsoluteFill>
  );
};

const SCENES: Record<string, React.FC<{ t: number; d: number; tag?: string }>> = {
  train_hook: TrainHook, stones_macro: StonesMacro, weight_spread: WeightSpread,
  grip: Grip, drain: Drain, no_weeds: NoWeeds, train_pass: TrainPass,
};

/* ---------- composition ---------- */

const Captions: React.FC<{ words: CurioWord[] }> = ({ words }) => {
  const f = useCurrentFrame();
  const w = words.find((x) => f >= x.from && f < x.to + 4);
  if (!w) return null;
  const pop = interpolate(f - w.from, [0, 4], [0.82, 1], clamp);
  return (
    <div style={{ position: "absolute", left: 60, right: 230, top: 1390, textAlign: "center" }}>
      <span style={{ display: "inline-block", scale: String(pop), fontFamily: HEAVY, fontWeight: 900, fontSize: 84, color: w.hl ? GOLD : "#FFFFFF", WebkitTextStroke: "3px #000", textShadow: "0 8px 22px #000c" }}>{w.text}</span>
    </div>
  );
};

export const Curio: React.FC<CurioProps> = (p) => {
  const f = useCurrentFrame();
  return (
    <AbsoluteFill style={{ backgroundColor: "#05070D" }}>
      {p.scenes.map((s, i) => {
        const Comp = SCENES[s.type] || StonesMacro;
        const tIn = 8;
        return (
          <Sequence key={i} from={s.from} durationInFrames={s.dur + (i < p.scenes.length - 1 ? tIn : 0)}>
            <SceneWrap from={s.from} dur={s.dur} first={i === 0}>
              <Comp t={Math.max(0, f - s.from)} d={s.dur} tag={s.tag} />
            </SceneWrap>
            <Audio src={staticFile(s.audio)} volume={1} />
          </Sequence>
        );
      })}
      <AbsoluteFill style={{ background: "radial-gradient(ellipse at 50% 45%, transparent 50%, #000000aa 100%)", pointerEvents: "none" }} />
      <AbsoluteFill style={{ backgroundImage: `url(${staticFile("grain.png")})`, backgroundSize: "256px 256px", backgroundPosition: `${Math.floor(random(`g${f}`) * 256)}px 0px`, opacity: 0.07, mixBlendMode: "overlay" }} />
      <Captions words={p.words} />
      {p.sfx.map((s, i) => (
        <Sequence key={`x${i}`} from={Math.max(0, s.at)}>
          <Audio src={staticFile(s.src)} volume={s.vol ?? 0.5} />
        </Sequence>
      ))}
      {p.music ? <Audio src={staticFile(p.music)} volume={0.12} loop /> : null}
    </AbsoluteFill>
  );
};

// whip-in from the right with motion blur, then a slow camera push
const SceneWrap: React.FC<{ from: number; dur: number; first: boolean; children: React.ReactNode }> = ({ from, dur, first, children }) => {
  const f = useCurrentFrame() + from;
  const t = f - from;
  const inX = first ? 0 : interpolate(t, [0, 8], [1080, 0], { ...clamp, easing: Easing.out(Easing.cubic) });
  const blur = first ? 0 : interpolate(t, [0, 8], [18, 0], clamp);
  const push = interpolate(t, [0, dur], [1, 1.07], clamp);
  return (
    <AbsoluteFill style={{ translate: `${inX}px 0px`, filter: blur ? `blur(${blur}px)` : undefined, scale: String(push) }}>{children}</AbsoluteFill>
  );
};
