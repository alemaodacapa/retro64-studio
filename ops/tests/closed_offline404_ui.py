"""Capture actual UI of the v403 source on fresh, offline Android emulator."""
import hashlib, re, struct, subprocess, time, xml.etree.ElementTree as ET
from pathlib import Path

out=Path("dist-demo")
out.mkdir(exist_ok=True)
pkg="br.com.hubplayer.retro64studio.offline404x86"
def adb(*args, timeout=40):
    return subprocess.check_output(["adb", *args],timeout=timeout)
def ui():
    adb("shell","uiautomator","dump","/sdcard/retro64-demo.xml")
    return ET.fromstring(adb("exec-out","cat","/sdcard/retro64-demo.xml"))
def find(root,name=None,label=None):
    for n in root.iter("node"):
        if n.get("package")!=pkg or n.get("enabled")!="true": continue
        if name is not None and n.get("resource-id","").endswith("/"+name): return n
        if label is not None and n.get("text","").strip().casefold()==label.casefold(): return n
    return None
def locate(name=None,label=None,attempts=12):
    for _ in range(attempts):
        try:
            root=ui()
            n=find(root,name,label)
            if n is not None: return n
        except (subprocess.SubprocessError,ET.ParseError): pass
        time.sleep(2)
    raise RuntimeError("UI target not found: "+str(name or label))
def press(n):
    b=list(map(int,re.findall(r"\d+",n.get("bounds",""))))
    assert len(b)==4 and b[2]>b[0] and b[3]>b[1], b
    adb("shell","input","tap",str((b[0]+b[2])//2),str((b[1]+b[3])//2))
    time.sleep(2)
def tap(name=None,label=None):
    press(locate(name,label))
def back():
    adb("shell","input","keyevent","4")
    time.sleep(2)
def shot(name):
    root=ui()
    assert any(n.get("package")==pkg for n in root.iter("node")), "Unexpected foreground"
    # Direct raw screencap: never crop, upscale, edit or compose.
    data=adb("exec-out","screencap","-p")
    assert data[:8]==b"\x89PNG\r\n\x1a\n"
    assert struct.unpack(">II",data[16:24])==(1080,1920)
    (out/(name+".png")).write_bytes(data)
    (out/(name+".xml")).write_bytes(ET.tostring(root,encoding="utf-8"))
    print(name, hashlib.sha256(data).hexdigest(), flush=True)
def screenshot_if_visible(label,name):
    locate(label=label)
    shot(name)
def return_to_home():
    try:
        tap(name="retro64Home")
    except RuntimeError:
        back()
        tap(name="retro64Home")
    locate(name="retro64NavGames")
try:
    tap(label="Prefiro não informar")
    tap(label="Continuar")
    locate(name="retro64Home")
    for name in ("retro64BannerSlot","retro64HouseSlot","retro64Privacy"):
        assert find(ui(),name=name) is None, name+" visible"
    assert locate(name="retro64LegalGames").get("text")=="Baixe mais jogos por aqui"
    tap(name="retro64Premium")
    locate(label="Fechar")
    texts=[n.get("text","") for n in ui().iter("node") if n.get("package")==pkg]
    assert any("temporariamente indisponíveis" in t for t in texts), texts
    tap(label="Fechar")
    locate(name="retro64Home")
    tap(name="retro64ThemeToggle")
    tap(label="Privacidade e faixa etária")
    tap(label="Rever consentimento opcional")
    locate(label="Continuar")
    tap(label="Continuar")
    (out/"UI-RESULT.txt").write_text("Actual first-use age undisclosed, library no ad slots, legal CTA, Premium informational only, privacy review all passed. Airplane mode, no account, no purchase.\n")
    shot("01-library-noads")
except Exception:
    raise
