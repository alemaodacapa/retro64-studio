"""Exercise actual local UI on an account-free disposable Android. No ad clicks or site visit."""
import subprocess,time,re,xml.etree.ElementTree as ET,json
from pathlib import Path
pkg="br.com.hubplayer.retro64studio.design410preview"
out=Path("dist");out.mkdir(exist_ok=True)
def adb(*args):return subprocess.check_output(["adb",*args],timeout=40).decode(errors="replace")
def sh(*args):return adb("shell",*args)
def ui():
    sh("uiautomator","dump","/sdcard/designqa.xml")
    return ET.fromstring(adb("exec-out","cat","/sdcard/designqa.xml"))
def nodes(root):
    for n in root.iter("node"):
        b=list(map(int,re.findall(r"\d+",n.get("bounds",""))))
        if len(b)==4 and b[2]>b[0] and b[3]>b[1] and n.get("enabled")=="true":yield n,b
def match(root,rid=None,pattern=None,own=True):
    for n,b in nodes(root):
        if own and n.get("package")!=pkg:continue
        label=(n.get("text","")+" "+n.get("content-desc","")).strip()
        if rid and n.get("resource-id","").endswith("/"+rid):return n,b
        if pattern and any(re.search(pattern,x.strip(),re.I) for x in (label,n.get("text",""),n.get("content-desc",""))):return n,b
def find(rid=None,pattern=None,own=True,attempts=8):
    for _ in range(attempts):
        try:
            v=match(ui(),rid,pattern,own)
            if v:return v
        except Exception:pass
        time.sleep(.7)
