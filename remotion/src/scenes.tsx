import React, { createContext, useContext } from "react";
import { TEAMS, inkOn } from "./teams";
import { AbsoluteFill, Easing, Img, OffthreadVideo, interpolate, random, spring, staticFile, useCurrentFrame, useVideoConfig } from "remotion";
import { AICore, Chip, ConfettiBurst, Flash, Gavel, KineticText, Mango, Particles, Phone, useShake } from "./fx";
import { ACCENTS, C, HEAVY, Look, clamp, glow } from "./theme";
import { SceneData } from "./types";

type P = { s: SceneData };

export const ReelCtx = createContext<{ look: Look; source?: string; strap?: string; ipl?: boolean; auction?: boolean }>({ look: "class" });
const useLook = () => useContext(ReelCtx);

const isMango = (l: string) => /mango/i.test(l);

/* ---------- HOOK: words slam in; news reels get a BREAKING strap and the source ---------- */
export const Hook: React.FC<P> = ({ s }) => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  const { look, source, strap: strapWord } = useLook();
  const news = look === "news";
  const shake = useShake([0, 2], 20);
  const reveal = s.cues.reveal ?? Math.round(s.dur * 0.45);
  const p = s.params;
  const strap = spring({ frame: f - 14, fps, config: { damping: 16, stiffness: 150 } });
  return (
    <AbsoluteFill style={{ translate: shake }}>
      <KineticText text={p.headline} top={340} size={p.phone ? 92 : String(p.headline || "").split(/\s+/).length > 4 ? 100 : 118} accent={p.accent || []} accentColor={news ? C.news : C.amber} stagger={5} delay={2} mode="slam" />
      {p.phone ? (
        <div style={{ position: "absolute", top: 640, left: 305, scale: "0.6", transformOrigin: "50% 0%" }}>
          <Phone typed={p.phone.typed} suggestion={p.phone.suggestion} revealAt={reveal} />
        </div>
      ) : null}
      {p.sub ? <SubChip text={p.sub} at={s.cues.sub ?? Math.round(s.dur * 0.6)} top={p.phone ? 1100 : 840} color={news ? C.news : C.amber} /> : null}
      {news && !p.phone ? (
        <div style={{ position: "absolute", top: 990, left: 60, right: 230, opacity: strap, translate: `${interpolate(strap, [0, 1], [-900, 0])}px 0px` }}>
          <div style={{ display: "flex", alignItems: "stretch", borderRadius: 14, overflow: "hidden", boxShadow: "0 20px 60px #000a" }}>
            <div style={{ background: C.news, color: "#fff", fontFamily: HEAVY, fontWeight: 900, fontSize: 34, letterSpacing: 4, padding: "18px 22px", display: "flex", alignItems: "center" }}>{strapWord || "BREAKING"}</div>
            <div style={{ flex: 1, background: "#F8FAFC", color: "#0B0B12", fontFamily: HEAVY, fontWeight: 800, fontSize: 30, padding: "18px 22px", display: "flex", alignItems: "center", lineHeight: 1.15 }}>
              {source ? `Source: ${source}` : "AI news, explained"}
            </div>
          </div>
        </div>
      ) : null}
      <Flash at={[0]} strength={0.6} />
    </AbsoluteFill>
  );
};

const SubChip: React.FC<{ text: string; at: number; top: number; color?: string }> = ({ text, at, top, color = C.amber }) => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  const sp = spring({ frame: f - at, fps, config: { damping: 12, stiffness: 180 } });
  return (
    <div style={{ position: "absolute", top, left: 0, right: 0, display: "flex", justifyContent: "center", opacity: sp, scale: String(interpolate(sp, [0, 1], [0.5, 1])) }}>
      <Chip label={text} color={color} size={46} />
    </div>
  );
};

/* ---------- STATEMENT ---------- */
export const Statement: React.FC<P> = ({ s }) => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  const lines: string[] = s.params.lines || [];
  const { ipl } = useLook();
  const color = ipl ? C.news : ACCENTS[s.params.accent || "amber"] || C.amber;
  const slot = (s.dur - 30) / Math.max(1, lines.length);
  return (
    <AbsoluteFill>
      <KineticText text={s.params.headline} top={340} size={92} accent={s.params.accentWords || []} accentColor={color} />
      <div style={{ position: "absolute", top: 640, left: 0, right: 0, display: "flex", flexDirection: "column", alignItems: "center", gap: 28 }}>
        {lines.map((l, i) => {
          const sp = spring({ frame: f - 24 - i * slot, fps, config: { damping: 14, stiffness: 150 } });
          return (
            <div key={i} style={{ opacity: sp, translate: `${interpolate(sp, [0, 1], [260, 0])}px 0px` }}>
              <Chip label={l} color={color} size={56} />
            </div>
          );
        })}
      </div>
    </AbsoluteFill>
  );
};

/* ---------- FLOW: inputs fly into the AI core, an answer bursts out ---------- */
export const Flow: React.FC<P> = ({ s }) => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  const inputs: string[] = (s.params.inputs || []).slice(0, 8);
  const absorb = s.cues.absorb ?? Math.round(s.dur * 0.3);
  const out = s.cues.out ?? Math.round(s.dur * 0.62);
  const core = { x: 540, y: 730 };
  const absorbTimes = inputs.map((_, i) => absorb + i * 5 + 16);
  const pulse = absorbTimes.reduce((acc, t) => acc + (f >= t ? Math.exp(-(f - t) / 5) : 0), 0);
  const outSp = spring({ frame: f - out, fps, config: { damping: 10, stiffness: 160 } });
  const beam = interpolate(f, [out - 8, out], [0, 1], clamp);
  const shake = useShake([out], 16);
  return (
    <AbsoluteFill style={{ translate: shake }}>
      {s.params.title ? <KineticText text={s.params.title} top={340} size={74} accent={s.params.accent || []} /> : null}
      {/* beam from core to answer */}
      <div
        style={{
          position: "absolute", left: core.x - 5, top: core.y + 140, width: 10, height: 90 * beam, borderRadius: 10,
          background: `linear-gradient(180deg, ${C.purple}, ${C.amber})`, boxShadow: glow(C.amber, 0.7),
        }}
      />
      <div style={{ position: "absolute", left: core.x - 170, top: core.y - 170 }}>
        <AICore label={s.params.box || "AI"} pulse={Math.min(1.2, pulse)} size={340} />
      </div>
      {inputs.map((label, i) => {
        const n = inputs.length;
        const side = i % 2 === 0 ? -1 : 1;
        const row = Math.floor(i / 2);
        const rows = Math.ceil(n / 2);
        const sx = core.x + side * 330;
        const sy = core.y - 150 + (rows > 1 ? (row * 300) / (rows - 1) : 120);
        const appear = spring({ frame: f - 3 - i * 4, fps, config: { damping: 12, stiffness: 150 } });
        const t0 = absorb + i * 5;
        const k = interpolate(f, [t0, t0 + 16], [0, 1], { ...clamp, easing: Easing.in(Easing.cubic) });
        const x = interpolate(k, [0, 1], [sx, core.x]);
        const y = interpolate(k, [0, 1], [sy, core.y]) - Math.sin(k * Math.PI) * 120;
        const bob = Math.sin(f * 0.12 + i) * 8 * (1 - k);
        if (k >= 1) return null;
        return (
          <div
            key={i}
            style={{
              position: "absolute", left: x, top: y + bob, translate: "-50% -50%", opacity: appear,
              scale: String(interpolate(appear, [0, 1], [0.3, 1]) * interpolate(k, [0, 1], [1, 0.15])),
              rotate: `${(k * 200 + (random(`r${i}`) - 0.5) * 20).toFixed(1)}deg`,
            }}
          >
            {isMango(label) ? <Mango size={150} /> : <Chip label={label} color={C.blue} size={42} />}
          </div>
        );
      })}
      <div
        style={{
          position: "absolute", top: core.y + 235, left: 0, right: 0, display: "flex", justifyContent: "center",
          opacity: outSp, scale: String(interpolate(outSp, [0, 1], [0.2, 1])),
        }}
      >
        <div
          style={{
            padding: "24px 42px", borderRadius: 30, background: `linear-gradient(135deg, ${C.amber}, ${C.orange})`,
            color: "#1a1204", fontFamily: HEAVY, fontWeight: 900, fontSize: 52, textTransform: "uppercase",
            boxShadow: glow(C.amber, 1), maxWidth: 900, textAlign: "center",
          }}
        >
          {s.params.output}
        </div>
      </div>
      <Particles at={out} x={540} y={core.y + 290} seed={`f${s.from}`} />
      <Flash at={[out]} strength={0.35} color={C.amber} />
    </AbsoluteFill>
  );
};

