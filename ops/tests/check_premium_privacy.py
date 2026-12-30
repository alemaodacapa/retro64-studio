from pathlib import Path
import xml.etree.ElementTree as ET

ROOT=Path("app/src")
ns="{http://schemas.android.com/apk/res/android}"
base=ROOT/"main/java/paulscode/android/mupen64plusae"
layout=ET.parse(ROOT/"main/res/layout/gallery_activity.xml").getroot()
ids=["@+id/retro64HouseSlot","@+id/retro64BannerSlot"]
matches=[p for p in layout.iter() if set(ids)<=set(c.get(ns+"id") for c in p)]
assert len(matches)==1 and matches[0].tag=="LinearLayout", "Ad rows must be distinct siblings in the vertical content column"
for node in matches[0]:
    if node.get(ns+"id") in ids:
        assert node.get(ns+"visibility")=="gone"
        assert node.get(ns+"layout_height") in ("48dp","50dp")
gallery=(base/"GalleryActivity.java").read_text()
ads=(ROOT/"ads/java/paulscode/android/mupen64plusae/GalleryAdController.java").read_text()
noads=(ROOT/"noads/java/paulscode/android/mupen64plusae/GalleryAdController.java").read_text()
assert "void retro64ShowHouse()" in ads and "retro64HouseSlot" in ads
assert "clearBanner();clearHouse();" in ads
assert "retro64Ads.refresh()" in gallery and "clearBanner();clearHouse();" in noads
assert "com.google.android.gms.ads" not in noads and "com.google.android.ump" not in noads
assert "PremiumClient.watch(this,this::retro64RefreshEntitlement)" in gallery
assert "PrivacyGate.canRequestGoogleAds(activity)" in ads
assert ads.index("!retro64AdsForeground||!retro64AdsAllowed()") < ads.index("UserMessagingPlatform.getConsentInformation(activity)")
assert "info.canRequestAds()" in ads and "retro64CanLoad(epoch,info)" in ads
assert "4638855525" not in ads
game=(base/"game/GameActivity.java").read_text()
assert "PremiumClient.watch(this,this::retro64GameAds)" in game
assert "AdBreakPolicy.mayOffer" in game
assert "Never show promotions during gameplay or capture" in game
client=(base/"retro/PremiumClient.java").read_text()
assert "return play()?PlayPremium.active(c)" in client
assert "EntitlementPolicy.resolve(" in client and "entitlementChanged(a)" in client
assert "payment_methods" in client and "checkout_available" in client and "paypal_available" in client
assert "updateDonationButton" in client and "donation_available" in client
play=(ROOT/"play/java/paulscode/android/mupen64plusae/retro/DirectSupport.java").read_text()
assert "paypal.com" not in play and "return false;" in play
store=(ROOT/"play/java/paulscode/android/mupen64plusae/retro/PlayAgeSignals.java").read_text()
assert "requestAgeSignalsAccess" in store and "checkAgeSignals" in store
assert ".installId()" not in store and ".significantChangeApprovalDate()" not in store
gradle=Path("app/build.gradle").read_text()
assert 'findProperty("retro64ProductionAdsEnabled") == "true"' in gradle
assert "age-signals:0.0.6" in gradle
print("Separate Google/house rows, consent and distribution source guards verified.")
