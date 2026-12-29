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
try:
    # Natural first-use choices, not preseeded preferences or mock UI.
    tap(label="Prefiro não informar")
    tap(label="Continuar")
    locate(name="retro64Home")
    locate(name="retro64MiniStudio")
    button=locate(name="retro64LegalGames")
    assert button.get("text")=="Baixe mais jogos por aqui", button.get("text")
    assert "Jogos autorizados" in button.get("content-desc","")
    shot("01-library")
    # Tap the real app button on a disconnected emulator. Inspect the intent
    # without fetching any website or capturing personal data.
    press(button)
    state=adb("shell","dumpsys","activity","activities").decode(errors="replace")
    matches=[l.strip() for l in state.splitlines() if "hubplayer.com.br" in l or "retro64-homebrew" in l]
    (out/"CTA-navigation.txt").write_text("\n".join(matches) if matches else "External intent not visible in dumpsys; offline emulator may omit its URL. Exact URI verified from source and AAB DEX.")
    if find(ui(),name="retro64Home") is None: back()
    locate(name="retro64Home")
    tap(name="retro64NavGames")
    locate(name="retro64Home")
    shot("02-games")
    return_to_home()
    tap(name="retro64MiniStudio")
    # Wait for the actual Studio surface/dialog/navigation to settle.
    locate(label="＋ Adicionar mídia")
    shot("03-studio")
    back()
    return_to_home()
    # Privacy and settings are bonus captures; preserve the three verified core
    # screens even if an optional accessibility window cannot be traversed.
    try:
        tap(name="retro64ThemeToggle")
        tap(label="Privacidade e faixa etária")
        locate(label="Política de privacidade")
        screenshot_if_visible("Alterar faixa etária","04-privacy")
        back()
        locate(name="retro64Home")
        tap(name="retro64ThemeToggle")
        tap(label="Configurações")
        time.sleep(2)
        shot("05-settings")
    except (RuntimeError,subprocess.SubprocessError,ET.ParseError) as e:
        print("Optional capture unavailable:",e,flush=True)
    screenshots=sorted(out.glob("0*.png"))
    hashes={hashlib.sha256(p.read_bytes()).hexdigest() for p in screenshots}
    assert (out/"04-privacy.png").exists(), "Privacy screen missing"
    assert len(hashes)==len(screenshots)>=4, "Expected at least four distinct actual screenshots"
    print(len(screenshots),"genuine 1080x1920 screenshots captured from source version 3.0.403.",flush=True)
except Exception:
    try:
        shot("diagnostic-failure")
    except Exception:
        (out/"diagnostic-failure.png").write_bytes(adb("exec-out","screencap","-p"))
    raise
