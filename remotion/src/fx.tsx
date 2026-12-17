import React from "react";
import { AbsoluteFill, Img, interpolate, random, spring, staticFile, useCurrentFrame, useVideoConfig, Easing } from "remotion";
import { C, HEAVY, Look, clamp, glow } from "./theme";
import { Team, inkOn } from "./teams";

/* ---------------- living background ---------------- */

export const Background: React.FC<{ look?: Look }> = ({ look = "class" }) => {
  const f = useCurrentFrame();
  const news = look === "news";
  if (look === "doc") return <Blueprint />;
  const blobs = news
    ? [
        { c: C.news, x: 12, y: 18, r: 1000, s: 0.012 },
        { c: "#2563EB", x: 88, y: 48, r: 1100, s: 0.009 },
        { c: C.amber, x: 40, y: 95, r: 700, s: 0.014 },
      ]
    : [
        { c: C.violet, x: 15, y: 22, r: 1100, s: 0.011 },
        { c: "#0EA5E9", x: 85, y: 55, r: 1000, s: 0.009 },
        { c: C.orange, x: 45, y: 92, r: 800, s: 0.013 },
      ];
  return (
    <AbsoluteFill style={{ backgroundColor: news ? "#07080F" : C.bg, overflow: "hidden" }}>
      {blobs.map((b, i) => (
        <div
          key={i}
          style={{
            position: "absolute",
            left: `calc(${b.x}% - ${b.r / 2}px)`,
            top: `calc(${b.y}% - ${b.r / 2}px)`,
            width: b.r,
            height: b.r,
            borderRadius: "50%",
            background: `radial-gradient(circle, ${b.c}${news ? "33" : "40"} 0%, ${b.c}14 35%, transparent 68%)`,
            translate: `${Math.sin(f * b.s + i * 2) * 140}px ${Math.cos(f * b.s * 0.8 + i) * 140}px`,
          }}
        />
      ))}
      {news ? <NewsBackdrop /> : (
        <div
          style={{
            position: "absolute", left: -700, right: -700, bottom: -260, height: 1150,
            transform: "perspective(650px) rotateX(64deg)", transformOrigin: "50% 100%",
            backgroundImage: `linear-gradient(${C.purple}40 2px, transparent 2px), linear-gradient(90deg, ${C.purple}40 2px, transparent 2px)`,
            backgroundSize: "96px 96px", backgroundPosition: `0px ${(f * 2.4) % 96}px`,
            WebkitMaskImage: "linear-gradient(to top, black 5%, transparent 80%)",
            maskImage: "linear-gradient(to top, black 5%, transparent 80%)", opacity: 0.55,
          }}
        />
      )}
      <Dust />
      <AbsoluteFill style={{ background: "radial-gradient(ellipse at 50% 40%, transparent 45%, rgba(0,0,0,0.78) 100%)" }} />
    </AbsoluteFill>
  );
};

/* documentary look: an engineer's blueprint, slowly drifting */
const Blueprint: React.FC = () => {
  const f = useCurrentFrame();
  return (
    <AbsoluteFill style={{ backgroundColor: C.blueprint, overflow: "hidden" }}>
      <AbsoluteFill
        style={{
          backgroundImage: "linear-gradient(#ffffff10 1px, transparent 1px), linear-gradient(90deg, #ffffff10 1px, transparent 1px), linear-gradient(#ffffff22 2px, transparent 2px), linear-gradient(90deg, #ffffff22 2px, transparent 2px)",
          backgroundSize: "30px 30px, 30px 30px, 150px 150px, 150px 150px",
          backgroundPosition: `${(f * 0.6) % 150}px ${(f * 0.4) % 150}px`,
        }}
      />
      <svg width={1080} height={1920} style={{ position: "absolute", inset: 0, opacity: 0.16 }}>
        <circle cx={880} cy={420} r={260 + Math.sin(f * 0.02) * 10} stroke="#fff" strokeWidth={2} fill="none" strokeDasharray="12 10" />
        <path d={`M60 ${1500 - (f % 300)} L1020 ${1500 - (f % 300)}`} stroke={C.doc} strokeWidth={2} />
        <path d="M120 1700 L400 1350 L700 1700" stroke="#fff" strokeWidth={2} fill="none" />
      </svg>
      <Dust />
      <AbsoluteFill style={{ background: "radial-gradient(ellipse at 50% 40%, transparent 40%, rgba(0,0,0,0.7) 100%)" }} />
    </AbsoluteFill>
  );
};

