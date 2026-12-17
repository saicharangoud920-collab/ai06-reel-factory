// All times are in frames (30 fps). Scene word times are local to the scene.
export type Word = { t: string; s: number; e: number; hl?: boolean };

export type SceneData = {
  template: string;
  params: Record<string, any>;
  from: number;
  dur: number;
  audio: string;
  audioFrom: number;
  words: Word[];
  cues: Record<string, any>;
  team?: string; // ipl look: team whose colours this scene wears
};

export type Sfx = { src: string; at: number; vol: number };

export type ReelProps = {
  id: string;
  day: number;
  total: number;
  scenes: SceneData[];
  words: Word[]; // global timeline, for captions + music ducking
  sfx: Sfx[];
  music: string | null;
  look?: "class" | "news" | "doc" | "ipl";
  source?: string; // e.g. "openai.com", shown on news reels
  badge?: string; // news badge text, default "AI NEWS"
  badgeSub?: string; // text after the badge, default "DAY n"
  strap?: string; // hook strap word, default "BREAKING"
};
