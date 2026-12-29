import sys,copy
import os; sys.path.insert(0,os.path.dirname(os.path.dirname(os.path.abspath(__file__))));import ops.music_agent as M
lib=M.load(M.LIB,[]);R=[]
def ck(n,b): R.append(b);print("PASS" if b else "FAIL",n)
ck("reads the real stats folder, extra folders and all",isinstance(M.views_by_track([{"reel":"ipl-050","track":"x"}]),dict) and M.views_by_track([{"reel":"ipl-050","track":"x"}]).get("x"))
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
ck("a death beats the writer's happy mood",M.mood_of({"id":"n","mood":"happy","title":"Nine dead"})[0]=="sad")
ck("parts: short ones join, moods switch once",[(a,b,m) for a,b,m in M.parts_of({"id":"n","title":"AI story"},{"parts":[[0,"tense"],[3,"happy"],[20,"curious"],[43,"happy"]]},45)]==[(0.0,20.0,"tense"),(20.0,45,"curious")])
ck("no part-by-part music in a story with a death",M.parts_of({"id":"n","title":"Nine dead"},{"parts":[[0,"tense"],[20,"happy"]]},45)==[])
import subprocess as sp, tempfile, json
d=tempfile.mkdtemp(); ed=d+"/e.mp4"
sp.run(["ffmpeg","-v","error","-y","-f","lavfi","-i","color=red:s=270x480:d=2:r=30","-f","lavfi","-i","color=white:s=270x480:d=2:r=30","-f","lavfi","-i","color=blue:s=270x480:d=2:r=30","-f","lavfi","-i","sine=300:d=6","-filter_complex","[0][1][2]concat=n=3[v]","-map","[v]","-map","3:a",ed],check=True)
e=M.study(ed); ck("sees both cuts at 2 s and 4 s",len(e["cuts"])==2 and abs(e["cuts"][0]-2)<.15 and abs(e["cuts"][1]-4)<.15)
bad=copy.deepcopy(lib[:1]); open(d+"/bad.mp3","w").write("x"); bad[0]["file"]=d+"/bad.mp3"
o=M.load; M.load=lambda p,q: bad if p==M.LIB else o(p,q); r=M.add(ed,{"id":"n","title":"cyber attack"},d+"/o.mp4"); M.load=o
ck("a broken track still gives a finished reel with house music",os.path.getsize(d+"/o.mp4")>1000 and r["track"] is None)
M.study=lambda *a:1/0; r=M.add(ed,{"id":"n","title":"cyber attack"},d+"/o2.mp4"); ck("cannot study the edit: still finishes",os.path.getsize(d+"/o2.mp4")>1000)
sys.exit(not all(R))