/* ---------- STEPS: numbered cards land on the spoken cue ---------- */
export const Steps: React.FC<P> = ({ s }) => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  const steps: string[] = (s.params.steps || []).slice(0, 4);
  const cues: number[] = s.cues.steps || steps.map((_, i) => Math.round(6 + (i * (s.dur - 20)) / steps.length));
  const active = cues.reduce((a, t, i) => (f >= t ? i : a), -1);
  const top0 = s.params.title ? 540 : 380;
  const GAP = 158;
  return (
    <AbsoluteFill>
      {s.params.title ? <KineticText text={s.params.title} top={340} size={80} accent={s.params.accent || []} /> : null}
      {/* spine */}
      <div
        style={{
          position: "absolute", left: 131, top: top0 + 65, width: 8, borderRadius: 8,
          height: interpolate(f, [cues[0] ?? 0, cues[cues.length - 1] ?? 1], [0, (steps.length - 1) * GAP], clamp),
          background: `linear-gradient(180deg, ${C.purple}, ${C.amber})`, boxShadow: glow(C.purple, 0.5),
        }}
      />
      {steps.map((label, i) => {
        const sp = spring({ frame: f - cues[i], fps, config: { damping: 13, stiffness: 160 } });
        const isAct = i === active;
        const done = i < active;
        return (
          <div
            key={i}
            style={{
              position: "absolute", left: 70, top: top0 + i * GAP, width: 900, height: 136, display: "flex", alignItems: "center", gap: 32,
              opacity: interpolate(sp, [0, 0.4], [0, done ? 0.5 : 1], clamp),
              translate: `${interpolate(sp, [0, 1], [500, 0])}px 0px`,
              scale: String(isAct ? 1.03 : done ? 0.95 : 1),
            }}
          >
            <div
              style={{
                width: 130, height: 130, borderRadius: 32, display: "flex", alignItems: "center", justifyContent: "center",
                background: isAct ? `linear-gradient(135deg, ${C.amber}, ${C.orange})` : `linear-gradient(135deg, ${C.violet}, ${C.purple})`,
                boxShadow: glow(isAct ? C.amber : C.violet, 0.8), fontFamily: HEAVY, fontWeight: 900, fontSize: 74,
                color: isAct ? "#1a1204" : "#fff",
              }}
            >
              {i + 1}
            </div>
            <div
              style={{
                flex: 1, padding: "26px 32px", borderRadius: 28, background: "#0E1428cc",
                border: `3px solid ${isAct ? C.amber : C.line}`, boxShadow: isAct ? glow(C.amber, 0.4) : "none",
                fontFamily: HEAVY, fontWeight: 800, fontSize: 48, color: C.text, lineHeight: 1.1,
              }}
            >
              {label}
            </div>
          </div>
        );
      })}
    </AbsoluteFill>
  );
};

/* ---------- GRID: a photo gets scanned and dissolves into numbers ---------- */
export const Grid: React.FC<P> = ({ s }) => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  const scan = s.cues.scan ?? Math.round(s.dur * 0.18);
  const nums = s.cues.numbers ?? Math.round(s.dur * 0.45);
  const N = 8;
  const cell = 76;
  const box = { x: 540 - (N * cell) / 2, y: 530 };
  const scanY = interpolate(f, [scan, scan + 28], [box.y - 20, box.y + N * cell + 20], clamp);
  const scanOn = f >= scan && f <= scan + 32;
  const mangoOut = interpolate(f, [nums, nums + 14], [1, 0], clamp);
  return (
    <AbsoluteFill>
      <KineticText text={s.params.label || "Everything becomes numbers"} top={340} size={76} accent={s.params.accent || ["numbers"]} accentColor={C.blue} />
      <div style={{ position: "absolute", left: 540 - 280, top: box.y + (N * cell) / 2 - 280, opacity: mangoOut, scale: String(1 + (1 - mangoOut) * 0.3) }}>
        <Mango size={560} />
      </div>
      {scanOn ? (
        <div
          style={{
            position: "absolute", left: box.x - 40, width: N * cell + 80, top: scanY, height: 8, borderRadius: 8,
            background: C.blue, boxShadow: glow(C.blue, 1.2),
          }}
        />
      ) : null}
      {new Array(N * N).fill(0).map((_, i) => {
        const r = Math.floor(i / N);
        const c = i % N;
        const dx = c - (N - 1) / 2;
        const dy = r - (N - 1) / 2;
        const dist = Math.sqrt(dx * dx + dy * dy);
        const inside = (dx * dx) / 16 + (dy * dy) / 13 < 1.05;
        const sp = spring({ frame: f - nums - dist * 2.5, fps, config: { damping: 12, stiffness: 170 } });
        const val = Math.floor(random(`g${i}-${Math.floor(f / 3)}`) * 256);
        const col = inside ? (dist < 1.6 ? C.amber : dist < 2.8 ? C.orange : "#84CC16") : C.blue;
        return (
          <div
            key={i}
            style={{
              position: "absolute", left: box.x + c * cell, top: box.y + r * cell, width: cell - 8, height: cell - 8, borderRadius: 14,
              display: "flex", alignItems: "center", justifyContent: "center", fontFamily: HEAVY, fontWeight: 800, fontSize: 26,
              color: inside ? "#fff" : C.blue, background: `${col}${inside ? "55" : "18"}`, border: `2px solid ${col}${inside ? "cc" : "40"}`,
              opacity: sp, scale: String(interpolate(sp, [0, 1], [0.2, 1])), boxShadow: inside ? `0 0 18px ${col}66` : "none",
            }}
          >
            {val}
          </div>
        );
      })}
    </AbsoluteFill>
  );
};

