"""Examine the actual unsigned AAB independently of Gradle configuration."""
import os, re, struct, sys, zipfile
import xml.etree.ElementTree as ET
from pathlib import Path
ANDROID="{http://schemas.android.com/apk/res/android}"
aab,manifest_path=map(Path,sys.argv[1:])
manifest=ET.parse(manifest_path).getroot()
assert manifest.get("package")=="br.com.hubplayer.retro64studio"
assert manifest.get(ANDROID+"versionCode")=="408"
assert manifest.find("uses-sdk").get(ANDROID+"targetSdkVersion")=="36"
permissions={x.get(ANDROID+"name"):x for x in manifest.findall("uses-permission")}
assert "com.android.vending.BILLING" in permissions
assert "android.permission.FOREGROUND_SERVICE_CONNECTED_DEVICE" not in permissions
assert "android.permission.FOREGROUND_SERVICE_DATA_SYNC" in permissions
assert "android.permission.FOREGROUND_SERVICE_MEDIA_PROJECTION" in permissions
assert "android.permission.MANAGE_EXTERNAL_STORAGE" not in permissions
for perm in ("android.permission.READ_EXTERNAL_STORAGE","android.permission.WRITE_EXTERNAL_STORAGE"):
    if perm in permissions: assert int(permissions[perm].get(ANDROID+"maxSdkVersion","999"))<=29
app=manifest.find("application")
# bundletool serializes Android flag attributes as either names or integer
# values. Only exact audited service names and exact bit patterns are legal.
expected_services={
    "paulscode.android.mupen64plusae.jni.CoreService":None,
    "paulscode.android.mupen64plusae.task.SyncProgramsJobService":None,
    "paulscode.android.mupen64plusae.retro.GameCaptureService":32,
    "paulscode.android.mupen64plusae.retro.AudioCaptureService":32,
    "paulscode.android.mupen64plusae.task.CacheRomInfoService":1,
    "paulscode.android.mupen64plusae.task.ExtractTexturesService":1,
    "paulscode.android.mupen64plusae.task.DeleteFilesService":1,
    "paulscode.android.mupen64plusae.task.CopyToSdService":1,
    "paulscode.android.mupen64plusae.task.CopyFromSdService":1,
}
def normalized_fgs(raw):
    if raw is None:return None
    if raw=="mediaProjection":return 32
    if raw=="dataSync":return 1
    assert re.fullmatch(r"(?:0[xX][0-9A-Fa-f]+|[0-9]+)",raw),("Unexpected FGS representation",raw)
    return int(raw,16) if raw.lower().startswith("0x") else int(raw,10)
# SDK services may be present, but must never acquire any FGS type.
sdk_services={"com.google.android.gms.ads.AdService",
              "com.google.android.datatransport.runtime.backends.TransportBackendDiscovery",
              "com.google.android.datatransport.runtime.scheduling.jobscheduling.JobInfoSchedulerService",
              "androidx.work.impl.background.systemalarm.SystemAlarmService",
              "androidx.work.impl.background.systemjob.SystemJobService",
              "androidx.room.MultiInstanceInvalidationService"}
actual_services={}
for n in app.findall("service"):
    name=n.get(ANDROID+"name")
    raw=n.get(ANDROID+"foregroundServiceType")
    assert (name in expected_services or name in sdk_services) and name not in actual_services,("Unexpected or duplicate service",name)
    if name=="androidx.work.impl.background.systemjob.SystemJobService":
        assert n.get(ANDROID+"permission")=="android.permission.BIND_JOB_SERVICE" and n.get(ANDROID+"enabled")=="false" and n.get(ANDROID+"exported")=="true",name
    elif name in sdk_services:
        assert n.get(ANDROID+"exported","false")=="false",name
    if name=="androidx.work.impl.background.systemalarm.SystemAlarmService":
        assert n.get(ANDROID+"enabled")=="false",name
    actual_services[name]=normalized_fgs(raw)
    assert actual_services[name]==expected_services.get(name),(name,raw,actual_services[name],expected_services.get(name))
assert {k:v for k,v in actual_services.items() if k in expected_services}==expected_services,("Missing service",sorted(set(expected_services)-set(actual_services)))
print("Verified FGS service map (none, 0x1=dataSync, 0x20=mediaProjection):")
for name,value in sorted(actual_services.items()):
    print(name, "none" if value is None else hex(value))
assert app.get(ANDROID+"debuggable","false")=="false"
assert app.get(ANDROID+"requestLegacyExternalStorage")=="false"
assert app.get(ANDROID+"usesCleartextTraffic")=="false"
components={n.get(ANDROID+"name","") for n in app if n.tag in ("activity","service","receiver")}
for forbidden in ("SystemForegroundService","DiagnosticsReceiver","RetroAchievementsHostOverrideReceiver","NetplayPrefsActivity","RetroAchievementsPrefsActivity","NetplayService"):
    assert not any(c.endswith("."+forbidden) for c in components), forbidden
