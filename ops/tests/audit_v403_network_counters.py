"""Synthetic app UID packet-attempt counts only. No payloads, host IDs,
account, screenshots, IP addresses or raw logcat; packets are blocked.
The system Play/GMS and DNS resolver run outside this UID, unmeasured.
"""
import re, subprocess, time, json, xml.etree.ElementTree as ET
from pathlib import Path
out=Path("audit-results");out.mkdir(exist_ok=True)
pkg="br.com.hubplayer.retro64studio.networkaudit403"
def adb(*args):
 return subprocess.check_output(["adb",*args],timeout=55,stderr=subprocess.DEVNULL).decode(errors="replace")
def sh(*args):return adb("shell",*args)
chain="RETROQA"
families=["iptables","ip6tables"]
labels=["TCP443","TCP80","TCP53","UDP443","UDP53","OTHER"]
report={"build":"v403 x86_64 Play preflight; real ads/test ads disabled; no public billing key, no Firebase, no account","scope":"app UID OUTPUT attempts; dropped before transmission, no other UID or DNS attribution; cannot prove TLS or domain or successful API calls; not equivalent to official ABI/signature","samples":[]}
def save():
 (out/"METADATA.json").write_text(json.dumps(report,ensure_ascii=False,indent=2))
save()
# The package manager's explicit UID listing is authoritative. Require the
# exact package to appear exactly once, an application UID, and no other
# package with that UID. Keep the UID and other package names in memory only.
def identify_uid():
 for command in [("cmd","package","list","packages","-U"),("pm","list","packages","-U")]:
  try:
   raw=sh(*command)
   parsed=[(m.group(1),m.group(2)) for line in raw.splitlines() if (m:=re.fullmatch(r"package:(\S+)\s+uid:(\d+)\s*",line.strip()))]
   matches=[v for k,v in parsed if k==pkg]
   if len(matches)==1 and 10000<=int(matches[0])<100000 and sum(v==matches[0] for k,v in parsed)==1:
    report["uid_identification"]={"verified":True,"method":"cmd package list packages -U" if command[0]=="cmd" else "pm list packages -U","unique_application_package":True}
    save()
    return matches[0]
  except (subprocess.SubprocessError,ValueError):pass
 report["uid_identification"]={"verified":False,"reason":"Exact unique application UID not proven; network remains disabled"}
 save()
 raise RuntimeError("Fail closed: exact application UID not proven")
uid=identify_uid()
# Fail closed before enabling internet. Counters never log addresses or payloads.
for ipt in families:
 sh(ipt,"-N",chain)
 for proto,port in [("tcp","443"),("tcp","80"),("tcp","53"),("udp","443"),("udp","53")]:
  sh(ipt,"-A",chain,"-p",proto,"--dport",port,"-j","DROP")
 sh(ipt,"-A",chain,"-j","DROP")
 sh(ipt,"-I","OUTPUT","1","-m","owner","--uid-owner",uid,"-j",chain)
 sh(ipt,"-C","OUTPUT","-m","owner","--uid-owner",uid,"-j",chain)
report["egress_guard_verified"]={"IPv4":True,"IPv6":True,"action":"DROP"};save()
def zero():
 for ipt in families:sh(ipt,"-Z",chain)
def sample(name,seconds=12):
 time.sleep(seconds);counts={}
 for ipt in families:
  lines=sh(ipt,"-L",chain,"-n","-v","-x").splitlines()
  rows=[line.split() for line in lines if re.match(r"^\s*\d+\s+\d+\s+DROP\s+",line)]
  if len(rows)!=6:raise RuntimeError("Unexpected counter layout")
  counts["IPv4" if ipt=="iptables" else "IPv6"]={label:{"packets":int(row[0]),"bytes":int(row[1])} for label,row in zip(labels,rows)}
 report["samples"].append({"scenario":name,"seconds_minimum":seconds,"blocked_attempt_counts":counts})
 save();zero()
def ui():
 sh("uiautomator","dump","/sdcard/retro-audit-ui.xml")
 return ET.fromstring(adb("exec-out","cat","/sdcard/retro-audit-ui.xml"))
def tap(label=None,name=None,attempts=6):
 for _ in range(attempts):
  try:
   for n in ui().iter("node"):
    if n.get("package")!=pkg or n.get("enabled")!="true":continue
    if label is not None and n.get("text","").strip().casefold()!=label.casefold():continue
    if name is not None and not n.get("resource-id","").endswith("/"+name):continue
    b=list(map(int,re.findall(r"\d+",n.get("bounds",""))))
    if len(b)==4:
     sh("input","tap",str((b[0]+b[2])//2),str((b[1]+b[3])//2));time.sleep(2);return True
  except (subprocess.SubprocessError,ET.ParseError):pass
  time.sleep(2)
 return False
def launch():
 sh("am","force-stop",pkg)
 sh("pm","clear",pkg)
 sh("pm","grant",pkg,"android.permission.POST_NOTIFICATIONS")
 zero()
 sh("am","start","-W","-n",pkg+"/paulscode.android.mupen64plusae.SplashActivity")
def status(name,passed):
 report.setdefault("ui",{})[name]=passed;save()
# Enable the network only after both per-UID drop rules verified.
sh("cmd","connectivity","airplane-mode","disable")
sh("svc","wifi","enable");sh("svc","data","enable")
time.sleep(12)
report["network_enabled"]=sh("settings","get","global","airplane_mode_on").strip()=="0";save()
launch();sample("fresh-install-before-any-choice")
if tap(label="Prefiro não informar"):
 status("age-not-disclosed",True);sample("not-disclosed-before-continue")
 status("continue",tap(label="Continuar"));sample("not-disclosed-library")
 # Real review UI, not preseeded prefs.
 if tap(name="retro64ThemeToggle") and tap(label="Privacidade e faixa etária") and tap(label="Rever consentimento opcional"):
  status("review-optional-settings",True);sample("review-optional-denied");tap(label="Continuar")
else:status("age-not-disclosed",False)
for label,prefix in [("Menor de 18","minor"),("18 anos ou mais","adult-self-declared")]:
 launch();sample(prefix+"-before-choice",8)
 if not tap(label=label):status(prefix,False);continue
 status(prefix,True);sample(prefix+"-after-choice")
 if tap(label="Continuar",attempts=3):
  status(prefix+"-continue",True);sample(prefix+"-after-fail-closed")
 if tap(label="Recusar opcionais",attempts=2):
  status(prefix+"-refusal",True);sample(prefix+"-refused")
 else:status(prefix+"-refusal","unreachable: no verified Play adult signal without account")
 # Never forge age signals or consent, never sign in, never purchase or enable ads.
report["not_tested"]=["signed official ARM64 AAB","Play-owned adult age signal","actual adult opt-in and revocation if unreachable","Billing transaction/API with account","outside app UID network and domains","TLS endpoint verification","v401 runtime (source compared only)"]
save()
