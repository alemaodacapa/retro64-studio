"""Capture actual UI of the v403 source on fresh, offline Android emulator."""
import hashlib, re, struct, subprocess, time, xml.etree.ElementTree as ET
from pathlib import Path

out=Path("dist-demo")
out.mkdir(exist_ok=True)
pkg="br.com.hubplayer.retro64studio.storecapturev403"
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

# Extend only the QA harness, not production application.
def press_any(pred, attempts=18):
    for _ in range(attempts):
        try:
            candidates=[n for n in ui().iter("node") if pred(n) and n.get("enabled")=="true"]
            if candidates: press(candidates[0]); return
        except (subprocess.SubprocessError, ET.ParseError): pass
        time.sleep(2)
    raise RuntimeError("Expected selector node missing")
def rawshot(name):
    raw=adb("exec-out","screencap","-p")
    assert raw[:8]==b"\x89PNG\r\n\x1a\n"
    (out/(name+".png")).write_bytes(raw)
    print(name,hashlib.sha256(raw).hexdigest(),flush=True)
    return raw
def ocr(name):
    return subprocess.check_output(["tesseract",str(out/(name+".png")),"stdout","--psm","11"],timeout=25,stderr=subprocess.DEVNULL).decode(errors="replace")
try:
    tap(label="Prefiro não informar")
    tap(label="Continuar")
    locate(name="retro64Home")
    rawshot("01-gallery-before")
    tap(name="retro64Add")
    tap(name="buttonFilePicker")
    # DocumentsUI: exact filename in Downloads/Recent. No other files or accounts.
    try:
        press_any(lambda n:"circuito-aurora64.z64" in (n.get("text","")+" "+n.get("content-desc","")),attempts=5)
    except RuntimeError:
        press_any(lambda n:"Show roots" in n.get("content-desc","") or "Open navigation drawer" in n.get("content-desc","") or "Mostrar ra" in n.get("content-desc",""),attempts=4)
        press_any(lambda n:n.get("text","").casefold() in ("downloads","download"))
        press_any(lambda n:"circuito-aurora64.z64" in (n.get("text","")+" "+n.get("content-desc","")))
    time.sleep(15)
    locate(name="retro64Home")
    press_any(lambda n:n.get("package")==pkg and "aurora" in n.get("text","").casefold(),attempts=10)
    rawshot("02-gallery-imported")
    # This is normal library start; sidebar menu chooses resume/start.
    try: tap(name="menuItem_resume")
    except RuntimeError:
        try: press_any(lambda n:n.get("package")==pkg and n.get("text","").casefold() in ("resume","continuar","retomar","jogar","start","iniciar"),attempts=5)
        except RuntimeError:
            tap(name="retro64Continue")
            press_any(lambda n:n.get("package")==pkg and n.get("text","").casefold() in ("resume","continuar","retomar","jogar","start","iniciar"))
    time.sleep(22)
    state=adb("shell","dumpsys","activity","activities").decode(errors="replace")
    (out/"launch-state.txt").write_text("\n".join(l for l in state.splitlines() if pkg in l)[:20000])
    assert "GameActivity" in state, "Game Activity not observed"
    rawshot("03-game-menu")
    menu=ocr("03-game-menu")
    (out/"menu-ocr.txt").write_text(menu)
    print("menu OCR:",menu,flush=True)
    assert "AURORA" in menu.upper() and ("CIRCUITO" in menu.upper() or "VOLTAS" in menu.upper()), "Original ROM menu not visually confirmed"
    adb("shell","input","keyevent","108")
    time.sleep(3)
    rawshot("04-game-start")
    started=ocr("04-game-start")
    (out/"start-ocr.txt").write_text(started)
    assert "VOLTA" in started.upper() and "PARA JOGAR" not in started.upper(), "Menu boot confirmed, but Start input unverified"
    adb("shell","input","keyevent","--longpress","96")
    time.sleep(2)
    rawshot("05-game-input")
    print("ROM launch and menu/start verified on v403 x86; full race and physical Android remain unverified.",flush=True)
except Exception:
    try:
        rawshot("diagnostic-failure")
        (out/"diagnostic-ui.xml").write_bytes(ET.tostring(ui(),encoding="utf-8"))
    except Exception: pass
    raise