/* ---------- NETWORK: signals race through the layers ---------- */
export const Network: React.FC<P> = ({ s }) => {
  const f = useCurrentFrame();
  const sizes: number[] = (s.params.layers || [4, 6, 6, 2]).map((n: number) => Math.max(1, Math.min(7, n))).slice(0, 6);
  const outs: string[] = s.params.outputs || [];
  const start = s.cues.start ?? 18;
  const gap = Math.max(10, Math.round((s.dur - start - 30) / sizes.length));
  const xs = sizes.map((_, i) => 130 + (i * 590) / Math.max(1, sizes.length - 1));
  const nodes = sizes.map((n, li) => new Array(n).fill(0).map((_, j) => ({ x: xs[li], y: 800 + (j - (n - 1) / 2) * 92 })));
  const lit = (li: number) => interpolate(f, [start + li * gap, start + li * gap + 8], [0, 1], clamp);
  return (
    <AbsoluteFill>
      <KineticText text={s.params.label || "Finding the pattern"} top={340} size={76} accent={s.params.accent || ["pattern"]} accentColor={C.purple} />
      <svg width={1080} height={1920} style={{ position: "absolute", left: 0, top: 0 }}>
        {nodes.slice(0, -1).map((layer, li) =>
          layer.map((a, ai) =>
            nodes[li + 1].map((b, bi) => {
              const t0 = start + li * gap + random(`e${li}${ai}${bi}`) * 6;
              const k = interpolate(f, [t0, t0 + gap], [0, 1], clamp);
              const on = lit(li + 1);
              return (
                <g key={`${li}-${ai}-${bi}`}>
                  <line x1={a.x} y1={a.y} x2={b.x} y2={b.y} stroke={on > 0.5 ? C.purple : "#334155"} strokeWidth={on > 0.5 ? 3 : 2} opacity={on > 0.5 ? 0.7 : 0.45} />
                  {k > 0 && k < 1 ? (
                    <circle cx={a.x + (b.x - a.x) * k} cy={a.y + (b.y - a.y) * k} r={7} fill={C.amber} style={{ filter: `drop-shadow(0 0 10px ${C.amber})` }} />
                  ) : null}
                </g>
              );
            })
          )
        )}
        {nodes.map((layer, li) =>
          layer.map((n, j) => {
            const on = lit(li);
            const last = li === nodes.length - 1;
            const winner = last && j === 0;
            const col = last ? (winner ? C.amber : C.muted) : li === 0 ? C.blue : C.purple;
            return (
              <circle
                key={`n${li}-${j}`} cx={n.x} cy={n.y} r={last ? 36 : 26}
                fill={on > 0.5 ? col : C.bg} stroke={col} strokeWidth={5}
                style={{ filter: on > 0.5 ? `drop-shadow(0 0 ${winner ? 30 : 14}px ${col})` : "none" }}
              />
            );
          })
        )}
      </svg>
      {outs.map((o, j) => {
        const n = nodes[nodes.length - 1][j];
        if (!n) return null;
        const on = lit(nodes.length - 1);
        return (
          <div
            key={o}
            style={{
              position: "absolute", left: n.x + 62, top: n.y - 28, opacity: on, fontFamily: HEAVY, fontWeight: 900, fontSize: 40, whiteSpace: "nowrap",
              color: j === 0 ? C.amber : C.muted, textTransform: "uppercase", textShadow: j === 0 ? glow(C.amber, 0.6) : "none",
            }}
          >
            {o}
          </div>
        );
      })}
    </AbsoluteFill>
  );
};

/* ---------- DIAL: suspense, then the confidence slams in ---------- */
export const Dial: React.FC<P> = ({ s }) => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  const value = Math.max(0, Math.min(100, Number(s.params.value ?? 90)));
  const reveal = s.cues.reveal ?? Math.round(s.dur * 0.5);
  const hit = s.cues.hit ?? reveal + 22;
  const v = interpolate(f, [reveal, hit], [0, value], { ...clamp, easing: Easing.out(Easing.cubic) });
  const R = 200;
  const circ = 2 * Math.PI * R;
  const beat = f < reveal ? 1 + 0.04 * Math.max(0, Math.sin(f * 0.5)) : 1;
  const stamp = spring({ frame: f - hit, fps, config: { damping: 9, stiffness: 140 } });
  const shake = useShake([hit], 24);
  const cardIn = spring({ frame: f - 4, fps, config: { damping: 14 } });
  return (
    <AbsoluteFill style={{ translate: shake }}>
      <KineticText text={s.params.label || "How sure is it?"} top={340} size={74} accent={s.params.accent || []} />
      {s.params.subject ? (
        <div style={{ position: "absolute", top: 510, left: 0, right: 0, display: "flex", justifyContent: "center", opacity: cardIn, translate: `0px ${interpolate(cardIn, [0, 1], [60, 0])}px` }}>
          <div style={{ display: "flex", alignItems: "center", gap: 22, padding: "16px 30px", borderRadius: 26, background: "#0E1428dd", border: `3px dashed ${C.blue}` }}>
            {isMango(s.params.subject) ? <Mango size={90} /> : null}
            <span style={{ fontFamily: HEAVY, fontWeight: 800, fontSize: 38, color: C.blue }}>{s.params.tag || "NEW PHOTO"}</span>
          </div>
        </div>
      ) : null}
      <div style={{ position: "absolute", left: 540 - R - 40, top: 800 - R - 40, width: 2 * R + 80, height: 2 * R + 80, scale: String(beat) }}>
        <svg width={2 * R + 80} height={2 * R + 80} style={{ overflow: "visible" }}>
          <defs>
            <linearGradient id="dg" x1="0" y1="0" x2="1" y2="1">
              <stop offset="0%" stopColor={C.amber} />
              <stop offset="100%" stopColor={C.orange} />
            </linearGradient>
          </defs>
          <circle cx={R + 40} cy={R + 40} r={R} fill="#0E1428aa" stroke={C.line} strokeWidth={34} />
          <circle
            cx={R + 40} cy={R + 40} r={R} fill="none" stroke="url(#dg)" strokeWidth={34} strokeLinecap="round"
            strokeDasharray={`${(circ * v) / 100} ${circ}`} transform={`rotate(-90 ${R + 40} ${R + 40})`}
            style={{ filter: `drop-shadow(0 0 ${12 + v * 0.3}px ${C.amber})` }}
          />
        </svg>
        <div
          style={{
            position: "absolute", inset: 0, display: "flex", alignItems: "center", justifyContent: "center",
            fontFamily: HEAVY, fontWeight: 900, fontSize: f < reveal ? 120 : 140, color: f < reveal ? C.muted : C.amber,
            textShadow: f < reveal ? "none" : glow(C.amber, 1),
          }}
        >
          {f < reveal ? "??" : `${Math.round(v)}%`}
        </div>
      </div>
      {s.params.verdict ? (
        <div
          style={{
            position: "absolute", top: 1030, left: 0, right: 0, display: "flex", justifyContent: "center",
            opacity: interpolate(stamp, [0, 0.2], [0, 1], clamp), scale: String(interpolate(stamp, [0, 1], [3, 1])), rotate: "-6deg",
          }}
        >
          <div style={{ padding: "10px 40px", border: `8px solid ${C.green}`, borderRadius: 24, color: C.green, fontFamily: HEAVY, fontWeight: 900, fontSize: 66, letterSpacing: 6, textShadow: glow(C.green, 0.6), background: "#06231a99" }}>
            {String(s.params.verdict).toUpperCase()}
          </div>
        </div>
      ) : null}
      <Particles at={hit} x={540} y={800} n={50} spread={560} seed={`d${s.from}`} />
      <Flash at={[hit]} strength={0.55} />
    </AbsoluteFill>
  );
};

