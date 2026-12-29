#!/usr/bin/env python3
"""Log how many tokens this Claude session used, from its own session log.

Usage: python3 ops/token_usage.py <routine-name>
Reads the newest ~/.claude/projects/*/*.jsonl, sums the usage of every model call,
counts the tools used, and appends one entry to stats/usage/<IST date>.json.
"""
import datetime as dt
import glob
import json
import os
import sys

name = sys.argv[1] if len(sys.argv) > 1 else "unknown"
logs = sorted(glob.glob(os.path.expanduser("~/.claude/projects/*/*.jsonl")), key=os.path.getmtime)
if not logs:
    sys.exit("no session log found")
calls, tools = {}, {}
for line in open(logs[-1]):
    try:
        d = json.loads(line)
    except ValueError:
        continue
    m = d.get("message")
    if d.get("type") != "assistant" or not isinstance(m, dict) or not m.get("usage"):
        continue
    calls[m.get("id")] = (d.get("timestamp"), m["usage"], m.get("model"))
    for c in m.get("content") or []:
        if isinstance(c, dict) and c.get("type") == "tool_use":
            tools[c["name"]] = tools.get(c["name"], 0) + 1
keys = ["input_tokens", "output_tokens", "cache_creation_input_tokens", "cache_read_input_tokens"]
tot = {k: sum((u.get(k) or 0) for _, u, _ in calls.values()) for k in keys}
times = sorted(t for t, _, _ in calls.values() if t)
ist = dt.timezone(dt.timedelta(hours=5, minutes=30))
entry = {
    "routine": name,
    "session": os.path.basename(logs[-1])[:-6],
    "start": times[0] if times else None,
    "end": times[-1] if times else None,
    "model_calls": len(calls),
    "models": sorted({m for _, _, m in calls.values() if m}),
    "tokens": tot,
    "tokens_total": sum(tot.values()),
    "tools": tools,
}
out = f"stats/usage/{dt.datetime.now(ist).date().isoformat()}.json"
os.makedirs(os.path.dirname(out), exist_ok=True)
data = json.load(open(out)) if os.path.exists(out) else []
data = [e for e in data if e.get("session") != entry["session"]] + [entry]
json.dump(data, open(out, "w"), indent=2)
print(json.dumps(entry, indent=2))