metadata={x.get(ANDROID+"name"):x.get(ANDROID+"value") for x in app.findall("meta-data")}
assert metadata["retro64_direct_checkout"]=="false"
assert metadata["com.google.android.play.billingclient.version"]=="8.3.0"
assert metadata["com.google.android.gms.ads.APPLICATION_ID"]=="ca-app-pub-3940256099942544~3347511713"
assert metadata["firebase_analytics_collection_enabled"]=="false"
assert metadata["com.google.android.gms.ads.DELAY_APP_MEASUREMENT_INIT"]=="true"
assert not any("AD_ID" in p or "AD_SERVICES" in p or "ADSERVICES" in p for p in permissions)
assert not any("MobileAdsInitProvider" in p.get(ANDROID+"name","") for p in app.findall("provider"))
assert not any("FirebaseInitProvider" in p.get(ANDROID+"name","") for p in app.findall("provider"))
# All startup providers and initializer metadata must be known offline AndroidX components.
for provider in app.findall("provider"):
    name=provider.get(ANDROID+"name","")
    assert name in ("androidx.core.content.FileProvider","androidx.startup.InitializationProvider"),name
    if name=="androidx.startup.InitializationProvider":
        for meta in provider.findall("meta-data"):
            assert meta.get(ANDROID+"name","") in ("androidx.emoji2.text.EmojiCompatInitializer","androidx.lifecycle.ProcessLifecycleInitializer","androidx.profileinstaller.ProfileInstallerInitializer"),meta.get(ANDROID+"name")
# Check the generated compiler constants, not merely command-line properties.
configs=[p for p in Path("app/build/generated").rglob("BuildConfig.java") if "RETRO64_PLAY_DISTRIBUTION" in p.read_text()]
assert configs, "Missing generated BuildConfig"
for p in configs:
    source=p.read_text()
    for name,value in (("RETRO64_PLAY_DISTRIBUTION","true"),("RETRO64_CLOSED_OFFLINE","false"),("RETRO64_SAFE_PLAY_LIFECYCLE","true"),("RETRO64_MONETIZATION_QA","true"),("RETRO64_ANALYTICS_ENABLED","false"),("RETRO64_PRODUCTION_ADS_ENABLED","false"),("RETRO64_TEST_ADS","true"),("RETRO64_MEDIATION_QA","false"),("RETRO64_HOMEBREW_REVIEWED","true")):
        assert re.search(r"\b"+name+r"\s*=\s*"+value+r"\s*;", source), name
    assert os.environ["RETRO64_PLAY_BILLING_PUBLIC_KEY"] in source
    assert "ca-app-pub-3940256099942544/6300978111" in source
    assert "ca-app-pub-3940256099942544/2247696110" in source
with zipfile.ZipFile(aab) as z:
    assert z.testzip() is None
    names=z.namelist()
    assert not any(re.match(r"(?i)^META-INF/[^/]+\.(RSA|DSA|EC|SF)$", n) for n in names)
    assert not any(n.lower().endswith((".z64",".n64",".v64")) for n in names)
    for required in ("Glide64mk2.ini","RiceVideoLinux.ini","font.ttf","gln64.conf","gln64rom.conf","mupen64plus.ini","mupencheat.default"):
        assert "base/assets/mupen64plus_data/"+required in names
    dex=[z.read(n) for n in names if re.match(r"base/dex/classes\d*\.dex$", n)]
    assert dex
    assert any(b"https://hubplayer.com.br/?p=retro64-homebrew" in x for x in dex), "Missing reviewed legal route"
    assert any(os.environ["RETRO64_PLAY_BILLING_PUBLIC_KEY"].encode() in x for x in dex),"Missing actual public verification key"
    for required in (b"retro64_premium_lifetime",b"ca-app-pub-3940256099942544/6300978111",b"ca-app-pub-3940256099942544/2247696110"):
        assert any(required in x for x in dex),required
    for forbidden in (b"com/google/firebase/analytics/",b"ca-app-pub-2515537651988762",b"com/pangle/ads",b"com/facebook/ads/AudienceNetworkAds",b"com/unity3d/ads/UnityAds"):
        assert not any(forbidden in x for x in dex), "Unexpected mediation SDK"
    libs=[n for n in names if n.startswith("base/lib/") and n.endswith(".so")]
    assert {n.split("/")[2] for n in libs}=={"arm64-v8a"}
    for lib in libs:
        elf=z.read(lib)
        assert elf[:6]==b"\x7fELF\x02\x01", lib
        offset=struct.unpack_from("<Q",elf,32)[0]
        size,count=struct.unpack_from("<HH",elf,54)
        loads=0
        for i in range(count):
            kind,_,start,virtual,_,_,_,align=struct.unpack_from("<IIQQQQQQ",elf,offset+i*size)
            if kind==1:
                loads+=1
                assert align>=16384 and (virtual-start)%16384==0, (lib,align)
        assert loads, lib
print("Actual unsigned ARM64 QA AAB, official package, Billing 8.3 and Google demo-only ad IDs, no advertising ID permissions, no analytics/mediation/live ads, no ROMs, ELF 16K verified.")
