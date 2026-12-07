import React from "react";
import { AbsoluteFill, Easing, Sequence, interpolate, random, staticFile, useCurrentFrame } from "remotion";
import { Audio } from "@remotion/media";
import { clamp } from "./theme";

/* Cinematic, text-free two-friend scene: night on a Godavari canal bund, moonlight + tea-stall glow,
   lip-sync from the voice's loudness, shot / reverse-shot camera with shallow depth of field. */

export type B2Line = { who: 0 | 1; audio: string; from: number; dur: number; env: number[]; punch?: boolean };
export type B2Props = { total: number; lines: B2Line[]; ambience: string | null };

type Look = { skin: string; skinShade: string; hair: string; shirt: string; shirtShade: string; accent: string };
const BUJJI: Look = { skin: "#C98E5F", skinShade: "#8E5A36", hair: "#120B07", shirt: "#2F5D8A", shirtShade: "#1B3A5C", accent: "#8FD3FF" };
const PANDU: Look = { skin: "#A86C42", skinShade: "#6B3F22", hair: "#0B0604", shirt: "#F4EDE0", shirtShade: "#BFB4A0", accent: "#FFB45C" };

const HEADS = [
  { x: 330, y: 1010 },
  { x: 760, y: 990 },
];

const level = (l: B2Line | undefined, f: number) => {
  if (!l) return 0;
  const k = f - l.from;
  if (k < 0 || k >= l.env.length) return 0;
  return l.env[k];
};

