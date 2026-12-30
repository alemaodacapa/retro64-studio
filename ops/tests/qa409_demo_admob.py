"""Actual Play closed x86 QA with a pinned silent public-domain ROM.
Unedited Android screenrecord captures only synthetic UI; no account/ads/network.
Release jobs require real native frames, actual capture output and checkpoint.
"""
import subprocess,time,re,xml.etree.ElementTree as ET,os,signal,json,atexit
from pathlib import Path
out=Path("dist-demo");out.mkdir(exist_ok=True)
pkg="br.com.hubplayer.retro64studio.consent409demoqa"
report={"monetization_qa":"Disposable synthetic adult fixture only; actual UMP and official Google demo ad SDK. Synthetic free only for debug no-key demo. No real age/ownership verification, account or payment; no ad clicks.","rom":"SaveTest-N64 by Christopher Bonhage, Unlicense, verified author commit 74235925e30d21f89e68151f554bdb577cdbcf37","test_mode":"synthetic Android x86, network allowed solely for Google demo QA, no account; actual screenrecord"}
def save(): (out/"FGS-QA.json").write_text(json.dumps(report,indent=2))
save()
def adb(*a,timeout=50):return subprocess.check_output(["adb",*a],timeout=timeout).decode(errors="replace")
def sh(*a,timeout=50):return adb("shell",*a,timeout=timeout)
def ui():
 sh("uiautomator","dump","/sdcard/retroqa.xml")
 return ET.fromstring(adb("exec-out","cat","/sdcard/retroqa.xml"))
def find(name=None,pattern=None,own=True,attempts=10):
 for _ in range(attempts):
  try:
   for n in ui().iter("node"):
    if own and n.get("package")!=pkg:continue
    if n.get("enabled")!="true":continue
    b=list(map(int,re.findall(r"\d+",n.get("bounds",""))))
    if len(b)!=4 or b[2]<=b[0] or b[3]<=b[1]:continue
    if name and n.get("resource-id","").endswith("/"+name):return n
    if pattern and re.search(pattern,n.get("text","")+" "+n.get("content-desc",""),re.I):return n
  except (ET.ParseError,subprocess.SubprocessError):pass
  time.sleep(1)
 return None