/* broadcast look: a slowly turning dotted globe, scanlines and a sweeping light bar */
const NewsBackdrop: React.FC = () => {
  const f = useCurrentFrame();
  const dots: React.ReactNode[] = [];
  const R = 620;
  for (let lat = -70; lat <= 70; lat += 10) {
    for (let lon = 0; lon < 360; lon += 9) {
      const a = ((lon + f * 0.35) * Math.PI) / 180;
      const phi = (lat * Math.PI) / 180;
      const z = Math.cos(phi) * Math.cos(a);
      if (z < 0) continue;
      const x = 540 + R * Math.cos(phi) * Math.sin(a);
      const y = 860 - R * Math.sin(phi);
      dots.push(<circle key={`${lat}_${lon}`} cx={x} cy={y} r={2.2 + z * 2.4} fill={lat % 20 === 0 ? C.news : "#60A5FA"} opacity={0.12 + z * 0.35} />);
    }
  }
  const sweep = ((f * 9) % 2600) - 400;
  return (
    <AbsoluteFill>
      <svg width={1080} height={1920} style={{ position: "absolute", inset: 0 }}>{dots}</svg>
      <AbsoluteFill style={{ backgroundImage: "repeating-linear-gradient(0deg, #ffffff07 0px, #ffffff07 2px, transparent 2px, transparent 6px)" }} />
      <div style={{ position: "absolute", left: 0, right: 0, top: sweep, height: 260, background: "linear-gradient(180deg, transparent, #ffffff0d, transparent)" }} />
    </AbsoluteFill>
  );
};

/* film grain + subtle light leak: the "shot on a camera" finish */
export const Grain: React.FC = () => {
  const f = useCurrentFrame();
  const ox = Math.floor(random(`gx${f}`) * 256);
  const oy = Math.floor(random(`gy${f}`) * 256);
  return (
    <AbsoluteFill
      style={{
        backgroundImage: `url(${staticFile("grain.png")})`, backgroundSize: "256px 256px", backgroundPosition: `${ox}px ${oy}px`,
        opacity: 0.07, mixBlendMode: "overlay", pointerEvents: "none",
      }}
    />
  );
};

export const LightLeak: React.FC<{ at: number[]; color?: string }> = ({ at, color = C.amber }) => {
  const f = useCurrentFrame();
  let o = 0;
  let x = 0;
  for (const t of at) {
    const k = f - t;
    if (k >= -6 && k < 22) {
      o = Math.max(o, interpolate(k, [-6, 2, 22], [0, 0.55, 0], clamp));
      x = interpolate(k, [-6, 22], [-500, 1300]);
    }
  }
  if (o <= 0) return null;
  return (
    <AbsoluteFill style={{ pointerEvents: "none", mixBlendMode: "screen", opacity: o }}>
      <div style={{ position: "absolute", left: x - 450, top: -200, width: 900, height: 2400, rotate: "18deg", background: `radial-gradient(ellipse at center, ${color}cc 0%, #F472B655 35%, transparent 70%)`, filter: "blur(40px)" }} />
    </AbsoluteFill>
  );
};

const Dust: React.FC = () => {
  const f = useCurrentFrame();
  return (
    <>
      {new Array(46).fill(0).map((_, i) => {
        const x = random(`dx${i}`) * 1080;
        const speed = 0.4 + random(`ds${i}`) * 1.2;
        const y = (random(`dy${i}`) * 2100 - f * speed) % 2100;
        const yy = y < -100 ? y + 2100 : y;
        const size = 2 + random(`dz${i}`) * 5;
        const tw = 0.35 + 0.65 * Math.abs(Math.sin(f * 0.05 + i));
        return (
          <div
            key={i}
            style={{
              position: "absolute",
              left: x,
              top: yy,
              width: size,
              height: size,
              borderRadius: "50%",
              background: i % 5 === 0 ? C.amber : C.blue,
              opacity: 0.45 * tw,
              boxShadow: `0 0 ${size * 3}px ${i % 5 === 0 ? C.amber : C.blue}`,
            }}
          />
        );
      })}
    </>
  );
};

/* ---------------- HUD: progress bar, day badge, handle ---------------- */

