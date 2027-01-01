"""Exercise actual local UI on an account-free disposable Android. No ad clicks or site visit."""
import subprocess,time,re,xml.etree.ElementTree as ET,json,os
from pathlib import Path
pkg=os.environ.get("RETRO64_QA_PACKAGE","br.com.hubplayer.retro64studio.design410preview")
out=Path(os.environ.get("RETRO64_QA_OUTPUT","dist"));out.mkdir(exist_ok=True)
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
def gallery_drawer_open(root):
    return bool(match(root,rid="drawerNavigation") or match(root,rid="gameSidebar"))
def close_gallery_drawer():
    # UIAutomator exposes enabled controls even when a drawer overlays them.
    # Never tap a footer while a drawer is present.
    for _ in range(3):
        root=ui()
        if not gallery_drawer_open(root):
            assert "GalleryActivity" in top(),top()
            return
        sh("input","keyevent","BACK");time.sleep(1.0)
    assert not gallery_drawer_open(ui()),"Gallery drawer failed to close"
    assert "GalleryActivity" in top(),top()
def open_settings_drawer():
    tap(find(rid="retro64ThemeToggle"),1.0)
    for _ in range(5):
        root=ui()
        if match(root,rid="drawerNavigation"):return
        # Dialog text1 row; on a slow device the initial click may be missed.
        if match(root,pattern=r"^Mini Studio$"):
            option=match(root,pattern=r"^Configurações$")
            if option:tap(option,1.1);continue
        time.sleep(.8)
    assert match(ui(),rid="drawerNavigation"),"Settings drawer did not open from the menu"
def save(report): (out/"DESIGN-UI-QA.json").write_text(json.dumps(report,indent=2,ensure_ascii=False))
def permission_state():
    dump=sh("dumpsys","package",pkg)
    return {k:(v=="true") for k,v in re.findall(r"android\.permission\.(RECORD_AUDIO|BLUETOOTH_CONNECT|POST_NOTIFICATIONS): granted=(true|false)",dump)}
def permission_dialogs(grant):
    handled=0
    deadline=time.monotonic()+45
    while time.monotonic()<deadline:
        if "GrantPermissionsActivity" not in top():
            if handled:break
            time.sleep(.6);continue
        root=ui()
        ids=("permission_allow_foreground_only_button","permission_allow_button") if grant else ("permission_deny_button","permission_deny_and_dont_ask_again_button")
        button=next((e for rid in ids if (e:=match(root,rid=rid,own=False))),None)
        if button is None:
            button=match(root,pattern=r"^While using the app$|^Durante o uso do app$|^Allow$|^Permitir$" if grant else r"^Don.t allow$|^Não permitir$",own=False)
        if button:tap(button);handled+=1
        else:time.sleep(.7)
    assert handled>0, "Expected real Android runtime permission prompts"
    assert "GrantPermissionsActivity" not in top(),"Permission prompt remained open"
    return handled
def cover_hash():
    output=sh("run-as",pkg,"ls","files/retro64-art")
    names=[x for x in output.splitlines() if re.fullmatch(r"[0-9a-f]{32}-cover\.png",x.strip())]
    assert len(names)==1,names
    return sh("run-as",pkg,"sha256sum","files/retro64-art/"+names[0].strip()).split()[0]

report={"system_locale":sh("getprop","persist.sys.locale").strip() or sh("getprop","ro.product.locale").strip(),"account":"none","rom":"SaveTest-N64 public-domain fixture, not bundled","ad_clicked":False}
save(report)
sh("am","start","-W","-n",pkg+"/paulscode.android.mupen64plusae.SplashActivity")
# Fresh install: decline every optional permission via actual system UI.
if os.environ.get("RETRO64_PERMISSION_QA")=="1":
    intro=find(pattern=r"^Permissões e acessos do Retro64$",attempts=15)
    assert intro, "First-run permission explanation unavailable"
    snap("00-permission-intro")
    tap(find(pattern=r"^Configurar agora$"))
    report["denial_dialogs"]=permission_dialogs(False)
    report["denied"]=permission_state()
    assert report["denied"].get("RECORD_AUDIO") is False
    assert report["denied"].get("POST_NOTIFICATIONS") is False
    save(report)
