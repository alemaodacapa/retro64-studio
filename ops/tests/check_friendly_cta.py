from pathlib import Path
import xml.etree.ElementTree as ET
ns="{http://schemas.android.com/apk/res/android}"
root=ET.parse("app/src/main/res/layout/gallery_activity.xml").getroot()
button=next(n for n in root.iter("Button") if n.get(ns+"id")=="@+id/retro64LegalGames")
assert button.get(ns+"text")=="@string/retro64_download_authorized_games"
assert button.get(ns+"contentDescription")=="@string/retro64_download_authorized_games_accessible"
assert button.get(ns+"layout_height")=="48dp"
assert button.get(ns+"maxLines")=="1"
assert button.get(ns+"drawableStart")=="@drawable/retro64_download_link_icon"
for p in ("app/src/main/res/values/strings.xml","app/src/main/res/values-pt-rBR/strings.xml"):
    strings={x.get("name"):x.text for x in ET.parse(p).getroot().findall("string")}
    assert strings["retro64_download_authorized_games"]=="Baixe mais jogos por aqui"
    assert "Jogos autorizados" in strings["retro64_download_authorized_games_accessible"]
g=Path("app/src/main/java/paulscode/android/mupen64plusae/GalleryActivity.java").read_text()
line=next(x for x in g.splitlines() if "legal.setOnClickListener" in x)
assert "RETRO64_HOMEBREW_REVIEWED" in line and "https://hubplayer.com.br/?p=retro64-homebrew" in line
assert "ACTION_VIEW" in line and "?p=home" not in line
print("CTA exact label, 48dp, icon, accessible label and authorized-only destination verified")
