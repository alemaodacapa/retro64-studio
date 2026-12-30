"""Actual Play closed x86 QA with a pinned silent public-domain ROM.
Unedited Android screenrecord captures only synthetic UI; no account/ads/network.
Release jobs require real native frames, actual capture output and checkpoint.
"""
import subprocess,time,re,xml.etree.ElementTree as ET,os,signal,json,atexit
from pathlib import Path
out=Path("dist-demo");out.mkdir(exist_ok=True)
pkg="br.com.hubplayer.retro64studio.monetization408x86"
report={"monetization_qa":"Google sample ad SDK and Billing library included; no account, no public key in sideload, no requests, no payment attempted.","rom":"SaveTest-N64 by Christopher Bonhage, Unlicense, verified author commit 74235925e30d21f89e68151f554bdb577cdbcf37","test_mode":"synthetic Android x86, airplane mode, no account; video evidence genuine raw screenrecord"}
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
  logs=adb("logcat","-d","-s","GamePrefs:I","Retro64ClosedQA:I","AndroidRuntime:E","libc:F","DEBUG:F","*:S")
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
# Initial local privacy dialog, actual UI.
tap(pattern="^Prefiro não informar")
tap(pattern="^Continuar")
assert find(name="retro64Home") is not None
report["privacy_initial"]=True;save()
verify_no_ad_work("before_game_unknown_age")
# Actual UI: undisclosed age cannot enable ads or access external checkout.
rec=screen_start("00-real-qa-premium-unavailable")
try:
 assert find(name="retro64Donate",attempts=1) is None
 assert find(name="retro64BannerSlot",attempts=1) is None and find(name="retro64HouseSlot",attempts=1) is None
 tap(name="retro64Pro")
 assert find(pattern="O pagamento pela Google Play estará disponível na versão oficial assinada",attempts=5) is not None
 tap(pattern="^Fechar\\s*$")
 assert find(name="retro64Home") is not None
 report["premium_sideload_no_purchase_ui"]=True
 report["no_ad_slots_or_donation_unknown_age"]=True;save()
finally:screen_end(rec)
rec=screen_start("01-real-local-rom-import")
try:
 tap(name="retro64Add")
 tap(name="buttonFilePicker")
 rom=find(pattern="SaveTest\\.z64",own=False,attempts=3)
 if rom is None:
  menu=find(pattern="Show roots|Open navigation drawer|Mostrar raízes|Abrir gaveta",own=False,attempts=3)
  if menu is not None:press(menu);tap(pattern="^Downloads|^Transferências",own=False,attempts=5)
  rom=find(pattern="SaveTest\\.z64",own=False,attempts=8)
 press(rom,delay=0.15)
 try:shade();time.sleep(.8);collapse()
 except subprocess.SubprocessError:pass
 assert find(name="retro64Continue",attempts=15) is not None
 report["rom_import_ui"]=True;save()
finally:screen_end(rec)
choose_renderer()
enable_fps_overlay()
# Clear only synthetic emulator logs so the next assertion is for launch, not settings UI.
adb("logcat","-c")
# Trial 1: real Home without capture -> checkpoint -> distinct native PID/load.
rec=screen_start("01d-real-home-without-capture")
try:
 start_real_game()
 expect_log("emulation profile found: GlideN64-Fast",seconds=30,tag="GamePrefs:I")
 expect_log("native frames confirmed",seconds=90)
 seen_pids=log_pids("native frames confirmed")
 assert seen_pids
 sh("input","keyevent","HOME");await_checkpoint_from(seen_pids);await_core_stopped()
 report["home_without_capture_checkpoint"]=verify_local_checkpoint();save()
 capture_pids=open_restored(seen_pids)
 seen_pids|=capture_pids
 report["home_without_capture_loaded_pids"]=sorted(capture_pids);save()
finally:screen_end(rec)
# Consent cancel and genuine AVD rotation: no capture service starts.
rec=screen_start("01e-real-consent-cancel-and-rotation")
try:
 tap(name="retro64GameVideo")
 assert find(pattern="^Gravar vídeo do jogo",attempts=5) is not None
 tap(pattern=r"^Cancelar\s*$")
 assert not fg_service("GameCaptureService") and "GameActivity" in trace("explicit recording dialog canceled")
 report["consent_canceled_no_capture"]=True;save()
 rotate_and_restore()
 report["rotation_verified"]=True;save()