def press(n,delay=1):
 if n is None:raise RuntimeError("Expected UI target unavailable")
 b=list(map(int,re.findall(r"\d+",n.get("bounds",""))));assert len(b)==4 and b[2]>b[0] and b[3]>b[1]
 sh("input","tap",str((b[0]+b[2])//2),str((b[1]+b[3])//2));time.sleep(delay)
def tap(name=None,pattern=None,own=True,attempts=10,delay=1):press(find(name,pattern,own,attempts),delay)
def trace(stage):
 # Synthetic only: top/resumed activity + selected diagnostic log tags; no payloads.
 try:
  activities=sh("dumpsys","activity","activities")
  top="\n".join(l.strip() for l in activities.splitlines() if re.search("mResumedActivity|topResumedActivity|ResumedActivity",l))
  service_lines=[]
  try:
   for line in sh("dumpsys","activity","services",pkg).splitlines():
    if re.search(r"ServiceRecord\{|isForeground=|foregroundId=|foregroundServiceType=",line):service_lines.append(line.strip())
  except subprocess.SubprocessError:pass
  logs=adb("logcat","-d","-s","GamePrefs:I","Retro64ClosedQA:I","Retro64DemoQA:I","Retro64ReturnQA:I","AndroidRuntime:E","libc:F","DEBUG:F","*:S")
  with (out/"gate-trace.txt").open("a") as f:
   f.write("\n=== "+stage+" ===\n"+top+"\n"+"\n".join(service_lines)+"\n"+logs[-24000:]+"\n")
  return top
 except Exception as e:
  with (out/"gate-trace.txt").open("a") as f:f.write("\nTrace unavailable: "+stage+": "+type(e).__name__+"\n")
  return ""
atexit.register(trace,"final state")
def drawer_visible():
 # Underlying library buttons can still be returned by UIAutomator while covered.
 # Recognize actual drawer labels unique to navigation/game drawer.
 for n in ui().iter("node"):
  if n.get("package")!=pkg:continue
  val=(n.get("text","")+" "+n.get("content-desc","")).strip()
  if re.search(r"^(Refresh ROMs|Atualizar ROMs|Usar celular como controle Bluetooth|Profiles|Perfis|Tools|Ferramentas|Escolher capa local|Resume|Retomar)(\s|$)",val,re.I):
   b=list(map(int,re.findall(r"\d+",n.get("bounds",""))))
   if len(b)==4 and b[2]>b[0] and b[3]>b[1]:return True
 return False
def close_library_drawer():
 top=trace("before closing library drawer")
 assert "GalleryActivity" in top,"Gallery not resumed"
 for _ in range(3):
  if not drawer_visible():break
  sh("input","keyevent","BACK");time.sleep(1.2)
 assert not drawer_visible(),"Navigation drawer still obscures library"
 assert "GalleryActivity" in trace("library drawer closed") and find(name="retro64Continue",attempts=4) is not None
def start_real_game():
 close_library_drawer()
 tap(name="retro64Continue",delay=.6)
 deadline=time.time()+15
 while time.time()<deadline:
  top=trace("after Continue")
  if "GameActivity" in top:return
  time.sleep(.5)
 raise RuntimeError("Continue never opened GameActivity")
def scroll_find(pattern,max_swipes=7):
 # Navigate actual preference list; never alter persisted preferences through ADB.
 for _ in range(max_swipes+1):
  n=find(pattern=pattern,attempts=1)
  if n is not None:return n
  nodes=list(ui().iter("node"))
  rects=[]
  for node in nodes:
   if node.get("package")==pkg and node.get("scrollable")=="true":
    b=list(map(int,re.findall(r"\d+",node.get("bounds",""))))
    if len(b)==4 and b[3]-b[1]>100:rects.append(b)
  if not rects:raise RuntimeError("No scrollable UI while looking for "+pattern)
  x1,y1,x2,y2=max(rects,key=lambda b:(b[2]-b[0])*(b[3]-b[1]))
  x=(x1+x2)//2
  sh("input","swipe",str(x),str(y1+int((y2-y1)*.80)),str(x),str(y1+int((y2-y1)*.25)),"400")
  time.sleep(.5)
 raise RuntimeError("Could not find UI setting "+pattern)
def choose_renderer():
 # SaveTest specific profile only. This is not a changed product default.
 rec=screen_start("01b-real-per-rom-graphics-profile")
 try:
  setting=find(name="retro64GameSettings",attempts=1)
  if setting is not None:press(setting)
  else:
   tap(name="retro64SelectedTitle")
   node=find(pattern="^(Settings|Configurações)\\s*$",attempts=2)
   if node is None:node=scroll_find("^(Settings|Configurações)\\s*$")
   press(node)
  press(scroll_find("^(Emulation profile|Perfil de emulação)\\s*$"))
  press(scroll_find("^GlideN64-Fast\\b"))
  assert find(pattern="^GlideN64-Fast\\s*$",attempts=5) is not None, "Selected renderer not visible in actual preferences"
  report["per_rom_renderer_ui"]="GlideN64-Fast"
  report["previous_renderer_failure"]="Prior diagnostic run 52719947699 / artifact 18227807509: SwiftShader x86 Glide64mk2 UpdateScreen SIGSEGV; unchanged ARM64 default."
  save()
  sh("input","keyevent","BACK");time.sleep(1.2)
  close_library_drawer()
 finally:screen_end(rec)
def open_general_drawer():
 close_library_drawer()
 tap(name="retro64ThemeToggle")
 tap(pattern="^Configurações")
 assert drawer_visible(),"General navigation drawer did not appear"
def enable_fps_overlay():
 # Required real user setting: marker lives behind isFpsEnabled.
 rec=screen_start("01c-real-framerate-setting")
 try:
  open_general_drawer()
  item=find(pattern=r"^(Display|Tela|Exibição)\s*$",attempts=2)
  if item is None:
   tap(pattern=r"^(Settings|Configurações)\s*$")
   item=scroll_find(r"^(Display|Tela|Exibição)\s*$")
  press(item)
  assert "DisplayPrefsActivity" in trace("display settings opened")
  press(scroll_find(r"^(Framerate|Taxa de quadros)\s*$"))
  press(scroll_find(r"^(Top left|Superior esquerdo|Canto superior esquerdo)\s*$"))
  assert find(pattern=r"^(Top left|Superior esquerdo|Canto superior esquerdo)\s*$",attempts=5) is not None,"FPS setting summary not changed"
  report["framerate_ui"]="Top left";save();trace("FPS overlay selected")
  sh("input","keyevent","BACK");time.sleep(1.2)
  close_library_drawer()
 finally:screen_end(rec)
def expect_log(text,minimum=1,seconds=65,tag="Retro64ClosedQA:I"):
 deadline=time.time()+seconds
 while time.time()<deadline:
  logs=adb("logcat","-d","-s",tag,"*:S")
  if logs.count(text)>=minimum:trace("passed log: "+text);return
  time.sleep(2)
 trace("FAILED log gate: "+text)
 raise RuntimeError("Real runtime evidence absent: "+text)
def log_pids(message):
 logs=adb("logcat","-d","-v","threadtime","-s","Retro64ClosedQA:I","*:S")
 return {int(m.group(1)) for m in re.finditer(r"(?m)^\d{2}-\d{2}\s+\S+\s+(\d+)\s+\d+\s+I\s+Retro64ClosedQA:\s+"+re.escape(message)+r"(?: ms=\d+)?\s*$",logs)}
def await_new_pid(message,exclude,seconds=90):
 deadline=time.time()+seconds
 while time.time()<deadline:
  observed=log_pids(message)-exclude
  if observed:
   trace("new PID "+message+": "+str(sorted(observed)));return observed
  time.sleep(2)
 trace("FAILED distinct PID "+message)
 raise RuntimeError("No distinct PID runtime marker: "+message)
def await_checkpoint_from(pids,seconds=60):
 deadline=time.time()+seconds
 while time.time()<deadline:
  if log_pids("checkpoint committed")&pids:
   trace("checkpoint from restored process");return
  time.sleep(2)
 raise RuntimeError("Checkpoint from restored native process missing")
def verify_local_checkpoint():
 # Read only the test app's synthetic checkpoint signature; report no ROM paths/data.
 listing=adb("shell",f"run-as {pkg} find files/GameData -type f -name '*.complete'").splitlines()
 assert listing,"No committed marker in test local app storage"
 latest=sorted(listing)[-1]
 assert re.fullmatch(r"[A-Za-z0-9_./ (),+-]+",latest),"Unexpected synthetic marker path"
 import shlex
 state=latest[:-len(".complete")]
 signature=adb("shell",f"run-as {pkg} cat {shlex.quote(latest)}").strip()
 size=adb("shell",f"run-as {pkg} stat -c %s {shlex.quote(state)}").strip()
 digest=adb("shell",f"run-as {pkg} sha256sum {shlex.quote(state)}").split()[0]
 assert int(size)>0 and signature==size+":"+digest,"Native checkpoint marker does not match actual byte count/SHA"
 return len(listing)
def await_core_stopped(seconds=40):
 deadline=time.time()+seconds
 while time.time()<deadline and service_record("CoreService") is not None:time.sleep(1)
 assert service_record("CoreService") is None,"Core remained active after close"
def open_restored(exclude):
 sh("am","start","-W","-n",pkg+"/paulscode.android.mupen64plusae.SplashActivity")
 deadline=time.time()+50
 while time.time()<deadline:
  top=trace("reopen launcher result")
  if "GameActivity" in top:break
  if "GalleryActivity" in top and find(name="retro64Continue",attempts=1) is not None:
   start_real_game();break
  time.sleep(1)
 else:raise RuntimeError("App did not resume Gallery or GameActivity")
 pids=await_new_pid("native frames confirmed",exclude,seconds=90)
 await_checkpoint_load(pids)
 assert "GameActivity" in trace("restored native frame and load") and service_record("CoreService") is not None
 return pids
def await_checkpoint_load(pids,seconds=60):
 deadline=time.time()+seconds
 while time.time()<deadline:
  if log_pids("checkpoint load complete")&pids:trace("restored native checkpoint load callback");return
  if log_pids("checkpoint load failed")&pids:raise RuntimeError("Native checkpoint load failed")
  time.sleep(2)
 raise RuntimeError("No native LOADCOMPLETE result on restored process")
def rotate_and_restore():
 before=ui().get("rotation")
 assert before in ("0","1","2","3"),"Initial display rotation not observable"
 emulation_process=pkg+":EmulationProcess"
 before_pids=sh("pidof",emulation_process).strip()
 assert before_pids and service_record("CoreService") is not None
 # FULL_SENSOR activity needs an actual virtual-device rotation.
 # The emulator console rotates the device physically (not user_rotation).
 def rotate():
  response=adb("emu","rotate")
  assert re.search(r"(?m)^OK\s*$",response),"Emulator rejected rotate: "+response
 def wait_rotation(allowed,seconds=12):
  deadline=time.monotonic()+seconds
  while time.monotonic()<deadline:
   try:
    current=ui().get("rotation")
    if current in allowed:return current
   except (ET.ParseError,subprocess.SubprocessError):pass
   time.sleep(.5)
  return None
 landscape=before in ("1","3")
 target=("0","2") if landscape else ("1","3")
 changed=None;rotations=0
 try:
  # Virtual rotate increments vary by console version; bound attempts.
  for _ in range(4):
   rotate();rotations+=1
   changed=wait_rotation(target)
   if changed is not None:break
  assert changed is not None,"Actual AVD console rotation did not occur"
  assert "GameActivity" in trace("rotation observed "+before+" -> "+changed)
  assert service_record("CoreService") is not None and not fg_service("CoreService"),"Core not retained while rotating"
 finally:
  restored=wait_rotation((before,),seconds=2)
  if rotations:
   for _ in range(8):
    if restored==before:break
    rotate()
    restored=wait_rotation((before,))
 assert restored==before,"AVD did not restore original rotation"
 assert find(name="retro64GameVideo",attempts=6) is not None
 assert sh("pidof",emulation_process).strip()==before_pids,"Native session process changed during rotation"
 assert service_record("CoreService") is not None and not fg_service("CoreService")
 assert not fg_service("GameCaptureService")
 report["rotation_observed"]={"before":before,"changed":changed,"restored":restored,"native_process_retained":True}
 trace("virtual device rotation restored")
def screen_start(label):
 path="/sdcard/"+label+".mp4"
 sh("rm","-f",path)
 p=subprocess.Popen(["adb","shell","screenrecord","--time-limit","180","--bit-rate","4000000",path],stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL)
 time.sleep(1)
 return p,path,label
def screen_end(rec):
 p,path,label=rec
 try:sh("pkill","-INT","screenrecord")
 except subprocess.CalledProcessError:pass
 try:p.wait(timeout=15)
 except subprocess.TimeoutExpired:p.terminate();p.wait(timeout=5)
 adb("pull",path,str(out/(label+".mp4")))
 assert (out/(label+".mp4")).stat().st_size>1024
 return
def shade():
 sh("cmd","statusbar","expand-notifications");time.sleep(1.3)
def collapse():
 sh("cmd","statusbar","collapse");time.sleep(.4)
def services():
 return sh("dumpsys","activity","services",pkg)
def service_record(name):
 st=services();blocks=re.split(r'(?=\n\s*\* ServiceRecord\{)',st)
 for block in blocks:
  if re.search(r"(?m)^\s*\*\s+ServiceRecord\{[^\n]*\."+re.escape(name)+r"(?:\s|\})",block):
   return block
 return None
def fg_service(name):
 block=service_record(name)
 return block is not None and ("isForeground=true" in block or re.search(r"foregroundId=[1-9]\d*\b",block) is not None)
def verify_no_ad_work(stage):
 # Fresh synthetic device; no SDK jobs or WorkManager DB before age/consent.
 dbs=adb("shell",f"run-as {pkg} find . -name '*workdb*'").strip()
 assert not dbs,"WorkManager database unexpectedly created"
 jobs=sh("dumpsys","jobscheduler")
 matching=[line for line in jobs.splitlines() if pkg in line and "androidx.work.impl.background.systemjob.SystemJobService" in line]
 assert not matching,"Unexpected Ads WorkManager job for this test app"
 report[stage]={"workdb_absent":True,"work_job_count":len(matching)};save()
def launch():
 sh("am","start","-W","-n",pkg+"/paulscode.android.mupen64plusae.SplashActivity")
 assert find(name="retro64Home") is not None

def demo_logs():
 return adb("logcat","-d","-s","Retro64DemoQA:I","Retro64ReturnQA:I","*:S")
def wait_demo(pattern,seconds=45):
 deadline=time.monotonic()+seconds
 while time.monotonic()<deadline:
  logs=demo_logs()
  if re.search(pattern,logs):return logs
  time.sleep(.5)
 return demo_logs()
def no_slots():
 assert find(name="retro64BannerSlot",attempts=1) is None
 assert find(name="retro64HouseSlot",attempts=1) is None
 assert find(name="retro64Donate",attempts=1) is None
def review_ads():
 tap(name="retro64ThemeToggle")
 tap(pattern=r"^Privacidade e faixa etária\s*$")
 tap(pattern=r"^Rever consentimento opcional\s*$")
def revoke():
 review_ads()
 tap(pattern=r"^Recusar anúncios\s*$")
 time.sleep(1)
 no_slots()
 report["local_revocation_ui_slots_hidden"]=True;save()
def store_demo_log():
 # Only our debug events: status/codes, no ad creative, account, ID, or payloads.
 (out/"demo-sdk-status.txt").write_text(demo_logs())
atexit.register(store_demo_log)
def blocked(reason):
 report["outcome"]=reason
 report["demo_loaded"]=False
 report["actual_purchase_attempted"]=False
 report["ad_clicks"]=0
 save()
# This branch simulates ONLY store age; TLS check is performed inside this AVD
# before the fixture reports adult. UMP and GMA are never mocked.
rec=screen_start("00-actual-local-consent-and-network-probe")
try:
 tap(pattern=r"^18 anos ou mais\s*$")
 logs=wait_demo("synthetic_adult_fixture=",seconds=45)
 assert "synthetic_adult_fixture=" in logs,"Synthetic fixture callback missing"
 if "google_https_reachable=true" not in logs:
  tap(pattern=r"^Continuar\s*$")
  no_slots();verify_no_ad_work("network_blocked_no_work")
  assert "ump_update_requested" not in demo_logs()
  blocked("AVD_GOOGLE_HTTPS_UNREACHABLE_NO_AD_REQUEST")
  raise SystemExit(0)
 report["google_https_reachable_in_avd"]=True
 report["age_signal"]="synthetic affirmative adult only, NOT actual Play Age Signals"
 tap(pattern=r"^Recusar anúncios\s*$")
 no_slots();verify_no_ad_work("decline_no_work")
 assert "ump_update_requested" not in demo_logs(),"UMP initialized despite first refusal"
 report["initial_local_decline_no_ump_or_ad_slots"]=True;save()
 review_ads()
 tap(pattern=r"^Aceitar anúncios\s*$")
 report["local_accept_ui"]=True;save()
finally:screen_end(rec)
# Actual UMP update and form. Never force or mock consent when unavailable.
rec=screen_start("01-actual-ump-consent-response")
try:
 deadline=time.monotonic()+90
 acted_on_form=False
 logs=""
 while time.monotonic()<deadline:
  logs=demo_logs()
  if re.search(r"ump_(?:update_error|init_exception|update_exception|form_exception)|ump_form_done ok=false|ump_form_done ok=true canRequest=false",logs):break
  if "ump_form_done ok=true canRequest=true" in logs:break
  if "ump_update_success" in logs and not acted_on_form:
   # Consent dialog only, before any gameplay/possible ad window.
   # Prefer refusal for personalized data if the SDK shows an explicit choice.
   n=find(pattern=r"^(Do not consent|Reject all|Não consentir|Recusar tudo|Rejeitar tudo)\s*$",own=False,attempts=1)
   if n is None:
    n=find(pattern=r"^(Consent|Accept all|Aceitar tudo|Consentir|I agree|Concordo)\s*$",own=False,attempts=1)
   if n is not None:
    assert "mobileads_initialize_requested" not in logs
    press(n);acted_on_form=True
    report["ump_form_button_clicked_synthetic_user"]=True;save()
  time.sleep(.6)
 logs=demo_logs()
 report["ump_update_success"]="ump_update_success" in logs
 report["ump_current_form_can_request_ads"]="ump_form_done ok=true canRequest=true" in logs
 if not report["ump_current_form_can_request_ads"]:
  assert "mobileads_initialize_requested" not in logs
  no_slots();verify_no_ad_work("ump_blocked_no_work")
  blocked("UMP_UNAVAILABLE_OR_NO_CURRENT_PERMISSION_DEMO_REQUEST_BLOCKED")
  # If a form still covers the local UI, leave it untouched rather than fake consent.
  raise SystemExit(0)
 assert "mobileads_initialize_requested" not in logs,"GMA started before natural break"
 no_slots();report["no_ads_before_natural_break"]=True;save()
finally:screen_end(rec)
# Import the same legal silent ROM and explicitly select the virtual renderer.
rec=screen_start("02-real-local-rom-import")
try:
 tap(name="retro64Add");tap(name="buttonFilePicker")
 rom=find(pattern="SaveTest\\.z64",own=False,attempts=3)
 if rom is None:
  menu=find(pattern="Show roots|Open navigation drawer|Mostrar raízes|Abrir gaveta",own=False,attempts=3)
  if menu is not None:press(menu);tap(pattern="^Downloads|^Transferências",own=False,attempts=5)
  rom=find(pattern="SaveTest\\.z64",own=False,attempts=8)
 press(rom,delay=.15)
 assert find(name="retro64Continue",attempts=15) is not None
finally:screen_end(rec)
choose_renderer();enable_fps_overlay()
start_real_game();expect_log("native frames confirmed",seconds=90)
native_pids=log_pids("native frames confirmed")
assert native_pids and "GameActivity" in trace("gameplay before natural ad eligibility")
# Config rotation retains native session; Home is not an explicit game exit.
rec=screen_start("03a-real-rotation-home-and-resume-no-ad")
try:
 rotate_and_restore()
 report["rotation_same_native_process"]=True;save()
 assert "mobileads_initialize_requested" not in demo_logs()
 sh("input","keyevent","HOME");await_checkpoint_from(native_pids);await_core_stopped()
 report["home_checkpoint_verified"]=verify_local_checkpoint()
 assert "cleanup complete ticket offered=true" not in demo_logs()
 assert "gallery matched return consumed=true" not in demo_logs()
 assert "mobileads_initialize_requested" not in demo_logs()
 native_pids=open_restored(native_pids)
 report["home_reopened_native_pids"]=sorted(native_pids)
 verify_no_ad_work("home_no_work_no_ad_ticket")
 save()
finally:screen_end(rec)
# Real active time, no preference/ledger/clock injection, no mid-game ad.
time.sleep(230)
assert "GameActivity" in trace("after real game activity") and service_record("CoreService") is not None
assert "mobileads_initialize_requested" not in demo_logs(),"GMA started during active gameplay"
report["real_gameplay_wait_seconds"]=230;save()
rec=screen_start("03-real-exit-and-demo-ad")
try:
 exit_item=find(pattern=r"^(Exit|Sair)\s*$",attempts=1)
 if exit_item is None:
  sh("input","keyevent","BACK");time.sleep(1)
  exit_item=find(pattern=r"^(Exit|Sair)\s*$",attempts=3)
 dialog=find(pattern="Are you sure you want to stop playing|Você tem certeza que quer parar de jogar",attempts=1)
 if dialog is None:
  press(exit_item);dialog=find(pattern="Are you sure you want to stop playing|Você tem certeza que quer parar de jogar",attempts=5)
 assert dialog is not None
 tap(pattern=r"^OK\s*$",delay=.1)
 logs=wait_demo(r"explicit exit active_ms=\d+ real=(?:true|false) capture=(?:true|false) eligible=",seconds=15)
 m=re.search(r"explicit exit active_ms=(\d+) real=(true|false) capture=(true|false) eligible=(true|false)",logs)
 assert m is not None,"No real explicit exit measurement"
 report["natural_exit_active_ms"]=int(m.group(1))
 report["natural_exit_real_session"]=m.group(2)=="true"
 report["natural_exit_capture_busy"]=m.group(3)=="true"
 report["natural_exit_eligible"]=m.group(4)=="true";save()
 if not report["natural_exit_eligible"]:
  assert "mobileads_initialize_requested" not in logs
  blocked("REAL_ACTIVE_TIME_OR_RETURN_GATE_NOT_MET")
  raise SystemExit(0)
 logs=wait_demo("cleanup complete ticket offered=",seconds=25)
 report["cleanup_ticket_offered"]="cleanup complete ticket offered=true" in logs
 assert report["cleanup_ticket_offered"],"No actual ticket after completed native cleanup"
 logs=wait_demo("gallery matched return consumed=",seconds=25)
 report["gallery_matched_consumed"]="gallery matched return consumed=true" in logs
 assert report["gallery_matched_consumed"],"Gallery did not consume its matching returned ticket"
 assert logs.count("gallery matched return consumed=true")==1
 # Wait for actual demo callback, not a simulated impression. No ad interaction.
 logs=wait_demo(r"demo_(?:native|banner)_loaded_visible|demo_banner_failed|workmanager_prepare_failed|mobileads_initialize_exception",seconds=35)
 report["workmanager_prepared"]="workmanager_prepared_after_consent" in logs
 report["mobileads_initialized_callback"]="mobileads_initialize_callback" in logs
 loaded="demo_banner_loaded_visible" in logs or "demo_native_loaded_visible" in logs
 report["demo_loaded"]=loaded
 report["demo_format"]="native" if "demo_native_loaded_visible" in logs else "banner" if loaded else None
 if loaded:
  (out/"demo-visible.png").write_bytes(subprocess.check_output(["adb","exec-out","screencap","-p"],timeout=10))
  report["actual_visible_slot_ui"]=find(name="retro64BannerSlot",attempts=1) is not None
  report["outcome"]="GOOGLE_DEMO_AD_LOADED_CALLBACK_NO_CLICK"
 else:
  report["outcome"]="GOOGLE_DEMO_AD_NOT_LOADED"
 report["actual_purchase_attempted"]=False
 report["ad_clicks"]=0;save()
 # Only the settings menu is tapped, never an ad. No assertion of instant
 # revocation if the 30-second slot naturally expired before this action.
 assert "GalleryActivity" in trace("returned to library after normal exit")
 report["slot_visible_before_revocation"]=find(name="retro64BannerSlot",attempts=1) is not None
 revoke()
 report["ad_slots_hidden_after_revocation"]=True
 report["real_checkpoint_after_exit"]=verify_local_checkpoint()
 # No new ad on a subsequent foreground session after revocation.
 before=demo_logs().count("gallery matched return consumed=true")
 sh("input","keyevent","HOME");time.sleep(1)
 launch();no_slots()
 assert demo_logs().count("gallery matched return consumed=true")==before==1
 report["subsequent_foreground_no_duplicate"]=True
 jobs=sh("dumpsys","jobscheduler")
 matches=[l for l in jobs.splitlines() if "JOB #" in l and pkg in l and "androidx.work.impl.background.systemjob.SystemJobService" in l]
 report["post_revoke_work_job_count"]=len(matches)
 save()
finally:screen_end(rec)