export const Hud: React.FC<{ day: number; total: number; look?: Look; badge?: string; badgeSub?: string }> = ({ day, total, look = "class", badge, badgeSub }) => {
  const f = useCurrentFrame();
  const news = look === "news";
  const live = 0.4 + 0.6 * Math.abs(Math.sin(f * 0.12));
  return (
    <AbsoluteFill style={{ pointerEvents: "none" }}>
      <div style={{ position: "absolute", top: 0, left: 0, height: 10, width: "100%", background: "#ffffff14" }} />
      <div
        style={{
          position: "absolute", top: 0, left: 0, height: 10,
          width: `${interpolate(f, [0, total], [0, 100], clamp)}%`,
          background: look === "doc" ? `linear-gradient(90deg, #60A5FA, ${C.doc})` : news ? `linear-gradient(90deg, ${C.news}, ${C.amber})` : `linear-gradient(90deg, ${C.purple}, ${C.amber})`,
          boxShadow: glow(news ? C.news : C.amber, 0.5),
        }}
      />
      {look === "doc" ? (
        <div
          style={{
            position: "absolute", top: 248, left: 60, padding: "10px 24px", borderRadius: 10, background: C.doc, color: "#1A1205",
            fontFamily: HEAVY, fontWeight: 900, fontSize: 30, letterSpacing: 2,
          }}
        >
          कैसे बना? · DAY {day}
        </div>
      ) : news ? (
        <div
          style={{
            position: "absolute", top: 248, left: 60, display: "flex", alignItems: "center", gap: 14, padding: "10px 24px 10px 18px",
            borderRadius: 12, background: C.news, color: "#fff", fontFamily: HEAVY, fontWeight: 900, fontSize: 30, letterSpacing: 3,
            boxShadow: `0 10px 30px ${C.news}66`,
          }}
        >
          <div style={{ width: 16, height: 16, borderRadius: "50%", background: "#fff", opacity: live }} />
          {badge || "AI NEWS"}
          <span style={{ fontWeight: 700, opacity: 0.8, letterSpacing: 1, marginLeft: 6 }}>· {badgeSub || `DAY ${day}`}</span>
        </div>
      ) : (
        <div
          style={{
            position: "absolute", top: 248, left: 60, padding: "10px 24px", borderRadius: 999,
            border: `3px solid ${C.amber}`, color: C.amber, fontFamily: HEAVY, fontWeight: 900,
            fontSize: 30, letterSpacing: 4, background: "#00000066",
          }}
        >
          DAY {day} · LESSON
        </div>
      )}
      <div style={{ position: "absolute", top: 260, right: 250, color: C.text, opacity: 0.7, fontFamily: HEAVY, fontWeight: 700, fontSize: 28, letterSpacing: 1 }}>
        ai06 · SSS
      </div>
    </AbsoluteFill>
  );
};

/* ---------------- impacts ---------------- */

export const Flash: React.FC<{ at: number[]; strength?: number; color?: string }> = ({ at, strength = 0.5, color = "#fff" }) => {
  const f = useCurrentFrame();
  const o = Math.max(0, ...at.map((t) => interpolate(f, [t, t + 2, t + 10], [0, strength, 0], clamp)));
  return <AbsoluteFill style={{ background: color, opacity: o, mixBlendMode: "screen" }} />;
};

export const useShake = (at: number[], amp = 18) => {
  const f = useCurrentFrame();
  let x = 0;
  let y = 0;
  for (const t of at) {
    const k = f - t;
    if (k >= 0 && k < 14) {
      const decay = (14 - k) / 14;
      x += Math.sin(k * 2.7) * amp * decay;
      y += Math.cos(k * 3.3) * amp * 0.7 * decay;
    }
  }
  return `${x}px ${y}px`;
};

export const Particles: React.FC<{ at: number; x: number; y: number; color?: string; n?: number; spread?: number; seed?: string }> = ({
  at, x, y, color = C.amber, n = 36, spread = 420, seed = "p",
}) => {
  const f = useCurrentFrame();
  const k = f - at;
  if (k < 0 || k > 40) return null;
  return (
    <>
      {new Array(n).fill(0).map((_, i) => {
        const a = random(`${seed}a${i}`) * Math.PI * 2;
        const d = spread * (0.35 + random(`${seed}d${i}`) * 0.65);
        const p = interpolate(k, [0, 30], [0, 1], { ...clamp, easing: Easing.out(Easing.cubic) });
        const size = 6 + random(`${seed}s${i}`) * 12;
        return (
          <div
            key={i}
            style={{
              position: "absolute",
              left: x + Math.cos(a) * d * p - size / 2,
              top: y + Math.sin(a) * d * p - size / 2 + k * k * 0.12,
              width: size,
              height: size,
              borderRadius: i % 3 === 0 ? 3 : "50%",
              rotate: `${k * 12 + i * 20}deg`,
              background: i % 4 === 0 ? "#fff" : color,
              opacity: interpolate(k, [0, 6, 40], [0, 1, 0], clamp),
              boxShadow: `0 0 14px ${color}`,
            }}
          />
        );
      })}
    </>
  );
};

/* ---------------- typography ---------------- */

