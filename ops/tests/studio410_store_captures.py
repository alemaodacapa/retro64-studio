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
        report["issues"].append({"stage":name,"error":str(exc)})
        save()
        try:
            path=base/"diagnostics"/(name+".png");path.parent.mkdir(exist_ok=True)
            path.write_bytes(subprocess.check_output(["adb","exec-out","screencap","-p"],timeout=30))
            (path.with_suffix(".xml")).write_bytes(ET.tostring(ui(),encoding="utf-8"))
        except Exception:pass
def video():
    gallery()
    sh("wm","size","1080x1920");sh("wm","density","320")
    sh("settings","put","system","accelerometer_rotation","0")
    sh("settings","put","system","user_rotation","1")
    time.sleep(2)
    # Verify actual landscape before recording and do not stretch.
    probe=subprocess.check_output(["adb","exec-out","screencap","-p"])
    import io
    width,height=Image.open(io.BytesIO(probe)).size
    assert (width,height)==(1920,1080),(width,height)
    sh("rm","-f","/sdcard/v410-preview.mp4")
    rec=subprocess.Popen(["adb","shell","screenrecord","--size","1920x1080","--bit-rate","6000000","--time-limit","90","/sdcard/v410-preview.mp4"])
    try:
        time.sleep(2);tap(id="retro64ThemeToggle");time.sleep(1.8)
        tap(pattern=r"^Mini Studio$");time.sleep(3)
        back();gallery();tap(id="retro64ThemeToggle");time.sleep(1.5)
        tap(pattern=r"^Configurações$");time.sleep(3)
        back();gallery();time.sleep(2)
    finally:
        try:sh("pkill","-INT","screenrecord")
        except Exception:pass
        try:rec.wait(timeout=15)
        except subprocess.TimeoutExpired:rec.terminate();rec.wait(timeout=5)
        adb("pull","/sdcard/v410-preview.mp4",str(base/"v410-preview-landscape.mp4"))
    data=json.loads(subprocess.check_output(["ffprobe","-v","error","-show_streams","-show_format","-of","json",str(base/"v410-preview-landscape.mp4")]))
    stream=data["streams"][0];assert stream["codec_name"]=="h264" and stream["width"]==1920 and stream["height"]==1080
    assert len(data["streams"])==1 and float(data["format"]["duration"])>4
    report["video"]={"file":"v410-preview-landscape.mp4","width":1920,"height":1080,"duration":data["format"]["duration"],"codec":"H264","audio":"none","actual_ui":"library, menu, Studio, settings; no gameplay"};save()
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
if len(sys.argv)>1 and sys.argv[1]=="fold":
    onboard();attempt("fold",fold_capture)
else:
    attempt("onboard",onboard)
    assert find(id="retro64Home",attempts=3) is not None,"Gallery not reached; diagnostic recorded"
    attempt("telefone",lambda:(display((1080,1920),420),capture_set("01-telefone",(1080,1920))))
    attempt("tablet7",lambda:(display((1080,1920),288),capture_set("02-tablet-7in",(1080,1920))))
    attempt("tablet10",lambda:(display((1440,2560),288),capture_set("03-tablet-10in",(1440,2560))))
    attempt("video",video)
    count=sum(len(list((base/d).glob("*.png"))) for d in ["01-telefone","02-tablet-7in","03-tablet-10in"])
    assert count>=4,f"only {count} genuine screen captures"
save()
