"""Actual Retro64 Studio v411 x86 Android UI import/game tests on private disposable AVD.
No ads, real payments, user accounts, downloads other than approved original ROMs.
Every ROM independently must render native frames, title menu and gameplay after touch input.
No untested result is marked PASS. Artifacts retain raw screenshots + surface crops + OCR + logs.
"""
import hashlib, json, re, subprocess, time, unicodedata, xml.etree.ElementTree as ET
from pathlib import Path
from PIL import Image, ImageStat

pkg="br.com.hubplayer.retro64studio.catalogqa411"
out=Path("dist-catalog-qa");out.mkdir(exist_ok=True)
manifest_path=Path("ops/tests/catalog_originals_manifest.json")
roms=Path("/tmp/retro64-approved-roms")
manifest=json.loads(manifest_path.read_text())
report={"device":"Disposable Android 34 x86_64 AVD, v411 source debug closedOffline; no accounts/ads/billing; GlideN64-Fast UI profile","results":[]}
def save(): (out/"CATALOG-QA.json").write_text(json.dumps(report,ensure_ascii=False,indent=2))
save()
def adb(*a,timeout=22,binary=False):
    b=subprocess.check_output(["adb",*map(str,a)],timeout=timeout)
    return b if binary else b.decode(errors="replace")
def sh(*a,timeout=22):return adb("shell",*a,timeout=timeout)
def ui(timeout=12):
    sh("uiautomator","dump","/sdcard/catalogqa.xml",timeout=timeout)
    return ET.fromstring(adb("exec-out","cat","/sdcard/catalogqa.xml",timeout=timeout))
def rect(n):
    b=list(map(int,re.findall(r'\d+',n.get("bounds",""))))
    return b if len(b)==4 and b[2]>b[0] and b[3]>b[1] else None
def pick(root,rid=None,pattern=None,own=True,enabled=True):
    for n in root.iter("node"):
        if own and n.get("package")!=pkg:continue
        if enabled and n.get("enabled")!="true":continue
        if rect(n) is None:continue
        if rid and n.get("resource-id","").endswith("/"+rid):return n
        if pattern and any(re.search(pattern,t.strip(),re.I) for t in [n.get("text",""),n.get("content-desc",""),n.get("text","")+" "+n.get("content-desc","")]):return n
def find(rid=None,pattern=None,own=True,attempts=4):
    for _ in range(attempts):
        try:
            n=pick(ui(),rid,pattern,own)
            if n is not None:return n
        except (ET.ParseError,subprocess.SubprocessError):pass
        time.sleep(.35)
