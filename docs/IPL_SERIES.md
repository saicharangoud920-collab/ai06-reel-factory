# IPL series (extra reels on @ai_engineer06)

Runs from 17 Dec 2026 until the day before IPL 2027 starts. The BCCI told franchises on 15 Dec 2026 that the
season runs 27 March to 30 May 2027, so the last reels go out on 26 March 2027 (follow any later official change). Two reels a day at 11:00 and 16:00 IST (cut from four on 29 Dec 2026: fewer, stronger reels). The 9 AM and 7 PM AI reels
are a separate flow and are never touched by this series. The series stops on the first match day.

## How it runs
- `config/extras.json` lists every extra reel: `{"id": "ipl-009", "at": "2026-12-19T11:00"}` (IST, no offset).
- Nightly at 2 AM IST, `daily.yml` (ops/plan.py) renders every extra whose `at` date is today.
- `post.yml` posts each extra when its time comes (crons at 11/14/16/18 IST plus every 3 hours as a
  fallback). It never posts the same id twice (state/state.json "posted").
- Scripts live in `reels/extra/<id>.json`. Ids are `ipl-` plus 3 digits, counting on from the last one.
- `reels/extra/topics.md` logs every topic used (date, id, one line). Read it before writing so nothing repeats.

## Script format
Same as docs/SCRIPT_FORMAT.md (Ryan voice, 150-220 words, 4-7 scenes, ≤5 hashtags, `python -m factory.render
<file> --check-only` must pass), plus these fields. Copy reels/extra/ipl-05.json as the model.

```
"slot": "extra", "level": "Trending", "look": "ipl",
"badge": "IPL 2027", "badge_sub": "<N> DAYS TO GO",   # days until the opening match
"strap": "IPL", "format": "IPL series",
"ticker": "<one line of key facts for the LIVE ticker, items separated by   ●   >",
"research": {"why": "...", "sources": ["https://..."]}
```

- `look: "ipl"` = team-colour edit. Every scene gets `"team"`: one of MI CSK RCB KKR DC PBKS RR SRH GT LSG,
  or IPL for neutral scenes (black and gold). The scene wears the colours of the team its voice talks about.
- `compare` scenes about two teams: `"team": "IPL"` and params `leftColor` / `rightColor` set to the team codes.
- `counter` scenes in this look show a red SOLD! stamp. Use counter only for prices/buys; for other numbers
  use `dial` (with `tag`), `statement` or `steps`.
- `dial` needs a short `tag` (e.g. "SQUAD"), or it shows a default label.
- Allowed templates: hook, counter, statement, steps, compare, timeline, mythfact, dial, chat, recap, photo.
  Never `grid`, `network` (AI visuals), never logos.
- Real photos: use 1 or 2 `photo` scenes per reel (not in every reel's hook). Params: `query` (what to find on
  Wikimedia Commons), `label` (headline, ≤ 24 chars), `accent`, `stat` (short pill), `tag` (e.g. "HOME GROUND").
  Photos must be of PLACES and THINGS only: stadiums, grounds under lights, crowds seen from far away, the
  pitch, cities. NEVER a person: no players, coaches, owners or officials, even if a free photo exists.
  The renderer skips person-looking files and falls back to a text card if nothing free is found.
  Good queries (home grounds): MI "Wankhede Stadium Mumbai" · CSK "Chepauk stadium Chennai" ·
  RCB "Chinnaswamy Stadium" · KKR "Eden Gardens Kolkata stadium" · DC "Arun Jaitley Stadium Delhi" ·
  PBKS "PCA Stadium Mohali" · RR "Sawai Mansingh Stadium Jaipur" · SRH "Rajiv Gandhi International Cricket Stadium" ·
  GT "Narendra Modi Stadium Ahmedabad" · LSG "Ekana Cricket Stadium Lucknow". Others: "cricket stadium floodlights
  night", "cricket pitch", "cricket ball", "cricket bat".
- `recap.text` ≤ 30 characters; `recap.next` names the next reel's time and topic.
- Hook voice 5-12 words, addresses "you", payload first. `python tools/ig/hookscore.py --hook "..."` ≥ 50.
- Caption: first line is the title; exactly one ask, phrased "Tell me: ...?" ending with 👇;
  `python tools/ig/caption.py` VERDICT READY. Hashtags: #ipl2027 #ipl #cricket plus 2 topic tags (e.g. #csk #iplauction).
- Numbers in the voice are written in words ("nineteen crore seventy five lakh"); on screen use ₹ and Cr.

## What to post (pick the 2 strongest for each day; captains, team stories, Dhoni and big-name angles got the most views)
1. 11:00 the freshest real IPL news of the last 24-48 h (injuries, replacements, captains, schedule,
   venue, rule changes, coach changes, retirements, trades). If there is no real news, use slot 4's type.
2. 16:00 a team deep-dive or the best of: an explainer, history or numbers: one franchise's squad after the auction, best XI, strengths, gaps (rotate all 10).
   (other ideas) an explainer or insight fans don't know (rules like the ₹18 Cr overseas cap, impact player,
   RTM, purse maths, how the schedule is made, how a player is "uncapped").
   (other ideas) history or numbers: records, legends, "this day in IPL", head-to-heads, 20 seasons of IPL.
Facts must come from sources fetched that night; give only what they support. Say "reportedly" for reports.
Opinions are allowed only as "My take:" and must be fair to every team.