finally:screen_end(rec)
# Trial 2: explicit consent, captured file, stop and Home -> final checkpoint.
rec=screen_start("02-real-media-projection-and-foreground-stop")
try:
 assert "GameActivity" in trace("game resumed before capture")
 expect_log("emulation profile found: GlideN64-Fast",seconds=30,tag="GamePrefs:I")
 report["per_rom_renderer_launch_log"]="GlideN64-Fast";save()
 expect_log("native frames confirmed",seconds=90)
 assert find(name="retro64GameVideo",attempts=6) is not None
 assert service_record("CoreService") is not None and not fg_service("CoreService"),"Core must be present and not foreground"
 trace("positive frame gate and video button visible")
 first_native_pids=capture_pids
 assert first_native_pids,"Positive native marker has no process ID"
 report["native_frames"]=True;report["core_not_foreground"]=True;report["first_native_pids"]=sorted(first_native_pids);save()
 tap(name="retro64GameVideo")
 assert find(pattern="^Gravar vídeo do jogo",attempts=5) is not None
 trace("explicit app recording confirmation shown")
 tap(pattern=r"^Continuar\s*$")
 report["explicit_recording_confirmation"]=True;save()
 for _ in range(12):
  if fg_service("GameCaptureService"):break
  n=find(pattern="While using the app|Durante o uso|Somente desta vez|Only this time",own=False,attempts=1)
  if n is not None:
   assert "GrantPermissionsActivity" in trace("audio permission dialog before tap"),"Audio grant prompt not resumed"
   press(n)
   for _ in range(8):
    if "GrantPermissionsActivity" not in trace("audio permission dialog after tap"):break
    time.sleep(.5)
   else:raise RuntimeError("Audio permission dialog still blocking")
   report["audio_permission_ui"]=True;save()
   continue
  # Android 14+ may offer a region/app selector. Select whole screen if shown.
  n=find(pattern=r"^(Share one app|Share a single app|A single app|Compartilhar um app|Um app|Um único app)\s*$",own=False,attempts=1)
  if n is not None:
   press(n)
   entire=find(pattern=r"^(Entire screen|Tela inteira|Share entire screen)\s*$",own=False,attempts=2)
   if entire is not None:press(entire)
   continue
  n=find(pattern=r"^(Start now|Iniciar agora|Start recording|Start sharing|Share screen|Share|Compartilhar tela|Compartilhar|Iniciar)\s*$",own=False,attempts=1)
  if n is not None:
   assert "MediaProjection" in trace("system capture consent before tap"),"Not system MediaProjection consent"
   press(n)
   trace("system capture consent clicked")
   report["media_projection_consent_ui"]=True;save()
   break
  n=find(pattern=r"^(Entire screen|Tela inteira|Share entire screen)\s*$",own=False,attempts=1)
  if n is not None:press(n);continue
  time.sleep(1)
 deadline=time.time()+35
 while time.time()<deadline:
  if fg_service("GameCaptureService") and find(name="retro64GameVideo",attempts=1) is not None:break
  time.sleep(2)
 else:raise RuntimeError("Actual MediaProjection FGS not observed")
 report["media_projection_foreground_observed"]=True;save();trace("MediaProjection foreground established")
 time.sleep(6)
 shade()
 notice=find(pattern=r"Retro64\s*[·-]\s*gravando",own=False,attempts=3)
 if notice is None:shade();notice=find(pattern=r"Retro64\s*[·-]\s*gravando",own=False,attempts=3)
 assert notice is not None,"Actual Retro64 capture notification was not visible"
 report["capture_notification_visible"]=True;save();trace("capture notification visible")
 stop=find(pattern=r"^(Parar|Stop)\s*$",own=False,attempts=4)
 if stop is not None:press(stop,delay=.1)
 else:
  collapse();tap(name="retro64GameVideo",delay=.1)
 collapse()
 # Background immediately after requesting stop, before finalization if still pending.
 sh("input","keyevent","HOME")
 deadline=time.time()+80
 paths=[]
 while time.time()<deadline:
  try:paths=sh("ls","/sdcard/Movies/Retro64").splitlines()
  except subprocess.CalledProcessError:pass
  paths=[x.strip() for x in paths if re.fullmatch(r"Retro64-[0-9-]+\.mp4",x.strip())]
  if paths and not fg_service("GameCaptureService"):break
  time.sleep(2)
 if not paths or fg_service("GameCaptureService"):raise RuntimeError("Capture still foreground or no finalized MediaStore clip")
 actual=out/"app-created-silent-test-clip.mp4"
 adb("pull","/sdcard/Movies/Retro64/"+paths[-1],str(actual))
 result=json.loads(subprocess.check_output(["ffprobe","-v","error","-show_streams","-show_format","-of","json",str(actual)]))
 assert float(result["format"]["duration"])>=1.0 and {s["codec_type"] for s in result["streams"]}>={"video","audio"}, "Capture output invalid"
 trace("app capture file verified")
 track_durations={}
 for stream in result["streams"]:
  kind=stream.get("codec_type")
  if kind in ("video","audio") and kind not in track_durations:
   value=stream.get("duration")
   track_durations[kind]=float(value) if value not in (None,"N/A") else None
 delta=abs(track_durations["video"]-track_durations["audio"]) if all(track_durations.get(k) is not None for k in ("video","audio")) else None
 report["actual_app_clip"]={"valid":True,"duration_seconds":float(result["format"]["duration"]),"tracks":["video","audio"],"duration_by_track_seconds":track_durations,"absolute_duration_difference_seconds":delta,"note":"Silent SaveTest ROM and software x86 graphics; stream presence only, no audio synchronization or physical-device claim."}
 report["share_scope"]="System permission is recording/casting consent, not file sharing. Static GameCaptureService and AudioCaptureService contain no ACTION_SEND or chooser; Retro64StudioActivity shares only on explicit UI action."
 save()
 await_checkpoint_from(capture_pids,seconds=60)
 report["background_checkpoint"]=True;report["capture_home_marker_count"]=verify_local_checkpoint();save()
 # Ensure native service has completed orderly shutdown, not just logged checkpoint.
 deadline=time.time()+30
 while time.time()<deadline and service_record("CoreService") is not None:time.sleep(1)
 assert service_record("CoreService") is None,"Core remained running after checkpoint shutdown"
 trace("Core stopped after committed checkpoint")
