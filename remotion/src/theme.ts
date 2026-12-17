import { loadFont } from "@remotion/google-fonts/Montserrat";
import { loadFont as loadDeva } from "@remotion/google-fonts/NotoSansDevanagari";

const { fontFamily: MONT } = loadFont("normal", {
  weights: ["600", "700", "800", "900"],
  subsets: ["latin"],
});
const { fontFamily: DEVA } = loadDeva("normal", { weights: ["700", "800", "900"], subsets: ["devanagari"] });
// Latin text uses Montserrat; Hindi letters fall back to Noto Sans Devanagari
export const HEAVY = `${MONT}, ${DEVA}`;

// ai06 colour language: data = blue, the AI = purple, answers = amber, right = green, wrong = red
export const C = {
  bg: "#060913",
  panel: "#0E1428",
  line: "#1C2541",
  text: "#F8FAFC",
  muted: "#94A3B8",
  blue: "#38BDF8",
  purple: "#A78BFA",
  violet: "#7C3AED",
  amber: "#FBBF24",
  orange: "#F59E0B",
  green: "#34D399",
  red: "#F87171",
  news: "#EF4444",
  doc: "#F5B841",
  blueprint: "#0B2545",
};

// Instagram covers the top bar, the caption/username strip and the right action rail.
// Everything important lives inside SAFE; captions live in the CAPTION band.
export const SAFE = { top: 240, contentBottom: 1150, bottom: 1430, left: 60, right: 850 };
export const CAPTION = { top: 1190, bottom: 1420, left: 60, right: 850 };

export type Look = "class" | "news" | "doc" | "ipl";

export const clamp = { extrapolateLeft: "clamp", extrapolateRight: "clamp" } as const;

export const glow = (color: string, a = 1) =>
  `0 0 ${18 * a}px ${color}cc, 0 0 ${48 * a}px ${color}66, 0 0 ${96 * a}px ${color}33`;

export const ACCENTS: Record<string, string> = { blue: C.blue, purple: C.purple, amber: C.amber, green: C.green, red: C.red };