/* ---------- a stylised friend ---------- */
const Person: React.FC<{ who: 0 | 1; open: number; laugh: number; listen: boolean }> = ({ who, open, laugh, listen }) => {
  const f = useCurrentFrame();
  const c = who === 0 ? BUJJI : PANDU;
  const blink = (f + who * 53) % 110 < 4;
  const breathe = Math.sin(f * 0.07 + who) * 4;
  const shake = laugh > 0 ? Math.sin(f * 1.3) * 7 * laugh : 0;
  const nod = listen ? Math.sin(f * 0.09 + who * 3) * 1.5 : Math.sin(f * 0.3) * open * 3;
  const m = Math.min(1, open * 1.4 + laugh * 0.8);
  const id = `p${who}`;
  return (
    <svg viewBox="0 0 520 760" width={520} height={760} style={{ overflow: "visible" }}>
      <defs>
        <radialGradient id={`${id}face`} cx="38%" cy="38%" r="70%">
          <stop offset="0%" stopColor={c.skin} />
          <stop offset="100%" stopColor={c.skinShade} />
        </radialGradient>
        <linearGradient id={`${id}shirt`} x1="0" x2="1" y1="0" y2="1">
          <stop offset="0%" stopColor={c.shirt} />
          <stop offset="100%" stopColor={c.shirtShade} />
        </linearGradient>
        <linearGradient id={`${id}rim`} x1={who === 0 ? "0" : "1"} x2={who === 0 ? "1" : "0"} y1="0" y2="0">
          <stop offset="0%" stopColor={c.accent} stopOpacity="0.9" />
          <stop offset="30%" stopColor={c.accent} stopOpacity="0" />
        </linearGradient>
      </defs>
      <g transform={`translate(0 ${breathe + shake})`}>
        {/* torso */}
        <path d="M70 760 Q80 520 260 500 Q440 520 450 760 Z" fill={`url(#${id}shirt)`} />
        <path d="M70 760 Q80 520 260 500 Q440 520 450 760 Z" fill={`url(#${id}rim)`} />
        {/* collar */}
        <path d="M210 505 L260 575 L310 505 L285 498 L260 540 L235 498 Z" fill={c.shirtShade} />
        {who === 1 ? (
          <>
            {/* towel on the shoulder (kanduva) + gold chain */}
            <path d="M330 520 Q420 530 440 640 L400 660 Q385 575 320 560 Z" fill="#B91C1C" />
            <path d="M335 535 L425 560 M345 555 L418 590 M360 570 L410 620" stroke="#FDE68A" strokeWidth={5} opacity={0.6} />
            <path d="M222 520 Q260 600 298 520" stroke="#E6B422" strokeWidth={7} fill="none" />
          </>
        ) : (
          <path d="M130 600 L390 600 M120 660 L400 660 M110 720 L410 720 M180 520 L180 760 M260 560 L260 760 M340 520 L340 760" stroke={c.shirtShade} strokeWidth={4} opacity={0.45} />
        )}
        {/* neck */}
        <path d="M225 420 L295 420 L300 505 Q260 525 220 505 Z" fill={c.skinShade} />
        {/* head */}
        <g transform={`rotate(${nod} 260 300)`}>
          <ellipse cx={260} cy={290} rx={128} ry={152} fill={`url(#${id}face)`} />
          <ellipse cx={260} cy={290} rx={128} ry={152} fill={`url(#${id}rim)`} />
          <ellipse cx={134} cy={300} rx={18} ry={32} fill={c.skinShade} />
          <ellipse cx={386} cy={300} rx={18} ry={32} fill={c.skinShade} />
          {/* hair */}
          {who === 0 ? (
            <path d="M130 270 Q120 140 260 128 Q400 140 392 270 Q380 200 330 190 Q300 230 250 200 Q200 230 160 200 Q140 220 130 270 Z" fill={c.hair} />
          ) : (
            <path d="M134 250 Q140 130 262 126 Q388 128 388 250 Q370 175 262 170 Q160 172 134 250 Z" fill={c.hair} />
          )}
          {who === 1 ? <path d="M150 330 Q160 430 260 445 Q360 430 372 330 Q360 400 260 410 Q162 400 150 330 Z" fill={c.hair} opacity={0.5} /> : null}
          {/* brows */}
          <path d={who === 0 ? "M180 238 Q205 222 232 236" : "M176 232 Q205 224 234 234"} stroke={c.hair} strokeWidth={11} fill="none" strokeLinecap="round" transform={`translate(0 ${-open * 6})`} />
          <path d={who === 0 ? "M288 236 Q315 222 340 238" : "M286 230 Q315 218 344 226"} stroke={c.hair} strokeWidth={11} fill="none" strokeLinecap="round" transform={`translate(0 ${-open * 6})`} />
          {/* eyes */}
          {[206, 314].map((ex) =>
            blink || laugh > 0.5 ? (
              <path key={ex} d={laugh > 0.5 ? `M${ex - 20} 276 Q${ex} 258 ${ex + 20} 276` : `M${ex - 20} 272 Q${ex} 280 ${ex + 20} 272`} stroke="#120B07" strokeWidth={6} fill="none" strokeLinecap="round" />
            ) : (
              <g key={ex}>
                <ellipse cx={ex} cy={270} rx={20} ry={13} fill="#F5EFE6" />
                <circle cx={ex + (who === 0 ? 5 : -5)} cy={271} r={9} fill="#2A1A10" />
                <circle cx={ex + (who === 0 ? 8 : -2)} cy={267} r={3} fill="#fff" />
              </g>
            ),
          )}
          {/* nose */}
          <path d="M262 285 Q250 335 262 345 Q272 348 280 340" stroke={c.skinShade} strokeWidth={6} fill="none" strokeLinecap="round" />
          {/* mustache */}
          <path d={who === 1 ? "M196 370 Q230 346 262 362 Q294 346 328 370 Q296 382 262 372 Q228 382 196 370 Z" : "M222 366 Q245 356 262 362 Q279 356 302 366 Q280 372 262 368 Q244 372 222 366 Z"} fill={c.hair} />
          {/* mouth: opens with the voice */}
          <path d={`M218 392 Q262 ${396 + m * 46} 306 392 Q262 ${394 + m * 8} 218 392 Z`} fill="#3B0D0D" />
          {m > 0.35 ? <path d={`M236 ${396 + m * 10} Q262 ${400 + m * 20} 288 ${396 + m * 10}`} stroke="#F5EFE6" strokeWidth={6} fill="none" /> : null}
        </g>
      </g>
    </svg>
  );
};

