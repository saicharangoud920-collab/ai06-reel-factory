"""Fetch free CC BY 4.0 music candidates for the sample."""
import os, re, urllib.parse, urllib.request
os.makedirs("music", exist_ok=True)
UA = {"User-Agent": "Mozilla/5.0 ai06-reel-factory/1.0"}
def get(u): return urllib.request.urlopen(urllib.request.Request(u, headers=UA), timeout=90).read()
def save(name, u):
    try:
        b = get(u)
        assert b[:3] == b"ID3" or b[0] == 0xFF, "not an mp3"
        open(f"music/{name}.mp3", "wb").write(b); print("RESULT music", name, len(b)); return True
    except Exception as e: print("RESULT music failed", name, u, type(e).__name__, str(e)[:80])
for t in ("Carefree", "Wallpaper", "Life of Riley", "Funkorama", "Heartbreaking", "Despair and Triumph", "Long Note Two", "At Rest", "Movement Proposition", "Clash Defiant", "Exhilarate", "Five Armies", "Rynos Theme", "Investigations", "Marty Gots a Plan", "Mystery Bazaar", "Inspired", "Local Forecast - Elevator"):
    save("KM " + t, "https://incompetech.com/music/royalty-free/mp3-royaltyfree/" + urllib.parse.quote(t) + ".mp3")