adult=False
for _ in range(60):
    root=ui();tapped=False
    for pat in [r"^Continuar sem permissões$",r"^Pular$",r"^Escolher faixa$",r"^18 anos ou mais$",r"^Aceitar anúncios$",r"^Não permitir$",r"^Don.t allow$"]:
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
# Prove that refusal did not block local startup, then grant via the menu.
if os.environ.get("RETRO64_PERMISSION_QA")=="1":
    report["gallery_after_denial"]=True
    tap(find(rid="retro64ThemeToggle"))
    tap(scroll_find(pattern=r"^Permissões e acessos$"))
    snap("00-permission-review")
    tap(find(pattern=r"^Configurar agora$"))
    report["grant_dialogs"]=permission_dialogs(True)
    state=permission_state()
    assert state.get("RECORD_AUDIO") is True and state.get("POST_NOTIFICATIONS") is True,state
    if "android.hardware.bluetooth" in sh("pm","list","features"):
        assert state.get("BLUETOOTH_CONNECT") is True,state
    report["granted"]=state;save(report)
    assert "GalleryActivity" in top()
# Show explicit CTA but never open the developing site.
promo=find(rid="retro64LegalGames",attempts=12)
if promo is None:
    promo=scroll_find(rid="retro64LegalGames",max_swipes=4)
assert promo and "Teste Jogos por aqui" in promo[0].get("text","")
report["hubtesters_cta_visible"]=True;save(report);snap("01-home-with-hubtesters")
# English system -> Portuguese native configuration menu.
open_settings_drawer()
snap("02-drawer-open")
for _ in range(4):
    if find(pattern=r"^Biblioteca$",attempts=1):break
    assert match(ui(),rid="drawerNavigation"),"Settings drawer disappeared"
    tap(find(pattern=r"^Configurações$",attempts=4),1.0)
snap("02-drawer-expanded")
assert find(pattern=r"^Biblioteca$",attempts=4), "Portuguese Library settings not found"
assert find(pattern=r"^Áudio$",attempts=2) or scroll_find(pattern=r"^Áudio$",max_swipes=3)
report["settings_menu_ptbr"]=True;save(report);snap("02-portuguese-settings")
close_gallery_drawer()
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
    raise RuntimeError("No indexed fixture image visible in the actual system picker")
# Cancel a second selection and prove the installed cover was not overwritten.
before=cover_hash()
tap(find(rid="retro64CoverEdit"))
assert "GalleryActivity" not in top(),"Second picker did not open"
sh("input","keyevent","BACK");time.sleep(1)
assert "GalleryActivity" in top(),top()
assert cover_hash()==before,"Cancel unexpectedly changed the existing cover"
report["cover_cancel_preserved_hash"]=before;save(report)
# Open the actual selected game title, not the cover '+' whose accessible description includes SaveTest.
tap(find(rid="retro64Home"))
rom_title=find(rid="retro64SelectedTitle",attempts=8)
if rom_title is None:
    tap(find(rid="retro64NavGames"))
    rom_title=scroll_find(rid="text1",max_swipes=6)
assert rom_title and "SaveTest" in rom_title[0].get("text",""),"Selected ROM title not found"
tap(rom_title)
assert "GalleryActivity" in top(),"ROM click reopened a picker or unexpected activity"
snap("06-rom-menu")
settings=scroll_find(pattern=r"^Configurações$")
assert settings, "Per-ROM settings not visible"
tap(settings)
assert "GamePrefsActivity" in top(),top()
swap=scroll_find(pattern=r"^Trocar capa$",max_swipes=16)
snap("06-game-settings")
assert swap, "Portuguese per-ROM cover option missing"
report["settings_cover_route_visible"]=True;save(report);snap("06-cover-option-in-settings")
sh("input","keyevent","BACK");time.sleep(.8)
assert "GalleryActivity" in top(),top()
# A game drawer or a restored expanded settings drawer can cover the Studio tab.
close_gallery_drawer()
tab=find(rid="retro64MiniStudio",attempts=5)
if tab is None:
    tap(find(rid="retro64ThemeToggle"));tab=scroll_find(pattern=r"^Mini Studio$")
tap(tab);time.sleep(.8)
assert "Retro64StudioActivity" in top(),top()
snap("07-mini-studio");report["studio_opened"]=True
sh("input","keyevent","BACK");time.sleep(.6)
save(report)
print("PASS actual Android design checks",report)