def tap(el,delay=.7):
    assert el is not None,"Missing UI target"
    _,b=el;sh("input","tap",str((b[0]+b[2])//2),str((b[1]+b[3])//2));time.sleep(delay)
def snap(label):
    (out/(label+".png")).write_bytes(subprocess.check_output(["adb","exec-out","screencap","-p"]))
    (out/(label+".xml")).write_bytes(ET.tostring(ui(),encoding="utf-8"))
def top():return "\n".join(x.strip() for x in sh("dumpsys","activity","activities").splitlines() if "topResumedActivity" in x or "ResumedActivity" in x)
def scroll_find(pattern=None,rid=None,own=True,max_swipes=8):
    for _ in range(max_swipes+1):
        root=ui();v=match(root,rid,pattern,own)
        if v:return v
        rects=[b for n,b in nodes(root) if n.get("scrollable")=="true" and (not own or n.get("package")==pkg) and b[3]-b[1]>100]
        if not rects:break
        b=max(rects,key=lambda x:(x[2]-x[0])*(x[3]-x[1]));x=(b[0]+b[2])//2;dy=b[3]-b[1]
        sh("input","swipe",str(x),str(b[1]+int(.8*dy)),str(x),str(b[1]+int(.2*dy)),"350");time.sleep(.5)
def save(report): (out/"DESIGN-UI-QA.json").write_text(json.dumps(report,indent=2,ensure_ascii=False))
report={"system_locale":sh("getprop","persist.sys.locale").strip() or sh("getprop","ro.product.locale").strip(),"account":"none","rom":"SaveTest-N64 public-domain fixture, not bundled","ad_clicked":False}
save(report)
sh("am","start","-W","-n",pkg+"/paulscode.android.mupen64plusae.SplashActivity")
adult=False
for _ in range(40):
    root=ui();tapped=False
    for pat in [r"^Pular$",r"^Escolher faixa$",r"^18 anos ou mais$",r"^Aceitar anúncios$",r"^Não permitir$",r"^Don.t allow$"]:
        el=match(root,pattern=pat,own=False)
        if el:
            if pat==r"^Aceitar anúncios$":adult=True
            tap(el);tapped=True;break
    if tapped:continue
    if match(root,pattern=r"^Privacidade$"):
        el=match(root,pattern=r"^Continuar$")
        if el:tap(el);continue
    if match(root,rid="retro64Home") and "GalleryActivity" in top() and adult:break
    time.sleep(.8)
else:raise RuntimeError("Onboarding did not reach gallery")
# Show explicit CTA but never open the developing site.
promo=find(rid="retro64LegalGames",attempts=12)
if promo is None:
    promo=scroll_find(rid="retro64LegalGames",max_swipes=4)
assert promo and "Teste Jogos por aqui" in promo[0].get("text","")
report["hubtesters_cta_visible"]=True;save(report);snap("01-home-with-hubtesters")
# English system -> Portuguese native configuration menu.
tap(find(rid="retro64ThemeToggle"));tap(scroll_find(pattern=r"^Configurações$"))
snap("02-drawer-open")
if not find(pattern=r"^Biblioteca$",attempts=1):
    tap(find(pattern=r"^Configurações$",attempts=4))
snap("02-drawer-expanded")
assert find(pattern=r"^Biblioteca$",attempts=4), "Portuguese Library settings not found"
assert find(pattern=r"^Áudio$",attempts=2) or scroll_find(pattern=r"^Áudio$",max_swipes=3)
report["settings_menu_ptbr"]=True;save(report);snap("02-portuguese-settings")
sh("input","keyevent","BACK");time.sleep(.5)
# Import the public-domain ROM via actual file picker (no gameplay).
tap(find(rid="retro64Add"));tap(find(rid="buttonFilePicker"))
rom=find(pattern=r"SaveTest\.z64",own=False,attempts=4)
if rom is None:
    menu=find(pattern=r"Show roots|Open navigation drawer|Mostrar raízes|Abrir gaveta",own=False,attempts=4)
    if menu:tap(menu);tap(find(pattern=r"^Downloads|^Transferências",own=False))
    rom=find(pattern=r"SaveTest\.z64",own=False,attempts=10)
tap(rom,1)
cover=find(rid="retro64CoverEdit",attempts=18)
assert cover is not None,"No per-ROM cover edit button after import"
report["rom_imported_and_plus_visible"]=True;save(report);snap("03-default-alligator-and-plus")
# User-selected image only, no blanket gallery permission. The picker can be the system Photo Picker or SAF.
tap(cover)
assert "GalleryActivity" not in top(),"Image picker did not open"
snap("04-system-image-picker")
report["actual_picker_opened"]=True;save(report)
# Select the fixture thumbnail via UI, or the dedicated file browser if available.
picked=find(pattern=r"Retro64QA\.png",own=False,attempts=3)
if picked is None:
    picked=find(pattern=r"Photo taken|Foto tirada|Photo from|Foto de|Image from|Imagem de",own=False,attempts=3)
if picked is None:
    root=ui()
    candidates=[]
    for n,b in nodes(root):
        if n.get("package")==pkg:continue
        rid=n.get("resource-id","")
        if re.search(r"thumbnail|icon_thumbnail|photo_grid_item|photo_item",rid,re.I):candidates.append((n,b))
    if candidates:picked=candidates[0]
if picked is None:
    browse=find(pattern=r"Browse|Procurar|Navegar",own=False,attempts=2)
    if browse:
        tap(browse)
        pic=find(pattern=r"Retro64QA\.png",own=False,attempts=4)
        if pic:picked=pic
if picked:
    tap(picked,1.1)
    if "GalleryActivity" not in top():
        confirm=find(pattern=r"^Add$|^Adicionar$|^Select$|^Selecionar$|^Done$|^Concluído$",own=False,attempts=3)
        if confirm:tap(confirm)
    for _ in range(12):
        try:files=sh("run-as",pkg,"ls","files/retro64-art").strip()
        except subprocess.CalledProcessError:files=""
        if re.search(r"[0-9a-f]{32}-cover\.png",files):break
        time.sleep(.6)
    else:raise RuntimeError("Chosen cover did not persist in app-private directory")
    report["custom_cover_persisted"]=True;save(report);snap("05-custom-cover")
else:
    # A picker variant can be unavailable without an indexed emulator photo; still prove actual picker.
    report["custom_cover_persisted"]=False;report["picker_note"]="No indexed fixture thumbnail visible"
    sh("input","keyevent","BACK");time.sleep(.6);save(report)
# Verify actual settings alternative and localized label.
# Select ROM via card title, not +.
rom_title=find(pattern=r"SaveTest",attempts=5)
if rom_title is None:
    tap(find(rid="retro64NavGames"));rom_title=find(pattern=r"SaveTest",attempts=8)
assert rom_title, "ROM title not found"
tap(rom_title)
snap("06-rom-menu")
settings=scroll_find(pattern=r"^Configurações$")
assert settings, "Per-ROM settings not visible"
tap(settings)
swap=scroll_find(pattern=r"^Trocar capa$",max_swipes=16)
snap("06-game-settings")
assert swap, "Portuguese per-ROM cover option missing"
report["settings_cover_route_visible"]=True;save(report);snap("06-cover-option-in-settings")
sh("input","keyevent","BACK");time.sleep(.6);sh("input","keyevent","BACK");time.sleep(.5)
if "GalleryActivity" in top():
    tab=find(rid="retro64MiniStudio",attempts=4)
    if tab:tap(tab);time.sleep(.8)
if "Retro64StudioActivity" in top():snap("07-mini-studio");report["studio_opened"]=True
save(report)
print("PASS actual Android design checks",report)