finally:screen_end(rec)
# Native reload from the same local ROM after actual background shutdown.
# Android may restore the previous GameActivity itself; accept the real entrypoint
# behavior rather than requiring a Gallery screen which is not necessarily shown.
rec=screen_start("03-real-checkpoint-reopen-and-exit")
try:
 sh("am","start","-W","-n",pkg+"/paulscode.android.mupen64plusae.SplashActivity")
 deadline=time.time()+50
 while time.time()<deadline:
  top=trace("reopen launcher result")
  if "GameActivity" in top:break
  if "GalleryActivity" in top and find(name="retro64Continue",attempts=1) is not None:
   start_real_game();break
  time.sleep(1)
 else:raise RuntimeError("App did not resume Gallery or GameActivity")
 second_pids=await_new_pid("native frames confirmed",seen_pids,seconds=90)
 await_checkpoint_load(second_pids)
 assert "GameActivity" in trace("restored native frames") and service_record("CoreService") is not None
 assert find(name="retro64GameVideo",attempts=5) is not None
 report["reopened_native_session"]=True;report["second_native_pids"]=sorted(second_pids);save()
 # Normal in-game exit UI, never force-stop or clear task/data.
 exit_item=find(pattern=r"^(Exit|Sair)\s*$",attempts=1)
 if exit_item is None:
  sh("input","keyevent","BACK");time.sleep(1)
  exit_item=find(pattern=r"^(Exit|Sair)\s*$",attempts=3)
 dialog=find(pattern="Are you sure you want to stop playing|Você tem certeza que quer parar de jogar",attempts=1)
 if dialog is None:
  press(exit_item)
  dialog=find(pattern="Are you sure you want to stop playing|Você tem certeza que quer parar de jogar",attempts=5)
 assert dialog is not None,"Normal game-exit confirmation missing"
 trace("exit confirmation shown")
 tap(pattern=r"^OK\s*$")
 await_checkpoint_from(second_pids)
 deadline=time.time()+30
 while time.time()<deadline and service_record("CoreService") is not None:time.sleep(1)
 assert service_record("CoreService") is None,"Reopened core remained running after exit checkpoint"
 report["reopened_exit_checkpoint"]=True;report["normal_exit_marker_count"]=verify_local_checkpoint();save();trace("normal game exit closed restored core")
 # Gallery is the normal destination after Exit; launch via icon if Android shows Home.
 top=trace("after normal game exit")
 if "GalleryActivity" not in top:
  launch()
 assert "GalleryActivity" in trace("returned to library") and find(name="retro64Home") is not None
