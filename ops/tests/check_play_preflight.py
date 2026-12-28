"""Reject a preflight bundle that could be mistaken for a Play submission."""
import re
import sys
import xml.etree.ElementTree as ET
import zipfile
from pathlib import Path
ANDROID = "{http://schemas.android.com/apk/res/android}"
PACKAGE = "br.com.hubplayer.retro64studio"

def check(intermediates: Path, bundle: Path):
    candidates = [
        p for p in intermediates.rglob("AndroidManifest.xml")
        if "release" in p.as_posix().lower()
        and ("merged_manifest" in p.as_posix().lower() or "packaged_manifest" in p.as_posix().lower())
    ]
    matches = []
    for candidate in candidates:
        root = ET.parse(candidate).getroot()
        if root.get("package") == PACKAGE:
            matches.append((candidate, root))
    assert matches, "No merged release manifest for the expected package"
    for path, manifest in matches:
        permissions = {x.get(ANDROID + "name"):x for x in manifest.findall("uses-permission")}
        assert "android.permission.MANAGE_EXTERNAL_STORAGE" not in permissions, str(path)
        assert "com.android.vending.BILLING" in permissions, str(path)
        for permission in ("android.permission.READ_EXTERNAL_STORAGE", "android.permission.WRITE_EXTERNAL_STORAGE"):
            if permission in permissions:
                assert int(permissions[permission].get(ANDROID + "maxSdkVersion", "999")) <= 29, str(path)
        app = manifest.find("application")
        assert app is not None
        assert app.get(ANDROID + "requestLegacyExternalStorage") == "false", str(path)
        metadata = {x.get(ANDROID + "name"):x.get(ANDROID + "value") for x in app.findall("meta-data")}
        assert metadata.get("retro64_direct_checkout") == "false", str(path)
        assert metadata.get("com.google.android.play.billingclient.version") == "8.3.0", str(path)
    with zipfile.ZipFile(bundle) as z:
        assert z.testzip() is None
        assert "base/manifest/AndroidManifest.xml" in z.namelist()
        assert not any(re.match(r"(?i)^META-INF/[^/]+\.(RSA|DSA|EC|SF)$", n) for n in z.namelist()), "Preflight must not be signed"
        abis = {n.split("/")[2] for n in z.namelist() if n.startswith("base/lib/") and n.endswith(".so")}
        assert abis == {"arm64-v8a"}, abis
    print("Unsigned Play preflight manifest and ARM64 ABI validated; not a production AAB.")

if __name__ == "__main__":
    if len(sys.argv) != 3:
        raise SystemExit("usage: check_play_preflight.py INTERMEDIATES BUNDLE.aab")
    check(Path(sys.argv[1]), Path(sys.argv[2]))
