import sys,copy
import os; sys.path.insert(0,os.path.dirname(os.path.dirname(os.path.abspath(__file__))));import ops.music_agent as M
lib=M.load(M.LIB,[]);R=[]
def ck(n,b): R.append(b);print("PASS" if b else "FAIL",n)
M.views_by_track=lambda l:V
V={}
def use(l,log): o=M.load; M.load=lambda p,d: l if p==M.LIB else o(p,d); r=M.choose(S,log); M.load=o; return r
S={"id":"news-x","title":"Banks hit by cyber attacks"}
ck("tense story gets your pick",use(lib,[])["track"]["id"]=="volatile-reaction")
S={"id":"news-y","title":"Bus crash kills nine, India wins cricket"}; r=use(lib,[]); ck("a death never gets upbeat music, even beside a win",r["mood"]=="sad" and r["track"] is None)
S={"id":"news-z","title":"Banks hit by cyber attacks"}
al=copy.deepcopy(lib)
for t in al: t["status"]="approved"
ck("rotates after a track was just used",use(al,[{"reel":"a","track":"volatile-reaction"}])["track"]["id"]=="cipher")
al2=copy.deepcopy(al); al2[0]["status"]="rejected"; ck("a rejected track is never used",use(al2,[])["track"]["id"]=="cipher")
old=[{"reel":str(i),"track":"volatile-reaction" if i%2 else "cipher"} for i in range(10)]+[{"reel":f"q{i}","track":"wallpaper"} for i in range(9)]
V={"volatile-reaction":[50]*5,"cipher":[900]*5}; r=use(al,old); ck("learns: the track with far more views wins",r["track"]["id"]=="cipher")
V={"volatile-reaction":[50],"cipher":[900]}; ck("does not learn from only 2 reels",use(al,old)["track"]["id"]=="volatile-reaction")
V={}
def one(**k): l=copy.deepcopy(lib[:1]); l[0].update(k); return use(l,[])["track"]
ck("no licence: refused",one(licence="") is None)
ck("no credit line: refused",one(credit="") is None)
ck("clashes with the voice: refused",one(measured={"bpm":120,"beat":1,"clash":.8}) is None)
ck("missing file: refused",one(file="x.mp3") is None)
ck("not approved: refused",one(status="candidate") is None)
ck("broken library: house music, no crash",use([{"status":"approved"}],[])["track"] is None and use(5,[])["track"] is None)
o=M.load; M.load=lambda p,d: {"enabled":False} if p=="config/music.json" else o(p,d); ck("off switch works",M.choose(S,[])["track"] is None); M.load=o
import re; src=open(M.__file__).read(); ck("no code that posts to Instagram",not re.search(r"media_publish|publish_reel|/media\b|\.comment\(|DELETE",src) and '"POST"' not in src)
sys.exit(not all(R))