/* ---------- COMPARE ---------- */
export const Compare: React.FC<P> = ({ s }) => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  const L = s.params.left || { title: "", points: [] };
  const R = s.params.right || { title: "", points: [] };
  const rows = Math.max(L.points?.length || 0, R.points?.length || 0, 1);
  const slot = (s.dur - 30) / rows;
  const vs = spring({ frame: f - 8, fps, config: { damping: 8, stiffness: 150 } });
  const col = (side: any, color: string, x: number, dir: number) => (
    <div style={{ position: "absolute", left: x, top: 380, width: 440, display: "flex", flexDirection: "column", gap: 24 }}>
      <div style={{ fontFamily: HEAVY, fontWeight: 900, fontSize: 64, color, textAlign: "center", textTransform: "uppercase", textShadow: glow(color, 0.6) }}>{side.title}</div>
      {(side.points || []).map((pt: string, i: number) => {
        const sp = spring({ frame: f - 20 - i * slot, fps, config: { damping: 14 } });
        return (
          <div key={i} style={{ opacity: sp, translate: `${interpolate(sp, [0, 1], [dir * 200, 0])}px 0px`, padding: "24px 26px", borderRadius: 26, background: `${color}1f`, border: `3px solid ${color}88`, fontFamily: HEAVY, fontWeight: 700, fontSize: 40, color: C.text, textAlign: "center" }}>
            {pt}
          </div>
        );
      })}
    </div>
  );
  return (
    <AbsoluteFill>
      {col(L, s.params.leftColor ? ACCENTS[s.params.leftColor] || TEAMS[s.params.leftColor]?.primary || s.params.leftColor : C.blue, 60, -1)}
      {col(R, s.params.rightColor ? ACCENTS[s.params.rightColor] || TEAMS[s.params.rightColor]?.primary || s.params.rightColor : C.purple, 580, 1)}
      <div style={{ position: "absolute", left: 540 - 60, top: 330, width: 120, height: 120, borderRadius: "50%", background: `linear-gradient(135deg, ${C.amber}, ${C.orange})`, display: "flex", alignItems: "center", justifyContent: "center", fontFamily: HEAVY, fontWeight: 900, fontSize: 60, color: "#1a1204", scale: String(vs), rotate: `${interpolate(vs, [0, 1], [-180, 0])}deg`, boxShadow: glow(C.amber, 0.8) }}>
        VS
      </div>
    </AbsoluteFill>
  );
};

/* ---------- RECAP ---------- */
export const Recap: React.FC<P> = ({ s }) => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  const draw = interpolate(f, [4, 22], [0, 1], { ...clamp, easing: Easing.out(Easing.cubic) });
  const next = (s.cues.next ?? Math.round(s.dur * 0.55)) - 6;
  const nx = spring({ frame: f - next, fps, config: { damping: 13, stiffness: 150 } });
  return (
    <AbsoluteFill>
      <svg width={260} height={260} style={{ position: "absolute", left: 410, top: 320, overflow: "visible" }}>
        <circle cx={130} cy={130} r={110} fill={`${C.green}22`} stroke={C.green} strokeWidth={10} strokeDasharray={`${691 * draw} 691`} transform="rotate(-90 130 130)" style={{ filter: `drop-shadow(0 0 20px ${C.green})` }} />
        <path d="M80 135 L118 172 L185 95" fill="none" stroke={C.green} strokeWidth={18} strokeLinecap="round" strokeLinejoin="round" strokeDasharray={`${200 * interpolate(f, [14, 30], [0, 1], clamp)} 200`} />
      </svg>
      <KineticText text={s.params.text} top={640} size={84} delay={10} accent={s.params.accent || []} accentColor={C.green} />
      {s.params.next ? (
        <div style={{ position: "absolute", top: 900, left: 70, right: 70, opacity: nx, translate: `0px ${interpolate(nx, [0, 1], [120, 0])}px` }}>
          <div style={{ padding: "30px 40px", borderRadius: 34, background: "#0E1428e6", border: `3px solid ${C.amber}`, boxShadow: glow(C.amber, 0.4) }}>
            <div style={{ fontFamily: HEAVY, fontWeight: 900, fontSize: 32, letterSpacing: 6, color: C.amber }}>{/^tonight/i.test(s.params.next) ? "TONIGHT'S LESSON →" : "NEXT LESSON →"}</div>
            <div style={{ fontFamily: HEAVY, fontWeight: 800, fontSize: 46, color: C.text, marginTop: 10 }}>{String(s.params.next).replace(/^(tonight|tomorrow):\s*/i, "")}</div>
          </div>
        </div>
      ) : null}
    </AbsoluteFill>
  );
};

/* ---------- SSS END CARD ---------- */
export const SSSEnd: React.FC<P> = ({ s }) => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  const cues: number[] = s.cues.words || [4, 16, 28, 42];
  const lines: [string, string][] = [["SEE IT.", C.blue], ["SIMPLIFY IT.", C.purple], ["SOLVE IT.", C.amber]];
  const ring = interpolate(f, [cues[3], cues[3] + 18], [0, 1], { ...clamp, easing: Easing.out(Easing.cubic) });
  const logo = spring({ frame: f - cues[3] - 6, fps, config: { damping: 10, stiffness: 150 } });
  const sweep = interpolate(f, [cues[3] + 14, cues[3] + 40], [-300, 1300], clamp);
  const shake = useShake([cues[3] + 6], 14);
  return (
    <AbsoluteFill style={{ translate: shake }}>
      {lines.map(([t, c], i) => {
        const sp = spring({ frame: f - cues[i], fps, config: { damping: 11, stiffness: 190 } });
        return (
          <div
            key={t}
            style={{
              position: "absolute", top: 320 + i * 140, left: 0, right: 0, textAlign: "center", fontFamily: HEAVY, fontWeight: 900,
              fontSize: 112, color: c, letterSpacing: -2, opacity: interpolate(sp, [0, 0.3], [0, 1], clamp),
              scale: String(interpolate(sp, [0, 1], [2.4, 1])), textShadow: glow(c, 0.7),
            }}
          >
            {t}
          </div>
        );
      })}
      <div style={{ position: "absolute", left: 540 - 190, top: 740, width: 380, height: 380, scale: String(interpolate(logo, [0, 1], [0.4, 1]) * 0.86) }}>
        <svg width={380} height={380} style={{ overflow: "visible" }}>
          <circle cx={190} cy={190} r={170} fill="#0E1428" stroke="#fff" strokeWidth={12} strokeDasharray={`${1068 * ring} 1068`} transform="rotate(-90 190 190)" style={{ filter: `drop-shadow(0 0 24px ${C.purple})` }} />
        </svg>
        <div style={{ position: "absolute", inset: 0, display: "flex", alignItems: "center", justifyContent: "center", overflow: "hidden", borderRadius: "50%" }}>
          <span style={{ fontFamily: HEAVY, fontWeight: 900, fontSize: 150, color: "#fff", opacity: logo, letterSpacing: -4, textShadow: glow(C.purple, 0.8) }}>SSS</span>
          <div style={{ position: "absolute", top: -50, bottom: -50, width: 90, left: sweep - 540 + 190, background: "linear-gradient(90deg, transparent, #ffffffaa, transparent)", rotate: "20deg" }} />
        </div>
      </div>
      <div style={{ position: "absolute", top: 1130, left: 0, right: 0, textAlign: "center", opacity: logo }}>

        <div style={{ fontFamily: HEAVY, fontWeight: 900, fontSize: 64, color: C.text }}>THAT'S SSS.</div>
        <div style={{ fontFamily: HEAVY, fontWeight: 700, fontSize: 36, color: C.muted, marginTop: 14 }}>@ai_engineer06 · follow for tomorrow's lesson</div>
      </div>
      <Particles at={cues[3] + 6} x={540} y={950} color={C.purple} n={44} spread={560} seed="sss" />
      <Flash at={[cues[3] + 6]} strength={0.4} color={C.purple} />
    </AbsoluteFill>
  );
};