def tap(n,delay=.55):
    assert n is not None,"Required interface target absent"
    a,b,c,d=rect(n);sh("input","tap",(a+c)//2,(b+d)//2);time.sleep(delay)
def taprid(rid,delay=.55):tap(find(rid=rid),delay)
def taptext(regex,delay=.55,own=True):tap(find(pattern=regex,own=own),delay)
def top():
    return "\n".join(l.strip() for l in sh("dumpsys","activity","activities").splitlines() if re.search("topResumedActivity|mResumedActivity|ResumedActivity",l))
def screenshot(path):
    path.write_bytes(adb("exec-out","screencap","-p",timeout=15,binary=True))
def snapshot(path):
    screenshot(path.with_suffix(".png"))
    try:path.with_suffix(".xml").write_text(ET.tostring(ui(),encoding="unicode"))
    except Exception as e:path.with_suffix(".xml").write_text(str(e))
def label(n):return n.get("text","")+" "+n.get("content-desc","")
def norm(s):
    return re.sub(r'[^A-Z0-9]+','',unicodedata.normalize("NFKD",s.upper()).encode("ascii","ignore").decode())
def scroll_find(pattern,rid=None,own=True,swipes=5):
    for _ in range(swipes+1):
        q=ui();n=pick(q,rid,pattern,own)
        if n is not None:return n
        boxes=[rect(n) for n in q.iter("node") if n.get("scrollable")=="true" and (not own or n.get("package")==pkg) and rect(n)]
        if not boxes:break
        a,b,c,d=max(boxes,key=lambda v:v[3]-v[1]);x=(a+c)//2
        sh("input","swipe",x,b+int(.82*(d-b)),x,b+int(.18*(d-b)),300);time.sleep(.4)
def close_drawer():
    for _ in range(3):
        q=ui()
        if not (pick(q,rid="drawerNavigation") is not None or pick(q,rid="gameSidebar") is not None or pick(q,pattern=r"^(Refresh ROMs|Atualizar ROMs|Usar celular como controle Bluetooth|Profiles|Perfis|Tools|Ferramentas|Escolher capa local|Resume|Retomar)(\s|$)") is not None):return
        sh("input","keyevent","BACK");time.sleep(.6)
def launch_gallery():
    # Actual disposable adult test persona; no account and no optional consent.
    # v411's FamilyPolicy requires a guardian for undisclosed ages, unlike legacy v407.
    # Do not bypass a guardian restriction, modify preferences or grant real age verification.
    sh("am","force-stop",pkg)
    sh("am","start","-W","-n",pkg+"/paulscode.android.mupen64plusae.SplashActivity")
    deadline=time.monotonic()+145
    trace=[]
    sleep_count=0
    while time.monotonic()<deadline:
        try:q=ui(timeout=15)
        except (ET.ParseError,subprocess.SubprocessError) as exc:
            trace.append({"ui_error":str(exc)[:150]});time.sleep(.8);continue
        current=top()
        labels=[label(n).strip() for n in q.iter("node") if label(n).strip() and rect(n)]
        trace.append({"top":current,"labels":labels[:36]})
        if pick(q,pattern=r"^Jogos bloqueados$|^Aguardando o Google Play$",own=False) is not None:
            snapshot(out/"onboarding-protected-or-play-blocked")
            (out/"onboarding-trace.json").write_text(json.dumps(trace,ensure_ascii=False,indent=2))
            raise RuntimeError("Real age signal or guardian gate blocked disposable offline QA")
        tapped=False
        # Match the proven v410/v411 real UI path, but decline every optional permission.
        for pattern in (r"^Continuar sem permissões$",r"^Pular$",r"^Escolher faixa$",r"^18 anos ou mais$",r"^Recusar anúncios$",r"^Recusar opcionais$",r"^Não permitir$|^Don.t allow$"):
            n=pick(q,pattern=pattern,own=False)
            if n is not None:
                print("ONBOARDING_UI:",label(n).strip(),flush=True)
                tap(n,.85);tapped=True;break
        if tapped:continue
        if pick(q,pattern=r"^Privacidade$",own=False) is not None:
            n=pick(q,pattern=r"^Continuar$",own=False)
            if n is not None:
                print("ONBOARDING_UI: continuar (closed-offline privacy)",flush=True)
                tap(n,.85);continue
        if "GalleryActivity" in current and pick(q,rid="retro64Home",enabled=False) is not None:
            close_drawer()
            if len(report["results"])==0:
                snapshot(out/"00-gallery-onboarding")
                (out/"onboarding-trace.json").write_text(json.dumps(trace,ensure_ascii=False,indent=2))
            return
        time.sleep(.8)
    snapshot(out/"onboarding-failure")
    (out/"onboarding-trace.json").write_text(json.dumps(trace,ensure_ascii=False,indent=2))
    raise RuntimeError("Gallery not reached after 145s through real onboarding")
def open_drawer():
    taprid("retro64ThemeToggle")
    for _ in range(5):
        q=ui()
        if pick(q,rid="drawerNavigation") is not None or pick(q,pattern=r"^(Refresh ROMs|Atualizar ROMs|Usar celular como controle Bluetooth|Profiles|Perfis|Tools|Ferramentas)(\s|$)") is not None:return
        n=pick(q,pattern=r"^Configurações$")
        if n is not None:tap(n)
        else:time.sleep(.4)
    raise RuntimeError("Settings drawer did not open")
def configure_fps():
    open_drawer()
    n=find(pattern=r"^(Display|Tela|Exibição)$",attempts=2)
    if n is None:
        taptext(r"^(Settings|Configurações)$")
        n=scroll_find(r"^(Display|Tela|Exibição)$")
    tap(n)
    tap(scroll_find(r"^(Framerate|Taxa de quadros|Taxa de frames)$"))
    tap(scroll_find(r"^(Top left|Superior esquerdo|Canto superior esquerdo)$"))
    assert find(pattern=r"^(Top left|Superior esquerdo|Canto superior esquerdo)$") is not None,"FPS option not selected"
    snapshot(out/"00-fps-settings")
    sh("input","keyevent","BACK");time.sleep(.6);close_drawer()
def configure_profiles():
    # Set the actual UI default profile once; if inaccessible we configure every game separately.
    try:
        open_drawer()
        n=find(pattern=r"^Select Profiles$|^Selecionar perfis$|^Perfis padrão$",attempts=1)
        if n is None:
            taptext(r"^(Profiles|Perfis)$")
            n=scroll_find(r"^Select Profiles$|^Selecionar perfis$|^Perfis padrão$")
        tap(n)
        tap(scroll_find(r"^(Emulation profile|Perfil de emulação)$"))
        tap(scroll_find(r"^GlideN64-Fast\b"))
        assert find(pattern=r"^GlideN64-Fast$") is not None
        snapshot(out/"00-renderer-default")
        sh("input","keyevent","BACK");time.sleep(.5);close_drawer()
        return True
    except Exception:
        launch_gallery();return False
def configure_game():
    taprid("retro64GameSettings")
    tap(scroll_find(r"^(Emulation profile|Perfil de emulação)$"))
    tap(scroll_find(r"^GlideN64-Fast\b"))
    assert find(pattern=r"^GlideN64-Fast$") is not None
    sh("input","keyevent","BACK");time.sleep(.5);close_drawer()
def remove_previous():
    n=find(rid="retro64Remove",attempts=1)
    if n is None:return
    tap(n);n=find(pattern=r"^(Yes|Sim|OK|Retirar|Confirmar)$",own=False,attempts=2)
    if n is None:
        # system positive dialog button; only after verified remove modal in the test collection.
        q=ui();assert pick(q,pattern=r"Retirar da coleção",own=False) is not None
        n=pick(q,rid="button1",own=False)
    tap(n)
    for _ in range(5):
        q=ui();n=pick(q,rid="retro64SelectedTitle",enabled=False)
        if n is not None and "IMPORTEUMJOGO" in norm(label(n)):return
        time.sleep(.4)
    raise RuntimeError("Previous synthetic ROM still in collection")
def import_rom(row,p):
    filename=p.name
    sh("mkdir","-p","/sdcard/Download")
    adb("push",str(p),"/sdcard/Download/"+filename)
    assert sh("sha256sum","/sdcard/Download/"+filename).split()[0]==row["sha256"]
    taprid("retro64Add");taprid("buttonFilePicker")
    n=find(pattern=r"^"+re.escape(filename)+r"$",own=False,attempts=2)
    if n is None:
        menu=find(pattern=r"Show roots|Open navigation drawer|Mostrar raízes|Abrir gaveta",own=False,attempts=2)
        if menu is not None:tap(menu)
        n=find(pattern=r"^Downloads$|^Transferências$",own=False,attempts=2)
        if n is not None:tap(n)
        n=find(pattern=re.escape(filename),own=False,attempts=3)
    tap(n,.25)
    # Await file cache and gallery.
    for _ in range(10):
        q=ui();sel=pick(q,rid="retro64SelectedTitle",enabled=False)
        if sel is not None and "IMPORTEUMJOGO" not in norm(label(sel)) and pick(q,rid="retro64Continue") is not None and "GalleryActivity" in top():
            selected=label(sel).strip()
            assert norm(row["header"]) in norm(selected) or norm(filename[:-4]) in norm(selected) or norm(selected) in norm(row["header"]),f"Imported file title does not match: {selected} vs {row['header']}"
            return selected
        time.sleep(.25)
    raise RuntimeError("Actual file picker import did not populate library")
def crop_and_text(raw,box,crop):
    with Image.open(raw) as im:
        x1,y1,x2,y2=box
        assert im.width>=x2 and im.height>=y2
        c=im.crop((x1,y1,x2,y2)).convert("RGB")
        # Native viewport only, not Retro64's toolbar or touch controls.
        stat=ImageStat.Stat(c.convert("L"))
        if stat.stddev[0]<9 or stat.mean[0]<8:return "",False
        c.save(crop)
        # Resize to >=960px to accommodate the N64's bitmap font. OCR is a conservative gate.
        w,h=c.size
        c=c.resize((max(960,w),round(h*max(960,w)/w)),Image.Resampling.NEAREST)
        tmp=crop.with_suffix(".ocr.png");c.save(tmp)
        try:
            t=subprocess.check_output(["tesseract",str(tmp),"stdout","--psm","11","-l","eng"],stderr=subprocess.DEVNULL,timeout=7).decode(errors="replace")
        finally:tmp.unlink(missing_ok=True)
        crop.with_suffix(".txt").write_text(t)
        return t,True
def is_menu(t):
    z=norm(t)
    return "JOGAR" in z and any(x in z for x in ("OPCO","COMO","START","CREDIT","HUBPLAYER"))
def is_game(t):
    z=norm(t)
    # All 20 authored games render at least two of these terms in their HUDs.
    return ("PTS" in z or "PONTO" in z or "FASE" in z) and any(x in z for x in ("TEMPO","SEG","FASE","HP","VIDAS","DIST","COLETA","RECORDE","NIVEL","TURBO","VOLTA","PORT"))
def is_logo(t):
    z=norm(t);return "FITOWAY" in z or "FITOWAYLABS" in z
def gameplay(row,sub):
    close_drawer()
    adb("logcat","-c")
    taprid("retro64Continue",.05)
    # Capture raw frames immediately through first boot, independent of marker.
    surface=overlay=None
    menu=logo=None;game=None;marker=False
    frames=[]
    # Keep consecutive startup captures (actual screenshot sequence).
    for i in range(30):
        f=sub/f"boot-{i:02}.png";screenshot(f);frames.append(f)
        if i%4==0:
            try:
                q=ui(timeout=7)
                s=pick(q,rid="shaderSurface",enabled=False)
                if s is None:s=pick(q,rid="retro64GameViewport",enabled=False)
                o=pick(q,rid="gameOverlay",enabled=False)
                if s is not None and o is not None:surface,overlay=rect(s),rect(o)
            except (ET.ParseError,subprocess.SubprocessError):pass
        if surface and overlay:
            # first pass uses prior raw frames only if dimensions match; crop observed bounds
            for raw in frames:
                if raw.with_suffix(".checked").exists():continue
                try:
                    t,ok=crop_and_text(raw,surface,raw.with_name(raw.stem+"-native.png"))
                except (AssertionError,subprocess.SubprocessError):continue
                raw.with_suffix(".checked").touch()
                if ok and is_logo(t) and logo is None:logo=raw.name
                if ok and is_menu(t) and not is_logo(t):menu=raw.name;break
            if menu:break
        time.sleep(.25)
    assert surface and overlay and "GameActivity" in top(),"Native game surface never opened"
    # Confirm marker independently of screenshots.
    logs=adb("logcat","-d","-s","Retro64ClosedQA:I","GamePrefs:I","AndroidRuntime:E","libc:F","DEBUG:F","*:S")
    (sub/"native.log").write_text(logs)
    marker="native frames confirmed" in logs
    if not marker:
        for _ in range(12):
            time.sleep(.5);logs=adb("logcat","-d","-s","Retro64ClosedQA:I","GamePrefs:I","AndroidRuntime:E","libc:F","DEBUG:F","*:S")
            if "native frames confirmed" in logs:marker=True;break
    (sub/"native.log").write_text(logs)
    assert marker,"Real native frames marker absent"
    assert "emulation profile found: GlideN64-Fast" in logs,"Actual profile not observed"
    # START touch at exact logical skin anchor from bundled Analog profile.
    # buttonS width 94 height 87, default screen density 420 / reference 260.
    x1,y1,x2,y2=overlay;w=x2-x1;h=y2-y1
    sw,shh=94*420/260,87*420/260
    start=(int(x1+w/2),int(y1+.05*(h-shh)+shh/2))
    # If OCR did not recognize menu, wait further and record it before input.
    if menu is None:
        for i in range(4):
            raw=sub/f"menu-{i}.png";screenshot(raw)
            t,ok=crop_and_text(raw,surface,raw.with_name(raw.stem+"-native.png"))
            if is_menu(t) and not is_logo(t):menu=raw.name;break
            time.sleep(.4)
    # A menu can require START to exit animated title; do not start blindly beyond one attempt.
    if menu is None:
        sh("input","tap",*start);time.sleep(.65)
        raw=sub/"menu-after-start.png";screenshot(raw);t,ok=crop_and_text(raw,surface,raw.with_name(raw.stem+"-native.png"))
        if is_menu(t) and not is_logo(t):menu=raw.name
    # Press actual virtual START to choose JOGAR (default selected); prove gameplay independently by HUD.
    for i in range(3):
        sh("input","tap",*start);time.sleep(1.05)
        raw=sub/f"game-{i}.png";screenshot(raw)
        t,ok=crop_and_text(raw,surface,raw.with_name(raw.stem+"-native.png"))
        if ok and is_game(t) and not is_menu(t):game=raw.name;break
    # A second actual frame + changing pixels in native viewport after analog direction is stronger than nonblack alone.
    x=int(x1+.05*(w-160)+80);y=int(y1+.95*(h-160)+80)
    sh("input","swipe",x,y,min(x2-12,x+50),y,550);time.sleep(.3)
    raw=sub/"game-after-analog.png";screenshot(raw)
    t,ok=crop_and_text(raw,surface,raw.with_name(raw.stem+"-native.png"))
    game2=ok and is_game(t) and not is_menu(t)
    logs2=adb("logcat","-d","-s","Retro64ClosedQA:I","GamePrefs:I","AndroidRuntime:E","libc:F","DEBUG:F","*:S")
    (sub/"native.log").write_text(logs2)
    crash=adb("logcat","-b","crash","-d")
    (sub/"crash.log").write_text(crash)
    assert pkg not in crash,"Isolated package crash"
    assert "GameActivity" in top(),"GameActivity lost foreground"
    # A missing OCR stage is a conservative partial, not a fabricated successful title.
    return {"native_frames":marker,"surface_bounds":surface,"controls_bounds":overlay,"logo_screenshot":logo,"menu_screenshot":menu,"gameplay_screenshot":game,"gameplay_after_analog":bool(game2),"touch_start_coordinate":start,
            "status":"PASS" if logo and menu and game and game2 else "PARTIAL_ACTUAL_RENDER_REVIEW_REQUIRED"}
def main():
    assert len(manifest)==20
    try:
        launch_gallery();configure_fps();default=configure_profiles()
    except Exception as e:
        report["setup_error"]=str(e);save()
        try:snapshot(out/"00-setup-failure")
        except Exception:pass
        try:(out/"setup-log.txt").write_text(adb("logcat","-d","-s","Retro64ClosedQA:I","GalleryActivity:I","AndroidRuntime:E","libc:F","DEBUG:F","*:S"))
        except Exception:pass
        raise
    report["default_renderer_UI"]=default;save()
    fail_streak=0
    for row in manifest:
        sub=out/row["slug"];sub.mkdir(exist_ok=True)
        p=roms/(row["slug"]+".z64")
        result={"slug":row["slug"],"sha256":row["sha256"],"status":"FAIL"}
        try:
            assert hashlib.sha256(p.read_bytes()).hexdigest()==row["sha256"]
            launch_gallery();remove_previous()
            # Remove only prior synthetic fixtures in a disposable virtual device.
            sh("rm","-f","/sdcard/Download/*.z64")
            result["selected_title"]=import_rom(row,p)
            snapshot(sub/"import-confirmed")
            if not default:configure_game()
            result.update(gameplay(row,sub))
            fail_streak=0
        except Exception as e:
            result["error"]=str(e)[:600];fail_streak+=1
            try:snapshot(sub/"failure")
            except Exception:pass
            try:(sub/"failure-log.txt").write_text(adb("logcat","-d","-s","Retro64ClosedQA:I","GamePrefs:I","AndroidRuntime:E","libc:F","DEBUG:F","*:S"))
            except Exception:pass
        report["results"].append(result);save();print(json.dumps(result,ensure_ascii=False),flush=True)
        if fail_streak>=3:
            report["stopped"]="3 consecutive setup/runtime failures; bounded run, no unverified pass"
            save();break
    assert len(report["results"])==20 and all(r["status"]=="PASS" for r in report["results"]), "Not all 20 ROMs completed and passed strict screenshot+runtime QA"
if __name__=="__main__": main()
