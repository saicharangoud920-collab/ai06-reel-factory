# ai06 reel script format (for the weekly Claude writer)

Each reel is one file: `reels/dayNNN-am.json` or `reels/dayNNN-pm.json` (NNN = 3-digit day).
The topic, level and format for each id are fixed in `reels/curriculum.json`; never change topics
or reuse an analogy/example already used in an earlier `reels/*.json` file.

Write in the **ai06-reel-teacher** style (SSS teacher, one idea, Indian everyday analogy, real
example, no unexplained jargon, Day N series, cliffhanger to the next reel). Do **not** add the
signature line or an `sss_end` scene: the factory appends "See it. Simplify it. Solve it. That's SSS." itself.

## Two kinds of reel (from Day 4)
- **pm = the learning series.** Topics come from `reels/curriculum.json` in order; never change them.
  Written weekly by the Sunday task.
- **am = trending / AI news, written nightly by the Researcher.** It picks the best AI story or trend of the
  last 24-48 h and explains it in the same SSS style (what happened, how it works, why it matters to an
  ordinary Indian viewer). Level `"Trending"`, format `"Trending explained"`. Its recap says
  "Tonight: <that day's pm topic>". It adds a `research` object:
  `{"trend": "...", "why": "one line shown on Telegram", "sources": ["primary URL", ...]}`.
  Facts must come from a primary or reputable source fetched that night; no rumours, no fear-mongering,
  say "not confirmed" when it isn't.
- **Spares:** `reels/spare/*.json` hold 2-3 evergreen am scripts (e.g. "an AI tool you should know").
  If no am script exists at 2 AM, the planner promotes the oldest spare. Their recap `next` is
  "Tonight: the next lesson". The Researcher keeps at least 2 spares.

## Hard rules (the validator rejects anything else)
- Total `voice` across scenes: **150-220 words** (aim ~165; Ryan speaks ~2.4 words/s → 65-85 s).
- 5-9 scenes; first scene `hook`, last scene `recap` whose `next` teases the next reel: an **am** reel says "Tonight: ..." (the pm reel is the same day), a **pm** reel says "Tomorrow: ...". Same in the voice.
- Every scene: `template`, `voice` (what Ryan says), `params`.
- On-screen text (headline, title, label, chips) must be SHORT: titles ≤ 5 words, chips ≤ 3 words.
- `voice` should contain the cue words the animation syncs to (see each template).
- Run `python -m factory.render reels/<id>.json --check-only` and fix until it prints OK.

## Top-level fields
```json
{
  "id": "day002-pm", "day": 2, "slot": "pm", "level": "1 Basics",
  "title": "What is data, and why AI is hungry for it", "format": "Daily-life analogy",
  "highlights": ["data", "patterns"],           // words shown in blue in captions
  "scenes": [ ... ],
  "caption": "Day 2: ... \n\n(3-line summary)\n\n(question for comments) 👇\n\nFollow for Day 3. See it. Simplify it. Solve it. That's SSS.",
  "hashtags": ["#ai", "#topic1", "#topic2", "#learnai"]   // 3-5 total
}
```

## Visual variety (editing v2)
- Never use the same template in two scenes in a row (the checker warns).
- Use at least 4 different templates per reel; reach for the newer ones (timeline, counter, chat, mythfact) when they fit the idea.
- Trending reels (level "Trending") get the news look automatically (red AI NEWS badge, BREAKING strap with the source domain from `research.sources[0]`, broadcast backdrop).
- On-screen text sits in the safe zone automatically; keep labels short so nothing wraps into 4+ lines.