/* ---------- TIMELINE: years light up along a glowing rail ---------- */
export const Timeline: React.FC<P> = ({ s }) => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  const ev: { year: string; label: string }[] = (s.params.events || []).slice(0, 4);
  const cues: number[] = s.cues.events || ev.map((_, i) => Math.round(10 + (i * (s.dur - 30)) / Math.max(1, ev.length)));
  const top0 = 600;
  const gap = ev.length > 1 ? 480 / (ev.length - 1) : 0;
  const rail = interpolate(f, [cues[0] ?? 0, (cues[cues.length - 1] ?? 0) + 10], [0, 1], { ...clamp, easing: Easing.out(Easing.cubic) });
  return (
    <AbsoluteFill>
      <KineticText text={s.params.title || "How we got here"} top={340} size={76} accent={s.params.accent || []} />
      <div style={{ position: "absolute", left: 196, top: top0, width: 8, height: 480, borderRadius: 8, background: "#ffffff14" }} />
      <div style={{ position: "absolute", left: 196, top: top0, width: 8, height: 480 * rail, borderRadius: 8, background: `linear-gradient(180deg, ${C.blue}, ${C.purple}, ${C.amber})`, boxShadow: glow(C.purple, 0.6) }} />
      {ev.map((e, i) => {
        const sp = spring({ frame: f - cues[i], fps, config: { damping: 13, stiffness: 170 } });
        const last = i === ev.length - 1;
        const col = last ? C.amber : C.blue;
        const y = top0 + i * gap;
        return (
          <React.Fragment key={i}>
            <div style={{ position: "absolute", left: 200 - 26, top: y - 26, width: 52, height: 52, borderRadius: "50%", background: sp > 0.5 ? col : C.bg, border: `6px solid ${col}`, boxShadow: sp > 0.5 ? glow(col, 0.9) : "none", scale: String(0.6 + 0.4 * sp) }} />
            <div style={{ position: "absolute", left: 20, top: y - 24, width: 150, textAlign: "right", whiteSpace: "nowrap", fontFamily: HEAVY, fontWeight: 900, fontSize: 40, color: col, opacity: sp }}>{e.year}</div>
            <div style={{ position: "absolute", left: 250, top: y - 46, width: 620, opacity: sp, translate: `${interpolate(sp, [0, 1], [120, 0])}px 0px` }}>
              <div style={{ display: "inline-block", padding: "18px 28px", borderRadius: 24, background: last ? `${C.amber}22` : "#0E1428cc", border: `3px solid ${last ? C.amber : C.line}`, fontFamily: HEAVY, fontWeight: 800, fontSize: 48, color: C.text, lineHeight: 1.1 }}>{e.label}</div>
            </div>
          </React.Fragment>
        );
      })}
    </AbsoluteFill>
  );
};

/* ---------- COUNTER: a giant number races up and lands with a hit ---------- */
const fmt = (n: number, d = 0) => (d ? n : Math.round(n)).toLocaleString("en-IN", { minimumFractionDigits: d, maximumFractionDigits: d });
export const Counter: React.FC<P> = ({ s }) => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  const { look, auction: ipl } = useLook();
  const value = Number(s.params.value ?? 100);
  const dec = (String(s.params.value ?? "").split(".")[1] || "").length;
  const start = s.cues.start ?? Math.round(s.dur * 0.25);
  const hit = s.cues.hit ?? start + 30;
  const v = f >= hit ? value : interpolate(f, [start, hit], [0, value], { ...clamp, easing: Easing.out(Easing.cubic) });
  const land = spring({ frame: f - hit, fps, config: { damping: 8, stiffness: 160 } });
  const shake = useShake([hit], 22);
  const col = look === "news" ? C.news : C.amber;
  const subIn = spring({ frame: f - hit - 8, fps, config: { damping: 14 } });
  const ticks = new Array(40).fill(0);
  return (
    <AbsoluteFill style={{ translate: shake }}>
      <KineticText text={s.params.label || "The number"} top={340} size={74} accent={s.params.accent || []} />
      <svg width={1080} height={700} style={{ position: "absolute", top: 450, left: 0 }}>
        {ticks.map((_, i) => {
          const a = (i / ticks.length) * Math.PI * 2 - Math.PI / 2;
          const on = i / ticks.length < v / Math.max(1, value);
          return <line key={i} x1={540 + Math.cos(a) * 270} y1={340 + Math.sin(a) * 270} x2={540 + Math.cos(a) * 310} y2={340 + Math.sin(a) * 310} stroke={on ? col : "#ffffff22"} strokeWidth={10} strokeLinecap="round" />;
        })}
      </svg>
      <div style={{ position: "absolute", top: 790 - Math.min(170, 880 / Math.max(1, `${s.params.prefix || ""}${fmt(value, dec)}${s.params.suffix || ""}`.length)) * 0.62, left: 0, right: 0, textAlign: "center", fontFamily: HEAVY, fontWeight: 900, fontSize: Math.min(170, 880 / Math.max(1, `${s.params.prefix || ""}${fmt(value, dec)}${s.params.suffix || ""}`.length)), color: "#fff", letterSpacing: -4, textShadow: glow(col, 0.4 + land * 0.6), scale: String(1 + 0.12 * Math.max(0, 1 - land) * (f >= hit ? 1 : 0)) }}>
        {s.params.prefix || ""}{fmt(v, dec)}{s.params.suffix || ""}
      </div>
      {ipl ? <Gavel at={hit} x={170} y={1010} color={col} /> : null}
      {ipl ? <ConfettiBurst at={hit + 6} x={540} y={760} colors={[col, "#FDE68A", "#ffffff", C.amber]} /> : null}
      {ipl && f >= hit + 6 ? (
        <div style={{ position: "absolute", top: 470, right: 70, rotate: "-14deg", scale: String(interpolate(spring({ frame: f - hit - 6, fps, config: { damping: 9, stiffness: 220 } }), [0, 1], [2.4, 1])), border: "8px solid #fff", borderRadius: 18, padding: "6px 26px", background: "#E11D2E", color: "#fff", fontFamily: HEAVY, fontWeight: 900, fontSize: 74, letterSpacing: 4, boxShadow: "0 18px 40px #000a" }}>
          SOLD!
        </div>
      ) : null}
      {s.params.sub ? (
        <div style={{ position: "absolute", top: 880, left: 0, right: 0, display: "flex", justifyContent: "center", opacity: subIn, translate: `0px ${interpolate(subIn, [0, 1], [40, 0])}px` }}>
          <Chip label={s.params.sub} color={col} size={36} />
        </div>
      ) : null}
      <Particles at={hit} x={540} y={790} n={46} spread={520} color={col} seed={`c${s.from}`} />
      <Flash at={[hit]} strength={0.22} color={col} />
    </AbsoluteFill>
  );
};

