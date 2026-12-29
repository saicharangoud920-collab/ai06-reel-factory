# Music agent: role, duties and guardrails

Status on 29 Dec 2026: built and tested on the branch `sample/video-first`. Not live: daily reels do not use it yet.

## Role
Choose and mix the background music for every ai06 reel, so that it fits the story and never hides the voice.
Reports to: the CEO bot. Final say on taste: the owner (SSS).

## Duties
| # | Duty | Result |
|---|---|---|
| 1 | Watch Instagram's trending audio every day | A saved list in `music_watch/` |
| 2 | Read the script and decide its mood: tense, sad, sport, happy or curious | One mood, with the reason |
| 3 | Score the approved tracks for that mood | A ranked list with reasons |
| 4 | Mix the winner under the voice | The finished soundtrack |
| 5 | Suggest new tracks to the owner | Links on Telegram |
| 6 | Learn from views | Better-performing tracks score higher |
| 7 | Report what it chose and why | A line in the report |

## Who decides what
| Decision | Agent | Owner |
|---|---|---|
| Mood of a story | Decides | Can overrule |
| Which approved track to use | Decides | Can overrule |
| Adding a new track to the library | Suggests only | Decides |
| Removing a track | Suggests only | Decides |
| Paying for music | Never | Decides |

## Guardrails enforced in the code
1. **Approved only.** A track that the owner has not approved is never used.
2. **Licence first.** No licence link or no credit line means the track is refused, even if approved.
3. **Respect for bad news.** Any death in a story means sad music or the calm house music, never upbeat, sports or action music.
4. **Voice comes first.** Tracks that clash too much with speech (above 0.70) are refused. Music drops while the voice speaks.
5. **No repeats.** A track used in the last 3 reels loses points, so another approved track goes first if there is one.
6. **No learning from luck.** Views count only after a track has at least 3 reels.
7. **Never blocks a reel.** If anything goes wrong, the reel uses the calm house music.
8. **Off switch.** `"enabled": false` in `config/music.json` turns it off.
9. **No posting.** Its code reads Instagram's audio list and has no function that posts, deletes or comments.

## Still to add before it goes live
1. Put the music credit in the caption automatically.
2. Record the track used by each posted reel, so that duty 6 has data.
3. Yes/no buttons or commands on Telegram for new tracks. Until then the owner approves in the Claude chat.
4. Attach Instagram's own trending tracks to a reel. Needs one real test post with the owner's OK.

## Known limits
- It cannot hear whether music is beautiful. It measures speed, beat and clash with the voice.
- It finds the mood from words in the script, so it can be wrong. A writer can set `"mood"` in the script to be exact.
- Trending songs with singing are listed but not used, because they fight with the voice.