export const KineticText: React.FC<{
  text: string; delay?: number; size?: number; color?: string; accent?: string[]; accentColor?: string;
  stagger?: number; top?: number; maxWidth?: number; upper?: boolean; mode?: "slam" | "rise";
}> = ({ text, delay = 0, size = 96, color = C.text, accent = [], accentColor = C.amber, stagger = 4, top = 330, maxWidth = 960, upper = true, mode = "rise" }) => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  const acc = accent.map((a) => a.toLowerCase().replace(/[^\p{L}\p{M}\p{N}%']/gu, ""));
  const words = (text || "").split(/\s+/).filter(Boolean);
  return (
    <div
      style={{
        position: "absolute", top, left: (1080 - maxWidth) / 2, width: maxWidth, display: "flex",
        flexWrap: "wrap", justifyContent: "center", gap: `${size * 0.08}px ${size * 0.26}px`, lineHeight: 1.08,
      }}
    >
      {words.map((w, i) => {
        const isAcc = acc.includes(w.toLowerCase().replace(/[^\p{L}\p{M}\p{N}%']/gu, ""));
        if (mode === "slam") {
          const p = spring({ frame: f - delay - i * stagger, fps, config: { damping: 13, stiffness: 170, mass: 0.7 } });
          const col = isAcc ? accentColor : color;
          return (
            <span
              key={i}
              style={{
                display: "inline-block", fontFamily: HEAVY, fontWeight: 900, fontSize: size,
                textTransform: upper ? "uppercase" : "none", color: col, letterSpacing: -1,
                opacity: interpolate(p, [0, 0.3], [0, 1], clamp),
                scale: String(interpolate(p, [0, 1], [2.1, 1])),
                translate: `0px ${interpolate(p, [0, 1], [-30, 0])}px`,
                filter: `blur(${interpolate(p, [0, 0.8], [14, 0], clamp)}px)`,
                textShadow: isAcc ? glow(accentColor, 0.8) : "0 8px 0 rgba(0,0,0,0.45)",
              }}
            >
              {w}
            </span>
          );
        }
        // "rise": each word slides up out of a mask; key words get a marker swipe behind them
        const t0 = delay + i * stagger;
        const p = spring({ frame: f - t0, fps, config: { damping: 16, stiffness: 140, mass: 0.8 } });
        const mk = isAcc ? interpolate(f, [t0 + 8, t0 + 18], [0, 1], { ...clamp, easing: Easing.out(Easing.cubic) }) : 0;
        return (
          <span key={i} style={{ position: "relative", display: "inline-block", overflow: "hidden", padding: `0 ${size * 0.08}px`, margin: `0 -${size * 0.08}px` }}>
            {isAcc ? (
              <span
                style={{
                  position: "absolute", left: 0, right: 0, top: "12%", bottom: "8%", borderRadius: size * 0.12,
                  background: accentColor, transformOrigin: "0% 50%", scale: `${mk} 1`, boxShadow: `0 0 40px ${accentColor}66`,
                }}
              />
            ) : null}
            <span
              style={{
                position: "relative", display: "inline-block", fontFamily: HEAVY, fontWeight: 900, fontSize: size,
                textTransform: upper ? "uppercase" : "none", letterSpacing: -1,
                color: isAcc && mk > 0.5 ? "#0B0B12" : color,
                translate: `0px ${interpolate(p, [0, 1], [size * 1.15, 0])}px`,
                textShadow: isAcc && mk > 0.5 ? "none" : "0 6px 0 rgba(0,0,0,0.45)",
              }}
            >
              {w}
            </span>
          </span>
        );
      })}
    </div>
  );
};

export const Chip: React.FC<{ label: string; color?: string; size?: number; style?: React.CSSProperties }> = ({ label, color = C.blue, size = 42, style }) => (
  <div
    style={{
      display: "inline-flex", alignItems: "center", justifyContent: "center", padding: `${size * 0.42}px ${size * 0.8}px`,
      borderRadius: 999, border: `3px solid ${color}`, background: `linear-gradient(180deg, ${color}38, ${color}12)`,
      color: C.text, fontFamily: HEAVY, fontWeight: 800, fontSize: size, whiteSpace: "nowrap",
      boxShadow: `0 0 30px ${color}55, inset 0 0 20px ${color}30`, ...style,
    }}
  >
    {label}
  </div>
);

/* ---------------- illustrations ---------------- */

export const Mango: React.FC<{ size?: number }> = ({ size = 160 }) => (
  <svg width={size} height={size} viewBox="0 0 200 200" style={{ overflow: "visible" }}>
    <defs>
      <radialGradient id="mg" cx="38%" cy="35%" r="75%">
        <stop offset="0%" stopColor="#FEF08A" />
        <stop offset="45%" stopColor="#FBBF24" />
        <stop offset="80%" stopColor="#F97316" />
        <stop offset="100%" stopColor="#65A30D" />
      </radialGradient>
    </defs>
    <ellipse cx="100" cy="112" rx="70" ry="82" transform="rotate(-24 100 112)" fill="url(#mg)" />
    <ellipse cx="74" cy="82" rx="18" ry="30" transform="rotate(-30 74 82)" fill="#ffffff" opacity="0.35" />
    <path d="M118 34 C 140 6, 178 12, 186 24 C 160 30, 140 40, 122 46 Z" fill="#22C55E" />
    <path d="M112 44 L 120 24" stroke="#4D7C0F" strokeWidth="7" strokeLinecap="round" />
  </svg>
);

export const AICore: React.FC<{ label: string; pulse?: number; size?: number }> = ({ label, pulse = 0, size = 380 }) => {
  const f = useCurrentFrame();
  const r = size / 2;
  return (
    <div style={{ position: "relative", width: size, height: size, scale: String(1 + pulse * 0.12) }}>
      <svg width={size} height={size} viewBox={`0 0 ${size} ${size}`} style={{ position: "absolute", overflow: "visible" }}>
        <defs>
          <radialGradient id="core" cx="50%" cy="50%" r="50%">
            <stop offset="0%" stopColor="#F5F3FF" stopOpacity={0.9} />
            <stop offset="30%" stopColor={C.purple} stopOpacity={0.85} />
            <stop offset="70%" stopColor={C.violet} stopOpacity={0.35} />
            <stop offset="100%" stopColor={C.violet} stopOpacity={0} />
          </radialGradient>
        </defs>
        <circle cx={r} cy={r} r={r * (0.62 + pulse * 0.2)} fill="url(#core)" />
        <g style={{ transformOrigin: `${r}px ${r}px`, rotate: `${f * 1.6}deg` }}>
          <circle cx={r} cy={r} r={r * 0.92} fill="none" stroke={C.purple} strokeWidth={5} strokeDasharray="34 22" opacity={0.9} />
        </g>
        <g style={{ transformOrigin: `${r}px ${r}px`, rotate: `${-f * 2.4}deg` }}>
          <circle cx={r} cy={r} r={r * 0.78} fill="none" stroke={C.blue} strokeWidth={3} strokeDasharray="8 14" opacity={0.8} />
        </g>
        <g style={{ transformOrigin: `${r}px ${r}px`, rotate: `${f * 0.8}deg` }}>
          <circle cx={r} cy={r} r={r * 1.05} fill="none" stroke={C.amber} strokeWidth={3} strokeDasharray="2 30" opacity={0.7} />
        </g>
      </svg>
      <div
        style={{
          position: "absolute", inset: 0, display: "flex", alignItems: "center", justifyContent: "center", textAlign: "center",
          fontFamily: HEAVY, fontWeight: 900, fontSize: size * 0.13, color: "#fff", textTransform: "uppercase",
          textShadow: glow(C.violet, 0.8), padding: size * 0.18, lineHeight: 1.05,
        }}
      >
        {label}
      </div>
    </div>
  );
};

export const Phone: React.FC<{ typed: string; suggestion: string; revealAt: number }> = ({ typed, suggestion, revealAt }) => {
  const f = useCurrentFrame();
  const { fps } = useVideoConfig();
  const chars = Math.floor(interpolate(f, [6, 6 + typed.length * 2.2], [0, typed.length], clamp));
  const sp = spring({ frame: f - revealAt, fps, config: { damping: 11, stiffness: 160 } });
  const pulse = 0.5 + 0.5 * Math.sin((f - revealAt) * 0.35);
  const cursor = Math.floor(f / 8) % 2 === 0;
  const cells = ["okay", suggestion, "soon"];
  return (
    <div
      style={{
        position: "relative", width: 470, height: 760, borderRadius: 74, padding: 16,
        background: "linear-gradient(160deg, #2a3150, #0b1020)", boxShadow: `0 40px 120px #000c, 0 0 0 3px #3b4466, 0 0 80px ${C.violet}40`,
      }}
    >
      <div style={{ position: "relative", width: "100%", height: "100%", borderRadius: 60, overflow: "hidden", background: "linear-gradient(180deg,#0f172a,#111827)" }}>
        <div style={{ position: "absolute", top: 18, left: "50%", translate: "-50% 0", width: 120, height: 32, borderRadius: 20, background: "#000" }} />
        <div style={{ position: "absolute", top: 120, left: 28, padding: "18px 26px", borderRadius: 30, background: "#1f2937", color: C.text, fontFamily: HEAVY, fontWeight: 600, fontSize: 30 }}>
          Where are you?
        </div>
        <div
          style={{
            position: "absolute", bottom: 300, right: 26, padding: "18px 26px", borderRadius: 30, background: "#2563EB",
            color: "#fff", fontFamily: HEAVY, fontWeight: 700, fontSize: 32, minWidth: 60,
          }}
        >
          {typed.slice(0, chars)}
          <span style={{ opacity: cursor ? 1 : 0 }}>|</span>
        </div>
        <div style={{ position: "absolute", bottom: 0, left: 0, right: 0, height: 270, background: "#1e2230" }}>
          <div style={{ display: "flex", height: 92, borderBottom: "2px solid #2d3345" }}>
            {cells.map((c, i) => {
              const mid = i === 1;
              return (
                <div
                  key={i}
                  style={{
                    flex: mid ? 1.7 : 1, display: "flex", alignItems: "center", justifyContent: "center", fontFamily: HEAVY, fontWeight: 800,
                    fontSize: mid ? 28 : 24, whiteSpace: "nowrap", color: mid ? C.amber : C.muted, opacity: mid ? interpolate(sp, [0, 1], [0, 1]) : 0.7,
                    scale: mid ? String(interpolate(sp, [0, 1], [0.4, 1]) * (1 + 0.05 * pulse)) : "1",
                    textShadow: mid ? glow(C.amber, 0.6 + 0.4 * pulse) : "none",
                    borderLeft: i ? "2px solid #2d3345" : "none",
                  }}
                >
                  {c}
                </div>
              );
            })}
          </div>
          <div style={{ display: "grid", gridTemplateColumns: "repeat(10, 1fr)", gap: 8, padding: 14 }}>
            {new Array(30).fill(0).map((_, i) => (
              <div key={i} style={{ height: 40, borderRadius: 8, background: "#363c50" }} />
            ))}
          </div>
        </div>
      </div>
      {/* ring pulses around the suggestion */}
      {[0, 12, 24].map((d, i) => {
        const k = (f - revealAt - d) % 36;
        if (f < revealAt + d) return null;
        return (
          <div
            key={i}
            style={{
              position: "absolute", left: "50%", bottom: 222, width: 200, height: 72, translate: "-50% 0", borderRadius: 40,
              border: `3px solid ${C.amber}`, opacity: interpolate(k, [0, 36], [0.9, 0]), scale: String(interpolate(k, [0, 36], [1, 2.2])),
            }}
          />
        );
      })}
    </div>
  );
};

/* ================= IPL look: team colours, stadium lights, jersey stripes, pitch ================= */

export const IplBackground: React.FC<{ tm: Team }> = ({ tm }) => {
  const f = useCurrentFrame();
  const beam = (side: number, phase: number) => (
    <div
      style={{
        position: "absolute", top: -200, left: side < 0 ? -260 : undefined, right: side > 0 ? -260 : undefined,
        width: 520, height: 2300, transformOrigin: "50% 0%",
        rotate: `${side * (-22 + Math.sin(f * 0.03 + phase) * 10)}deg`,
        background: `linear-gradient(180deg, #ffffff55 0%, ${tm.primary}22 35%, transparent 75%)`,
        filter: "blur(18px)", mixBlendMode: "screen",
      }}
    />
  );
  return (
    <AbsoluteFill style={{ backgroundColor: tm.bg, overflow: "hidden" }}>
      <AbsoluteFill style={{ background: `radial-gradient(ellipse at 50% 30%, ${tm.primary}55 0%, ${tm.bg} 60%, #000 100%)` }} />
      {/* jersey stripes drifting diagonally */}
      <div
        style={{
          position: "absolute", inset: -400, rotate: "-28deg", opacity: 0.09,
          backgroundImage: `repeating-linear-gradient(90deg, ${tm.primary} 0 60px, transparent 60px 130px, ${tm.secondary} 130px 146px, transparent 146px 220px)`,
          backgroundPosition: `${(f * 1.6) % 220}px 0px`,
        }}
      />
      {/* floodlights at the top corners */}
      {beam(-1, 0)}
      {beam(1, 1.7)}
      {[-1, 1].map((s) => (
        <div key={s} style={{ position: "absolute", top: 120, left: s < 0 ? 40 : undefined, right: s > 0 ? 40 : undefined, display: "grid", gridTemplateColumns: "repeat(4, 22px)", gap: 8, opacity: 0.85 }}>
          {new Array(8).fill(0).map((_, i) => (
            <div key={i} style={{ width: 22, height: 22, borderRadius: "50%", background: "#fff", boxShadow: glow("#ffffff", 0.6 + 0.3 * Math.sin(f * 0.2 + i)) }} />
          ))}
        </div>
      ))}
      {/* the pitch, in perspective */}
      <div
        style={{
          position: "absolute", left: 340, width: 400, bottom: -420, height: 1300,
          transform: "perspective(700px) rotateX(66deg)", transformOrigin: "50% 100%",
          background: `linear-gradient(180deg, transparent 0%, #C9A36A55 20%, #C9A36A88 100%)`,
          backgroundImage: `linear-gradient(#ffffffaa 6px, transparent 6px)`, backgroundSize: "100% 260px",
          backgroundPosition: `0px ${(f * 3) % 260}px`, opacity: 0.55,
          WebkitMaskImage: "linear-gradient(to top, black 10%, transparent 85%)", maskImage: "linear-gradient(to top, black 10%, transparent 85%)",
        }}
      />
      <Dust />
      <AbsoluteFill style={{ background: "radial-gradient(ellipse at 50% 42%, transparent 40%, rgba(0,0,0,0.8) 100%)" }} />
    </AbsoluteFill>
  );
};

/* scoreboard HUD: LED panel with the series part and the team on screen */
export const IplHud: React.FC<{ total: number; tm: Team; badge?: string; badgeSub?: string }> = ({ total, tm, badge, badgeSub }) => {
  const f = useCurrentFrame();
  const live = 0.4 + 0.6 * Math.abs(Math.sin(f * 0.12));
  return (
    <AbsoluteFill style={{ pointerEvents: "none" }}>
      <div style={{ position: "absolute", top: 0, left: 0, height: 12, width: "100%", background: "#ffffff14" }} />
      <div style={{ position: "absolute", top: 0, left: 0, height: 12, width: `${interpolate(f, [0, total], [0, 100], clamp)}%`, background: `linear-gradient(90deg, ${tm.secondary}, ${tm.primary})`, boxShadow: glow(tm.primary, 0.5) }} />
      <div style={{ position: "absolute", top: 244, left: 60, display: "flex", alignItems: "stretch", borderRadius: 12, overflow: "hidden", boxShadow: `0 12px 34px #000a, 0 0 0 3px ${tm.primary}` }}>
        <div style={{ background: "#05070D", color: "#FDE68A", fontFamily: "monospace", fontWeight: 900, fontSize: 30, letterSpacing: 4, padding: "10px 18px", display: "flex", alignItems: "center", gap: 12, textShadow: "0 0 10px #FBBF24" }}>
          <div style={{ width: 14, height: 14, borderRadius: "50%", background: "#EF4444", opacity: live, boxShadow: glow("#EF4444", 0.5) }} />
          {badge || "IPL AUCTION"}
        </div>
        <div style={{ background: tm.primary, color: inkOn(tm.primary), fontFamily: HEAVY, fontWeight: 900, fontSize: 30, letterSpacing: 2, padding: "10px 18px", display: "flex", alignItems: "center" }}>
          {tm.code === "IPL" ? badgeSub || "" : tm.code}
        </div>
      </div>
    </AbsoluteFill>
  );
};

/* when the story moves to another team: a jersey-coloured diagonal wipe carrying the team code */
export const TeamWipe: React.FC<{ at: number; tm: Team }> = ({ at, tm }) => {
  const f = useCurrentFrame();
  const t = f - at;
  if (t < -10 || t > 16) return null;
  const x = interpolate(t, [-10, 16], [-1600, 1600], { ...clamp, easing: Easing.inOut(Easing.cubic) });
  return (
    <AbsoluteFill style={{ pointerEvents: "none", overflow: "hidden" }}>
      <div style={{ position: "absolute", top: -300, bottom: -300, left: 0, width: 1500, translate: `${x}px 0px`, rotate: "14deg", display: "flex" }}>
        <div style={{ width: 90, background: tm.secondary }} />
        <div style={{ flex: 1, background: tm.primary, display: "flex", alignItems: "center", justifyContent: "center" }}>
          <div style={{ rotate: "-14deg", fontFamily: HEAVY, fontWeight: 900, fontSize: 300, color: inkOn(tm.primary), letterSpacing: -8, opacity: 0.95 }}>{tm.code}</div>
        </div>
        <div style={{ width: 40, background: tm.secondary }} />
      </div>
    </AbsoluteFill>
  );
};

/* ---------- fancier IPL extras ---------- */

/* gold + team confetti that bursts from a point and falls */
export const ConfettiBurst: React.FC<{ at: number; x: number; y: number; colors: string[]; n?: number }> = ({ at, x, y, colors, n = 120 }) => {
  const f = useCurrentFrame();
  const t = f - at;
  if (t < 0 || t > 75) return null;
  return (
    <AbsoluteFill style={{ pointerEvents: "none" }}>
      {new Array(n).fill(0).map((_, i) => {
        const a = random(`ca${i}`) * Math.PI * 2;
        const v = 18 + random(`cv${i}`) * 30;
        const px = x + Math.cos(a) * v * t * 0.9;
        const py = y + Math.sin(a) * v * t * 0.9 + 0.7 * t * t;
        const w = 18 + random(`cw${i}`) * 22;
        return (
          <div key={i} style={{ position: "absolute", left: px, top: py, width: w, height: w * 0.45, borderRadius: 3,
            background: colors[i % colors.length], rotate: `${t * (8 + random(`cr${i}`) * 20)}deg`, opacity: interpolate(t, [50, 75], [1, 0], clamp) }} />
        );
      })}
    </AbsoluteFill>
  );
};

/* auctioneer's gavel that slams down at `at`, with a shockwave */
export const Gavel: React.FC<{ at: number; x: number; y: number; color: string }> = ({ at, x, y, color }) => {
  const f = useCurrentFrame();
  const t = f - at;
  if (t < -12 || t > 40) return null;
  const rot = interpolate(t, [-12, 0, 4, 8], [-70, 0, -8, 0], clamp);
  const ring = interpolate(t, [0, 22], [0, 1], clamp);
  return (
    <AbsoluteFill style={{ pointerEvents: "none" }}>
      <div style={{ position: "absolute", left: x - 160 * ring - 20, top: y - 50 * ring, width: 40 + 320 * ring, height: 100 * ring, borderRadius: "50%", border: `6px solid ${color}`, opacity: 1 - ring }} />
      <svg width={260} height={260} style={{ position: "absolute", left: x - 40, top: y - 200, rotate: `${rot}deg`, transformOrigin: "40px 200px", filter: "drop-shadow(0 12px 20px #000a)", opacity: interpolate(t, [28, 40], [1, 0], clamp) }}>
        <rect x={30} y={60} width={150} height={16} rx={6} fill="#8B5A2B" transform="rotate(-40 40 200)" />
        <g transform="rotate(-40 40 200) translate(160 30)">
          <rect x={0} y={0} width={46} height={80} rx={10} fill="#6B3E1F" />
          <rect x={-4} y={8} width={54} height={10} rx={4} fill={color} />
          <rect x={-4} y={62} width={54} height={10} rx={4} fill={color} />
        </g>
      </svg>
    </AbsoluteFill>
  );
};

/* a red cricket ball rocketing across with a trail */
export const CricketBall: React.FC<{ at: number }> = ({ at }) => {
  const f = useCurrentFrame();
  const t = f - at;
  if (t < -14 || t > 14) return null;
  const x = interpolate(t, [-14, 14], [-200, 1280], clamp);
  const y = 1050 - Math.sin(interpolate(t, [-14, 14], [0, Math.PI], clamp)) * 420;
  return (
    <AbsoluteFill style={{ pointerEvents: "none" }}>
      {[1, 2, 3, 4, 5].map((k) => (
        <div key={k} style={{ position: "absolute", left: x - k * 38, top: y + k * 6, width: 70, height: 70, borderRadius: "50%", background: "#ffffff", opacity: 0.22 - k * 0.04, filter: "blur(6px)" }} />
      ))}
      <svg width={80} height={80} style={{ position: "absolute", left: x - 40, top: y - 40, rotate: `${t * 40}deg`, filter: "drop-shadow(0 0 18px #ff5a4a)" }}>
        <circle cx={40} cy={40} r={36} fill="#C8102E" />
        <circle cx={30} cy={28} r={12} fill="#ffffff33" />
        <path d="M18 10 Q40 40 18 70 M62 10 Q40 40 62 70" stroke="#F5E6C8" strokeWidth={3} fill="none" strokeDasharray="5 4" />
      </svg>
    </AbsoluteFill>
  );
};

/* a light sheen that sweeps across the headline area at each scene start */
export const Sheen: React.FC<{ at: number[] }> = ({ at }) => {
  const f = useCurrentFrame();
  const a = [...at].reverse().find((x) => f >= x + 8 && f < x + 34);
  if (a === undefined) return null;
  const x = interpolate(f - a - 8, [0, 26], [-500, 1300], clamp);
  return (
    <div style={{ position: "absolute", left: 0, top: 320, width: 1080, height: 260, overflow: "hidden", pointerEvents: "none", mixBlendMode: "overlay" }}>
      <div style={{ position: "absolute", top: -100, left: x, width: 180, height: 460, rotate: "20deg", background: "linear-gradient(90deg, transparent, #ffffffee, transparent)" }} />
    </div>
  );
};

/* sparks rising from the bottom in team colours */
export const Sparks: React.FC<{ colors: string[] }> = ({ colors }) => {
  const f = useCurrentFrame();
  return (
    <AbsoluteFill style={{ pointerEvents: "none" }}>
      {new Array(26).fill(0).map((_, i) => {
        const sp = 2 + random(`sp${i}`) * 4;
        const y = 1920 - ((f * sp + random(`sy${i}`) * 1920) % 2100);
        const x = random(`sx${i}`) * 1080 + Math.sin(f * 0.05 + i) * 30;
        const s = 4 + random(`ss${i}`) * 6;
        const c = colors[i % colors.length];
        return <div key={i} style={{ position: "absolute", left: x, top: y, width: s, height: s, borderRadius: "50%", background: c, boxShadow: glow(c, 0.5), opacity: 0.75 }} />;
      })}
    </AbsoluteFill>
  );
};

/* broadcast ticker between the content and the captions */
export const Ticker: React.FC<{ text: string; tm: Team }> = ({ text, tm }) => {
  const f = useCurrentFrame();
  const item = `${text}   ●   `;
  const full = item.repeat(6);
  const shift = (f * 4) % (item.length * 19);
  return (
    <div style={{ position: "absolute", top: 1098, left: 0, right: 0, height: 40, display: "flex", alignItems: "center", overflow: "hidden", background: "#05070Dcc", borderTop: `2px solid ${tm.primary}`, borderBottom: `2px solid ${tm.primary}` }}>
      <div style={{ background: tm.primary, color: inkOn(tm.primary), fontFamily: HEAVY, fontWeight: 900, fontSize: 22, letterSpacing: 2, padding: "0 16px", height: "100%", display: "flex", alignItems: "center", zIndex: 2 }}>LIVE</div>
      <div style={{ whiteSpace: "nowrap", fontFamily: "monospace", fontWeight: 900, fontSize: 24, color: "#FDE68A", letterSpacing: 1, translate: `${-shift}px 0px` }}>{full}</div>
    </div>
  );
};