/* ---------- CHAT: a conversation with the AI, typing dots and all ---------- */
export const Chat: React.FC<P> = ({ s }) => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  const msgs: { from: string; text: string }[] = (s.params.messages || []).slice(0, 4);
  const cues: number[] = s.cues.msgs || msgs.map((_, i) => Math.round(8 + (i * (s.dur - 30)) / Math.max(1, msgs.length)));
  let y = s.params.title ? 570 : 400;
  return (
    <AbsoluteFill>
      {s.params.title ? <KineticText text={s.params.title} top={340} size={72} accent={s.params.accent || []} /> : null}
      {msgs.map((m, i) => {
        const ai = m.from !== "user";
        const typing = ai && f >= cues[i] - 16 && f < cues[i];
        const sp = spring({ frame: f - cues[i], fps, config: { damping: 14, stiffness: 190 } });
        const top = y;
        const lines = Math.ceil(m.text.length / 24);
        y += 64 + lines * 62;
        return (
          <div key={i} style={{ position: "absolute", top, left: ai ? 60 : 130, width: 720, display: "flex", justifyContent: ai ? "flex-start" : "flex-end" }}>
            {typing ? (
              <div style={{ display: "flex", gap: 12, padding: "24px 30px", borderRadius: 30, background: "#1E293B" }}>
                {[0, 1, 2].map((d) => (
                  <div key={d} style={{ width: 16, height: 16, borderRadius: "50%", background: C.muted, translate: `0px ${Math.sin((f + d * 4) * 0.5) * 6}px` }} />
                ))}
              </div>
            ) : f >= cues[i] ? (
              <div
                style={{
                  maxWidth: 720, padding: "22px 32px", borderRadius: 32, borderBottomLeftRadius: ai ? 8 : 32, borderBottomRightRadius: ai ? 32 : 8,
                  background: ai ? `linear-gradient(135deg, ${C.violet}, ${C.purple})` : "#2563EB", color: "#fff",
                  fontFamily: HEAVY, fontWeight: 700, fontSize: 48, lineHeight: 1.18, boxShadow: ai ? glow(C.violet, 0.5) : "0 10px 30px #0008",
                  opacity: sp, scale: String(interpolate(sp, [0, 1], [0.6, 1])), transformOrigin: ai ? "0% 100%" : "100% 100%",
                }}
              >
                {ai ? <div style={{ fontSize: 24, fontWeight: 900, letterSpacing: 3, opacity: 0.8, marginBottom: 6 }}>AI</div> : null}
                {m.text}
              </div>
            ) : null}
          </div>
        );
      })}
    </AbsoluteFill>
  );
};

/* ---------- MYTH vs FACT: the myth gets stamped BUSTED, the fact slides in ---------- */
export const MythFact: React.FC<P> = ({ s }) => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  const bust = s.cues.bust ?? Math.round(s.dur * 0.45);
  const inMyth = spring({ frame: f - 4, fps, config: { damping: 14 } });
  const stamp = spring({ frame: f - bust, fps, config: { damping: 9, stiffness: 150 } });
  const fact = spring({ frame: f - bust - 10, fps, config: { damping: 14, stiffness: 150 } });
  const shake = useShake([bust], 22);
  const glitch = f >= bust - 3 && f < bust + 3 ? (random(`gl${f}`) - 0.5) * 30 : 0;
  return (
    <AbsoluteFill style={{ translate: shake }}>
      <div style={{ position: "absolute", top: 380, left: 70, right: 70, opacity: inMyth * interpolate(fact, [0, 1], [1, 0.55]), translate: `${glitch}px ${interpolate(inMyth, [0, 1], [80, 0])}px`, scale: String(interpolate(fact, [0, 1], [1, 0.92])) }}>
        <div style={{ padding: "30px 36px", borderRadius: 30, background: `${C.red}1c`, border: `4px solid ${C.red}` }}>
          <div style={{ fontFamily: HEAVY, fontWeight: 900, fontSize: 34, letterSpacing: 6, color: C.red }}>MYTH</div>
          <div style={{ fontFamily: HEAVY, fontWeight: 800, fontSize: 64, color: C.text, marginTop: 10, lineHeight: 1.1 }}>{s.params.myth}</div>
        </div>
        <div style={{ position: "absolute", right: 16, bottom: -112,
 opacity: interpolate(stamp, [0, 0.2], [0, 1], clamp), scale: String(interpolate(stamp, [0, 1], [3, 1])), rotate: "-10deg", padding: "8px 28px", border: `7px solid ${C.red}`, borderRadius: 18, color: C.red, fontFamily: HEAVY, fontWeight: 900, fontSize: 60, letterSpacing: 5, background: "#2a0a0acc", textShadow: glow(C.red, 0.5) }}>
          BUSTED
        </div>
      </div>
      <div style={{ position: "absolute", top: 800, left: 70, right: 70, opacity: fact, translate: `0px ${interpolate(fact, [0, 1], [160, 0])}px` }}>
        <div style={{ padding: "30px 36px", borderRadius: 30, background: `${C.green}1f`, border: `4px solid ${C.green}`, boxShadow: glow(C.green, 0.4) }}>
          <div style={{ fontFamily: HEAVY, fontWeight: 900, fontSize: 34, letterSpacing: 6, color: C.green }}>FACT</div>
          <div style={{ fontFamily: HEAVY, fontWeight: 800, fontSize: 64, color: C.text, marginTop: 10, lineHeight: 1.1 }}>{s.params.fact}</div>

        </div>
      </div>
      <Flash at={[bust]} strength={0.22} color={C.red} />
    </AbsoluteFill>
  );
};

/* ---------- PHOTO: a real, freely licensed photo with a slow documentary camera move ---------- */
export const Photo: React.FC<P> = ({ s }) => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  const p = s.params;
  const dir = random(`ph${s.from}`) > 0.5 ? 1 : -1;
  const zoom = interpolate(f, [0, s.dur], [1.12, 1.28]);
  const pan = interpolate(f, [0, s.dur], [-40, 40]) * dir;
  const card = spring({ frame: f - 8, fps, config: { damping: 16, stiffness: 140 } });
  const { ipl } = useLook();
  const acc = ipl ? C.news : C.doc;
  const reveal = interpolate(f, [0, 14], [0, 100], { ...clamp, easing: Easing.out(Easing.cubic) });
  return (
    <AbsoluteFill>
      <AbsoluteFill style={{ overflow: "hidden" }}>
        {p.src ? <Img src={staticFile(p.src)} style={{ width: "100%", height: "100%", objectFit: "cover", scale: String(zoom), translate: `${pan}px 0px`, clipPath: ipl ? `inset(0 ${100 - reveal}% 0 0)` : undefined }} /> : null}
      </AbsoluteFill>
      {ipl ? <AbsoluteFill style={{ background: `linear-gradient(160deg, ${C.blue}55 0%, transparent 45%, ${C.purple}44 100%)`, mixBlendMode: "color" }} /> : null}
      {ipl ? <AbsoluteFill style={{ boxShadow: `inset 0 0 0 14px ${acc}, inset 0 0 120px ${acc}66` }} /> : null}
      {ipl && p.tag ? (
        <div style={{ position: "absolute", top: 560, left: 60, padding: "8px 18px", borderRadius: 10, background: acc, color: inkOn(acc), fontFamily: HEAVY, fontWeight: 900, fontSize: 30, letterSpacing: 3, opacity: card }}>{p.tag}</div>
      ) : null}
      <AbsoluteFill style={{ background: "linear-gradient(180deg, rgba(6,9,19,0.85) 0%, rgba(6,9,19,0.15) 30%, rgba(6,9,19,0.1) 55%, rgba(6,9,19,0.9) 82%)" }} />
      {p.label ? <KineticText text={p.label} top={330} size={78} accent={p.accent || []} accentColor={acc} /> : null}
      {p.stat ? (
        <div style={{ position: "absolute", top: 960, left: 60, opacity: card, translate: `${interpolate(card, [0, 1], [-200, 0])}px 0px` }}>
          <div style={{ display: "inline-block", padding: "16px 28px", borderRadius: 18, background: acc, color: inkOn(acc), fontFamily: HEAVY, fontWeight: 900, fontSize: 50 }}>{p.stat}</div>
        </div>
      ) : null}
      {p.credit ? (
        <div style={{ position: "absolute", top: ipl ? 1056 : 1080, left: 60, right: 240, fontFamily: HEAVY, fontWeight: 600, fontSize: 20, color: "#ffffffaa", textShadow: "0 2px 4px #000" }}>{p.credit}</div>
      ) : null}
    </AbsoluteFill>
  );
};


