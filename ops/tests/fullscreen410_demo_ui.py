"""Real Google demo ad UI on disposable account-free Android; never click any ad."""
import subprocess,time,re,xml.etree.ElementTree as ET,json
from pathlib import Path
pkg="br.com.hubplayer.retro64studio.ads410preview"
out=Path("dist");out.mkdir(exist_ok=True)
expected="SDK interstitial displayed"
def adb(*args):return subprocess.check_output(["adb",*args],timeout=30).decode(errors="replace")
def sh(*args):return adb("shell",*args)
def ui():
    sh("uiautomator","dump","/sdcard/communityqa.xml")
    return ET.fromstring(adb("exec-out","cat","/sdcard/communityqa.xml"))
def nodes(root):
    for node in root.iter("node"):
        b=list(map(int,re.findall(r"\d+",node.get("bounds",""))))
        if len(b)==4 and b[2]>b[0] and b[3]>b[1] and node.get("enabled")=="true":yield node,b
def seek(root,pattern=None,rid=None,own=True):
    for node,b in nodes(root):
        if own and node.get("package")!=pkg:continue
        label=(node.get("text","")+" "+node.get("content-desc","")).strip()
        if rid and node.get("resource-id","").endswith("/"+rid):return node,b
        if pattern and re.search(pattern,label,re.I):return node,b
def tap(target):
    assert target is not None,"Missing UI target"
    _,b=target
    sh("input","tap",str((b[0]+b[2])//2),str((b[1]+b[3])//2));time.sleep(.65)
def find(pattern=None,rid=None,own=True,attempts=6):
    for i in range(attempts):
        try:
            result=seek(ui(),pattern,rid,own)
            if result is not None:return result
        except Exception:pass
        time.sleep(.7)
def check_top():
    return "\n".join(x.strip() for x in sh("dumpsys","activity","activities").splitlines() if "topResumedActivity" in x or "ResumedActivity" in x)
def snap(label):
    (out/(label+".png")).write_bytes(subprocess.check_output(["adb","exec-out","screencap","-p"]))
    (out/(label+".xml")).write_bytes(ET.tostring(ui(),encoding="utf-8"))

def open_menu():
    tap(find(rid="retro64ThemeToggle"))
    for _ in range(7):
        root=ui()
        result=seek(root,pattern=r"^Testar anúncio de tela cheia$")
        if result is not None:return result
        scrolls=[b for n,b in nodes(root) if n.get("scrollable")=="true" and n.get("package")==pkg and b[3]-b[1]>100]
        if not scrolls:break
        b=max(scrolls,key=lambda x:(x[2]-x[0])*(x[3]-x[1]))
        x=(b[0]+b[2])//2;y=b[3]-b[1]
        sh("input","swipe",str(x),str(b[1]+int(.8*y)),str(x),str(b[1]+int(.18*y)),"350");time.sleep(.5)
    raise RuntimeError("Demo menu entry not visible")
sh("am","start","-W","-n",pkg+"/paulscode.android.mupen64plusae.SplashActivity")
accepted=False
for _ in range(40):
    root=ui()
    tapped=False
    for pattern in [r"^Pular$",r"^Escolher faixa$",r"^18 anos ou mais$",r"^Aceitar anúncios$",r"^Não permitir$",r"^Don.t allow$"]:
        el=seek(root,pattern=pattern,own=False)
        if el is not None:
            if pattern==r"^Aceitar anúncios$":accepted=True
            tap(el);tapped=True;break
    if tapped:continue
    if seek(root,pattern=r"^Privacidade$",own=True):
        el=seek(root,pattern=r"^Continuar$")
        if el:tap(el);continue
    if seek(root,rid="retro64Home") is not None and "GalleryActivity" in check_top() and accepted:break
    time.sleep(.75)
else: raise RuntimeError("Onboarding/explicit adult and ad consent did not reach Gallery")
assert expected not in adb("logcat","-d","-s","Retro64FullscreenQA:I","*:S")
entry=open_menu();snap("fullscreen-demo-menu")
tap(entry)
shown=False
logs=""
for _ in range(42):
    logs=adb("logcat","-d","-s","Retro64FullscreenQA:I","*:S")
    if expected in logs:
        shown=True
        snap("actual-google-demo-interstitial")
        break
    time.sleep(1)
(out/"FULLSCREEN-AD-QA.json").write_text(json.dumps({"entry":"actual Android menu", "adult":"explicit local declaration in isolated debug package", "opt_in":"actual UI button", "display_verified":shown, "display_status":"SDK full-screen callback observed" if shown else "not verified: demo fill, UMP, connection or focus unavailable", "traffic":"Google demo IDs only; no ad clicked or real billing", "account":"none"},indent=2))
(out/"FULLSCREEN-SDK-LOG.txt").write_text(logs)
print("PASS actual menu and explicit consent; SDK display witnessed:",shown)
