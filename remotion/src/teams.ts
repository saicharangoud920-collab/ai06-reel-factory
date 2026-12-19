// IPL team palettes for the "ipl" look. Colours only: no logos.
// bg = dark tint for the backdrop, primary = vivid accent, secondary = second accent.
export type Team = { code: string; name: string; bg: string; primary: string; secondary: string; pop?: string };
// pop = text/pill accent when the primary is too close to the backdrop

export const TEAMS: Record<string, Team> = {
  IPL: { code: "IPL", name: "IPL Auction", bg: "#0B0B10", primary: "#F2B705", secondary: "#E5E7EB" },
  NEWS: { code: "NEWS", name: "Trending", bg: "#140608", primary: "#E11D2E", secondary: "#F5F5F5", pop: "#FF4651" },
  IND: { code: "INDIA", name: "India", bg: "#0B1A2E", primary: "#FF9933", secondary: "#2EA043" },
  MI: { code: "MI", name: "Mumbai Indians", bg: "#002260", primary: "#1E6FE0", secondary: "#D1AB3E", pop: "#F2C94C" },
  CSK: { code: "CSK", name: "Chennai Super Kings", bg: "#14254F", primary: "#FDB913", secondary: "#2E6BD8" },
  RCB: { code: "RCB", name: "Royal Challengers", bg: "#1C0709", primary: "#E0242B", secondary: "#C9A54A" },
  KKR: { code: "KKR", name: "Kolkata Knight Riders", bg: "#1E1036", primary: "#8E5BD6", secondary: "#E0C25A", pop: "#E0C25A" },
  DC: { code: "DC", name: "Delhi Capitals", bg: "#0A1C4A", primary: "#2F6BE0", secondary: "#EF2B35", pop: "#FF4B55" },
  PBKS: { code: "PBKS", name: "Punjab Kings", bg: "#2A0608", primary: "#E8303F", secondary: "#C0C3C7" },
  RR: { code: "RR", name: "Rajasthan Royals", bg: "#1C0B30", primary: "#EC1C8C", secondary: "#3D6BE0" },
  SRH: { code: "SRH", name: "Sunrisers Hyderabad", bg: "#1C0D05", primary: "#F7701F", secondary: "#FFC93C" },
  GT: { code: "GT", name: "Gujarat Titans", bg: "#0C1430", primary: "#D8B867", secondary: "#7FA6E8" },
  LSG: { code: "LSG", name: "Lucknow Super Giants", bg: "#062042", primary: "#2AB4E8", secondary: "#F28B00" },
};

export const team = (code?: string): Team => TEAMS[(code || "IPL").toUpperCase()] || TEAMS.IPL;

// readable text on a coloured pill
export const inkOn = (hex: string) => {
  const n = parseInt(hex.slice(1), 16);
  const [r, g, b] = [(n >> 16) & 255, (n >> 8) & 255, n & 255];
  return 0.299 * r + 0.587 * g + 0.114 * b > 150 ? "#0B0B12" : "#FFFFFF";
};

export const mix = (a: string, b: string, t: number) => {
  const pa = parseInt(a.slice(1), 16), pb = parseInt(b.slice(1), 16);
  const ch = (s: number) => Math.round(((pa >> s) & 255) * (1 - t) + ((pb >> s) & 255) * t);
  return "#" + ((1 << 24) + (ch(16) << 16) + (ch(8) << 8) + ch(0)).toString(16).slice(1);
};