/* ---------- night on the canal bund ---------- */
const World: React.FC<{ blur: number }> = ({ blur }) => {
  const f = useCurrentFrame();
  const flies = new Array(26).fill(0);
  return (
    <AbsoluteFill style={{ filter: blur > 0.3 ? `blur(${blur}px)` : undefined }}>
      <AbsoluteFill style={{ background: "linear-gradient(180deg, #050B1A 0%, #0B1D3A 45%, #1D3557 62%, #0B1426 100%)" }} />
      {/* moon + glow */}
      <div style={{ position: "absolute", left: 760, top: 260, width: 150, height: 150, borderRadius: "50%", background: "#F8F1DC", boxShadow: "0 0 80px 30px #F8F1DC55, 0 0 240px 90px #9CC3FF22" }} />
      {/* stars */}
      {new Array(60).fill(0).map((_, i) => (
        <div key={i} style={{ position: "absolute", left: random(`sx${i}`) * 1080, top: random(`sy${i}`) * 700, width: 3, height: 3, borderRadius: 2, background: "#fff", opacity: 0.25 + 0.5 * Math.abs(Math.sin(f * 0.05 + i)) }} />
      ))}
      {/* far bank: coconut palms */}
      <svg width={1080} height={1920} style={{ position: "absolute", inset: 0 }}>
        <path d="M0 860 Q200 820 420 850 Q700 800 1080 845 L1080 960 L0 960 Z" fill="#06101F" />
        {[90, 260, 930, 1010].map((x, i) => (
          <g key={i} transform={`translate(${x} ${840 - i * 8}) rotate(${Math.sin(f * 0.03 + i) * 2})`}>
            <path d={`M0 0 Q${8 + i * 3} -180 ${-6 + i * 4} -360`} stroke="#040A14" strokeWidth={14} fill="none" />
            {[-70, -30, 10, 50, 90, 140].map((a, j) => (
              <path key={j} d={`M${-6 + i * 4} -360 q${Math.cos(((a - 90) * Math.PI) / 180) * 90} ${Math.sin(((a - 90) * Math.PI) / 180) * 50 + 30} ${Math.cos(((a - 90) * Math.PI) / 180) * 170} ${60}`} stroke="#040A14" strokeWidth={10} fill="none" strokeLinecap="round" />
            ))}
          </g>
        ))}
      </svg>
      {/* canal water with moon path */}
      <div style={{ position: "absolute", left: 0, right: 0, top: 940, height: 330, background: "linear-gradient(180deg, #0E2442, #081428)" }} />
      {new Array(16).fill(0).map((_, i) => (
        <div key={i} style={{ position: "absolute", left: 760 + Math.sin(f * 0.08 + i) * 30 - (40 + i * 4), top: 960 + i * 19, width: 80 + i * 8, height: 4, borderRadius: 4, background: "#F8F1DC", opacity: 0.5 - i * 0.025 }} />
      ))}
      {/* tea-stall glow on the left */}
      <div style={{ position: "absolute", left: -260, top: 820, width: 760, height: 760, borderRadius: "50%", background: "radial-gradient(circle, #FF9A3C55 0%, #FF9A3C18 40%, transparent 70%)" }} />
      {/* the bund they sit on */}
      <div style={{ position: "absolute", left: 0, right: 0, top: 1260, bottom: 0, background: "linear-gradient(180deg, #1A120C, #0A0705)" }} />
      {/* fireflies */}
      {flies.map((_, i) => {
        const x = (random(`fx${i}`) * 1080 + f * (0.4 + random(`fv${i}`))) % 1080;
        const y = 760 + random(`fy${i}`) * 620 + Math.sin(f * 0.05 + i) * 30;
        return <div key={i} style={{ position: "absolute", left: x, top: y, width: 7, height: 7, borderRadius: "50%", background: "#FFE58A", boxShadow: "0 0 14px 6px #FFE58A88", opacity: 0.3 + 0.7 * Math.abs(Math.sin(f * 0.11 + i * 1.7)) }} />;
      })}
    </AbsoluteFill>
  );
};

/* steaming tea glasses on the bund */
const Tea: React.FC<{ x: number }> = ({ x }) => {
  const f = useCurrentFrame();
  return (
    <div style={{ position: "absolute", left: x, top: 1350 }}>
      <svg width={70} height={180} style={{ overflow: "visible" }}>
        {[0, 1, 2].map((i) => (
          <path key={i} d={`M${20 + i * 14} ${60 - ((f * 1.2 + i * 20) % 60)} q10 -15 0 -30 q-10 -15 0 -30`} stroke="#ffffff" strokeOpacity={0.18} strokeWidth={4} fill="none" />
        ))}
        <path d="M10 70 L60 70 L54 150 L16 150 Z" fill="#E7C08A" opacity={0.9} />
        <path d="M10 70 L60 70 L59 90 L11 90 Z" fill="#F3E3C3" opacity={0.7} />
      </svg>
    </div>
  );
};

/* camera: wide two-shot or a close-up on the speaker */
type Shot = { s: number; x: number; y: number };
const shotFor = (l: B2Line | undefined, i: number): Shot => {
  if (!l) return { s: 1, x: 540, y: 980 };
  if (l.punch || i % 4 === 3) return { s: 1.08, x: 540, y: 1000 };
  const h = HEADS[l.who];
  return { s: 1.85, x: h.x + (l.who === 0 ? 60 : -60), y: h.y + 40 };
};