# Extended permission release gate. Real Android UI, no auto-grant and no consent bypass.
if os.environ.get("RETRO64_PERMISSION_QA")=="1":
    def await_condition(fn,seconds,message):
        end=time.monotonic()+seconds
        while time.monotonic()<end:
            try:
                val=fn()
                if val:return val
            except (subprocess.SubprocessError,ET.ParseError):pass
            time.sleep(1)
        raise RuntimeError(message)

    def scroll_up_find(pattern,swipes=12):
        for _ in range(swipes+1):
            root=ui();v=match(root,pattern=pattern)
            if v:return v
            rects=[b for n,b in nodes(root) if n.get("scrollable")=="true" and n.get("package")==pkg and b[3]-b[1]>100]
            if not rects:break
            b=max(rects,key=lambda x:(x[2]-x[0])*(x[3]-x[1]));x=(b[0]+b[2])//2;dy=b[3]-b[1]
            sh("input","swipe",str(x),str(b[1]+int(.2*dy)),str(x),str(b[1]+int(.8*dy)),"350");time.sleep(.4)

    # Use isolated test ROM with a renderer previously verified on the virtual GPU.
    tap(find(rid="retro64Home"))
    tap(find(rid="retro64SelectedTitle"))
    tap(scroll_find(pattern=r"^Configurações$"))
    assert "GamePrefsActivity" in top(),top()
    renderer=scroll_find(pattern=r"^Perfil de emulação$|^Emulation profile$")
    if renderer is None:renderer=scroll_up_find(r"^Perfil de emulação$|^Emulation profile$")
    tap(renderer)
    tap(scroll_find(pattern=r"^GlideN64-Fast(?:\s|$)"))
    sh("input","keyevent","BACK");time.sleep(.8)
    close_gallery_drawer()
    # Retain startup evidence if a noisy virtual audio driver floods logcat.
    try:adb("logcat","-G","16M")
    except subprocess.SubprocessError as error:print("Log buffer resize unavailable:",error,flush=True)
    tap(find(rid="retro64Continue"))
    # Capture the actual state even if UIAutomator cannot obtain an idle tree
    # while the game is rendering. This is evidence, not a substitute for the
    # required game controls or the recording checks below.
    def gameplay_ready():
        resumed=top()
        if "GameActivity" not in resumed:
            print("Waiting for gameplay:",resumed,flush=True)
            return False
        try:
            sh("rm","-f","/sdcard/designqa.xml")
            result=sh("uiautomator","dump","/sdcard/designqa.xml")
            if "ERROR" in result.upper():
                raise RuntimeError("UIAutomator dump failed: "+result.strip())
            root=ET.fromstring(adb("exec-out","cat","/sdcard/designqa.xml"))
            # Android 16 first immersive launch opens a SystemUI help overlay.
            # This is an informational "Viewing full screen" tip, not a
            # permission or recording consent. Acknowledge only that exact UI.
            hint=match(root,rid="immersive_cling_title",own=False)
            ok=match(root,rid="ok",own=False)
            if (hint and ok and
                hint[0].get("package")=="com.android.systemui" and
                ok[0].get("package")=="com.android.systemui" and
                hint[0].get("text")=="Viewing full screen" and
                ok[0].get("text")=="Got it" and
                not report.get("system_immersive_tip_acknowledged")):
                (out/"08-system-immersive-tip.xml").write_bytes(ET.tostring(root,encoding="utf-8"))
                (out/"08-system-immersive-tip.png").write_bytes(subprocess.check_output(["adb","exec-out","screencap","-p"]))
                tap(ok,1.0)
                report["system_immersive_tip_acknowledged"]=True
                save(report)
                print("Acknowledged Android SystemUI informational fullscreen tip",flush=True)
                return False
            video=match(root,rid="retro64GameVideo")
            if video:return video
            print("GameActivity resumed but video control not in current UI tree",flush=True)
            (out/"08-gameplay-last-tree.xml").write_bytes(ET.tostring(root,encoding="utf-8"))
        except Exception as error:
            print("GameActivity resumed; accessibility dump error:",repr(error),flush=True)
        return False
    try:
        await_condition(gameplay_ready,90,"Real gameplay UI not reached")
    except RuntimeError:
        (out/"08-gameplay-failure.png").write_bytes(subprocess.check_output(["adb","exec-out","screencap","-p"]))
        (out/"08-gameplay-activities.txt").write_text(sh("dumpsys","activity","activities"))
        (out/"08-gameplay-window.txt").write_text(sh("dumpsys","window","windows"))
        (out/"08-gameplay-app-log.txt").write_text(sh("logcat","-d","GameActivity:D","CoreService:D","ActivityTaskManager:I","AndroidRuntime:E","*:S"))
        raise
    time.sleep(8)
    snap("08-real-gameplay")

    def foreground(name):
        blocks=re.split(r"(?=\n\s*\* ServiceRecord\{)",sh("dumpsys","activity","services",pkg))
        return any(re.search(r"ServiceRecord\{[^\n]*\."+re.escape(name)+r"(?:\s|\})",b) and
                   ("isForeground=true" in b or re.search(r"foregroundId=[1-9]\d*\b",b)) for b in blocks)
    def projection_consent():
        deadline=time.monotonic()+40
        while time.monotonic()<deadline:
            current=top()
            root=ui()
            if "MediaProjection" not in current:
                time.sleep(.6);continue
            dropdown=match(root,pattern=r"^(Share one app|Share a single app|A single app|Compartilhar um app|Um app|Um único app)$",own=False)
            if dropdown:
                tap(dropdown)
                entire=find(pattern=r"^(Entire screen|Tela inteira|Share entire screen|Full screen)$",own=False,attempts=3)
                if entire:tap(entire)
                continue
            positive=match(root,pattern=r"^(Start now|Iniciar agora|Start recording|Start sharing|Share screen|Share|Compartilhar tela|Compartilhar|Iniciar)$",own=False)
            if positive:
                snap("projection-system-consent-"+str(time.time_ns()))
                tap(positive);return
            entire=match(root,pattern=r"^(Entire screen|Tela inteira|Share entire screen|Full screen)$",own=False)
            if entire:tap(entire);continue
            time.sleep(.7)
        raise RuntimeError("No actual Android MediaProjection consent accepted")

    # Dismissing the real system authorization must never start a service.
    tap(find(rid="retro64GameVideo"));tap(find(pattern=r"^Continuar$"))
    await_condition(lambda:"MediaProjection" in top(),20,"Android recording consent was not opened")
    sh("input","keyevent","BACK");time.sleep(1)
    assert not foreground("GameCaptureService") and not foreground("AudioCaptureService")
    assert "GameActivity" in top(),top()
    report["system_consent_cancel_no_service"]=True;save(report)

    def files_in(dir,suffix):
        try:
            return {x.strip() for x in sh("ls",dir).splitlines() if re.fullmatch(r"Retro64-[0-9-]+\."+suffix,x.strip())}
        except subprocess.CalledProcessError:return set()

    for service,button,folder,suffix,tracks in [
        ("GameCaptureService","retro64GameVideo","/sdcard/Movies/Retro64","mp4",{"video","audio"}),
        ("AudioCaptureService","retro64GameAudio","/sdcard/Music/Retro64","wav",{"audio"}),
    ]:
        old=files_in(folder,suffix)
        tap(find(rid=button));tap(find(pattern=r"^Continuar$"))
        projection_consent()
        await_condition(lambda:foreground(service),35,"Actual foreground service not observed: "+service)
        time.sleep(6)
        assert foreground(service),"Capture service failed during recording: "+service
        snap("09-foreground-"+service)
        # Stop via the actual in-app control (works even if notifications were declined).
        tap(find(rid=button))
        fresh=await_condition(lambda: (files_in(folder,suffix)-old) if not foreground(service) else None,65,"No finalized local "+suffix+" after Stop")
        actual=out/("actual-capture."+suffix)
        adb("pull",folder+"/"+sorted(fresh)[-1],str(actual))
        result=json.loads(subprocess.check_output(["ffprobe","-v","error","-show_streams","-show_format","-of","json",str(actual)]))
        assert {s["codec_type"] for s in result["streams"]}>=tracks
        assert float(result["format"]["duration"])>=1.0
        report[service]={"foreground":True,"local_file_valid":True,"duration_seconds":float(result["format"]["duration"]),"tracks":sorted(tracks)}
        save(report)
        assert "GameActivity" in top(),top()
    report["capture_note"]="Silent public-domain fixture; track presence and file validity, not audible quality or physical-device proof."
    report["bluetooth_note"]="Permission status checked; real paired-device connection requires two physical devices."
    report["complete"]=True;save(report)
    print("PASS permission, denial, cover and MediaProjection release gate",report)
