from pathlib import Path
import xml.etree.ElementTree as ET
P=Path("app/src/main/java/paulscode/android/mupen64plusae")
main=Path("app/src/main/AndroidManifest.xml").read_text()
play=Path("app/src/play/AndroidManifest.xml").read_text()
assert "RetroAchievementsHostOverrideReceiver" not in main
assert "RetroAchievementsHostOverrideReceiver" not in play
for name in ("NetplayPrefsActivity","RetroAchievementsPrefsActivity","NetplayService"):
    assert name+'" tools:node="remove"' in play
assert 'android:usesCleartextTraffic="false"' in play
config=Path("app/src/play/res/xml/network_security_config.xml").read_text()
assert "cleartextTrafficPermitted=\"true\"" not in config
assert 'cleartextTrafficPermitted="false"' in config
app=(P/"AppMupen64Plus.java").read_text()
assert '.remove("retroAchievementsHostOverride")' in app
ra=(P/"jni/RetroAchievementsManager.java").read_text()
assert 'bridge.rcheevosSetHost("https://retroachievements.org")' in ra
assert "raApiUrl(url)" in ra and "setInstanceFollowRedirects(false)" in ra and "Redirect rejected" in ra
assert "setHostOverride(" not in ra and "body.substring(0" not in ra
login=(P/"persistent/RetroAchievementsPrefsActivity.java").read_text()
assert "https://retroachievements.org/" in login and "setInstanceFollowRedirects(false)" in login and "Login response:" not in login
game=(P/"game/GameActivity.java").read_text()
assert "RETRO64_PLAY_DISTRIBUTION && extras.getBoolean( ActivityHelper.Keys.NETPLAY_ENABLED" in game
assert "raBadgeUrl(url)" in game and "setInstanceFollowRedirects(false)" in game
assert "retro64BluetoothHost" in game
core=(P/"jni/CoreService.java").read_text()
assert "RETRO64_PLAY_DISTRIBUTION && mGlobalPrefs.retroAchievementsEnabled" in core
assert "RETRO64_PLAY_DISTRIBUTION && extras.getBoolean(ActivityHelper.Keys.NETPLAY_ENABLED)" in core
gallery=(P/"GalleryActivity.java").read_text()
assert "getSubMenu().removeItem(R.id.menuItem_categoryNetplay)" in gallery
assert "getSubMenu().removeItem(R.id.menuItem_categoryRetroAchievements)" in gallery
assert "RETRO64_PLAY_DISTRIBUTION && downloadArt" in gallery
cache=(P/"task/CacheRomInfoService.java").read_text()
assert "LegacyNetworkPolicy.mayDownloadCover" in cache and "LegacyNetworkPolicy.coverUrl(sourceUrl)" in cache
assert "setInstanceFollowRedirects(false)" in cache
rom=(P/"util/RomDatabase.java").read_text()
assert "http://coverart" not in rom and "https://coverart" in rom
assert "AudioPlaybackCaptureConfiguration.Builder(projection)" in (P/"retro/AudioCaptureService.java").read_text()
assert "addMatchingUid(android.os.Process.myUid())" in (P/"retro/GameCaptureService.java").read_text()
print("Play v401 legacy routes blocked, HTTPS restrictions, local Bluetooth and internal capture preserved")
