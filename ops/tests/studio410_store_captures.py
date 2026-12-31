"""Raw in-app screenshots on disposable Android x86 AVD. No synthetic UI or accounts."""
import subprocess,sys,time,re,xml.etree.ElementTree as ET,json,os,signal
from pathlib import Path
from PIL import Image
pkg="br.com.hubplayer.retro64studio.studio410captures"
base=Path("dist-captures")
base.mkdir(exist_ok=True)
report={"build":"v410 closed/offline x86_64 Play-compatible debug variant; same v410 interface, no ad SDK, Billing or analytics; not v407 production","source":"Raw Android screencap output, lossless RGB conversion only, no overlays/crop/resizing","test":"Virtual AVD, no account, ad requests, credentials, or commercial ROMs. No physical device, desktop/Chromebook or XR compatibility claim.","images":[],"issues":[]}
if (base/"PROVENANCE.json").is_file(): report=json.loads((base/"PROVENANCE.json").read_text())
def save(): (base/"PROVENANCE.json").write_text(json.dumps(report,indent=2,ensure_ascii=False))
def adb(*a,timeout=45): return subprocess.check_output(["adb",*a],timeout=timeout).decode(errors="replace")
def sh(*a,timeout=45): return adb("shell",*a,timeout=timeout)
def ui():
    sh("uiautomator","dump","/sdcard/retro64-captures.xml")
    return ET.fromstring(adb("exec-out","cat","/sdcard/retro64-captures.xml"))
def bounds(node):return list(map(int,re.findall(r"\d+",node.get("bounds",""))))
def find(id=None,pattern=None,attempts=4,own=True):
    for _ in range(attempts):
        try:
            for n in ui().iter("node"):
                if own and n.get("package")!=pkg:continue
                b=bounds(n)
                if n.get("enabled")!="true" or len(b)!=4 or b[2]<=b[0] or b[3]<=b[1]:continue
                label=(n.get("text","")+" "+n.get("content-desc","")).strip()
                if id and n.get("resource-id","").endswith("/"+id):return n
                if pattern and re.search(pattern,label,re.I):return n
        except (Exception,):pass
        time.sleep(1)
    return None
