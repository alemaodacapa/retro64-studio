"""Static regression checks for the tester invite and Android launcher resources."""
from pathlib import Path
import struct

main = Path("app/src/main")
src = main / "java/paulscode/android/mupen64plusae"
link = (src / "retro/TesterGroupLink.java").read_text()
gallery = (src / "GalleryActivity.java").read_text()
discord = (src / "retro/CommunityLink.java").read_text()
assert 'https://chat.whatsapp.com/EknD3YnbfknCFbK9CcsZoY' in link
assert 'return CommunityLink.available(activity);' in link
assert 'setNegativeButton("Cancelar", null)' in link
assert 'setPositiveButton("Abrir WhatsApp", (dialog, which) -> open(activity))' in link
assert link.count('if (!available(activity)) return;') == 2
assert 'Intent.ACTION_VIEW, Uri.parse(INVITE_URL)' in link
assert 'Intent.CATEGORY_BROWSABLE' in link
assert 'não envia prints ou informações automaticamente' in link
assert 'if (TesterGroupLink.available(this)) add.accept("Grupo de testadores no WhatsApp",()->TesterGroupLink.confirm(this));' in gallery
assert 'if (CommunityLink.available(this)) add.accept("Comunidade HubPlayer no Discord",()->CommunityLink.confirm(this));' in gallery
assert 'https://discord.gg/b8GaRq58w' in discord
assert 'android:icon="@mipmap/ic_launcher"' in (main / "AndroidManifest.xml").read_text()
assert 'android:roundIcon="@mipmap/ic_launcher_round"' in (main / "AndroidManifest.xml").read_text()

def check_image(path, size):
    data = path.read_bytes()
    assert data[:8] == b"\x89PNG\r\n\x1a\n", path
    assert struct.unpack(">II", data[16:24]) == (size, size), path

for density, size, adaptive in [('mdpi',48,108),('hdpi',72,162),('xhdpi',96,216),('xxhdpi',144,324),('xxxhdpi',192,432)]:
    folder = main / "res" / ("mipmap-" + density)
    check_image(folder / "ic_launcher.png",size)
    check_image(folder / "ic_launcher_round.png",size)
    check_image(folder / "ic_launcher_foreground.png",adaptive)
for density,size in [('ldpi',36),('mdpi',48),('hdpi',72),('xhdpi',96)]:
    check_image(main / "res" / ("drawable-" + density) / "icon.png",size)
print("PASS WhatsApp consent controls, Discord preserved, launcher density resources")

# The same non-translatable brand supplies both the application and launchable activity labels.
import xml.etree.ElementTree as ET
values = ET.parse(main / "res/values/strings-no-translate.xml").getroot()
assert values.find("./string[@name='app_name']").text == "Retro64 Studio"
assert values.find("./string[@name='app_name']").get("translatable") == "false"
assert values.find("./string[@name='SplashActivity_title']").text == "@string/app_name"
assert values.find("./string[@name='GalleryActivity_title']").text == "@string/app_name"
assert 'android:label="@string/app_name"' in (main / "AndroidManifest.xml").read_text()
assert 'android:label="@string/SplashActivity_title"' in (main / "AndroidManifest.xml").read_text()
print("PASS shared Retro64 Studio launcher/application name")
