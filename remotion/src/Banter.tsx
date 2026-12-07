import React from "react";
import { AbsoluteFill, Sequence, interpolate, random, spring, staticFile, useCurrentFrame, useVideoConfig } from "remotion";
import { Audio } from "@remotion/media";
import { loadFont } from "@remotion/google-fonts/NotoSansTelugu";
import { HEAVY, clamp } from "./theme";

const { fontFamily: TELUGU } = loadFont("normal", { weights: ["700", "900"], subsets: ["telugu", "latin"] });

export type BanterLine = { who: 0 | 1; text: string; audio: string; from: number; dur: number; punch?: boolean };
export type BanterProps = {
  total: number;
  title: string;
  names: [string, string];
  lines: BanterLine[];
  music: string | null;
  outro: string;
};

const PANDU = { shirt: "#F97316", shirt2: "#C2410C", skin: "#C68642", skinDark: "#8D5524", hair: "#1F1308" };
const BUJJI = { shirt: "#38BDF8", shirt2: "#0369A1", skin: "#E0AC69", skinDark: "#A86F3A", hair: "#2B1B0E" };

/* A cartoon friend: blinks, bobs, and talks only when it's their line. */
const Friend: React.FC<{ kind: 0 | 1; talking: boolean; active: boolean; laugh: boolean; x: number }> = ({ kind, talking, active, laugh, x }) => {
  const f = useCurrentFrame();
  const c = kind === 0 ? BUJJI : PANDU;
  const blink = (f + kind * 37) % 96 < 4;
  const mouth = talking ? 6 + Math.abs(Math.sin(f * 0.9 + kind)) * 30 * (0.6 + 0.4 * random(`m${Math.floor(f / 3)}${kind}`)) : laugh ? 26 : 5;
  const bob = Math.sin(f * 0.12 + kind * 2) * 6 + (talking ? Math.sin(f * 0.5) * 5 : 0) + (laugh ? Math.abs(Math.sin(f * 0.8)) * -14 : 0);
  const tilt = talking ? Math.sin(f * 0.18 + kind) * 4 : laugh ? Math.sin(f * 0.6) * 6 : 0;
  const sweat = kind === 0 && !talking;
  return (
    <div
      style={{
        position: "absolute", left: x - 230, top: 830, width: 460, height: 640,
        translate: `0px ${bob}px`, rotate: `${tilt}deg`, transformOrigin: "50% 100%",
        scale: active ? "1.06" : "0.94", filter: active ? "none" : "brightness(0.72) saturate(0.85)",
      }}
    >
      <svg viewBox="0 0 460 640" width={460} height={640}>
        {/* body */}
        <path d="M60 640 Q70 450 230 430 Q390 450 400 640 Z" fill={c.shirt} />
        <path d="M200 432 L230 500 L260 432 Z" fill={c.shirt2} />
        {kind === 1 ? <path d="M150 470 L150 640 M310 470 L310 640" stroke={c.shirt2} strokeWidth={10} opacity={0.5} /> : null}
        {/* neck + head */}
        <rect x={200} y={360} width={60} height={90} rx={20} fill={c.skinDark} />
        <ellipse cx={230} cy={260} rx={kind === 0 ? 150 : 138} ry={kind === 0 ? 160 : 170} fill={c.skin} />
        <ellipse cx={84} cy={270} rx={22} ry={36} fill={c.skin} />
        <ellipse cx={376} cy={270} rx={22} ry={36} fill={c.skin} />
        {/* hair */}
        {kind === 0 ? (
          <path d="M84 220 Q90 90 230 92 Q370 90 378 220 Q340 150 230 160 Q130 150 84 220 Z" fill={c.hair} />
        ) : (
          <path d="M96 210 L110 100 L150 150 L180 70 L215 140 L250 60 L280 140 L320 80 L335 150 L370 110 L366 210 Q300 140 230 150 Q160 140 96 210 Z" fill={c.hair} />
        )}
        {/* eyes */}
        {[175, 285].map((ex, i) => (
          <g key={i}>
            {blink ? (
              <path d={`M${ex - 24} 250 Q${ex} 262 ${ex + 24} 250`} stroke="#1a1a1a" strokeWidth={7} fill="none" strokeLinecap="round" />
            ) : laugh ? (
              <path d={`M${ex - 24} 256 Q${ex} 232 ${ex + 24} 256`} stroke="#1a1a1a" strokeWidth={8} fill="none" strokeLinecap="round" />
            ) : (
              <>
                <ellipse cx={ex} cy={250} rx={kind === 0 ? 26 : 22} ry={kind === 0 ? 30 : 20} fill="#fff" />
                <circle cx={ex + (talking ? 4 : 0)} cy={kind === 0 ? 256 : 252} r={13} fill="#1a1a1a" />
                <circle cx={ex + 5} cy={246} r={4} fill="#fff" />
              </>
            )}
            {/* brows: Bujji worried, Pandu cocky */}
            <path
              d={kind === 0 ? `M${ex - 30} ${i === 0 ? 206 : 214} L${ex + 28} ${i === 0 ? 214 : 206}` : `M${ex - 30} ${i === 0 ? 214 : 200} L${ex + 28} ${i === 0 ? 206 : 214}`}
              stroke={c.hair} strokeWidth={12} strokeLinecap="round"
            />
          </g>
        ))}
        {/* Bujji's specs */}
        {kind === 0 ? (
          <g stroke="#111" strokeWidth={7} fill="none">
            <circle cx={175} cy={252} r={42} />
            <circle cx={285} cy={252} r={42} />
            <path d="M217 250 L243 250" />
          </g>
        ) : null}
        {/* Pandu's mustache */}
        {kind === 1 ? <path d="M168 318 Q200 296 230 312 Q260 296 292 318 Q262 330 230 322 Q198 330 168 318 Z" fill={c.hair} /> : null}
        {/* mouth */}
        <ellipse cx={230} cy={kind === 1 ? 350 : 340} rx={laugh ? 46 : 34} ry={mouth / 2 + 3} fill="#5B1A1A" />
        {mouth > 16 ? <ellipse cx={230} cy={(kind === 1 ? 350 : 340) + mouth / 4} rx={18} ry={Math.min(10, mouth / 4)} fill="#E57373" /> : null}
        {/* nervous sweat drop */}
        {sweat ? <path d={`M360 ${170 + ((f * 1.2) % 60)} q12 20 0 30 q-12 -10 0 -30 Z`} fill="#7DD3FC" opacity={0.85} /> : null}
      </svg>
    </div>
  );
};