def press(n,delay=0.8):
    assert n is not None,"UI target absent"
    x1,y1,x2,y2=bounds(n)
    sh("input","tap",str((x1+x2)//2),str((y1+y2)//2))
    time.sleep(delay)
def tap(*a,**k):press(find(*a,**k))
def back():
    sh("input","keyevent","BACK");time.sleep(.7)
def top():
    s=sh("dumpsys","activity","activities")
    return "\n".join(l.strip() for l in s.splitlines() if re.search("mResumedActivity|topResumedActivity|ResumedActivity",l))
def launch():
    sh("am","start","-W","-n",pkg+"/paulscode.android.mupen64plusae.SplashActivity")
def onboard():
    launch()
    for _ in range(12):
        for pattern in [r"^Pular$",r"^Escolher faixa$",r"^18 anos ou mais$",r"^Continuar$",r"^Recusar anúncios$",r"^Não permitir$",r"^Don.t allow$"]:
            n=find(pattern=pattern,attempts=1,own=False)
            if n is not None:
                press(n);break
        else:
            if find(id="retro64Home",attempts=2) is not None:return
            time.sleep(.7)
    assert find(id="retro64Home",attempts=3) is not None,"Gallery inaccessible after actual onboarding"
def gallery():
    for _ in range(5):
        if "GalleryActivity" in top() and find(id="retro64Home",attempts=1) is not None:
            # close any modal by actual back; don't confuse visible underlying views with menu.
            if find(pattern=r"^Fechar$",attempts=1) is not None:
                back();continue
            if find(pattern=r"^Mini Studio$",attempts=1) is None or find(id="retro64MiniStudio",attempts=1) is not None:return
        back()
    launch()
    assert find(id="retro64Home") is not None,"Gallery did not reopen"
def snap(folder,label,expect,expected_size=None):
    root=ui()
    own=[n for n in root.iter("node") if n.get("package")==pkg]
    text="\n".join((n.get("text","")+" "+n.get("content-desc","")).strip() for n in own)
    assert own and re.search(expect,text,re.I),f"Unexpected UI state {folder}/{label}: {text[:500]}"
    assert not re.search(r"Antes de jogar|Aguardando o Google Play|Jogos bloqueados|anúncio de teste|test ad",text,re.I),"onboarding/modal/ad obscures frame"
    path=base/folder/(label+".png");path.parent.mkdir(exist_ok=True)
    raw=subprocess.check_output(["adb","exec-out","screencap","-p"],timeout=30)
    path.write_bytes(raw)
    with Image.open(path) as img:
        size=img.size
        assert all(320<=p<=7680 for p in size)
        if expected_size:assert size==expected_size,(folder,label,size,expected_size)
        assert img.convert("RGB").getextrema()!=((0,0),(0,0),(0,0))
        if img.mode!="RGB":img.convert("RGB").save(path)
    assert path.stat().st_size<8*1024*1024
    (path.with_suffix(".xml")).write_bytes(ET.tostring(root,encoding="utf-8"))
    report["images"].append({"file":str(path.relative_to(base)),"size":size,"bytes":path.stat().st_size,"activity":top(),"verified_visible_state":label})
    save()
def display(size,dpi):
    sh("wm","density",str(dpi));sh("wm","size",f"{size[0]}x{size[1]}")
    time.sleep(2)
    # Android must recalculate view layout, not a scaled screenshot.
    sh("am","force-stop",pkg);launch()
    assert find(id="retro64Home",attempts=10) is not None
def capture_set(folder,size=None):
    gallery()
    snap(folder,"01-biblioteca",r"Minha coleção|Importar ROM",size)
    tap(id="retro64ThemeToggle")
    snap(folder,"02-menu",r"Jogos adicionados|Desempenho",size)
    tap(pattern=r"^Mini Studio$",attempts=4)
    snap(folder,"03-mini-studio",r"Studio|Vídeo|Mídia|Áudio",size)
    back();gallery()
    tap(id="retro64ThemeToggle")
    tap(pattern=r"^Configurações$",attempts=4)
    snap(folder,"04-configuracoes",r"Configurações|Settings|Tela|Display|Áudio|Audio",size)
    back();gallery()
def attempt(name,fn):
    try: fn()
    except Exception as exc:
        print("Capture issue",name,repr(exc),flush=True)
        report["issues"].append({"stage":name,"error":str(exc)})
        save()
        try:
            path=base/"diagnostics"/(name+".png");path.parent.mkdir(exist_ok=True)
            path.write_bytes(subprocess.check_output(["adb","exec-out","screencap","-p"],timeout=30))
            (path.with_suffix(".xml")).write_bytes(ET.tostring(ui(),encoding="utf-8"))
        except Exception:pass
def video():
    gallery()
    sh("settings","put","system","accelerometer_rotation","0")
    sh("settings","put","system","user_rotation","0")
    display((1080,1920),420)
    import io
    probe=subprocess.check_output(["adb","exec-out","screencap","-p"])
    width,height=Image.open(io.BytesIO(probe)).size
    assert (width,height)==(1080,1920),(width,height)
    clips=base/"video-bruto";clips.mkdir(exist_ok=True)
    recorded=[]
    def scene(label,transition=None):
        # Actual screenrecord, Android-generated H264, no overlays and no synthetic animation.
        target="/sdcard/v410-"+label+".mp4";out=clips/(label+".mp4")
        sh("rm","-f",target)
        rec=subprocess.Popen(["adb","shell","screenrecord","--size","1080x1920","--bit-rate","5000000","--time-limit","12",target])
        try:
            time.sleep(6)
            if transition:transition()
            elapsed=time.monotonic()
            rec.wait(timeout=20)
        finally:
            if rec.poll() is None:
                try:sh("pkill","-INT","screenrecord")
                except Exception:pass
                rec.wait(timeout=15)
        adb("pull",target,str(out))
        data=json.loads(subprocess.check_output(["ffprobe","-v","error","-show_streams","-show_format","-of","json",str(out)]))
        stream=data["streams"][0];assert stream["codec_name"]=="h264" and stream["width"]==1080 and stream["height"]==1920
        dur=float(data["format"]["duration"]);assert len([v for v in data["streams"] if v.get("codec_type")=="video"])==1 and not any(v.get("codec_type")=="audio" for v in data["streams"]) and 4<=dur<=14,(label,dur,data["streams"])
        # Android may attach non-audio metadata tracks; preserve raw, strip only in edited edition.
        recorded.append(out)
        report.setdefault("video_clips",[]).append({"file":str(out.relative_to(base)),"size":[1080,1920],"duration":dur,"codec":"H264","audio":"none","actual_ui":label})
        save()
    scene("01-biblioteca",lambda:tap(id="retro64ThemeToggle"))
    assert find(pattern=r"^Mini Studio$",attempts=3) is not None
    scene("02-menu-para-studio",lambda:tap(pattern=r"^Mini Studio$"))
    assert "Retro64StudioActivity" in top()
    scene("03-studio-para-biblioteca",back)
    gallery();tap(id="retro64ThemeToggle")
    scene("04-configuracoes",lambda:tap(pattern=r"^Configurações$"))
    assert len(recorded)==4
    # Genuine portrait compilation, then a separate 16:9 letterboxed edition with
    # no stretch or invented visuals.  Actual interface content remains intact.
    listing=clips/"concat.txt"
    listing.write_text("".join("file '"+p.name+"'\n" for p in recorded))
    portrait=base/"v410-previa-real-vertical-1080x1920.mp4"
    landscape=base/"v410-previa-real-youtube-1920x1080.mp4"
    subprocess.check_call(["ffmpeg","-hide_banner","-loglevel","error","-y","-f","concat","-safe","0","-i",str(listing),"-map","0:v:0","-an","-dn","-r","30","-c:v","libx264","-preset","fast","-crf","20","-pix_fmt","yuv420p","-movflags","+faststart",str(portrait)])
    subprocess.check_call(["ffmpeg","-hide_banner","-loglevel","error","-y","-i",str(portrait),"-vf","scale=-2:1080,pad=1920:1080:(ow-iw)/2:(oh-ih)/2:color=black,setsar=1","-an","-c:v","libx264","-preset","fast","-crf","20","-pix_fmt","yuv420p","-movflags","+faststart",str(landscape)])
    for path,size in [(portrait,(1080,1920)),(landscape,(1920,1080))]:
        data=json.loads(subprocess.check_output(["ffprobe","-v","error","-show_streams","-show_format","-of","json",str(path)]))
        stream=data["streams"][0];assert (stream["width"],stream["height"])==size and stream["codec_name"]=="h264" and len(data["streams"])==1
        report.setdefault("video_editions",[]).append({"file":path.name,"size":size,"duration":float(data["format"]["duration"]),"audio":"none","actual_ui":"Four real screenrecord segments; 16:9 uses black letterbox only, no crop/stretch; no gameplay"})
    save()
def fold_capture():
    # AVD profile must be an actual foldable, not a screen size override.
    profile=os.environ.get("FOLD_PROFILE","")
    assert profile,"Foldable hardware profile absent in installed SDK"
    report["fold_profile"]=profile
    report["device_state"]=sh("cmd","device_state","print-states")
    sh("wm","size","reset");sh("wm","density","reset");time.sleep(2)
    # Inspect device state on real virtual foldable before selecting open state id.
    states=report["device_state"]
    found=re.search(r"identifier\s*=\s*(\d+)[^\n]*name\s*=\s*['\"]?(?:OPENED|OPEN|UNFOLDED)",states,re.I)
    if not found:found=re.search(r"(\d+)\s*[=:]\s*(?:OPENED|OPEN|UNFOLDED)",states,re.I)
    if found: sh("cmd","device_state","state",found.group(1));time.sleep(2)
    snap_raw=subprocess.check_output(["adb","exec-out","screencap","-p"])
    import io
    size=Image.open(io.BytesIO(snap_raw)).size
    ratio=max(size)/min(size)
    assert min(size)>=960 and max(size)<=3840 and (abs(ratio-1)<.02 or abs(ratio-(4/3))<.025),(profile,size,states)
    report["fold_qualification"]="Verified real AVD fold profile with native screen resolution; not physical hardware";save()
    capture_set("04-dobravel-real-avd",size)
attempt("onboard",onboard)
assert find(id="retro64Home",attempts=3) is not None,"Gallery not reached; diagnostic recorded"
def native_tablet():
    gallery()
    sh("wm","size","reset");sh("wm","density","reset")
    time.sleep(2)
    report["native_tablet_config"]={"wm_size":sh("wm","size"),"wm_density":sh("wm","density")}
    save()
    capture_set("03-tablet-10in",(1440,2560))
attempt("video",video)
save()
assert len(report.get("video_clips",[]))==4 and len(report.get("video_editions",[]))==2,"Missing required real video evidence"