/* ---------- FOOTAGE: a free video clip behind the story (team/news colours) ---------- */
export const Footage: React.FC<P> = ({ s }) => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  const p = s.params;
  const { ipl } = useLook();
  const acc = ipl ? C.news : C.doc;
  const zoom = interpolate(f, [0, s.dur], [1.04, 1.16]);
  const card = spring({ frame: f - 8, fps, config: { damping: 16, stiffness: 140 } });
  const reveal = interpolate(f, [0, 12], [0, 100], { ...clamp, easing: Easing.out(Easing.cubic) });
  return (
    <AbsoluteFill>
      <AbsoluteFill style={{ overflow: "hidden", clipPath: `circle(${reveal * 1.2}% at 50% 45%)` }}>
        {p.src ? <OffthreadVideo src={staticFile(p.src)} muted style={{ width: "100%", height: "100%", objectFit: "cover", scale: String(zoom) }} /> : null}
      </AbsoluteFill>
      <AbsoluteFill style={{ background: "linear-gradient(180deg, rgba(6,9,19,0.88) 0%, rgba(6,9,19,0.2) 30%, rgba(6,9,19,0.15) 55%, rgba(6,9,19,0.92) 82%)" }} />
      {ipl ? <AbsoluteFill style={{ boxShadow: `inset 0 0 0 14px ${acc}, inset 0 0 140px ${acc}77` }} /> : null}
      {/* REC-style corner marks */}
      {[[40, 300], [1000, 300], [40, 1040], [1000, 1040]].map(([x, y], i) => (
        <div key={i} style={{ position: "absolute", left: x, top: y, width: 40, height: 40, borderColor: "#ffffffcc", borderStyle: "solid", borderWidth: `${i < 2 ? 5 : 0}px ${i % 2 ? 5 : 0}px ${i >= 2 ? 5 : 0}px ${i % 2 ? 0 : 5}px` }} />
      ))}
      {p.tag ? (
        <div style={{ position: "absolute", top: 560, left: 60, padding: "8px 18px", borderRadius: 10, background: acc, color: inkOn(acc), fontFamily: HEAVY, fontWeight: 900, fontSize: 30, letterSpacing: 3, opacity: card }}>{p.tag}</div>
      ) : null}
      {p.label ? <KineticText text={p.label} top={330} size={78} accent={p.accent || []} accentColor={acc} /> : null}
      {p.stat ? (
        <div style={{ position: "absolute", top: 960, left: 60, opacity: card, translate: `${interpolate(card, [0, 1], [-200, 0])}px 0px` }}>
          <div style={{ display: "inline-block", padding: "16px 28px", borderRadius: 18, background: acc, color: inkOn(acc), fontFamily: HEAVY, fontWeight: 900, fontSize: 50 }}>{p.stat}</div>
        </div>
      ) : null}
      {p.credit ? (
        <div style={{ position: "absolute", top: ipl ? 1056 : 1080, left: 60, right: 240, fontFamily: HEAVY, fontWeight: 600, fontSize: 20, color: "#ffffffaa", textShadow: "0 2px 4px #000" }}>{p.credit}</div>
      ) : null}
    </AbsoluteFill>
  );
};

/* ---------- DAM PLAN: top-down view of how a river is tamed, stage by stage ---------- */
// stage 1: island wall + new channel · 2: main river closed · 3: cofferdams, pit drained · 5: dam done, water returns
const Note: React.FC<{ text?: string; at: number; color?: string }> = ({ text, at, color = C.doc }) => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  if (!text) return null;
  const sp = spring({ frame: f - at, fps, config: { damping: 14, stiffness: 160 } });
  return (
    <div style={{ position: "absolute", top: 470, left: 0, right: 0, display: "flex", justifyContent: "center", opacity: sp, translate: `0px ${interpolate(sp, [0, 1], [30, 0])}px` }}>
      <Chip label={text} color={color} size={40} />
    </div>
  );
};