/* The speech bubble: Telugu line, pops from the speaker's side. */
const Bubble: React.FC<{ line: BanterLine; names: [string, string] }> = ({ line, names }) => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  const p = spring({ frame: f, fps, config: { damping: 13, stiffness: 190 } });
  const out = interpolate(f, [line.dur - 5, line.dur], [1, 0], clamp);
  const left = line.who === 0;
  const color = left ? BUJJI.shirt : PANDU.shirt;
  const size = line.text.length > 60 ? 50 : line.text.length > 36 ? 58 : 66;
  return (
    <div
      style={{
        position: "absolute", top: 300, left: 60, right: 60, height: 500, display: "flex", alignItems: "flex-end",
        justifyContent: left ? "flex-start" : "flex-end", opacity: Math.min(p * 1.4, 1) * out,
      }}
    >
      <div
        style={{
          position: "relative", maxWidth: 860, padding: "28px 38px 34px", borderRadius: 44, background: "#FFFBF2",
          border: `8px solid ${color}`, boxShadow: `0 16px 0 #0004`, scale: String(interpolate(p, [0, 1], [0.5, 1])),
          transformOrigin: left ? "15% 100%" : "85% 100%", rotate: `${left ? -1.5 : 1.5}deg`,
        }}
      >
        <div style={{ fontFamily: HEAVY, fontWeight: 900, fontSize: 30, letterSpacing: 4, color, marginBottom: 6 }}>{names[line.who].toUpperCase()}</div>
        <div style={{ fontFamily: TELUGU, fontWeight: 900, fontSize: size, lineHeight: 1.35, color: "#1B1206" }}>{line.text}</div>
        <div
          style={{
            position: "absolute", bottom: -44, [left ? "left" : "right"]: 120, width: 0, height: 0,
            borderLeft: "28px solid transparent", borderRight: "28px solid transparent", borderTop: `46px solid ${color}`,
          }}
        />
      </div>
    </div>
  );
};

