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
for t in ("Cipher", "Crypto", "Volatile Reaction", "Echoes of Time v2", "Hitman", "Harmful or Fatal", "Tech Live"):
    save("KM " + t, "https://incompetech.com/music/royalty-free/mp3-royaltyfree/" + urllib.parse.quote(t) + ".mp3")
for n, u in (("SE Low Energy Tension 3", "https://ende.app/en/song/13571-low-energy-tension-vol-3"), ("SE Breaking News 5", "https://filmmusic.io/en/song/5973-breaking-news-5"), ("SE Breaking News 2", "https://filmmusic.io/en/song/5951-breaking-news-2")):
    try:
        h = get(u).decode("utf8", "replace")
        links = list(dict.fromkeys(re.findall(r"""["'(]([^"'()\s]+?\.mp3[^"'()\s]*)""", h)))
        print("RESULT links", n, links[:4])
        for l in links[:2]:
            if save(n, urllib.parse.urljoin(u, l.replace("&amp;", "&").replace("\\/", "/"))): break
    except Exception as e: print("RESULT page failed", n, type(e).__name__, str(e)[:80])
