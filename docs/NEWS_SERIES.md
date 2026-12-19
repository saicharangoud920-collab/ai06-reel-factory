# Trending news series (extra reels on @ai_engineer06)

Two reels a day: 08:00 and 20:00 IST. Topics: ALL kinds of news people in India are talking about:
national news, world news, politics (neutral), business and money, tech and gadgets, science and space, jobs and exams,
weather, health, cricket and other sports, films and entertainment, viral moments.
Every story comes from news sites fetched a few hours before posting. The AI reels (9 AM, 7 PM) and the
IPL series (11, 14, 16, 18) are separate flows and are never touched by this series.

## How it runs
- A scheduled writer runs at about 05:15 IST (for 08:00) and 17:15 IST (for 20:00).
- It writes `reels/extra/news-YYYYMMDD-am.json` or `-pm.json`, appends `{"id", "at"}` to `config/extras.json`,
  pushes, then starts `render.yml` for that file and waits until the mp4 is on the previews branch.
- `post.yml` posts it at its time (crons at 08:00/20:00 IST plus the every-3-hours fallback). Ids starting
  with `news-` are skipped by the 2 AM planner because their writer renders them.
- `reels/extra/news-topics.md` logs every story (date, id, one line) so nothing repeats.

## Picking the story: go for views
The goal is views. Pick the story people are talking about RIGHT NOW, not the most "important" one.
NEVER pick a story because it is safe, serious or easy to illustrate. Always take the #1 most-trending story
that passes the skip list below, even if it is gossip-y, a viral moment, a celebrity's public news or a
cricket controversy. Dry policy/economy stories (trade deals, GDP, RBI notes) only win if they are
genuinely the top trend that day. If the top trend fails the skip list, take the next one down.
1. Check what is trending first, then confirm with news sites:
   - Google Trends India "Trending now" (trends.google.com/trending?geo=IN), Google News India top stories,
     X/Twitter India trending topics (via news coverage of "trending on X"), YouTube India trending,
     the "most read" / "trending" boxes on Times of India, NDTV, India Today, Hindustan Times, News18.
   - Every topic is open and none gets a head start. Examples: big national and world events, tech and phone launches,
     space missions, cricket moments, big film releases and box office numbers,
     OTT releases, celebrity weddings/announcements (public news only), viral moments, gadget launches,
     prices people pay (petrol, gold, phones, tickets), weather shocks (cold wave, fog, flights cancelled),
     money changes (tax, UPI, salaries, bank rules), exam/job news for students.
2. Score each candidate 0-3 on: (a) how many outlets/trends carry it in the last 12 h, (b) does it touch the
   viewer's money, phone, plans or favourite team/star, (c) is there a surprising number or twist,
   (d) can a 20-year-old explain it to a friend in one line. Take the highest total. Break ties toward
   a different topic from the last two reels in news-topics.md, so the feed covers all kinds of news.
3. Angle it for the viewer: lead with what it means for YOU, the shock number, or the twist; then the facts.
   The hook must work with the sound off (the on-screen headline carries it).
- Never chase views with falsehoods: no clickbait the facts don't back, no rumours, no "leaked" claims.
- Skip: graphic crime or violence details, suicides, sexual crimes, communal or caste conflict, unverified
  rumours, anything about minors, ongoing court cases' allegations as fact. For politics and elections,
  report only verified facts and both sides' positions; never take a side.
- Every number, name and claim must come from at least one fetched source (two for anything surprising).
  Say "reportedly" for reports. Never invent quotes.
- Caption: put 1-2 searchable keywords of the story in the first line (people search Instagram), add the
  story's own trending hashtag if one exists (max 5 hashtags total).

## Script format
Same as docs/SCRIPT_FORMAT.md (Ryan voice, 150-220 words, 5-7 scenes, ≤5 hashtags, check-only must pass) and
reels/samples/draft-news-sample.json as the model:

```
"slot": "extra", "level": "Trending", "look": "ipl", "team": "NEWS",
"badge": "TRENDING", "badge_sub": "INDIA" | "SPORTS" | "FILMS",
"strap": "BIG NEWS", "format": "Trending news",
"ticker": "<4-5 key facts separated by   ●   >",
"research": {"why": "...", "sources": ["https://...", "https://..."]}
```

- Scene `team`: NEWS (red/white) for general scenes, IND (saffron/green) for India-pride or national
  scenes, IPL team codes for cricket teams.
- Use 2 or 3 `footage` scenes per reel: free real video behind the story. Params: `query` (2-3 plain words of what to film:
  places, objects, generic scenes, e.g. "cinema hall", "cricket stadium", "Mumbai traffic"), `label` (≤ 24 chars), `accent`, `stat`, `tag`. If no free video is
  found the renderer uses a free photo, then a text card.
- Footage and photos are of PLACES and THINGS or generic scenes (a port, a stadium, a city at night, a
  hospital corridor, rain on a street). NEVER a real named person: no politicians, celebrities, players,
  victims or accused. Never footage or clips from news channels or films.
- Other templates: hook, counter (prices/money only), statement, steps, compare, timeline, mythfact,
  dial (with `tag`), recap. No `grid`/`network`.
- Hook: 5-12 words, addresses "you", payload first, hookscore ≥ 50. Caption: first line = headline, one
  "Tell me: ...?" ask ending 👇, caption lint VERDICT READY. Hashtags: #indianews #trending + 1-3 topic tags.
- compare: column titles ≤ 10 characters (they sit beside the VS badge).
- recap.next: the next news reel's time ("Next news: 8 PM").