export const DamPlan: React.FC<P> = ({ s }) => {
  const f = useCurrentFrame();
  const st = Number(s.params.stage || 1);
  const p = interpolate(f, [12, s.dur - 20], [0, 1], { ...clamp, easing: Easing.inOut(Easing.cubic) });
  const W = 1080;
  const water = "#1E6FB8";
  const land = "#3A2E21";
  const wall = interpolate(st === 1 ? p : 1, [0, 1], [0, 1]);
  const closeUp = st === 2 ? interpolate(p, [0, 0.8], [0, 1], clamp) : st > 2 ? 1 : 0;
  const closeDn = st === 3 ? interpolate(p, [0, 0.45], [0, 1], clamp) : st > 3 ? 1 : 0;
  const dry = st === 3 ? interpolate(p, [0.45, 1], [0, 1], clamp) : st > 3 ? 1 : 0;
  const blast = st === 5 ? interpolate(f, [14, 20, 40], [0, 1, 0], clamp) : 0;
  const refill = st === 5 ? interpolate(p, [0.15, 0.7], [0, 1], clamp) : 0;
  const glow = st === 5 ? interpolate(p, [0.6, 1], [0, 1], clamp) : 0;
  const mainFlows = closeUp < 1;
  const flow = (x0: number, x1: number, y0: number, y1: number, key: string) =>
    new Array(Math.floor((x1 - x0) / 60)).fill(0).map((_, i) => {
      const x = x0 + 30 + i * 60;
      const y = y0 + ((f * 6 + i * 47) % (y1 - y0));
      return <path key={`${key}${i}`} d={`M${x} ${y} l0 34`} stroke="#BFE3FF" strokeWidth={5} strokeLinecap="round" opacity={0.55} />;
    });
  const pitColor = dry > 0 ? `rgb(${Math.round(30 + dry * 98)}, ${Math.round(111 - dry * 25)}, ${Math.round(184 - dry * 130)})` : water;
  return (
    <AbsoluteFill>
      {s.params.title ? <KineticText text={s.params.title} top={330} size={70} accent={s.params.accent || []} accentColor={C.doc} /> : null}
      <Note text={s.params.note} at={Math.round(s.dur * 0.35)} />
      <svg viewBox={`0 0 ${W} 760`} width={900} height={633} style={{ position: "absolute", left: 90, top: 540, borderRadius: 30, overflow: "hidden" }}>
        <rect x={0} y={0} width={W} height={760} fill={land} />
        <path d="M0 0 L180 0 L150 760 L0 760 Z M900 0 L1080 0 L1080 760 L930 760 Z" fill="#2F6B3A" opacity={0.55} />
        {/* the river */}
        <rect x={170} y={0} width={750} height={760} fill={water} />
        {/* upstream reservoir rises in the last stage */}
        {st === 5 ? <rect x={170} y={0} width={750} height={430} fill="#0D4A85" opacity={0.6 + refill * 0.4} /> : null}
        {/* the drained pit between the cofferdams */}
        {st >= 3 ? <rect x={170} y={240} width={520} height={420} fill={st === 5 ? (refill > 0.5 ? "#0D4A85" : pitColor) : pitColor} /> : null}
        {st === 5 ? <rect x={170} y={470} width={520} height={190} fill={water} opacity={refill} /> : null}
        {/* flowing water */}
        {mainFlows && st < 3 ? flow(170, 680, 0, 760, "m") : null}
        {flow(700, 920, 0, 760, "c")}
        {st === 5 ? flow(170, 690, 470, 760, "d").map((x, i) => <g key={`dd${i}`} opacity={glow}>{x}</g>) : null}
        {/* channel deepened */}
        <rect x={700} y={0} width={220} height={760} fill="#0A2F5C" opacity={st === 1 ? p * 0.55 : 0.55} />
        {/* island -> long concrete wall */}
        <ellipse cx={690} cy={380} rx={34} ry={110} fill="#6B5B45" />
        <rect x={680} y={380 - 380 * wall} width={20} height={760 * wall} fill="#CBD5E1" />
        {/* stage II cofferdams: upstream and downstream rock walls */}
        <rect x={170} y={210} width={520 * closeUp} height={34} fill="#8A7A62" opacity={st === 5 ? 1 - interpolate(f, [16, 22], [0, 1], clamp) : 1} />
        <rect x={170} y={656} width={520 * closeDn} height={34} fill="#8A7A62" />
        {/* dump trucks while closing */}
        {st === 2 && closeUp < 1
          ? [0, 1, 2].map((i) => {
              const tx = 170 + 520 * closeUp - 10 - ((f * 5 + i * 70) % 200);
              return tx > 160 ? <rect key={`t${i}`} x={tx} y={186} width={34} height={18} rx={4} fill={C.amber} /> : null;
            })
          : null}
        {/* pumps draining the pit */}
        {st === 3 && dry > 0 && dry < 1 ? [300, 520].map((x) => <circle key={x} cx={x} cy={450} r={14 + Math.sin(f * 0.5) * 3} fill={C.amber} />) : null}
        {/* the dam itself */}
        {st === 5 ? (
          <g>
            <rect x={170} y={428} width={750} height={44} fill="#E2E8F0" />
            {new Array(16).fill(0).map((_, i) => (
              <rect key={i} x={190 + i * 45} y={438} width={24} height={24} rx={4} fill={C.doc} opacity={glow * (0.6 + 0.4 * Math.abs(Math.sin(f * 0.2 + i)))} />
            ))}
          </g>
        ) : null}
        {blast > 0 ? <circle cx={430} cy={227} r={60 + blast * 160} fill="#FDE68A" opacity={blast * 0.8} /> : null}
        <text x={1040} y={60} fill="#ffffff99" fontSize={28} fontWeight={800} textAnchor="end">N ↑</text>
      </svg>
    </AbsoluteFill>
  );
};

/* ---------- DAM RISE: side view, concrete climbs block by block ---------- */
export const DamRise: React.FC<P> = ({ s }) => {
  const f = useCurrentFrame();
  const p = interpolate(f, [10, s.dur - 18], [0, 1], { ...clamp, easing: Easing.inOut(Easing.quad) });
  const H = Number(s.params.height || 185);
  const top = 600 - p * 480;
  const waterY = 600 - Math.max(0, p - 0.35) / 0.65 * 0.85 * 480;
  const rows = 16;
  const belt = (f * 4) % 40;
  return (
    <AbsoluteFill>
      {s.params.title ? <KineticText text={s.params.title} top={330} size={70} accent={s.params.accent || []} accentColor={C.doc} /> : null}
      <svg viewBox="0 0 1080 700" width={1000} height={648} style={{ position: "absolute", left: 40, top: 500, overflow: "visible" }}>
        <defs>
          <clipPath id="rise">
            <rect x={0} y={top} width={1080} height={700} />
          </clipPath>
        </defs>
        {/* reservoir water behind the dam */}
        <rect x={0} y={waterY} width={548} height={600 - waterY} fill="#1E6FB8" opacity={0.85} />
        {/* bedrock */}
        <rect x={0} y={600} width={1080} height={100} fill="#4A3B2C" />
        {new Array(14).fill(0).map((_, i) => <path key={i} d={`M${i * 80} ${620 + (i % 3) * 20} l40 12`} stroke="#6B5640" strokeWidth={4} />)}
        {/* ghost outline of the finished dam */}
        <path d="M540 600 L548 120 L640 120 L790 600 Z" fill="none" stroke="#ffffff33" strokeWidth={3} strokeDasharray="10 8" />
        {/* concrete, rising block by block */}
        <g clipPath="url(#rise)">
          <path d="M540 600 L548 120 L640 120 L790 600 Z" fill="#CBD5E1" />
          {new Array(rows).fill(0).map((_, r) => {
            const y = 600 - (r + 1) * 30;
            return (
              <g key={r}>
                <path d={`M530 ${y} L800 ${y}`} stroke="#94A3B8" strokeWidth={3} />
                {[0, 1, 2, 3].map((c) => <path key={c} d={`M${560 + c * 55 + (r % 2) * 25} ${y} l0 30`} stroke="#94A3B8" strokeWidth={3} />)}
              </g>
            );
          })}
          {/* turbines inside the dam (penstocks) */}
          <path d="M560 470 Q640 500 700 580" stroke="#1E293B" strokeWidth={18} fill="none" opacity={0.5} />
        </g>
        {/* fresh pour on top */}
        <rect x={548 + (1 - p) * 0} y={top - 8} width={Math.max(92, 250 * (1 - p) + 92)} height={10} fill={C.doc} opacity={p < 0.99 ? 0.9 : 0} />
        {/* tower belt crane + conveyor */}
        <g>
          <rect x={900} y={100} width={22} height={500} fill="#F59E0B" />
          {new Array(12).fill(0).map((_, i) => <path key={i} d={`M900 ${120 + i * 40} l22 30`} stroke="#92400E" strokeWidth={3} />)}
          <path d={`M911 110 L${660} ${top - 30}`} stroke="#FCD34D" strokeWidth={10} />
          <path d={`M911 110 L${660} ${top - 30}`} stroke="#78350F" strokeWidth={4} strokeDasharray="14 26" strokeDashoffset={-belt} />
          <rect x={880} y={84} width={62} height={30} rx={6} fill="#B45309" />
        </g>
        {/* height gauge */}
        <path d="M980 600 L980 120" stroke="#ffffff55" strokeWidth={4} />
        <path d={`M970 ${top} L990 ${top}`} stroke={C.doc} strokeWidth={8} />
        <text x={960} y={top - 14} fill="#fff" fontSize={44} fontWeight={900} textAnchor="end">{Math.round(p * H)} m</text>
      </svg>
      <Note text={s.params.note} at={Math.round(s.dur * 0.3)} />
    </AbsoluteFill>
  );
};

export const TEMPLATES: Record<string, React.FC<P>> = {
  hook: Hook,
  statement: Statement,
  flow: Flow,
  steps: Steps,
  grid: Grid,
  network: Network,
  dial: Dial,
  compare: Compare,
  recap: Recap,
  sss_end: SSSEnd,
  timeline: Timeline,
  counter: Counter,
  chat: Chat,
  mythfact: MythFact,
  photo: Photo,
  footage: Footage,
  damplan: DamPlan,
  damrise: DamRise,
};