finally:screen_end(rec)
# Actual user-initiated local export, where UI permits; do not forge a path.
rec=screen_start("04-real-local-export")
try:
 open_general_drawer()
 assert "GalleryActivity" in trace("export drawer opened")
 export_pattern=r"^(Import/Export Data|Importar/Exportar dados|Importação e exportação)\s*$"
 item=find(pattern=export_pattern,attempts=2)
 if item is None:
  # Settings was expanded after the earlier FPS preference; collapse the
  # visible header so Tools is no longer below the viewport.
  settings=find(pattern=r"^(Settings|Configurações)\s*$",attempts=2)
  display=find(pattern=r"^(Display|Tela|Exibição)\s*$",attempts=1)
  if settings is not None and display is not None:
   press(settings)
  tools=find(pattern=r"^(Tools|Ferramentas)\s*$",attempts=2)
  if tools is None:tools=scroll_find(r"^(Tools|Ferramentas)\s*$")
  assert drawer_visible(),"Actual navigation drawer not visible"
  press(tools)
  item=scroll_find(export_pattern)
 press(item)
 assert "ImportExportActivity" in trace("real Import/Export tool opened")
 # Prepare empty destination before picker; no test file is created.
 sh("mkdir","-p","/sdcard/Documents/Retro64-QA")
 assert not sh("find","/sdcard/Documents/Retro64-QA","-type","f").strip()
 tap(pattern=r"^(Export Game Data|Exportar dados do jogo|Exportar dados)\s*$",attempts=8)
 # Destination chooser is a genuine user-selected folder in synthetic storage.
 assert re.search(r"documentsui|DocumentsActivity",trace("SAF export picker opened"),re.I),"System document picker not resumed"
 n=find(pattern=r"^Retro64-QA(?:\s|$)",own=False,attempts=2)
 if n is None:
  d=find(pattern=r"^Documents(?:\s|$)|^Documentos(?:\s|$)",own=False,attempts=4)
  if d is not None:press(d);n=find(pattern=r"^Retro64-QA(?:\s|$)",own=False,attempts=4)
 if n is None:
  menu=find(pattern="Show roots|Open navigation drawer|Mostrar raízes|Abrir gaveta",own=False,attempts=2)
  if menu is not None:
   press(menu)
   tap(pattern="Internal storage|Internal shared storage|Android SDK|Armazenamento interno|sdk_gphone|^Pixel",own=False,attempts=5)
   tap(pattern=r"^Documents(?:\s|$)|^Documentos(?:\s|$)",own=False,attempts=5)
   n=find(pattern=r"^Retro64-QA(?:\s|$)",own=False,attempts=5)
 press(n)
 assert find(pattern=r"^Retro64-QA(?:\s|$)",own=False,attempts=3) is not None,"Actual destination folder not visible"
 tap(pattern="USE THIS FOLDER|USAR ESTA PASTA",own=False,attempts=6)
 allow=find(pattern=r"^(Allow|Permitir)\s*$",own=False,attempts=5)
 assert allow is not None,"SAF folder consent not visible"
 assert re.search(r"documentsui|DocumentsActivity",trace("SAF folder consent shown"),re.I),"Not the system SAF folder consent"
 # Observe the real service while consent returns; a small export might
 # legitimately finish before the notification shade opens.
 import threading
 observations=[];sampling_done=threading.Event()
 def sample_export():
  while not sampling_done.is_set():
   try:
    block=service_record("CopyToSdService")
    if block is not None and ("isForeground=true" in block or re.search(r"foregroundId=[1-9]\d*\b",block) is not None):
     observations.append(True)
     return
   except subprocess.SubprocessError:pass
   sampling_done.wait(.2)
 sampler=threading.Thread(target=sample_export,daemon=True);sampler.start()
 try:
  press(allow,delay=.1)
  shade();time.sleep(.8)
  report["data_sync_notification_visible"]=find(pattern="Exporting Data|Exportando dados",own=False,attempts=1) is not None
  collapse()
  deadline=time.time()+60
  listing=[]
  while time.time()<deadline:
   listing=sh("find","/sdcard/Documents/Retro64-QA","-type","f").splitlines()
   if listing and not fg_service("CopyToSdService"):break
   time.sleep(2)
  assert len(listing)>0 and not fg_service("CopyToSdService"),"No completed actual exported file"
  report["actual_export_files"]=len(listing)
 finally:
  sampling_done.set();sampler.join(5)
  report["data_sync_foreground_observed"]=bool(observations);save()
 # Verify that the exported checkpoint data itself is genuine, not merely
 # a directory or unrelated file. No source content or personal data logged.
 import shlex
 markers=[p for p in listing if p.endswith(".complete")]
 assert markers,"No actual exported checkpoint marker"
 for marker in markers:
  assert re.fullmatch(r"[A-Za-z0-9_./ (),+-]+",marker),"Unexpected synthetic exported marker path"
  state=marker[:-len(".complete")]
  signature=adb("shell",f"cat {shlex.quote(marker)}").strip()
  size=adb("shell",f"stat -c %s {shlex.quote(state)}").strip()
  digest=adb("shell",f"sha256sum {shlex.quote(state)}").split()[0]
  assert int(size)>0 and signature==size+":"+digest,"Exported checkpoint bytes do not match marker"
 report["actual_export_checkpoint_markers_verified"]=len(markers)
 assert "ImportExportActivity" in trace("local export verified")
 save()
finally:screen_end(rec)
assert "checkpoint failure:" not in adb("logcat","-d","-s","Retro64ClosedQA:I","*:S"),"Observed real checkpoint failure"
verify_no_ad_work("after_game_unknown_age")
report["complete"]=True;save()
