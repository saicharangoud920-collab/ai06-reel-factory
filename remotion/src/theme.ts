import { loadFont } from "@remotion/google-fonts/Montserrat";

export const { fontFamily: HEAVY } = loadFont("normal", {
  weights: ["600", "700", "800", "900"],
  subsets: ["latin"],
});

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
};

export const clamp = { extrapolateLeft: "clamp", extrapolateRight: "clamp" } as const;

export const glow = (color: string, a = 1) =>
  `0 0 ${18 * a}px ${color}cc, 0 0 ${48 * a}px ${color}66, 0 0 ${96 * a}px ${color}33`;