export const Banter2: React.FC<B2Props> = (p) => {
  const f = useCurrentFrame();
  const idx = p.lines.findIndex((l) => f >= l.from && f < l.from + l.dur);
  const lastIdx = (() => {
    let k = -1;
    p.lines.forEach((l, i) => { if (f >= l.from) k = i; });
    return k;
  })();
  const cur = idx >= 0 ? p.lines[idx] : undefined;
  const prevLine = lastIdx > 0 ? p.lines[lastIdx - 1] : undefined;
  const nowLine = lastIdx >= 0 ? p.lines[lastIdx] : undefined;
  const a = shotFor(prevLine, lastIdx - 1);
  const b = shotFor(nowLine, lastIdx);
  const k = nowLine ? interpolate(f - nowLine.from, [0, 9], [0, 1], { ...clamp, easing: Easing.inOut(Easing.cubic) }) : 1;
  const end = p.lines.length ? p.lines[p.lines.length - 1].from + p.lines[p.lines.length - 1].dur : 0;
  const outro = interpolate(f, [end + 10, end + 60], [0, 1], clamp);
  let s = a.s + (b.s - a.s) * k;
  let cx = a.x + (b.x - a.x) * k;
  let cy = a.y + (b.y - a.y) * k;
  s = s + (1 - s) * outro;
  cx = cx + (540 - cx) * outro;
  cy = cy + (980 - cy) * outro;
  const push = nowLine ? interpolate(f - nowLine.from, [0, nowLine.dur], [1, 1.035], clamp) : 1;
  s *= push;
  const hx = Math.sin(f * 0.21) * 3 + Math.sin(f * 0.07) * 4;
  const hy = Math.cos(f * 0.17) * 3;
  const close = Math.max(0, (s - 1.1) / 0.8);
  // listener laughs right after a punchline
  const laughFor = (who: 0 | 1) => {
    const l = [...p.lines].reverse().find((x) => x.punch && x.who !== who && f >= x.from + x.dur - 6 && f < x.from + x.dur + 40);
    return l ? interpolate(f - (l.from + l.dur - 6), [0, 6, 34, 46], [0, 1, 1, 0], clamp) : 0;
  };
  const open0 = cur && cur.who === 0 ? level(cur, f) : 0;
  const open1 = cur && cur.who === 1 ? level(cur, f) : 0;
  const speaker = cur?.who;
  const intro = interpolate(f, [0, 20], [1, 0], clamp);
  return (
    <AbsoluteFill style={{ backgroundColor: "#000", overflow: "hidden" }}>
      <AbsoluteFill style={{ transformOrigin: "0 0", transform: `translate(${540 - cx * s + hx}px, ${960 - cy * s + hy}px) scale(${s})` }}>
        <World blur={close * 7} />
        <div style={{ position: "absolute", left: HEADS[0].x - 260, top: 720, filter: speaker === 1 && close > 0.3 ? `blur(${close * 8}px) brightness(0.8)` : undefined }}>
          <Person who={0} open={open0} laugh={laughFor(0)} listen={speaker !== 0} />
        </div>
        <div style={{ position: "absolute", left: HEADS[1].x - 260, top: 700, filter: speaker === 0 && close > 0.3 ? `blur(${close * 8}px) brightness(0.8)` : undefined }}>
          <Person who={1} open={open1} laugh={laughFor(1)} listen={speaker !== 1} />
        </div>
        <Tea x={460} />
        <Tea x={540} />
      </AbsoluteFill>
      {/* grade: teal shadows, warm highlights, vignette, letterbox */}
      <AbsoluteFill style={{ background: "linear-gradient(180deg, #0E7490 0%, transparent 40%, transparent 60%, #F97316 100%)", mixBlendMode: "soft-light", opacity: 0.35 }} />
      <AbsoluteFill style={{ background: "radial-gradient(ellipse at 50% 50%, transparent 45%, rgba(0,0,0,0.8) 100%)" }} />
      <div style={{ position: "absolute", left: 0, right: 0, top: 0, height: 150, background: "#000" }} />
      <div style={{ position: "absolute", left: 0, right: 0, bottom: 0, height: 150, background: "#000" }} />
      <AbsoluteFill style={{ backgroundImage: `url(${staticFile("grain.png")})`, backgroundSize: "256px 256px", backgroundPosition: `${Math.floor(random(`g${f}`) * 256)}px ${Math.floor(random(`h${f}`) * 256)}px`, opacity: 0.09, mixBlendMode: "overlay" }} />
      <AbsoluteFill style={{ background: "#000", opacity: Math.max(intro, interpolate(f, [p.total - 20, p.total], [0, 1], clamp)) }} />
      {p.lines.map((l, i) => (
        <Sequence key={i} from={l.from}>
          <Audio src={staticFile(l.audio)} volume={1} />
        </Sequence>
      ))}
      {p.ambience ? <Audio src={staticFile(p.ambience)} volume={0.35} /> : null}
    </AbsoluteFill>
  );
};
