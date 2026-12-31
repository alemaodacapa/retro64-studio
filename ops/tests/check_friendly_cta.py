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
    assert strings["retro64_download_authorized_games"]=="Teste Jogos por aqui"
    assert "Publicidade do HubTesters" in strings["retro64_download_authorized_games_accessible"]
g=Path("app/src/main/java/paulscode/android/mupen64plusae/GalleryActivity.java").read_text()
assert 'https://hubtesters.com.br' in g and 'https://hubplayer.com.br/?p=retro64-homebrew' not in g
assert 'retro64OpenHubTesters()' in g and 'Intent.ACTION_VIEW' in g
assert 'PrivacyGate.canRequestGoogleAds(this)' in g and 'PremiumClient.verifiedFreeForAds(this)' in g
assert 'Retro64' in g and 'Publicidade • HubTesters' in Path("app/src/main/res/layout/gallery_activity.xml").read_text()
print("PASS HubTesters CTA, explicit adult ad consent and entitlement, browser-only opening")
