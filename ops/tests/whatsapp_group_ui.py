"""Actual UI route into disposable QA-only link receiver; no network or WhatsApp account."""
import subprocess,time,re,xml.etree.ElementTree as ET,json
from pathlib import Path
pkg="br.com.hubplayer.retro64studio.testerslinkqa"
out=Path("dist");out.mkdir(exist_ok=True)
expected="https://chat.whatsapp.com/EknD3YnbfknCFbK9CcsZoY"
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
    for _ in range(5):
        root=ui()
        result=seek(root,pattern=r"^Grupo de testadores no WhatsApp$")
        if result is not None:return result
        scrolls=[b for n,b in nodes(root) if n.get("scrollable")=="true" and n.get("package")==pkg and b[3]-b[1]>100]
        if not scrolls:break
        b=max(scrolls,key=lambda x:(x[2]-x[0])*(x[3]-x[1]))
        x=(b[0]+b[2])//2;y=b[3]-b[1]
        sh("input","swipe",str(x),str(b[1]+int(.8*y)),str(x),str(b[1]+int(.22*y)),"350");time.sleep(.5)
    raise RuntimeError("Tester group entry not visible in actual menu")
sh("am","start","-W","-n",pkg+"/paulscode.android.mupen64plusae.SplashActivity")
for _ in range(25):
    root=ui()
    tapped=False
    # A fresh, account-free offline AVD; local age self-declaration solely for test UI.
    for pattern in [r"^Pular$",r"^Escolher faixa$",r"^18 anos ou mais$",r"^Recusar anúncios$",r"^Não permitir$",r"^Don.t allow$"]:
        el=seek(root,pattern=pattern,own=False)
        if el is not None:tap(el);tapped=True;break
    if tapped:continue
    if seek(root,pattern=r"^Privacidade$",own=True):
        el=seek(root,pattern=r"^Continuar$")
        if el:tap(el);continue
    if seek(root,rid="retro64Home") is not None and "GalleryActivity" in check_top():break
    time.sleep(.7)
else: raise RuntimeError("Onboarding did not reach Gallery")
# Fresh device: no external launch at app startup or opening the dialog.
assert "RECEIVED_VIEW" not in adb("logcat","-d","-s","Retro64LinkProbe:I","*:S")
tap(open_menu());assert find(pattern=r"^Abrir WhatsApp$") is not None
snap("testers-whatsapp-confirmation")
tap(find(pattern=r"^Cancelar$"))
assert "GalleryActivity" in check_top()
assert "RECEIVED_VIEW" not in adb("logcat","-d","-s","Retro64LinkProbe:I","*:S")
tap(open_menu());tap(find(pattern=r"^Abrir WhatsApp$"))
# Explicit opt-in: route only to disposable offline QA probe, not network.
for i in range(12):
    logs=adb("logcat","-d","-s","Retro64LinkProbe:I","*:S")
    if "RECEIVED_VIEW "+expected in logs:break
    root=ui()
    candidate=seek(root,pattern=r"^QA Link Probe$",own=False)
    if candidate is not None:tap(candidate)
    candidate=seek(root,pattern=r"^(Just once|Só uma vez|Apenas uma vez)$",own=False)
    if candidate is not None:tap(candidate)
    time.sleep(.7)
else:raise RuntimeError("Receiver did not witness exact confirmed ACTION_VIEW URI")
assert "br.com.hubplayer.retro64.qa.linkprobe" in check_top()
(out/"TESTERS-WHATSAPP-QA.json").write_text(json.dumps({"entry":"actual Studio menu", "confirmation":"actual dialog", "cancel":"no outgoing receiver dispatch", "confirmed":"exact URI received by offline test-only ACTION_VIEW receiver", "uri":expected,"external_network":"disabled; actual WhatsApp service/invite availability not tested", "account":"none", "ads_or_payments":"disabled"},indent=2))
(out/"QA-LINK-PROBE-LOG.txt").write_text(logs)
snap("qa-offline-probe")
sh("input","keyevent","BACK");time.sleep(1)
assert "GalleryActivity" in check_top()
print("PASS real menu, confirmation/cancellation, exact ACTION_VIEW URI, return to Gallery on disposable offline Android")
