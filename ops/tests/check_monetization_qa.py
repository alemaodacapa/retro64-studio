"""Verify the distinct QA package cannot present a live purchase or AdMob unit."""
from pathlib import Path
import sys
import xml.etree.ElementTree as ET
import zipfile
NS="{http://schemas.android.com/apk/res/android}"
PACKAGE="br.com.hubplayer.retro64studio.monetizationpreview"
def verify(root, apk):
    matching=[]
    for path in root.rglob("AndroidManifest.xml"):
        if "debug" not in path.as_posix().lower() or not any(x in path.as_posix().lower() for x in ("merged_manifest","packaged_manifest")):
            continue
        item=ET.parse(path).getroot()
        if item.get("package")==PACKAGE:
            matching.append(item)
    assert matching, "Expected QA package manifest missing"
    for item in matching:
        app=item.find("application")
        assert app is not None
        data={x.get(NS+"name"):x.get(NS+"value") for x in app.findall("meta-data")}
        assert data.get("retro64_qa_mode")=="true", data
        assert data.get("retro64_direct_checkout")=="false", data
        assert data.get("com.google.android.gms.ads.APPLICATION_ID")=="ca-app-pub-3940256099942544~3347511713", data
        assert not any(x.get(NS+"name")=="com.android.vending.BILLING" for x in item.findall("uses-permission"))
    with zipfile.ZipFile(apk) as z:
        assert z.testzip() is None
        abis={n.split("/")[1] for n in z.namelist() if n.startswith("lib/") and n.endswith(".so")}
        assert abis=={"arm64-v8a"}, abis
    print("QA manifest: separate package, sample app ID, no checkout/Billing, ARM64 validated.")
if __name__=="__main__":
    verify(Path(sys.argv[1]),Path(sys.argv[2]))