## Templates and params
| template | what viewers see | params | voice cue |
|---|---|---|---|
| `hook` | Headline slams in; optional phone mockup predicting text; sub chip | `headline` (≤6 words, a question or shock), `accent` (words to glow), `sub` (≤4 words), optional `phone`: `{typed, suggestion}` | the word **"before"** triggers the phone suggestion |
| `statement` | Headline + up to 4 chips sliding in | `headline`, `lines` [≤4 short], `accent`: blue/purple/amber/green/red, `accentWords` | — |
| `flow` | Inputs fly into a glowing AI core; answer card bursts out | `title` (≤5 words), `accent`, `inputs` [3-6 short labels; use "mango" to draw a mango], `box` (core label ≤2 words), `output` (≤4 words) | answer appears ~60% through |
| `steps` | 2-4 numbered cards landing in sync | `title`, `accent`, `steps` [≤4, each ≤4 words] | say **"one", "two", "three"** (or first/second/third) |
| `grid` | A photo is scanned and dissolves into flickering numbers | `label` (≤5 words), `accent` | word starting **"number"** triggers the dissolve |
| `network` | Signals race through a neural network | `label`, `accent`, `layers` e.g. [4,6,6,2], `outputs` e.g. ["Cat","Dog"] (first = winner) | — |
| `dial` | Suspense "??", then the % counts up and a stamp slams | `label`, `accent`, `value` 0-100, `verdict` (≤2 words), `subject` (optional, "mango" draws one) | say the number as words, e.g. **"ninety two percent"** |
| `compare` | X vs Y columns | `left`/`right`: `{title, points[≤4 short]}` | — |
| `timeline` | Years light up along a glowing rail | `title`, `accent`, `events` [≤4 `{year, label}`; year ≤6 chars, label ≤4 words] | spread evenly across the scene |
| `counter` | A giant number races up and lands with a hit | `label` (≤5 words), `value` (number), optional `prefix`/`suffix` (e.g. "₹", "%", "+"), `sub` (≤4 words) | say the number, e.g. **"one lakh"**, "ninety", "2 crore" |
| `chat` | A chat with the AI: bubbles, typing dots | optional `title`, `messages` [≤4 `{from: "user"|"ai", text ≤8 words}`] | spread evenly |
| `mythfact` | MYTH card gets stamped BUSTED, FACT card slides in | `myth` (≤6 words), `fact` (≤8 words) | say **"actually"**, "truth", "fact" or "but" when the fact lands |
| `recap` | Check mark, one-line summary, next-lesson card | `text` (≤7 words), `accent`, `next` ("Tomorrow: ...") | word **"tomorrow"** brings the card |

Optional per scene: `"highlight": ["word"]`, `"pause_after": 0.5` (seconds of extra hold).
Optional top-level: `"first_comment": "..."`, a conversation-starting question the channel posts as its own first comment (default: the caption's question).

## Plain words + a real example (mandatory)
- Every reel SHOWS one concrete everyday example on screen, not just mentions it: e.g. "you pay Rs 20 for chai on UPI"
  drawn as a flow (Rs 20 -> lock -> gibberish), with a real-feeling name or place. If the hook mentions something
  (UPI, WhatsApp, a phone feature), a scene must show it working.
- No jargon: explain every technical word in plain words in the same sentence, or replace it
  ("post-quantum locks, meaning stronger new locks"). Say "the company behind ChatGPT" before "OpenAI".
- Mom test: before saving, reread every line as a non-tech viewer and rewrite anything they wouldn't get.
- Write "Rs" in on-screen text, not the rupee symbol (the font may not have it).

## Growth toolkit (tools/ig, MIT, from instagram-agent-skill) - use on every script
1. **Hook:** read `tools/ig/hooks.json` (26 formulas). Write 3 hook lines from 3 DIFFERENT formulas,
   one per line in a temp file, and run `python3 -I tools/ig/hookscore.py <file>`. Use the top one as the
   first sentence of the hook scene's voice. It must score **50 or more**; if none does, write 3 more.
   Concrete beats vague: a number or a name, and a stake for the viewer. Never invent facts to score higher.
2. **Loop:** the last line echoes one word from the hook.
3. **Caption:** line 1 (first 125 characters) carries the topic in words people would search
   (e.g. "AI news", "machine learning"), no emoji as the first character. One ask only
   (the comment question; "Follow for ..." at the end is fine). No links.
4. **Hashtags: 3-5 specific topic labels** (Instagram counts at most 5 since Dec 2025); no #viral/#fyp.
5. Run `python3 -I tools/ig/humanize.py --json -` on the caption and keep the cleaned text, then
   `python3 -I tools/ig/caption.py <caption+hashtags file> --keywords "<2 search terms>"` until VERDICT READY.
6. On-screen text and captions stay inside Instagram's safe zone (1080x1920: y 230-1440, right 230 px clear).

## Growth goal
The channel aims for 500K views per reel. Write for shares and saves: a scroll-stopping first 2 seconds, one surprising, shareable insight, and a caption with a question plus a share prompt. Honest methods only: no clickbait the reel doesn't deliver, no fake engagement.

Colour language: data = blue, the AI = purple, answers = amber, right = green, wrong = red.

See `reels/day001-am.json` for a complete, approved example.


## accent values
`accent` is always a list of words to highlight (e.g. `["record"]`). Only the `statement` template takes a colour name in `accent` (red, amber, green, blue, purple) and its highlighted words in `accentWords`. A colour name anywhere else used to crash the render; the renderer now drops it.
