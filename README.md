# ai06 reel factory by SSS

Turns a reel script (JSON) into a finished Instagram reel for **@ai_engineer06**:
animated graphics (Manim), Ryan's voice (free Edge TTS), synced captions, calm
background music and the SSS end card — *See it. Simplify it. Solve it. That's SSS.*

Runs free on GitHub Actions (4 CPU, 16 GB). The Oracle Micro server running n8n
only sends scripts in and posts the finished videos.

## How a reel is made

```
script JSON ─► validate (150-220 words, known templates)
            ─► per scene: Ryan voice (edge-tts) + word timings
            ─► per scene: Manim template rendered to exactly the narration length
            ─► join scenes + narration ─► captions (amber highlights) ─► music ─► loudness
            ─► quality gate (1080x1920, H.264, 60-90 s, <100 MB) ─► reel.mp4, thumb.jpg, report.json
```

## Animation templates (`factory/templates.py`)

| template | shows | params |
|---|---|---|
| `hook` | Big bold headline that pops | `headline`, `sub` |
| `statement` | Headline + up to 4 point chips | `headline`, `lines`, `accent` |
| `flow` | Inputs fly into the AI box, an answer comes out | `inputs`, `box`, `output` |
| `steps` | 3-4 numbered steps revealed in sync | `steps` |
| `grid` | Things turning into numbers | `label`, `rows`, `cols` |
| `network` | Neural network lighting up layer by layer | `layers`, `label` |
| `dial` | Confidence meter counting up after a pause | `value`, `label`, `verdict`, `pause` |
| `compare` | X vs Y side by side | `left{title,points}`, `right{title,points}` |
| `recap` | ✓ one-line summary + tomorrow's teaser | `text`, `next` |
| `sss_end` | Signature end card (added automatically) | — |

Colour language: data = blue, the AI = purple, answers = amber, wrong = red, right = green.

## Run it

- **From GitHub:** Actions → *Render reel* → *Run workflow* → `reels/day001-am.json`.
  The finished reel appears under the run's **Artifacts**.
- **From n8n:** `POST https://api.github.com/repos/<you>/ai06-reel-factory/dispatches`
  with `{"event_type":"render","client_payload":{"script":{...}}}`.
- **Locally:** `pip install -r requirements.txt` then `python -m factory.render reels/day001-am.json`.

## Secrets (Settings → Secrets and variables → Actions)

| secret | what | needed for |
|---|---|---|
| `MICRO_HOST` | Micro server IP | copying finished reels to the server |
| `MICRO_SSH_KEY` | private key for `ubuntu@MICRO_HOST` | same |
| `N8N_WEBHOOK_URL` | n8n webhook that receives each report | CEO bot / Telegram updates |

All three are optional for the first test: without them the reel is still rendered
and downloadable from the run's artifacts.

## Running the channel (all automatic, all free)

| When (IST) | Workflow | What happens |
|---|---|---|
| Sunday ~1 AM | Claude scheduled task | Writes the next 14 scripts into `reels/` (format: `docs/SCRIPT_FORMAT.md`) and a weekly `notes/strategy.md` |
| 2:00 AM daily | `daily.yml` | Renders today's two reels; each finished reel is sent to Telegram |
| 9:00 AM / 7:00 PM | `post.yml` | Posts the reel to Instagram (direct upload, no public hosting needed) |
| every 3 h | `post.yml` | Answers Telegram commands |
| 9:30 PM | `report.yml` | CEO report on Telegram; stats saved to `stats/` |

Schedule and start date: `config/schedule.json`. Live state (approvals, posted reels): `state/state.json`.

Telegram commands: `/approve [id]` · `/status` · `/pause` · `/resume` · `/auto` (stop asking) · `/manual` (ask again).
Commands are read at the next run (within 3 hours, or at posting time).

Secrets needed: `IG_TOKEN`, `IG_USER_ID`, `TELEGRAM_BOT_TOKEN`, `TELEGRAM_CHAT_ID`. Optional: `PIXABAY_API_KEY` (free stock video for footage scenes).