const HahaBurst: React.FC = () => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  const p = spring({ frame: f, fps, config: { damping: 8, stiffness: 200 } });
  return (
    <div style={{ position: "absolute", top: 760, left: 0, right: 0, textAlign: "center", fontFamily: HEAVY, fontWeight: 900, fontSize: 120, color: "#FDE047", WebkitTextStroke: "6px #7C2D12", paintOrder: "stroke fill", rotate: "-8deg", scale: String(interpolate(p, [0, 1], [0.3, 1])), opacity: interpolate(f, [24, 34], [1, 0], clamp) }}>
      HAHAHA
    </div>
  );
};

export const Banter: React.FC<BanterProps> = (p) => {
  const f = useCurrentFrame();
  const cur = p.lines.find((l) => f >= l.from && f < l.from + l.dur);
  const lastPunch = [...p.lines].reverse().find((l) => l.punch && f >= l.from + l.dur && f < l.from + l.dur + 40);
  const endAt = p.lines.length ? p.lines[p.lines.length - 1].from + p.lines[p.lines.length - 1].dur : 0;
  const sun = interpolate(f, [0, p.total], [0, 1]);
  return (
    <AbsoluteFill style={{ background: `linear-gradient(180deg, #2E1065 0%, #9D174D ${40 + sun * 10}%, #F59E0B 100%)`, overflow: "hidden" }}>
      {/* street + tea stall */}
      <div style={{ position: "absolute", left: 640, top: 520, width: 380, height: 420, background: "#3F2A1D", borderRadius: 12, opacity: 0.55 }} />
      <div style={{ position: "absolute", left: 610, top: 490, width: 440, height: 70, background: "repeating-linear-gradient(90deg, #DC2626 0 55px, #FDE68A 55px 110px)", borderRadius: 10, opacity: 0.75 }} />
      <div style={{ position: "absolute", left: 650, top: 600, fontFamily: TELUGU, fontWeight: 900, fontSize: 44, color: "#FDE68A", opacity: 0.6 }}>రాజు టీ స్టాల్</div>
      <div style={{ position: "absolute", left: 0, right: 0, top: 1380, bottom: 0, background: "#1C1917" }} />
      <div style={{ position: "absolute", left: 80, right: 80, top: 1300, height: 50, background: "#78350F", borderRadius: 14 }} />
      {/* title */}
      <div style={{ position: "absolute", top: 210, left: 0, right: 0, textAlign: "center", fontFamily: TELUGU, fontWeight: 900, fontSize: 62, color: "#fff", textShadow: "0 6px 0 #0006" }}>{p.title}</div>
      {/* friends */}
      <Friend kind={0} x={290} talking={cur?.who === 0} active={!cur || cur.who === 0} laugh={!!lastPunch && lastPunch.who === 1} />
      <Friend kind={1} x={790} talking={cur?.who === 1} active={!cur || cur.who === 1} laugh={!!lastPunch && lastPunch.who === 0} />
      {p.lines.map((l, i) => (
        <Sequence key={`b${i}`} from={l.from} durationInFrames={l.dur}>
          <Bubble line={l} names={p.names} />
        </Sequence>
      ))}
      {p.lines.filter((l) => l.punch).map((l, i) => (
        <Sequence key={`h${i}`} from={l.from + l.dur - 4} durationInFrames={36}>
          <HahaBurst />
          <Audio src={staticFile("sfx/pop.wav")} volume={0.6} />
        </Sequence>
      ))}
      {f >= endAt ? (
        <div style={{ position: "absolute", top: 420, left: 0, right: 0, textAlign: "center", fontFamily: TELUGU, fontWeight: 900, fontSize: 76, color: "#fff", textShadow: "0 8px 0 #0007", opacity: interpolate(f, [endAt, endAt + 12], [0, 1], clamp) }}>{p.outro}</div>
      ) : null}
      {p.lines.map((l, i) => (
        <Sequence key={`a${i}`} from={l.from}>
          <Audio src={staticFile(l.audio)} volume={1} />
        </Sequence>
      ))}
      {p.music ? <Audio src={staticFile(p.music)} volume={0.07} /> : null}
    </AbsoluteFill>
  );
};
